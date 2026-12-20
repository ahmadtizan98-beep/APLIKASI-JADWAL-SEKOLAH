package com.example.engine

import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.ScheduleConflict
import com.example.data.ScheduleEntry
import com.example.data.ScheduleStatus
import com.example.data.SchoolClass
import com.example.data.SchoolUnit
import com.example.data.Semester
import com.example.data.SlotType
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeachingAllocation
import com.example.data.TimeSlot
import kotlin.math.abs

data class UnplacedAllocation(
    val allocation: TeachingAllocation,
    val teacherName: String,
    val className: String,
    val subjectName: String,
    val missingHours: Int,
    val reason: String
)

data class GenerationResult(
    val entries: List<ScheduleEntry>,
    val conflicts: List<ScheduleConflict>,
    val unplaced: List<UnplacedAllocation>,
    val totalRequestedHours: Int,
    val totalPlacedHours: Int,
    val qualityScore: Int,
    val constraintSummary: List<String>
)

/**
 * Constraint-based scheduling engine with hard-constraint enforcement
 * and soft-constraint scoring (balance, minimal gaps, heavy subject spread,
 * preferred days, and locked-entry preservation).
 */
object SchedulingEngine {

    fun generate(
        unitFilter: SchoolUnit, // SMP, SMA, or BOTH
        keepLocked: Boolean,
        effectiveDays: List<String>,
        academicYear: String,
        semester: Semester,
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>,
        timeSlots: List<TimeSlot>,
        allocations: List<TeachingAllocation>,
        existingSchedules: List<ScheduleEntry>,
        defaultMaxTeacherHoursPerDay: Int = 8
    ): GenerationResult {
        val days = effectiveDays.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS }
        val teacherMap = teachers.associateBy { it.id }
        val classMap = classes.associateBy { it.id }
        val subjectMap = subjects.associateBy { it.id }
        val roomMap = rooms.associateBy { it.id }

        // Lesson period numbers per day per unit
        fun lessonPeriodsFor(day: String, unit: String): List<Int> {
            val fromConfig = timeSlots.filter { slot ->
                val dayOk = slot.dayOfWeek.equals("ALL", true) || slot.dayOfWeek.equals(day, true)
                val unitOk = slot.unit.equals("BOTH", true) || slot.unit.equals(unit, true)
                dayOk && unitOk && slot.active && SlotType.fromRaw(slot.slotType) == SlotType.LESSON
            }.map { it.periodNumber.toInt() }.distinct().sorted()
            return if (fromConfig.isNotEmpty()) fromConfig else (1..8).toList()
        }

        // Preserve locked entries and entries outside current scope
        val lockedInScope = if (keepLocked) {
            existingSchedules.filter {
                it.locked && (unitFilter == SchoolUnit.BOTH || it.unit == unitFilter.name)
            }
        } else emptyList()

        val outsideScope = existingSchedules.filter {
            unitFilter != SchoolUnit.BOTH && it.unit != unitFilter.name
        }

        val placed = (outsideScope + lockedInScope).toMutableList()
        val teacherBusy = mutableSetOf<Triple<String, String, Int>>()
        val classBusy = mutableSetOf<Triple<String, String, Int>>()
        val roomBusy = mutableSetOf<Triple<String, String, Int>>()
        val teacherDayCount = mutableMapOf<Pair<String, String>, Int>()
        val classSubjectDayCount = mutableMapOf<Triple<String, String, String>, Int>()
        val classHeavyDayCount = mutableMapOf<Pair<String, String>, Int>()

        fun markBusy(entry: ScheduleEntry) {
            val start = entry.periodNumber.toInt()
            val dur = entry.durationPeriods.toInt().coerceAtLeast(1)
            for (p in start until start + dur) {
                teacherBusy.add(Triple(entry.teacherId, entry.dayOfWeek, p))
                classBusy.add(Triple(entry.classId, entry.dayOfWeek, p))
                if (entry.roomId.isNotBlank()) {
                    roomBusy.add(Triple(entry.roomId, entry.dayOfWeek, p))
                }
            }
            teacherDayCount[entry.teacherId to entry.dayOfWeek] =
                (teacherDayCount[entry.teacherId to entry.dayOfWeek] ?: 0) + dur
            classSubjectDayCount[Triple(entry.classId, entry.subjectId, entry.dayOfWeek)] =
                (classSubjectDayCount[Triple(entry.classId, entry.subjectId, entry.dayOfWeek)] ?: 0) + dur
            if (subjectMap[entry.subjectId]?.heavy == true) {
                classHeavyDayCount[entry.classId to entry.dayOfWeek] =
                    (classHeavyDayCount[entry.classId to entry.dayOfWeek] ?: 0) + dur
            }
        }

