package com.example.engine

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.RoomType
import com.example.data.ScheduleEntry
import com.example.data.ScheduleStatus
import com.example.data.SchoolClass
import com.example.data.SchoolUnit
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeachingAllocation
import com.example.ui.theme.SubjectPalette
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class ExcelSheetInfo(
    val name: String,
    val detectedUnit: SchoolUnit,
    val rowCount: Int,
    val colCount: Int,
    val mergedRangeCount: Int,
    val detectedClasses: List<String>,
    val previewGrid: List<List<String>>
)

data class UnmappedExcelItem(
    val id: String,
    val sheetName: String,
    val unit: SchoolUnit,
    val cellRef: String,
    val rawText: String,
    val contextDay: String,
    val contextClass: String,
    val suggestedAction: String,
    val resolution: String = "PENDING"
)

data class ExcelImportPreview(
    val fileName: String,
    val sheets: List<ExcelSheetInfo>,
    val teachers: List<Teacher>,
    val classes: List<SchoolClass>,
    val subjects: List<Subject>,
    val rooms: List<Room>,
    val allocations: List<TeachingAllocation>,
    val schedules: List<ScheduleEntry>,
    val detectedBreaks: List<String>,
    val unmappedItems: List<UnmappedExcelItem>
)

object ExcelImportEngine {

    private val DAY_WORDS = listOf("SENIN", "SELASA", "RABU", "KAMIS", "JUMAT", "JUM'AT", "SABTU")
    private val BREAK_WORDS = listOf(
        "ISTIRAHAT", "SHALAT", "SHOLAT", "SALAT", "DZUHUR", "ZUHUR",
        "DHUHA", "UPACARA", "PEMBIASAAN", "LITERASI", "APEL", "PULANG"
    )

