package com.example.engine

import com.example.data.ConflictSeverity
import com.example.data.ConflictType
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.RoomUtilization
import com.example.data.ScheduleConflict
import com.example.data.ScheduleEntry
import com.example.data.SchoolClass
import com.example.data.SchoolDashboardMetrics
import com.example.data.SchoolUnit
import com.example.data.SlotType
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeacherWorkload
import com.example.data.TeachingAllocation
import com.example.data.TimeSlot

object ConflictEngine {

    private fun coveredPeriods(entry: ScheduleEntry): IntRange {
        val start = entry.periodNumber.toInt()
        val dur = entry.durationPeriods.toInt().coerceAtLeast(1)
        return start until (start + dur)
    }

    fun validateAll(
        schedules: List<ScheduleEntry>,
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>,
        timeSlots: List<TimeSlot>,
        defaultMaxTeacherHoursPerDay: Int = 8
    ): List<ScheduleConflict> {
        val teacherMap = teachers.associateBy { it.id }
        val classMap = classes.associateBy { it.id }
        val subjectMap = subjects.associateBy { it.id }
        val roomMap = rooms.associateBy { it.id }

        val conflicts = mutableListOf<ScheduleConflict>()
        val activeSchedules = schedules.filter { it.status != "ARCHIVED" }

        // Index by (day, period)
        val byDayPeriod = mutableMapOf<Pair<String, Int>, MutableList<ScheduleEntry>>()
        activeSchedules.forEach { entry ->
            val dayKey = entry.dayOfWeek.trim().lowercase()
            coveredPeriods(entry).forEach { p ->
                byDayPeriod.getOrPut(dayKey to p) { mutableListOf() }.add(entry)
            }
        }

        // Check time slot / non-active / teacher unavailability
        activeSchedules.forEach { entry ->
            val day = entry.dayOfWeek
            val teacher = teacherMap[entry.teacherId]
            val cls = classMap[entry.classId]
            val subj = subjectMap[entry.subjectId]
            coveredPeriods(entry).forEach { period ->
                val matchingSlot = timeSlots.firstOrNull { slot ->
                    val dayOk = slot.dayOfWeek.equals("ALL", ignoreCase = true) ||
                        slot.dayOfWeek.equals(day, ignoreCase = true)
                    val unitOk = slot.unit.equals("BOTH", ignoreCase = true) ||
                        slot.unit.equals(entry.unit, ignoreCase = true)
                    dayOk && unitOk && slot.periodNumber.toInt() == period &&
                        SlotType.fromRaw(slot.slotType) == SlotType.LESSON && slot.active
                }
                val blockedSlot = timeSlots.firstOrNull { slot ->
                    val dayOk = slot.dayOfWeek.equals("ALL", ignoreCase = true) ||
                        slot.dayOfWeek.equals(day, ignoreCase = true)
                    val unitOk = slot.unit.equals("BOTH", ignoreCase = true) ||
                        slot.unit.equals(entry.unit, ignoreCase = true)
                    dayOk && unitOk && slot.periodNumber.toInt() == period &&
                        (!slot.active || SlotType.fromRaw(slot.slotType).blocksLesson)
                }
                if (blockedSlot != null && matchingSlot == null) {
                    conflicts.add(
                        ScheduleConflict(
                            id = "time_${entry.id}_$period",
                            type = ConflictType.TIME_CONFLICT,
                            severity = ConflictSeverity.CRITICAL,
                            dayOfWeek = day,
                            periodNumber = period,
                            scheduleIds = listOf(entry.id),
                            title = "Bentrok Waktu: ${blockedSlot.label}",
                            description = "Kelas ${cls?.name ?: entry.classId} (${subj?.code ?: "-"}) ditempatkan pada waktu ${blockedSlot.label} (${blockedSlot.startTime}-${blockedSlot.endTime})."
                        )
                    )
                }
                val slotToken = "$day:$period"
                if (teacher != null && teacher.unavailableSlots.any { it.equals(slotToken, ignoreCase = true) }) {
                    conflicts.add(
                        ScheduleConflict(
                            id = "unavail_${entry.id}_$period",
                            type = ConflictType.TIME_CONFLICT,
                            severity = ConflictSeverity.WARNING,
                            dayOfWeek = day,
                            periodNumber = period,
                            scheduleIds = listOf(entry.id),
                            title = "Guru Tidak Tersedia",
                            description = "${teacher.name} (${teacher.code}) ditandai tidak tersedia pada $day jam ke-$period."
                        )
                    )
                }
            }
        }

        // Check Teacher, Class, and Room overlaps per (day, period)
        byDayPeriod.forEach { (dayPeriod, entries) ->
            if (entries.size < 2) return@forEach
            val displayDay = entries.first().dayOfWeek
            val period = dayPeriod.second

            // Teacher conflicts
            entries.filter { it.teacherId.isNotBlank() }
                .groupBy { it.teacherId }
                .filter { it.value.size > 1 }
                .forEach { (teacherId, group) ->
                    val t = teacherMap[teacherId]
                    val classNames = group.joinToString(", ") { classMap[it.classId]?.name ?: it.classId }
                    conflicts.add(
                        ScheduleConflict(
                            id = "tch_${teacherId}_${dayPeriod.first}_$period",
                            type = ConflictType.TEACHER_CONFLICT,
                            severity = ConflictSeverity.CRITICAL,
                            dayOfWeek = displayDay,
                            periodNumber = period,
                            scheduleIds = group.map { it.id },
                            title = "Bentrok Guru: ${t?.code ?: teacherId}",
                            description = "${t?.name ?: "Guru"} dijadwalkan di ${group.size} kelas bersamaan ($classNames) pada $displayDay jam ke-$period."
                        )
                    )
                }

            // Class conflicts
            entries.filter { it.classId.isNotBlank() }
                .groupBy { it.classId }
                .filter { it.value.size > 1 }
                .forEach { (classId, group) ->
                    val c = classMap[classId]
                    val subjNames = group.joinToString(", ") { subjectMap[it.subjectId]?.code ?: it.subjectId }
                    conflicts.add(
                        ScheduleConflict(
                            id = "cls_${classId}_${dayPeriod.first}_$period",
                            type = ConflictType.CLASS_CONFLICT,
                            severity = ConflictSeverity.CRITICAL,
                            dayOfWeek = displayDay,
                            periodNumber = period,
                            scheduleIds = group.map { it.id },
                            title = "Bentrok Kelas: ${c?.name ?: classId}",
                            description = "Kelas ${c?.name ?: classId} memiliki ${group.size} pelajaran bersamaan ($subjNames) pada $displayDay jam ke-$period."
                        )
                    )
                }

            // Room conflicts
            entries.filter { it.roomId.isNotBlank() }
                .groupBy { it.roomId }
                .filter { it.value.size > 1 }
                .forEach { (roomId, group) ->
                    val r = roomMap[roomId]
                    val classNames = group.joinToString(", ") { classMap[it.classId]?.name ?: it.classId }
                    conflicts.add(
                        ScheduleConflict(
                            id = "rm_${roomId}_${dayPeriod.first}_$period",
                            type = ConflictType.ROOM_CONFLICT,
                            severity = ConflictSeverity.CRITICAL,
                            dayOfWeek = displayDay,
                            periodNumber = period,
                            scheduleIds = group.map { it.id },
                            title = "Bentrok Ruangan: ${r?.name ?: roomId}",
                            description = "Ruangan ${r?.name ?: roomId} dipakai oleh $classNames bersamaan pada $displayDay jam ke-$period."
                        )
                    )
                }
        }

        // Daily teacher load overload check
        activeSchedules.groupBy { it.teacherId to it.dayOfWeek.lowercase() }
            .forEach { (key, dayEntries) ->
                val teacher = teacherMap[key.first] ?: return@forEach
                val maxDay = teacher.maxHoursPerDay.toInt().coerceAtLeast(1).coerceAtMost(defaultMaxTeacherHoursPerDay.coerceAtLeast(1))
                val totalDayHours = dayEntries.sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
                if (totalDayHours > maxDay) {
                    val dayName = dayEntries.first().dayOfWeek
                    conflicts.add(
                        ScheduleConflict(
                            id = "load_${teacher.id}_${key.second}",
                            type = ConflictType.TEACHER_OVERLOAD,
                            severity = ConflictSeverity.WARNING,
                            dayOfWeek = dayName,
                            periodNumber = dayEntries.first().periodNumber.toInt(),
                            scheduleIds = dayEntries.map { it.id },
                            title = "Beban Berlebih: ${teacher.code}",
                            description = "${teacher.name} mengajar $totalDayHours JP pada hari $dayName (batas maks $maxDay JP/hari)."
                        )
                    )
                }
            }

        return conflicts.sortedWith(
            compareBy({ it.severity.ordinal }, { it.type.ordinal }, { it.dayOfWeek }, { it.periodNumber })
        )
    }