        placed.forEach { markBusy(it) }

        val targetAllocations = allocations.filter {
            unitFilter == SchoolUnit.BOTH || it.unit == unitFilter.name
        }

        // Most-constrained-first ordering (harder allocations first)
        val sortedAllocations = targetAllocations.sortedWith(
            compareByDescending<TeachingAllocation> { subjectMap[it.subjectId]?.requiresSpecialRoom == true }
                .thenByDescending { teacherMap[it.teacherId]?.unavailableSlots?.size ?: 0 }
                .thenByDescending { it.weeklyHours }
                .thenByDescending { subjectMap[it.subjectId]?.heavy == true }
        )

        val unplaced = mutableListOf<UnplacedAllocation>()
        var totalRequested = 0
        var totalPlacedFromAlloc = 0

        for (alloc in sortedAllocations) {
            val teacher = teacherMap[alloc.teacherId]
            val cls = classMap[alloc.classId]
            val subj = subjectMap[alloc.subjectId]
            val requested = alloc.weeklyHours.toInt().coerceAtLeast(1)
            totalRequested += requested

            if (teacher == null || cls == null || subj == null) {
                unplaced.add(
                    UnplacedAllocation(
                        allocation = alloc,
                        teacherName = teacher?.name ?: "Guru tidak ditemukan",
                        className = cls?.name ?: "Kelas tidak ditemukan",
                        subjectName = subj?.name ?: "Mapel tidak ditemukan",
                        missingHours = requested,
                        reason = "Referensi data master guru/kelas/mapel tidak lengkap."
                    )
                )
                continue
            }

            // Subtract already-locked hours for this allocation
            val alreadyLockedHours = lockedInScope
                .filter { it.classId == alloc.classId && it.subjectId == alloc.subjectId && it.teacherId == alloc.teacherId }
                .sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
            var remaining = (requested - alreadyLockedHours).coerceAtLeast(0)
            totalPlacedFromAlloc += requested - remaining

            if (remaining == 0) continue

            val preferredRoomId = alloc.roomId.ifBlank { cls.defaultRoomId }
            val candidateRoomIds: List<String> = when {
                subj.requiresSpecialRoom && subj.specialRoomType.isNotBlank() -> {
                    rooms.filter {
                        it.available && it.roomType == subj.specialRoomType &&
                            (it.unit == "BOTH" || it.unit == alloc.unit)
                    }.map { it.id }.ifEmpty { listOf(preferredRoomId).filter { it.isNotBlank() } }
                }
                preferredRoomId.isNotBlank() && roomMap[preferredRoomId]?.available == true -> listOf(preferredRoomId)
                else -> listOf("")
            }

            // Split remaining into blocks of up to min(maxPerDay, 2)
            val maxPerDay = alloc.maxPerDay.toInt().coerceIn(1, 4)
            var safetyCounter = 0
            while (remaining > 0 && safetyCounter < 40) {
                safetyCounter++
                val blockLen = if (remaining >= 2 && maxPerDay >= 2) 2 else 1
                var bestPlacement: Triple<String, Int, String>? = null
                var bestPenalty = Int.MAX_VALUE

                for (day in days) {
                    val existingOnDay = classSubjectDayCount[Triple(alloc.classId, alloc.subjectId, day)] ?: 0
                    if (existingOnDay + blockLen > maxPerDay) continue

                    val dayMaxTeacher = teacher.maxHoursPerDay.toInt().coerceAtLeast(1)
                        .coerceAtMost(defaultMaxTeacherHoursPerDay.coerceAtLeast(1))
                    val tLoadDay = teacherDayCount[teacher.id to day] ?: 0
                    if (tLoadDay + blockLen > dayMaxTeacher) continue

                    val periods = lessonPeriodsFor(day, alloc.unit)
                    for (startP in periods) {
                        val range = (startP until startP + blockLen)
                        // Ensure all periods in block are valid contiguous lesson slots
                        if (!range.all { it in periods }) continue

                        // Hard constraint checks
                        val teacherFree = range.none {
                            Triple(teacher.id, day, it) in teacherBusy ||
                                teacher.unavailableSlots.any { slot -> slot.equals("$day:$it", true) }
                        }
                        if (!teacherFree) continue

                        val classFree = range.none { Triple(cls.id, day, it) in classBusy }
                        if (!classFree) continue

                        val freeRoom = candidateRoomIds.firstOrNull { rid ->
                            rid.isBlank() || range.none { Triple(rid, day, it) in roomBusy }
                        } ?: continue

                        // Soft constraint penalty (lower is better)
                        var penalty = 0
                        // Prefer spreading subject across distinct days
                        penalty += existingOnDay * 35
                        // Prefer preferred days if specified
                        if (alloc.preferredDays.isNotEmpty() && alloc.preferredDays.none { it.equals(day, true) }) {
                            penalty += 25
                        }
                        // Spread heavy subjects (avoid >4 heavy JP per day & prefer earlier periods)
                        if (subj.heavy) {
                            penalty += (classHeavyDayCount[cls.id to day] ?: 0) * 18
                            penalty += startP * 4
                        }
                        // Balance teacher daily load
                        penalty += tLoadDay * 10
                        // Minimize teacher idle gap (*jam kosong*)
                        val existingTeacherPeriods = placed
                            .filter { it.teacherId == teacher.id && it.dayOfWeek == day }
                            .flatMap { e -> (e.periodNumber.toInt() until e.periodNumber.toInt() + e.durationPeriods.toInt().coerceAtLeast(1)).toList() }
                        if (existingTeacherPeriods.isNotEmpty()) {
                            val nearest = existingTeacherPeriods.minOf { abs(it - startP) }
                            if (nearest > 2) penalty += (nearest - 1) * 14 else penalty -= 6
                        }
                        // Small bonus for keeping class schedules compact early in the day
                        penalty += startP * 2

                        if (penalty < bestPenalty) {
                            bestPenalty = penalty
                            bestPlacement = Triple(day, startP, freeRoom)
                        }
                    }
                }

                // Fallback: try single-period placement if 2-period block couldn't fit
                if (bestPlacement == null && blockLen > 1) {
                    val singleLen = 1
                    for (day in days) {
                        val periods = lessonPeriodsFor(day, alloc.unit)
                        for (startP in periods) {
                            val teacherFree = Triple(teacher.id, day, startP) !in teacherBusy &&
                                teacher.unavailableSlots.none { it.equals("$day:$startP", true) }
                            val classFree = Triple(cls.id, day, startP) !in classBusy
                            val freeRoom = candidateRoomIds.firstOrNull { rid ->
                                rid.isBlank() || Triple(rid, day, startP) !in roomBusy
                            }
                            if (teacherFree && classFree && freeRoom != null) {
                                bestPlacement = Triple(day, startP, freeRoom)
                                break
                            }
                        }
                        if (bestPlacement != null) break
                    }
                    if (bestPlacement != null) {
                        val entry = ScheduleEntry(
                            unit = alloc.unit,
                            academicYear = academicYear,
                            semester = semester.name,
                            dayOfWeek = bestPlacement.first,
                            periodNumber = bestPlacement.second.toLong(),
                            durationPeriods = singleLen.toLong(),
                            classId = cls.id,
                            subjectId = subj.id,
                            teacherId = teacher.id,
                            roomId = bestPlacement.third,
                            locked = false,
                            status = ScheduleStatus.ACTIVE.name,
                            versionLabel = "Auto-Generated"
                        )
                        placed.add(entry)
                        markBusy(entry)
                        remaining -= singleLen
                        totalPlacedFromAlloc += singleLen
                        continue
                    }
                }

                if (bestPlacement == null) {
                    unplaced.add(
                        UnplacedAllocation(
                            allocation = alloc,
                            teacherName = teacher.name,
                            className = cls.name,
                            subjectName = subj.name,
                            missingHours = remaining,
                            reason = buildUnplacedReason(teacher, cls, subj, days, candidateRoomIds, rooms, defaultMaxTeacherHoursPerDay)
                        )
                    )
                    break
                }

                val entry = ScheduleEntry(
                    unit = alloc.unit,
                    academicYear = academicYear,
                    semester = semester.name,
                    dayOfWeek = bestPlacement.first,
                    periodNumber = bestPlacement.second.toLong(),
                    durationPeriods = blockLen.toLong(),
                    classId = cls.id,
                    subjectId = subj.id,
                    teacherId = teacher.id,
                    roomId = bestPlacement.third,
                    locked = false,
                    status = ScheduleStatus.ACTIVE.name,
                    versionLabel = "Auto-Generated"
                )
                placed.add(entry)
                markBusy(entry)
                remaining -= blockLen
                totalPlacedFromAlloc += blockLen
            }
        }

