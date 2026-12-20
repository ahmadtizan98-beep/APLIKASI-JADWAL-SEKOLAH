package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class SchoolUnit(val label: String) {
    SMP("SMP"),
    SMA("SMA"),
    BOTH("SMP & SMA");

    companion object {
        fun fromRaw(raw: String?): SchoolUnit =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SMP
    }
}

enum class Semester(val label: String) {
    GANJIL("Semester I (Ganjil)"),
    GENAP("Semester II (Genap)");

    companion object {
        fun fromRaw(raw: String?): Semester =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GANJIL
    }
}

enum class UserRole(val label: String, val shortLabel: String) {
    ADMIN_UTAMA("Admin Utama", "Admin"),
    KEPSEK_SMP("Kepala Sekolah SMP", "Kepsek SMP"),
    KEPSEK_SMA("Kepala Sekolah SMA", "Kepsek SMA"),
    OPERATOR("Operator Sekolah", "Operator"),
    GURU("Guru", "Guru"),
    USER("Pengguna", "User");

    val canEditMaster: Boolean
        get() = this == ADMIN_UTAMA || this == OPERATOR

    val canEditSchedule: Boolean
        get() = this == ADMIN_UTAMA || this == OPERATOR

    val canManageUsers: Boolean
        get() = this == ADMIN_UTAMA

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: GURU
    }
}

enum class RoomType(val label: String) {
    KELAS("Ruang Kelas"),
    LAB_IPA("Lab IPA"),
    LAB_KOMPUTER("Lab Komputer"),
    LAB_BAHASA("Lab Bahasa"),
    MASJID("Masjid / Musholla"),
    LAPANGAN("Lapangan Olahraga"),
    PERPUSTAKAAN("Perpustakaan"),
    AULA("Aula Sekolah"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String?): RoomType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: KELAS
    }
}

enum class SlotType(val label: String) {
    LESSON("Jam Pelajaran"),
    BREAK("Istirahat"),
    PRAYER("Waktu Salat"),
    CEREMONY("Upacara / Pembiasaan"),
    OFF("Nonaktif");

    val blocksLesson: Boolean
        get() = this != LESSON

    companion object {
        fun fromRaw(raw: String?): SlotType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LESSON
    }
}

enum class ScheduleStatus(val label: String) {
    ACTIVE("Aktif"),
    DRAFT("Draf"),
    ARCHIVED("Arsip");

