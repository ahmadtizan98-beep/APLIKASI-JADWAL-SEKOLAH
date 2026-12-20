package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.ScheduleConflict
import com.example.data.ScheduleEntry
import com.example.data.SchoolClass
import com.example.data.SchoolUnit
import com.example.data.Semester
import com.example.data.SlotType
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TimeSlot
import com.example.data.Workspace
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ExportScope(val label: String) {
    ALL("Seluruh Sekolah (Gabungan)"),
    SMP("Unit SMP IT Al-Hidayah"),
    SMA("Unit SMA Terpadu Al-Hidayah"),
    CLASS("Per Kelas"),
    TEACHER("Per Guru"),
    ROOM("Per Ruangan")
}

object ExportEngine {

    private fun exportsDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun xmlEscape(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")

    fun generatePdf(
        context: Context,
        workspace: Workspace,
        scope: ExportScope,
        targetName: String,
        days: List<String>,
        timeSlots: List<TimeSlot>,
        schedules: List<ScheduleEntry>,
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>
    ): Result<File> {
        return try {
            val teacherMap = teachers.associateBy { it.id }
            val classMap = classes.associateBy { it.id }
            val subjectMap = subjects.associateBy { it.id }
            val roomMap = rooms.associateBy { it.id }
            val activeDays = days.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS }

            val dailySlots = timeSlots
                .filter { it.dayOfWeek == "ALL" || it.dayOfWeek.equals(activeDays.first(), true) }
                .sortedWith(compareBy({ it.startTime }, { it.periodNumber }))
                .distinctBy { "${it.startTime}_${it.slotType}_${it.periodNumber}" }
                .ifEmpty {
                    DefaultSchoolConfig.DEFAULT_DAILY_SLOTS.mapIndexed { i, t ->
                        TimeSlot(
                            id = "d_$i",
                            periodNumber = t.periodNumber.toLong(),
                            label = t.label,
                            startTime = t.startTime,
                            endTime = t.endTime,
                            slotType = t.slotType.name
                        )
                    }
                }

            val pageW = 842 // A4 Landscape in points
            val pageH = 595
            val margin = 28f
            val doc = PdfDocument()

            // Decide sections (one page per class when ALL/SMP/SMA, or 1 page for specific scope)
            val pages: List<Pair<String, List<ScheduleEntry>>> = when (scope) {
                ExportScope.CLASS, ExportScope.TEACHER, ExportScope.ROOM -> listOf(targetName to schedules)
                else -> {
                    val grouped = schedules.groupBy { it.classId }
                    if (grouped.isEmpty()) listOf(targetName to emptyList())
                    else grouped.entries.sortedBy { classMap[it.key]?.name ?: it.key }
                        .map { (cid, list) ->
                            val c = classMap[cid]
                            ("Kelas ${c?.name ?: cid} (${c?.unit ?: "-"})") to list
                        }
                }
            }

            val navyPaint = Paint().apply { color = Color.parseColor("#101B35"); isAntiAlias = true }
            val royalPaint = Paint().apply { color = Color.parseColor("#243F73"); isAntiAlias = true }
            val goldPaint = Paint().apply { color = Color.parseColor("#D6AD60"); isAntiAlias = true }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#CBD4E3")
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
                isAntiAlias = true
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 14f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val subTitlePaint = Paint().apply {
                color = Color.parseColor("#E6ECF7")
                textSize = 8.5f
                isAntiAlias = true
            }
            val textBold = Paint().apply {
                color = Color.parseColor("#101B35")
                textSize = 7.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val textNorm = Paint().apply {
                color = Color.parseColor("#33425E")
                textSize = 6.8f
                isAntiAlias = true
            }
            val headerTxt = Paint().apply {
                color = Color.WHITE
                textSize = 8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }

            pages.forEachIndexed { pageIdx, (sectionTitle, pageEntries) ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, pageIdx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas: Canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                // Kop Sekolah Header Banner
                val headerRect = RectF(margin, margin, pageW - margin, margin + 60f)
                canvas.drawRoundRect(headerRect, 6f, 6f, navyPaint)
                canvas.drawRect(margin, margin + 56f, pageW - margin, margin + 60f, goldPaint)

                val schoolHeadline = when (scope) {
                    ExportScope.SMP -> workspace.schoolSmpName
                    ExportScope.SMA -> workspace.schoolSmaName
                    else -> "${workspace.schoolSmpName}  •  ${workspace.schoolSmaName}"
                }
                canvas.drawText(workspace.foundationName.uppercase(), margin + 14f, margin + 16f, subTitlePaint)
                canvas.drawText(schoolHeadline, margin + 14f, margin + 33f, titlePaint)
                val semLabel = Semester.fromRaw(workspace.activeSemester).label
                canvas.drawText(
                    "JADWAL PELAJARAN T.A. ${workspace.academicYear}  |  $semLabel  |  $sectionTitle",
                    margin + 14f,
                    margin + 48f,
                    subTitlePaint
                )

                // Grid geometry
                val tableTop = margin + 72f
                val timeColW = 92f
                val gridW = pageW - margin * 2 - timeColW
                val dayColW = gridW / activeDays.size.coerceAtLeast(1)
                val headerH = 22f
                val availH = pageH - tableTop - margin - 62f - headerH
                val rowH = (availH / dailySlots.size.coerceAtLeast(1)).coerceIn(22f, 38f)

                // Draw Header Row
                canvas.drawRect(margin, tableTop, margin + timeColW, tableTop + headerH, royalPaint)
                canvas.drawText("JAM / WAKTU", margin + timeColW / 2f, tableTop + 14f, headerTxt)
                activeDays.forEachIndexed { dIdx, day ->
                    val x = margin + timeColW + dIdx * dayColW
                    canvas.drawRect(x, tableTop, x + dayColW, tableTop + headerH, royalPaint)
                    canvas.drawRect(x, tableTop, x + dayColW, tableTop + headerH, borderPaint)
                    canvas.drawText(day.uppercase(), x + dayColW / 2f, tableTop + 14f, headerTxt)
                }

                // Draw Rows
                val breakFill = Paint().apply { color = Color.parseColor("#F7EEDB"); style = Paint.Style.FILL }
                val altFill = Paint().apply { color = Color.parseColor("#F4F6FA"); style = Paint.Style.FILL }
                dailySlots.forEachIndexed { rIdx, slot ->
                    val y = tableTop + headerH + rIdx * rowH
                    val type = SlotType.fromRaw(slot.slotType)

                    if (type.blocksLesson) {
                        canvas.drawRect(margin, y, pageW - margin, y + rowH, breakFill)
                        canvas.drawRect(margin, y, pageW - margin, y + rowH, borderPaint)
                        canvas.drawText(slot.label, margin + 6f, y + rowH * 0.48f, textBold)
                        canvas.drawText("${slot.startTime} - ${slot.endTime}", margin + 6f, y + rowH * 0.8f, textNorm)
                    } else {
                        if (rIdx % 2 == 1) {
                            canvas.drawRect(margin, y, pageW - margin, y + rowH, altFill)
                        }
                        canvas.drawRect(margin, y, margin + timeColW, y + rowH, borderPaint)
                        canvas.drawText("Jam ke-${slot.periodNumber}", margin + 6f, y + rowH * 0.46f, textBold)
                        canvas.drawText("${slot.startTime} - ${slot.endTime}", margin + 6f, y + rowH * 0.78f, textNorm)

                        activeDays.forEachIndexed { dIdx, day ->
                            val x = margin + timeColW + dIdx * dayColW
                            canvas.drawRect(x, y, x + dayColW, y + rowH, borderPaint)
                            val pNum = slot.periodNumber.toInt()
                            val cellEntries = pageEntries.filter { e ->
                                e.dayOfWeek.equals(day, true) &&
                                    pNum in e.periodNumber.toInt() until (e.periodNumber.toInt() + e.durationPeriods.toInt().coerceAtLeast(1))
                            }
                            if (cellEntries.isNotEmpty()) {
                                val e = cellEntries.first()
                                val s = subjectMap[e.subjectId]
                                val t = teacherMap[e.teacherId]
                                val c = classMap[e.classId]
                                val r = roomMap[e.roomId]
                                val swatch = try {
                                    Paint().apply { color = Color.parseColor(s?.colorHex ?: "#243F73") }
                                } catch (_: Exception) { royalPaint }
                                canvas.drawRect(x + 1.5f, y + 1.5f, x + 4.5f, y + rowH - 1.5f, swatch)
                                val topText = s?.code?.ifBlank { s.name } ?: "-"
                                val line2 = when (scope) {
                                    ExportScope.TEACHER -> "${c?.name ?: "-"} • ${r?.name ?: "-"}"
                                    ExportScope.ROOM -> "${c?.name ?: "-"} • ${t?.code ?: "-"}"
                                    else -> "${t?.code ?: "-"} • ${r?.name ?: c?.name ?: "-"}"
                                }
                                canvas.drawText(topText.take(18), x + 8f, y + rowH * 0.45f, textBold)
                                canvas.drawText(line2.take(22), x + 8f, y + rowH * 0.78f, textNorm)
                            }
                        }
                    }
                }

                // Footer & Signatures
                val footerY = pageH - margin - 42f
                canvas.drawLine(margin, footerY, pageW - margin, footerY, borderPaint)
                canvas.drawText(
                    "Dicetak dari School Schedule Pro • ${workspace.schoolAddress} • Halaman ${pageIdx + 1}/${pages.size}",
                    margin,
                    footerY + 14f,
                    textNorm
                )
                val sigX = pageW - margin - 180f
                canvas.drawText("Mancak, T.A. ${workspace.academicYear}", sigX, footerY + 12f, textNorm)
                canvas.drawText("Mengetahui, Kepala Sekolah", sigX, footerY + 23f, textBold)
                val principal = when (scope) {
                    ExportScope.SMA -> workspace.principalSmaName.ifBlank { "( ........................................ )" }
                    else -> workspace.principalSmpName.ifBlank { "( ........................................ )" }
                }
                canvas.drawText(principal, sigX, footerY + 41f, textBold)

                doc.finishPage(page)
            }

            val safeName = targetName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(36)
            val outFile = File(exportsDir(context), "Jadwal_${safeName}_${workspace.academicYear.replace("/", "-")}.pdf")
            FileOutputStream(outFile).use { doc.writeTo(it) }
            doc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Writes a valid multi-sheet OOXML (.xlsx) workbook with sheets:
     * SMA ALHIDAYAH, SMP ALHIDAYAH, DATA GURU, and REKAP KONFLIK.
     */
    fun generateExcelWorkbook(
        context: Context,
        workspace: Workspace,
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>,
        schedules: List<ScheduleEntry>,
        conflicts: List<ScheduleConflict>,
        templateOnly: Boolean = false
    ): Result<File> {
        return try {
            val fileName = if (templateOnly) {
                "Template_Jadwal_KBM_Al_Hidayah_2026_2027.xlsx"
            } else {
                "Jadwal_KBM_Al_Hidayah_${workspace.academicYear.replace("/", "-")}_${workspace.activeSemester}.xlsx"
            }
            val outFile = File(exportsDir(context), fileName)

            val sheetNames = listOf("SMA ALHIDAYAH", "SMP ALHIDAYAH", "DATA GURU", "REKAP KONFLIK")
            val sheetXmlList = listOf(
                buildScheduleSheetXml(workspace, SchoolUnit.SMA, classes, subjects, teachers, rooms, schedules, templateOnly),
                buildScheduleSheetXml(workspace, SchoolUnit.SMP, classes, subjects, teachers, rooms, schedules, templateOnly),
                buildTeachersSheetXml(teachers),
                buildConflictsSheetXml(conflicts)
            )

            ZipOutputStream(FileOutputStream(outFile)).use { zip ->
                fun putXml(path: String, xml: String) {
                    zip.putNextEntry(ZipEntry(path))
                    zip.write(xml.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                putXml("[Content_Types].xml", buildContentTypesXml(sheetNames.size))
                putXml("_rels/.rels", buildRootRelsXml())
                putXml("xl/workbook.xml", buildWorkbookXml(sheetNames))
                putXml("xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheetNames.size))
                putXml("xl/styles.xml", buildMinimalStylesXml())
                sheetXmlList.forEachIndexed { i, xml ->
                    putXml("xl/worksheets/sheet${i + 1}.xml", xml)
                }
            }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildScheduleSheetXml(
        ws: Workspace,
        unit: SchoolUnit,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        teachers: List<Teacher>,
        rooms: List<Room>,
        schedules: List<ScheduleEntry>,
        templateOnly: Boolean
    ): String {
        val unitClasses = classes.filter { it.unit == unit.name }.sortedBy { it.name }
        val fallbackClasses = if (unitClasses.isNotEmpty()) unitClasses else {
            if (unit == SchoolUnit.SMA) listOf("X", "XI", "XII").map { SchoolClass(id = it, name = it, grade = it, unit = "SMA") }
            else listOf("VII", "VIII", "IX").map { SchoolClass(id = it, name = it, grade = it, unit = "SMP") }
        }
        val tMap = teachers.associateBy { it.id }
        val sMap = subjects.associateBy { it.id }
        val rMap = rooms.associateBy { it.id }
        val schoolTitle = if (unit == SchoolUnit.SMA) ws.schoolSmaName else ws.schoolSmpName

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")

        fun addRow(rowNum: Int, cells: List<String>) {
            sb.append("<row r=\"$rowNum\">")
            cells.forEachIndexed { cIdx, text ->
                val ref = "${colLetter(cIdx)}$rowNum"
                sb.append("<c r=\"$ref\" t=\"inlineStr\"><is><t>${xmlEscape(text)}</t></is></c>")
            }
            sb.append("</row>")
        }

        addRow(1, listOf("JADWAL KBM $schoolTitle"))
        addRow(2, listOf("TAHUN AJARAN ${ws.academicYear} - ${Semester.fromRaw(ws.activeSemester).label}"))
        addRow(3, listOf("HARI", "JAM", "WAKTU") + fallbackClasses.map { it.name })

        var rowIdx = 4
        val days = ws.effectiveDays.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS }
        for (day in days) {
            for (tpl in DefaultSchoolConfig.DEFAULT_DAILY_SLOTS) {
                if (tpl.slotType.blocksLesson) {
                    addRow(rowIdx++, listOf(day, "-", "${tpl.startTime}-${tpl.endTime}", tpl.label))
                } else {
                    val values = fallbackClasses.map { cls ->
                        if (templateOnly) ""
                        else {
                            val entry = schedules.firstOrNull { e ->
                                e.unit == unit.name &&
                                    e.classId == cls.id &&
                                    e.dayOfWeek.equals(day, true) &&
                                    tpl.periodNumber in e.periodNumber.toInt() until (e.periodNumber.toInt() + e.durationPeriods.toInt().coerceAtLeast(1))
                            }
                            if (entry == null) "" else {
                                val sc = sMap[entry.subjectId]?.code ?: entry.subjectId
                                val tc = tMap[entry.teacherId]?.code ?: ""
                                val rm = rMap[entry.roomId]?.name.orEmpty()
                                listOfNotNull(sc, tc.takeIf { it.isNotBlank() }?.let { "($it)" }, rm.takeIf { it.isNotBlank() && it != "R. ${cls.name}" }).joinToString(" ")
                            }
                        }
                    }
                    addRow(rowIdx++, listOf(day, tpl.periodNumber.toString(), "${tpl.startTime}-${tpl.endTime}") + values)
                }
            }
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun buildTeachersSheetXml(teachers: List<Teacher>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
        fun row(r: Int, cols: List<String>) {
            sb.append("<row r=\"$r\">")
            cols.forEachIndexed { idx, txt ->
                sb.append("<c r=\"${colLetter(idx)}$r\" t=\"inlineStr\"><is><t>${xmlEscape(txt)}</t></is></c>")
            }
            sb.append("</row>")
        }
        row(1, listOf("KD", "NAMA GURU", "NIP", "UNIT", "MAKS JP/MINGGU", "MAKS JP/HARI", "STATUS"))
        teachers.forEachIndexed { i, t ->
            row(
                i + 2,
                listOf(t.code, t.name, t.nip, t.unit, t.maxHoursPerWeek.toString(), t.maxHoursPerDay.toString(), if (t.active) "Aktif" else "Nonaktif")
            )
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun buildConflictsSheetXml(conflicts: List<ScheduleConflict>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
        fun row(r: Int, cols: List<String>) {
            sb.append("<row r=\"$r\">")
            cols.forEachIndexed { idx, txt ->
                sb.append("<c r=\"${colLetter(idx)}$r\" t=\"inlineStr\"><is><t>${xmlEscape(txt)}</t></is></c>")
            }
            sb.append("</row>")
        }
        row(1, listOf("JENIS", "TINGKAT", "HARI", "JAM", "JUDUL", "DESKRIPSI"))
        conflicts.forEachIndexed { i, c ->
            row(i + 2, listOf(c.type.label, c.severity.label, c.dayOfWeek, c.periodNumber.toString(), c.title, c.description))
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun buildContentTypesXml(sheetCount: Int): String {
        val overrides = (1..sheetCount).joinToString("") {
            "<Override PartName=\"/xl/worksheets/sheet$it.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
            "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
            overrides + "</Types>"
    }

    private fun buildRootRelsXml(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    private fun buildWorkbookXml(names: List<String>): String {
        val sheets = names.mapIndexed { i, n ->
            "<sheet name=\"${xmlEscape(n)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>"
        }.joinToString("")
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
            "<sheets>$sheets</sheets></workbook>"
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String {
        val rels = (1..sheetCount).joinToString("") {
            "<Relationship Id=\"rId$it\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$it.xml\"/>"
        }
        val styleId = sheetCount + 1
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            rels +
            "<Relationship Id=\"rId$styleId\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
            "</Relationships>"
    }

    private fun buildMinimalStylesXml(): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
            "<fonts count=\"1\"><font><sz val=\"10\"/><name val=\"Calibri\"/></font></fonts>" +
            "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
            "<borders count=\"1\"><border/></borders>" +
            "<cellXfs count=\"1\"><xf fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellXfs></styleSheet>"

    private fun colLetter(idx: Int): String {
        var n = idx + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A' + rem))
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun saveBackupFile(context: Context, json: String, fileName: String): File {
        val file = File(exportsDir(context), fileName)
        file.writeText(json)
        return file
    }

    fun printPdfFile(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Tujuan cetak tidak tersedia")
                    return
                }
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.localizedMessage)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
            .build()
        printManager.print(jobName, adapter, attrs)
    }
}