        val conflicts = ConflictEngine.validateAll(
            schedules = placed,
            teachers = teachers,
            classes = classes,
            subjects = subjects,
            rooms = rooms,
            timeSlots = timeSlots,
            defaultMaxTeacherHoursPerDay = defaultMaxTeacherHoursPerDay
        )

        val placementScore = if (totalRequested > 0) {
            ((totalPlacedFromAlloc * 70f) / totalRequested).toInt()
        } else 0
        val conflictPenalty = conflicts.count { it.severity.name == "CRITICAL" } * 12 +
            conflicts.count { it.severity.name == "WARNING" } * 4
        val gapPenalty = estimateTeacherGapPenalty(placed)
        val rawScore = if (totalRequested == 0) 0 else (placementScore + 30 - conflictPenalty - gapPenalty).coerceIn(0, 100)

        val summary = buildList {
            add("Penempatan alokasi: $totalPlacedFromAlloc / $totalRequested JP (${if (totalRequested > 0) (totalPlacedFromAlloc * 100 / totalRequested) else 0}%)")
            add("Konflik kritis: ${conflicts.count { it.severity.name == "CRITICAL" }} • Peringatan: ${conflicts.count { it.severity.name == "WARNING" }}")
            add("Jadwal terkunci dipertahankan: ${lockedInScope.size} entri")
            add("Estimasi penalti jam kosong guru: -$gapPenalty poin")
            if (unplaced.isEmpty() && totalRequested > 0) {
                add("Seluruh hard constraint terpenuhi tanpa alokasi tersisa.")
            } else if (unplaced.isNotEmpty()) {
                add("${unplaced.size} alokasi memerlukan penyesuaian manual atau penambahan slot/ruangan.")
            }
        }