    fun parseWorkbook(context: Context, uri: Uri, displayFileName: String): Result<ExcelImportPreview> {
        return try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return Result.failure(IllegalStateException("Tidak dapat membuka file Excel."))
            stream.use { readZipWorkbook(it, displayFileName) }
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Gagal membaca file Excel: ${e.localizedMessage ?: "format tidak didukung"}"))
        }
    }

    private fun readZipWorkbook(inputStream: InputStream, fileName: String): Result<ExcelImportPreview> {
        val archive = mutableMapOf<String, ByteArray>()
        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    archive[entry.name] = zip.readBytes()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val workbookXml = archive["xl/workbook.xml"]
            ?: return Result.failure(IllegalArgumentException("Struktur workbook .xlsx tidak ditemukan."))

        val strings = archive["xl/sharedStrings.xml"]?.let(::readSharedStrings).orEmpty()
        val relMap = archive["xl/_rels/workbook.xml.rels"]?.let(::readRels).orEmpty()
        val sheets = readSheetList(workbookXml, relMap)

        val infoList = mutableListOf<ExcelSheetInfo>()
        val teacherByCode = linkedMapOf<String, Teacher>()
        val classByKey = linkedMapOf<String, SchoolClass>()
        val subjectByKey = linkedMapOf<String, Subject>()
        val roomByKey = linkedMapOf<String, Room>()
        val importedSchedules = mutableListOf<ScheduleEntry>()
        val breakLines = mutableListOf<String>()
        val unmapped = mutableListOf<UnmappedExcelItem>()
        var paletteCursor = 0

        for ((sheetName, relTarget) in sheets) {
            val path = if (relTarget.startsWith("xl/")) relTarget else "xl/${relTarget.removePrefix("/")}"
            val xmlBytes = archive[path] ?: continue
            val (grid, mergedTotal) = readSheetGrid(xmlBytes, strings)
            val unit = guessUnit(sheetName)
            val rows = grid.size
            val cols = grid.maxOfOrNull { it.size } ?: 0

            val classColumns = mutableMapOf<Int, SchoolClass>()
            for (r in 0 until minOf(rows, 18)) {
                val row = grid[r]
                for (c in row.indices) {
                    val label = row[c].trim()
                    if (looksLikeClassLabel(label, unit)) {
                        val normalized = label.uppercase().replace(Regex("\\s+"), " ")
                        val key = "${unit.name}_$normalized"
                        val cls = classByKey.getOrPut(key) {
                            SchoolClass(
                                id = sanitizeId("imp_cls_$key"),
                                name = normalized,
                                grade = guessGrade(normalized, unit),
                                unit = unit.name,
                                studentCount = 30L
                            )
                        }
                        if (c !in classColumns) classColumns[c] = cls
                        val rId = "imp_room_${cls.id}"
                        roomByKey.putIfAbsent(
                            rId,
                            Room(
                                id = rId,
                                name = "R. ${cls.name}",
                                capacity = 32L,
                                roomType = RoomType.KELAS.name,
                                unit = unit.name,
                                available = true
                            )
                        )
                    }
                }
            }

            // Read teacher code legend if present
            for (r in 0 until rows) {
                val row = grid[r]
                val joined = row.joinToString(" ").uppercase()
                if (joined.contains("NAMA GURU") && (joined.contains("KD") || joined.contains("KODE"))) {
                    val codeCol = row.indexOfFirst { it.trim().equals("KD", true) || it.uppercase().contains("KODE") }
                    val nameCol = row.indexOfFirst { it.uppercase().contains("NAMA GURU") }
                    if (codeCol >= 0 && nameCol >= 0) {
                        for (rr in r + 1 until rows) {
                            val lr = grid[rr]
                            val kd = lr.getOrNull(codeCol)?.trim().orEmpty().uppercase()
                            val tName = lr.getOrNull(nameCol)?.trim().orEmpty()
                            if (kd.isBlank() && tName.isBlank()) break
                            if (kd.isNotBlank() && tName.length >= 2 && kd.length <= 12 && kd !in DAY_WORDS) {
                                teacherByCode.putIfAbsent(
                                    kd,
                                    Teacher(
                                        id = sanitizeId("imp_tch_$kd"),
                                        name = tName,
                                        code = kd,
                                        unit = unit.name,
                                        maxHoursPerWeek = 24L,
                                        maxHoursPerDay = 6L,
                                        active = true
                                    )
                                )
                            } else if (tName.isNotBlank()) {
                                unmapped.add(
                                    UnmappedExcelItem(
                                        id = "unm_t_${sheetName}_${rr}_$nameCol",
                                        sheetName = sheetName,
                                        unit = unit,
                                        cellRef = "${columnName(nameCol)}${rr + 1}",
                                        rawText = "$kd — $tName",
                                        contextDay = "-",
                                        contextClass = "Daftar Guru",
                                        suggestedAction = "Konfirmasi nama & kode guru"
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Parse daily schedule cells
            var activeDay = "Senin"
            var activePeriod = 0
            for (r in 0 until rows) {
                val row = grid[r]
                if (row.all { it.isBlank() }) continue

                val dayToken = row.take(3).firstNotNullOfOrNull { cell ->
                    val up = cell.trim().uppercase()
                    DAY_WORDS.firstOrNull { up == it || up.startsWith("$it ") }
                }
                if (dayToken != null) {
                    activeDay = normalizeDay(dayToken)
                    activePeriod = 0
                }

                val upperLine = row.joinToString(" ").uppercase()
                val brk = BREAK_WORDS.firstOrNull { upperLine.contains(it) }
                if (brk != null && classColumns.isNotEmpty()) {
                    val timePart = row.take(4).firstOrNull { it.contains(":") || it.contains(".") }.orEmpty()
                    breakLines.add("$sheetName • $activeDay • $brk ${if (timePart.isNotBlank()) "($timePart)" else ""}".trim())
                    continue
                }

                val explicitPeriod = row.take(3).firstNotNullOfOrNull { cell ->
                    cell.trim().toIntOrNull()?.takeIf { it in 1..14 }
                }
                if (explicitPeriod != null) {
                    activePeriod = explicitPeriod
                } else if (dayToken == null && classColumns.keys.any { !row.getOrNull(it).isNullOrBlank() }) {
                    val head = row.firstOrNull { it.isNotBlank() }.orEmpty().uppercase()
                    if (head.length in 2..40 && !head.contains("HARI") && !head.contains("JAM") && !head.contains("WAKTU")) {
                        activePeriod += 1
                    } else continue
                } else continue

                if (activePeriod !in 1..14) continue

                for ((colIdx, cls) in classColumns) {
                    val value = row.getOrNull(colIdx)?.trim().orEmpty()
                    if (value.isBlank() || value == "-" || value.equals("N/A", true)) continue
                    if (value.equals(cls.name, true) || value.uppercase() in DAY_WORDS) continue
                    if (BREAK_WORDS.any { value.uppercase().contains(it) }) continue

                    val split = extractSubjectAndTeacher(value)
                    if (split == null) {
                        unmapped.add(
                            UnmappedExcelItem(
                                id = "unm_${sheetName}_${r}_$colIdx",
                                sheetName = sheetName,
                                unit = unit,
                                cellRef = "${columnName(colIdx)}${r + 1}",
                                rawText = value,
                                contextDay = activeDay,
                                contextClass = cls.name,
                                suggestedAction = "Petakan manual ke mapel & kode guru"
                            )
                        )
                        continue
                    }

                    val (subRaw, kdRaw) = split
                    val subCode = subRaw.uppercase().take(20)
                    val subKey = "${unit.name}_$subCode"
                    val subj = subjectByKey.getOrPut(subKey) {
                        val hex = SubjectPalette[paletteCursor % SubjectPalette.size]
                        paletteCursor++
                        Subject(
                            id = sanitizeId("imp_sub_$subKey"),
                            name = subCode,
                            code = subCode,
                            unit = unit.name,
                            weeklyHours = 2L,
                            colorHex = hex,
                            heavy = subCode in listOf("MTK", "FIS", "KIM", "BIO", "B.ING", "ING"),
                            requiresSpecialRoom = subCode in listOf("TIK", "INF", "KOMP")
                        )
                    }

                    val kd = if (kdRaw.isNotBlank()) kdRaw.uppercase().take(16) else "TB_${subCode.take(5)}"
                    val teacher = teacherByCode.getOrPut(kd) {
                        Teacher(
                            id = sanitizeId("imp_tch_$kd"),
                            name = if (kdRaw.isNotBlank()) "Guru Kode $kd" else "Perlu Konfirmasi ($subCode)",
                            code = kd,
                            unit = unit.name,
                            maxHoursPerWeek = 24L,
                            maxHoursPerDay = 6L,
                            active = true
                        )
                    }
                    if (kdRaw.isBlank()) {
                        unmapped.add(
                            UnmappedExcelItem(
                                id = "unm_kd_${sheetName}_${r}_$colIdx",
                                sheetName = sheetName,
                                unit = unit,
                                cellRef = "${columnName(colIdx)}${r + 1}",
                                rawText = value,
                                contextDay = activeDay,
                                contextClass = cls.name,
                                suggestedAction = "Kode guru (KD) belum tertulis"
                            )
                        )
                    }

                    importedSchedules.add(
                        ScheduleEntry(
                            id = "imp_sc_${importedSchedules.size}",
                            unit = unit.name,
                            dayOfWeek = activeDay,
                            periodNumber = activePeriod.toLong(),
                            durationPeriods = 1L,
                            classId = cls.id,
                            subjectId = subj.id,
                            teacherId = teacher.id,
                            roomId = "imp_room_${cls.id}",
                            locked = false,
                            status = ScheduleStatus.ACTIVE.name,
                            notes = "Impor $sheetName ${columnName(colIdx)}${r + 1}"
                        )
                    )
                }
            }

            infoList.add(
                ExcelSheetInfo(
                    name = sheetName,
                    detectedUnit = unit,
                    rowCount = rows,
                    colCount = cols,
                    mergedRangeCount = mergedTotal,
                    detectedClasses = classColumns.values.map { it.name }.distinct(),
                    previewGrid = grid.take(12).map { it.take(8) }
                )
            )
        }

        val allocations = importedSchedules
            .groupBy { Triple(it.teacherId, it.classId, it.subjectId) }
            .map { (key, list) ->
                val sample = list.first()
                TeachingAllocation(
                    id = sanitizeId("imp_al_${key.first}_${key.second}_${key.third}").take(96),
                    teacherId = key.first,
                    classId = key.second,
                    subjectId = key.third,
                    roomId = sample.roomId,
                    weeklyHours = list.size.toLong().coerceIn(1L, 20L),
                    maxPerDay = list.groupBy { it.dayOfWeek }.maxOf { it.value.size }.toLong().coerceIn(1L, 6L),
                    unit = sample.unit
                )
            }

        return Result.success(
            ExcelImportPreview(
                fileName = fileName,
                sheets = infoList,
                teachers = teacherByCode.values.toList(),
                classes = classByKey.values.toList(),
                subjects = subjectByKey.values.toList(),
                rooms = roomByKey.values.toList(),
                allocations = allocations,
                schedules = importedSchedules,
                detectedBreaks = breakLines.distinct().take(24),
                unmappedItems = unmapped.take(80)
            )
        )
    }

    private fun readSharedStrings(bytes: ByteArray): List<String> {
        val result = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var insideItem = false
        var insideText = false
        val buffer = StringBuilder()
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "si") { insideItem = true; buffer.setLength(0) }
                    else if (parser.name == "t" && insideItem) insideText = true
                }
                XmlPullParser.TEXT -> if (insideItem && insideText) buffer.append(parser.text)
                XmlPullParser.END_TAG -> {
                    if (parser.name == "t") insideText = false
                    else if (parser.name == "si") { insideItem = false; result.add(buffer.toString()) }
                }
            }
            ev = parser.next()
        }
        return result
    }

    private fun readRels(bytes: ByteArray): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val id = parser.getAttributeValue(null, "Id")
                val target = parser.getAttributeValue(null, "Target")
                if (!id.isNullOrBlank() && !target.isNullOrBlank()) map[id] = target
            }
            ev = parser.next()
        }
        return map
    }

    private fun readSheetList(bytes: ByteArray, rels: Map<String, String>): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet"
                var relId: String? = null
                for (i in 0 until parser.attributeCount) {
                    val attrName = parser.getAttributeName(i)
                    if (attrName == "id" || attrName.endsWith(":id")) {
                        relId = parser.getAttributeValue(i)
                        break
                    }
                }
                val target = relId?.let { rels[it] } ?: continue
                out.add(name to target)
            }
            ev = parser.next()
        }
        return out
    }

    private fun readSheetGrid(bytes: ByteArray, shared: List<String>): Pair<List<List<String>>, Int> {
        val cellMap = mutableMapOf<Pair<Int, Int>, String>()
        val mergedSpans = mutableListOf<Pair<Pair<Int, Int>, Pair<Int, Int>>>()
        var maxR = 0
        var maxC = 0

        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var refPos: Pair<Int, Int>? = null
        var cellKind: String? = null
        var inVal = false
        var inInline = false
        var inTxt = false
        val buf = StringBuilder()

        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "c" -> {
                        refPos = parser.getAttributeValue(null, "r")?.let(::decodeRef)
                        cellKind = parser.getAttributeValue(null, "t")
                        buf.setLength(0)
                    }
                    "v" -> inVal = true
                    "is" -> inInline = true
                    "t" -> if (inInline) inTxt = true
                    "mergeCell" -> {
                        val range = parser.getAttributeValue(null, "ref")
                        if (!range.isNullOrBlank() && ":" in range) {
                            val parts = range.split(":")
                            val a = decodeRef(parts[0])
                            val b = decodeRef(parts[1])
                            if (a != null && b != null) mergedSpans.add(a to b)
                        }
                    }
                }
                XmlPullParser.TEXT -> if (inVal || (inInline && inTxt)) buf.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v" -> inVal = false
                    "t" -> inTxt = false
                    "is" -> inInline = false
                    "c" -> {
                        val pos = refPos
                        if (pos != null) {
                            val raw = buf.toString()
                            val value = if (cellKind == "s") raw.toIntOrNull()?.let { shared.getOrNull(it) } ?: raw else raw
                            cellMap[pos] = value
                            if (pos.first > maxR) maxR = pos.first
                            if (pos.second > maxC) maxC = pos.second
                        }
                        refPos = null
                        cellKind = null
                    }
                }
            }
            ev = parser.next()
        }

        for ((start, end) in mergedSpans) {
            val anchor = cellMap[start].orEmpty()
            if (anchor.isBlank()) continue
            for (r in start.first..end.first) {
                for (c in start.second..end.second) {
                    if (cellMap[r to c].isNullOrBlank()) {
                        cellMap[r to c] = anchor
                        if (r > maxR) maxR = r
                        if (c > maxC) maxC = c
                    }
                }
            }
        }

        val rCount = (maxR + 1).coerceAtMost(240)
        val cCount = (maxC + 1).coerceAtMost(36)
        val matrix = List(rCount) { r -> List(cCount) { c -> cellMap[r to c].orEmpty() } }
        return matrix to mergedSpans.size
    }

    private fun guessUnit(sheetName: String): SchoolUnit {
        val up = sheetName.uppercase()
        return if (up.contains("SMA") || up.contains("MA ")) SchoolUnit.SMA else SchoolUnit.SMP
    }

    private fun looksLikeClassLabel(raw: String, unit: SchoolUnit): Boolean {
        val clean = raw.trim().uppercase().replace(Regex("^(KELAS|KLS)\\s+"), "")
        if (clean.length !in 1..10) return false
        val smp = Regex("^(VII|VIII|IX|7|8|9)(\\s*[- ]?[A-Z1-9])?$").matches(clean)
        val sma = Regex("^(X|XI|XII|10|11|12)(\\s*[- ]?(IPA|IPS|MIPA|A|B|C|D|1|2|3|4))?$").matches(clean)
        return if (unit == SchoolUnit.SMA) sma || smp else smp || sma
    }

    private fun guessGrade(raw: String, unit: SchoolUnit): String = when {
        raw.contains("XII") || raw.startsWith("12") -> "XII"
        raw.contains("XI") || raw.startsWith("11") -> "XI"
        raw.contains("VIII") || raw.startsWith("8") -> "VIII"
        raw.contains("VII") || raw.startsWith("7") -> "VII"
        raw.contains("IX") || raw.startsWith("9") -> "IX"
        raw.contains("X") || raw.startsWith("10") -> "X"
        else -> if (unit == SchoolUnit.SMA) "X" else "VII"
    }

    private fun normalizeDay(token: String): String = when {
        token.startsWith("SENIN") -> "Senin"
        token.startsWith("SELASA") -> "Selasa"
        token.startsWith("RABU") -> "Rabu"
        token.startsWith("KAMIS") -> "Kamis"
        token.startsWith("JUM") -> "Jumat"
        token.startsWith("SABTU") -> "Sabtu"
        else -> DefaultSchoolConfig.EFFECTIVE_DAYS.first()
    }

    private fun extractSubjectAndTeacher(raw: String): Pair<String, String>? {
        val clean = raw.replace("\n", " ").trim()
        if (clean.length < 2) return null
        Regex("^([A-Za-z0-9.\\s]{2,20})\\s*\\(([A-Za-z0-9.\\-_]{1,10})\\)$").find(clean)?.let {
            return it.groupValues[1].trim() to it.groupValues[2].trim()
        }
        Regex("^([A-Za-z.]{2,15})\\s*[-/|]\\s*([A-Za-z0-9]{1,8})$").find(clean)?.let {
            return it.groupValues[1].trim() to it.groupValues[2].trim()
        }
        Regex("^([A-Za-z.]{2,14})\\s+([A-Z0-9]{1,5})$").find(clean)?.let {
            return it.groupValues[1].trim() to it.groupValues[2].trim()
        }
        return if (clean.length <= 16 && clean.any { it.isLetter() }) clean to "" else null
    }

    private fun decodeRef(ref: String): Pair<Int, Int>? {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        val rowNum = ref.dropWhile { it.isLetter() }.toIntOrNull() ?: return null
        if (letters.isEmpty() || rowNum < 1) return null
        var col = 0
        letters.forEach { col = col * 26 + (it - 'A' + 1) }
        return (rowNum - 1) to (col - 1)
    }

    private fun columnName(idx: Int): String {
        var n = idx + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A' + rem))
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun sanitizeId(input: String): String =
        input.replace(Regex("[^a-zA-Z0-9_]"), "_").take(96)
}