    companion object {
        fun fromRaw(raw: String?): ScheduleStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class ConflictType(val label: String) {
    TEACHER_CONFLICT("Bentrok Guru"),
    CLASS_CONFLICT("Bentrok Kelas"),
    ROOM_CONFLICT("Bentrok Ruangan"),
    TIME_CONFLICT("Bentrok Waktu / Nonaktif"),
    TEACHER_OVERLOAD("Beban Guru Harian Berlebih")
}

enum class ConflictSeverity(val label: String) {
    CRITICAL("Kritis"),
    WARNING("Peringatan")
}

object DefaultSchoolConfig {
    const val BOOTSTRAP_ADMIN_EMAIL = "smpislamterpadualhidayah12@gmail.com"
    const val SCHOOL_SMP_NAME = "SMP IT Al-Hidayah Mancak"
    const val SCHOOL_SMA_NAME = "SMA Terpadu Al-Hidayah Mancak"
    const val FOUNDATION_NAME = "Yayasan Al-Hidayah Mancak"
    const val SCHOOL_ADDRESS = "Kec. Mancak, Kab. Serang, Banten"
    const val ACADEMIC_YEAR = "2026/2027"
    val EFFECTIVE_DAYS = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu")
    val SMP_GRADES = listOf("VII", "VIII", "IX")
    val SMA_GRADES = listOf("X", "XI", "XII")

    data class SlotTemplate(
        val periodNumber: Int,
        val label: String,
        val startTime: String,
        val endTime: String,
        val slotType: SlotType
    )

    val DEFAULT_DAILY_SLOTS = listOf(
        SlotTemplate(0, "Upacara / Pembiasaan", "07:00", "07:30", SlotType.CEREMONY),
        SlotTemplate(1, "Jam Ke-1", "07:30", "08:10", SlotType.LESSON),
        SlotTemplate(2, "Jam Ke-2", "08:10", "08:50", SlotType.LESSON),
        SlotTemplate(3, "Jam Ke-3", "08:50", "09:30", SlotType.LESSON),
        SlotTemplate(4, "Jam Ke-4", "09:30", "10:10", SlotType.LESSON),
        SlotTemplate(0, "Istirahat I", "10:10", "10:30", SlotType.BREAK),
        SlotTemplate(5, "Jam Ke-5", "10:30", "11:10", SlotType.LESSON),
        SlotTemplate(6, "Jam Ke-6", "11:10", "11:50", SlotType.LESSON),
        SlotTemplate(0, "Salat Dzuhur & Istirahat II", "11:50", "12:40", SlotType.PRAYER),
        SlotTemplate(7, "Jam Ke-7", "12:40", "13:20", SlotType.LESSON),
        SlotTemplate(8, "Jam Ke-8", "13:20", "14:00", SlotType.LESSON)
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val systemRole: String = UserRole.USER.name,
    val activeWorkspaceId: String = "",
    val linkedTeacherId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val schoolSmpName: String = DefaultSchoolConfig.SCHOOL_SMP_NAME,
    val schoolSmaName: String = DefaultSchoolConfig.SCHOOL_SMA_NAME,
    val foundationName: String = DefaultSchoolConfig.FOUNDATION_NAME,
    val schoolAddress: String = DefaultSchoolConfig.SCHOOL_ADDRESS,
    val academicYear: String = DefaultSchoolConfig.ACADEMIC_YEAR,
    val activeSemester: String = Semester.GANJIL.name,
    val effectiveDays: List<String> = DefaultSchoolConfig.EFFECTIVE_DAYS,
    val maxTeacherHoursPerDay: Long = 8L,
    val principalSmpName: String = "",
    val principalSmaName: String = "",
    val curriculumCoordinator: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberUid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.GURU.name,
    val schoolUnit: String = "ALL",
    val linkedTeacherId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Teacher(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val nip: String = "",
    val name: String = "",
    val code: String = "",
    val photoUrl: String = "",
    val unit: String = SchoolUnit.SMP.name,
    val subjectIds: List<String> = emptyList(),
    val maxHoursPerWeek: Long = 24L,
    val maxHoursPerDay: Long = 6L,
    val unavailableSlots: List<String> = emptyList(), // Format: "Senin:1"
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SchoolClass(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val grade: String = "VII",
    val unit: String = SchoolUnit.SMP.name,
    val studentCount: Long = 30L,
    val homeroomTeacherId: String = "",
    val defaultRoomId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val code: String = "",
    val unit: String = SchoolUnit.SMP.name,
    val grade: String = "",
    val weeklyHours: Long = 2L,
    val colorHex: String = "#243F73",
    val heavy: Boolean = false,
    val requiresSpecialRoom: Boolean = false,
    val specialRoomType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Room(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val capacity: Long = 32L,
    val roomType: String = RoomType.KELAS.name,
    val unit: String = SchoolUnit.BOTH.name,
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimeSlot(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val periodNumber: Long = 1L,
    val label: String = "",
    val dayOfWeek: String = "Senin",
    val startTime: String = "07:30",
    val endTime: String = "08:10",
    val slotType: String = SlotType.LESSON.name,
    val unit: String = SchoolUnit.BOTH.name,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeachingAllocation(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val teacherId: String = "",
    val classId: String = "",
    val subjectId: String = "",
    val roomId: String = "",
    val weeklyHours: Long = 2L,
    val maxPerDay: Long = 2L,
    val unit: String = SchoolUnit.SMP.name,
    val preferredDays: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduleEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val academicYear: String = DefaultSchoolConfig.ACADEMIC_YEAR,
    val semester: String = Semester.GANJIL.name,
    val unit: String = SchoolUnit.SMP.name,
    val dayOfWeek: String = "Senin",
    val periodNumber: Long = 1L,
    val durationPeriods: Long = 1L,
    val classId: String = "",
    val subjectId: String = "",
    val teacherId: String = "",
    val roomId: String = "",
    val locked: Boolean = false,
    val status: String = ScheduleStatus.ACTIVE.name,
    val notes: String = "",
    val versionLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScheduleVersion(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val label: String = "",
    val academicYear: String = DefaultSchoolConfig.ACADEMIC_YEAR,
    val semester: String = Semester.GANJIL.name,
    val unit: String = SchoolUnit.BOTH.name,
    val qualityScore: Long = 0L,
    val totalPlaced: Long = 0L,
    val totalUnplaced: Long = 0L,
    val conflictCount: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ScheduleConflict(
    val id: String,
    val type: ConflictType,
    val severity: ConflictSeverity,
    val dayOfWeek: String,
    val periodNumber: Int,
    val scheduleIds: List<String>,
    val title: String,
    val description: String
)

data class TeacherWorkload(
    val teacher: Teacher,
    val assignedHours: Int,
    val scheduledHours: Int,
    val maxHours: Int
)

data class RoomUtilization(
    val room: Room,
    val usedPeriods: Int,
    val totalAvailablePeriods: Int
)

data class SchoolDashboardMetrics(
    val totalTeachers: Int = 0,
    val totalClasses: Int = 0,
    val totalSubjects: Int = 0,
    val totalRooms: Int = 0,
    val totalSchedules: Int = 0,
    val totalScheduledHours: Int = 0,
    val totalAllocatedHours: Int = 0,
    val incompleteSchedulesCount: Int = 0,
    val conflictCount: Int = 0,
    val smpHours: Int = 0,
    val smaHours: Int = 0,
    val completionPercent: Int = 0,
    val teacherWorkloads: List<TeacherWorkload> = emptyList(),
    val roomUtilizations: List<RoomUtilization> = emptyList()
)

data class ScheduleEditAction(
    val description: String,
    val previousEntries: List<ScheduleEntry>,
    val nextEntries: List<ScheduleEntry>
)