        return GenerationResult(
            entries = placed,
            conflicts = conflicts,
            unplaced = unplaced,
            totalRequestedHours = totalRequested,
            totalPlacedHours = totalPlacedFromAlloc,
            qualityScore = rawScore,
            constraintSummary = summary
        )
    }

    private fun estimateTeacherGapPenalty(entries: List<ScheduleEntry>): Int {
        var totalGaps = 0
        entries.groupBy { it.teacherId to it.dayOfWeek }.forEach { (_, list) ->
            val periods = list.flatMap { e ->
                (e.periodNumber.toInt() until e.periodNumber.toInt() + e.durationPeriods.toInt().coerceAtLeast(1)).toList()
            }.distinct().sorted()
            if (periods.size >= 2) {
                val span = periods.last() - periods.first() + 1
                totalGaps += (span - periods.size).coerceAtLeast(0)
            }
        }
        return (totalGaps / 2).coerceAtMost(15)
    }

    private fun buildUnplacedReason(
        teacher: Teacher,
        cls: SchoolClass,
        subj: Subject,
        days: List<String>,
        roomIds: List<String>,
        rooms: List<Room>,
        maxDayGlobal: Int
    ): String {
        if (subj.requiresSpecialRoom && roomIds.isEmpty()) {
            return "Tidak ada ruangan khusus '${subj.specialRoomType}' yang aktif."
        }
        val availableDays = days.size
        val maxTeach = teacher.maxHoursPerDay.toInt().coerceAtMost(maxDayGlobal) * availableDays
        if (teacher.unavailableSlots.size >= maxTeach / 2) {
            return "Ketersediaan guru ${teacher.code} sangat terbatas (${teacher.unavailableSlots.size} slot diblokir)."
        }
        val roomHint = if (roomIds.size == 1 && roomIds.first().isNotBlank()) {
            val rName = rooms.firstOrNull { it.id == roomIds.first() }?.name ?: roomIds.first()
            " atau ruangan '$rName' penuh"
        } else ""
        return "Tidak ditemukan slot kosong serentak untuk guru ${teacher.code} dan kelas ${cls.name}$roomHint."
    }
}