    fun validateCandidate(
        candidate: ScheduleEntry,
        allExisting: List<ScheduleEntry>,
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>,
        timeSlots: List<TimeSlot>,
        defaultMaxTeacherHoursPerDay: Int = 8
    ): List<ScheduleConflict> {
        val merged = allExisting.filter { it.id.isBlank() || it.id != candidate.id } + candidate
        val all = validateAll(merged, teachers, classes, subjects, rooms, timeSlots, defaultMaxTeacherHoursPerDay)
        return all.filter { conflict ->
            conflict.scheduleIds.contains(candidate.id) || (candidate.id.isBlank() && conflict.scheduleIds.contains(""))
        }
    }

    fun computeMetrics(
        teachers: List<Teacher>,
        classes: List<SchoolClass>,
        subjects: List<Subject>,
        rooms: List<Room>,
        timeSlots: List<TimeSlot>,
        allocations: List<TeachingAllocation>,
        schedules: List<ScheduleEntry>,
        conflicts: List<ScheduleConflict>,
        effectiveDays: List<String> = DefaultSchoolConfig.EFFECTIVE_DAYS
    ): SchoolDashboardMetrics {
        val activeSchedules = schedules.filter { it.status != "ARCHIVED" }
        val totalScheduledHours = activeSchedules.sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
        val totalAllocatedHours = allocations.sumOf { it.weeklyHours.toInt().coerceAtLeast(0) }
        val smpHours = activeSchedules.filter { it.unit == SchoolUnit.SMP.name }
            .sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
        val smaHours = activeSchedules.filter { it.unit == SchoolUnit.SMA.name }
            .sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }

        val completion = when {
            totalAllocatedHours > 0 -> ((totalScheduledHours * 100f) / totalAllocatedHours).toInt().coerceIn(0, 100)
            totalScheduledHours > 0 -> 100
            else -> 0
        }

        val scheduledByTeacher = activeSchedules.groupBy { it.teacherId }
            .mapValues { (_, list) -> list.sumOf { it.durationPeriods.toInt().coerceAtLeast(1) } }
        val allocatedByTeacher = allocations.groupBy { it.teacherId }
            .mapValues { (_, list) -> list.sumOf { it.weeklyHours.toInt().coerceAtLeast(0) } }

        val teacherWorkloads = teachers.map { t ->
            TeacherWorkload(
                teacher = t,
                assignedHours = allocatedByTeacher[t.id] ?: 0,
                scheduledHours = scheduledByTeacher[t.id] ?: 0,
                maxHours = t.maxHoursPerWeek.toInt().coerceAtLeast(1)
            )
        }.sortedByDescending { it.scheduledHours.coerceAtLeast(it.assignedHours) }

        val lessonPeriodsPerDay = timeSlots
            .filter { SlotType.fromRaw(it.slotType) == SlotType.LESSON && it.active && (it.dayOfWeek == "ALL" || it.dayOfWeek.equals("Senin", true)) }
            .map { it.periodNumber.toInt() }
            .distinct()
            .count()
            .coerceAtLeast(8)
        val totalRoomCap = lessonPeriodsPerDay * effectiveDays.size.coerceAtLeast(1)

        val usedByRoom = activeSchedules.filter { it.roomId.isNotBlank() }
            .groupBy { it.roomId }
            .mapValues { (_, list) -> list.sumOf { it.durationPeriods.toInt().coerceAtLeast(1) } }

        val roomUtilizations = rooms.map { r ->
            RoomUtilization(
                room = r,
                usedPeriods = usedByRoom[r.id] ?: 0,
                totalAvailablePeriods = totalRoomCap
            )
        }.sortedByDescending { it.usedPeriods }

        val incompleteCount = allocations.count { alloc ->
            val placed = activeSchedules
                .filter { it.classId == alloc.classId && it.subjectId == alloc.subjectId && it.teacherId == alloc.teacherId }
                .sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
            placed < alloc.weeklyHours.toInt()
        }

        return SchoolDashboardMetrics(
            totalTeachers = teachers.size,
            totalClasses = classes.size,
            totalSubjects = subjects.size,
            totalRooms = rooms.size,
            totalSchedules = activeSchedules.size,
            totalScheduledHours = totalScheduledHours,
            totalAllocatedHours = totalAllocatedHours,
            incompleteSchedulesCount = incompleteCount,
            conflictCount = conflicts.size,
            smpHours = smpHours,
            smaHours = smaHours,
            completionPercent = completion,
            teacherWorkloads = teacherWorkloads,
            roomUtilizations = roomUtilizations
        )
    }
}
