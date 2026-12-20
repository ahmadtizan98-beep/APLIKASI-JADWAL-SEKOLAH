package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Room
import com.example.data.ScheduleConflict
import com.example.data.ScheduleEntry
import com.example.data.SchoolClass
import com.example.data.SchoolUnit
import com.example.data.Semester
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TimeSlot
import com.example.data.Workspace
import com.example.engine.ExportEngine
import com.example.engine.ExportScope
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.SuccessGreen

@Composable
fun ExportScreen(
    workspace: Workspace,
    teachers: List<Teacher>,
    classes: List<SchoolClass>,
    subjects: List<Subject>,
    rooms: List<Room>,
    timeSlots: List<TimeSlot>,
    schedules: List<ScheduleEntry>,
    conflicts: List<ScheduleConflict>,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var scope by remember { mutableStateOf(ExportScope.ALL) }
    var targetId by remember { mutableStateOf("") }

    val (targetName, scopedSchedules) = remember(scope, targetId, schedules, classes, teachers, rooms) {
        when (scope) {
            ExportScope.ALL -> "Seluruh_Sekolah" to schedules
            ExportScope.SMP -> "SMP_Al_Hidayah" to schedules.filter { it.unit == SchoolUnit.SMP.name }
            ExportScope.SMA -> "SMA_Al_Hidayah" to schedules.filter { it.unit == SchoolUnit.SMA.name }
            ExportScope.CLASS -> {
                val c = classes.firstOrNull { it.id == targetId } ?: classes.firstOrNull()
                "Kelas_${c?.name ?: "Kosong"}" to schedules.filter { it.classId == c?.id }
            }
            ExportScope.TEACHER -> {
                val t = teachers.firstOrNull { it.id == targetId } ?: teachers.firstOrNull()
                "Guru_${t?.name?.substringBefore(",") ?: "Kosong"}" to schedules.filter { it.teacherId == t?.id }
            }
            ExportScope.ROOM -> {
                val r = rooms.firstOrNull { it.id == targetId } ?: rooms.firstOrNull()
                "Ruang_${r?.name ?: "Kosong"}" to schedules.filter { it.roomId == r?.id }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepNavy)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Cetak & Export Dokumen Resmi", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = "${workspace.foundationName} • T.A. ${workspace.academicYear} (${Semester.fromRaw(workspace.activeSemester).label})",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChampagneGold
                    )
                    Text(
                        text = "Setiap PDF menyertakan kop sekolah, tabel jadwal rapi landscape A4, dan blok tanda tangan Kepala Sekolah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD6E0F5)
                    )
                }
            }
        }

        item {
            SectionHeader("Pilih Cakupan Laporan", "Target saat ini: $targetName (${scopedSchedules.size} entri)")
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ExportScope.entries) { s ->
                    FilterChip(
                        selected = scope == s,
                        onClick = { scope = s; targetId = "" },
                        label = { Text(s.label) }
                    )
                }
            }
        }

        if (scope == ExportScope.CLASS && classes.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(classes) { c ->
                        FilterChip(
                            selected = (targetId.ifBlank { classes.first().id }) == c.id,
                            onClick = { targetId = c.id },
                            label = { Text("${c.name} (${c.unit})") }
                        )
                    }
                }
            }
        } else if (scope == ExportScope.TEACHER && teachers.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(teachers) { t ->
                        FilterChip(
                            selected = (targetId.ifBlank { teachers.first().id }) == t.id,
                            onClick = { targetId = t.id },
                            label = { Text("${t.code} • ${t.name.substringBefore(",")}") }
                        )
                    }
                }
            }
        } else if (scope == ExportScope.ROOM && rooms.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rooms) { r ->
                        FilterChip(
                            selected = (targetId.ifBlank { rooms.first().id }) == r.id,
                            onClick = { targetId = r.id },
                            label = { Text(r.name) }
                        )
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            ExportEngine.generatePdf(
                                context, workspace, scope, targetName,
                                workspace.effectiveDays, timeSlots, scopedSchedules,
                                teachers, classes, subjects, rooms
                            ).onSuccess { file ->
                                ExportEngine.shareFile(context, file, "application/pdf", "Bagikan / Simpan PDF Jadwal")
                                onNotify("PDF siap: ${file.name}")
                            }.onFailure {
                                onNotify("Gagal membuat PDF: ${it.localizedMessage}")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavy, contentColor = ChampagneGold),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_pdf_btn")
                    ) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export PDF (Kop Sekolah)")
                    }

                    Button(
                        onClick = {
                            ExportEngine.generateExcelWorkbook(
                                context, workspace, teachers, classes, subjects, rooms, schedules, conflicts, templateOnly = false
                            ).onSuccess { file ->
                                ExportEngine.shareFile(
                                    context, file,
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "Bagikan / Simpan Excel (.xlsx)"
                                )
                                onNotify("Excel siap: ${file.name}")
                            }.onFailure {
                                onNotify("Gagal membuat Excel: ${it.localizedMessage}")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_excel_btn")
                    ) {
                        Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Excel Multi-Sheet (.xlsx)")
                    }

                    OutlinedButton(
                        onClick = {
                            ExportEngine.generatePdf(
                                context, workspace, scope, targetName,
                                workspace.effectiveDays, timeSlots, scopedSchedules,
                                teachers, classes, subjects, rooms
                            ).onSuccess { file ->
                                ExportEngine.printPdfFile(context, file, "Jadwal $targetName")
                            }.onFailure {
                                onNotify("Gagal mencetak: ${it.localizedMessage}")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("print_direct_btn")
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Print Langsung")
                    }
                }
            }
        }
    }
}
