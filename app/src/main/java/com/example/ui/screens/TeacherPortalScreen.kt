package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.ScheduleEntry
import com.example.data.SchoolClass
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.UserRole
import com.example.ui.components.EmptyDataState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TeacherAvatar
import com.example.ui.components.UnitBadge
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue

@Composable
fun TeacherPortalScreen(
    teachers: List<Teacher>,
    classes: List<SchoolClass>,
    subjects: List<Subject>,
    rooms: List<Room>,
    schedules: List<ScheduleEntry>,
    role: UserRole,
    linkedTeacherId: String,
    initialTeacherId: String? = null
) {
    val allowedTeachers = if (role == UserRole.GURU && linkedTeacherId.isNotBlank()) {
        teachers.filter { it.id == linkedTeacherId }
    } else teachers

    var selectedId by remember(allowedTeachers, initialTeacherId) {
        mutableStateOf(
            initialTeacherId?.takeIf { id -> allowedTeachers.any { it.id == id } }
                ?: allowedTeachers.firstOrNull()?.id.orEmpty()
        )
    }

    val teacher = allowedTeachers.firstOrNull { it.id == selectedId }
    val classMap = remember(classes) { classes.associateBy { it.id } }
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }
    val roomMap = remember(rooms) { rooms.associateBy { it.id } }

    if (allowedTeachers.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyDataState(
                title = "Belum Ada Data Guru",
                message = if (role == UserRole.GURU) "Akun guru Anda belum ditautkan oleh Admin Utama." else "Tambahkan guru atau impor Excel terlebih dahulu untuk membuka portal jadwal guru."
            )
        }
        return
    }

    val teacherSchedules = schedules.filter { it.teacherId == teacher?.id }
    val totalWeeklyHours = teacherSchedules.sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
    val taughtClasses = teacherSchedules.mapNotNull { classMap[it.classId]?.name }.distinct()
    val taughtRooms = teacherSchedules.mapNotNull { roomMap[it.roomId]?.name }.distinct()
    val taughtSubjects = teacherSchedules.mapNotNull { subjectMap[it.subjectId]?.name }.distinct()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (allowedTeachers.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(allowedTeachers, key = { it.id }) { t ->
                        FilterChip(
                            selected = t.id == selectedId,
                            onClick = { selectedId = t.id },
                            label = { Text("${t.code} • ${t.name.substringBefore(",")}") }
                        )
                    }
                }
            }
        }

        if (teacher != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepNavy)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            TeacherAvatar(code = teacher.code, name = teacher.name, accentHex = "#243F73", sizeDp = 62)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(teacher.name, style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Text(
                                    text = "KD: ${teacher.code}${if (teacher.nip.isNotBlank()) " • NIP: ${teacher.nip}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    UnitBadge(teacher.unit)
                                    StatusPill(if (teacher.active) "Aktif" else "Nonaktif", positive = teacher.active)
                                }
                            }
                        }
                        val pct = (totalWeeklyHours.toFloat() / teacher.maxHoursPerWeek.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Beban Mengajar Mingguan", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD6E0F5))
                                Text("$totalWeeklyHours / ${teacher.maxHoursPerWeek} JP", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                            }
                            LinearProgressIndicator(
                                progress = { pct },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                                color = ChampagneGold,
                                trackColor = RoyalBlue
                            )
                        }
                        Text(
                            text = "Mapel: ${taughtSubjects.ifEmpty { listOf("Belum terjadwal") }.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD6E0F5)
                        )
                        Text(
                            text = "Kelas: ${taughtClasses.ifEmpty { listOf("-") }.joinToString(", ")}  •  Ruang: ${taughtRooms.ifEmpty { listOf("-") }.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFAAB8D0)
                        )
                    }
                }
            }

            item {
                SectionHeader("Jadwal Mengajar Mingguan", "${teacherSchedules.size} sesi terdaftar")
            }

            val byDay = DefaultSchoolConfig.EFFECTIVE_DAYS.mapNotNull { day ->
                val list = teacherSchedules.filter { it.dayOfWeek.equals(day, true) }.sortedBy { it.periodNumber }
                if (list.isEmpty()) null else day to list
            }

            if (byDay.isEmpty()) {
                item {
                    EmptyDataState(
                        title = "Belum Ada Jadwal Mengajar",
                        message = "Guru ini belum memiliki entri jadwal pada semester aktif.",
                        showIllustration = false
                    )
                }
            } else {
                items(byDay) { (day, entries) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(day.uppercase(), style = MaterialTheme.typography.labelLarge, color = RoyalBlue, fontWeight = FontWeight.Bold)
                            entries.forEach { e ->
                                val s = subjectMap[e.subjectId]
                                val c = classMap[e.classId]
                                val r = roomMap[e.roomId]
                                val col = parseColorSafe(s?.colorHex)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(modifier = Modifier.width(4.dp).height(34.dp).background(col, RoundedCornerShape(4.dp)))
                                    Surface(color = col.copy(alpha = 0.14f), shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            text = "Jam ${e.periodNumber}${if (e.durationPeriods > 1) "-${e.periodNumber + e.durationPeriods - 1}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = col,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s?.name ?: "-", style = MaterialTheme.typography.titleSmall)
                                        Text("Kelas ${c?.name ?: "-"} (${e.unit}) • ${r?.name ?: "Ruang Kelas"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
