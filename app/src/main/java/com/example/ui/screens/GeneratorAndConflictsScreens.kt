package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ConflictSeverity
import com.example.data.ConflictType
import com.example.data.ScheduleConflict
import com.example.data.SchoolUnit
import com.example.data.TeachingAllocation
import com.example.engine.GenerationResult
import com.example.ui.components.EmptyDataState
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberSoft

@Composable
fun GeneratorScreen(
    allocations: List<TeachingAllocation>,
    result: GenerationResult?,
    isBusy: Boolean,
    canEdit: Boolean,
    onRunGenerator: (SchoolUnit, Boolean) -> Unit,
    onApplyResult: (String) -> Unit,
    onClearResult: () -> Unit,
    onOpenAllocations: () -> Unit
) {
    var selectedUnit by remember { mutableStateOf(SchoolUnit.BOTH) }
    var keepLocked by remember { mutableStateOf(true) }
    var versionLabel by remember { mutableStateOf("Optimasi Otomatis") }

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
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(26.dp))
                        Column {
                            Text("Scheduling Engine Cerdas", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text("Optimasi gabungan SMP & SMA bebas bentrok", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD6E0F5))
                        }
                    }

                    Text("Cakupan Penjadwalan", style = MaterialTheme.typography.labelLarge, color = ChampagneGold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SchoolUnit.BOTH to "Gabungan", SchoolUnit.SMP to "SMP", SchoolUnit.SMA to "SMA").forEach { (u, lbl) ->
                            FilterChip(
                                selected = selectedUnit == u,
                                onClick = { selectedUnit = u },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pertahankan Jadwal Terkunci", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                            Text("Slot bertanda gembok tidak akan dipindahkan", style = MaterialTheme.typography.bodySmall, color = Color(0xFFAAB8D0))
                        }
                        Switch(checked = keepLocked, onCheckedChange = { keepLocked = it })
                    }

                    Button(
                        onClick = { onRunGenerator(selectedUnit, keepLocked) },
                        enabled = canEdit && !isBusy && allocations.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = DeepNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_auto_button")
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("GENERATE JADWAL OTOMATIS", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (allocations.isEmpty()) {
            item {
                EmptyDataState(
                    title = "Alokasi Jam Mengajar Belum Tersedia",
                    message = "Tambahkan alokasi jam mengajar (guru + kelas + mapel + JP/minggu) terlebih dahulu agar mesin penjadwalan dapat menyusun jadwal otomatis.",
                    actionLabel = "Buka Alokasi",
                    onAction = onOpenAllocations
                )
            }
        }

        if (result != null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                                val track = MaterialTheme.colorScheme.surfaceVariant
                                val ring = when {
                                    result.qualityScore >= 85 -> SuccessGreen
                                    result.qualityScore >= 60 -> ChampagneGold
                                    else -> DangerRed
                                }
                                Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                                    drawArc(track, 0f, 360f, false, style = Stroke(18f, cap = StrokeCap.Round))
                                    drawArc(ring, -90f, 360f * (result.qualityScore / 100f), false, style = Stroke(18f, cap = StrokeCap.Round))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${result.qualityScore}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text("Skor", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Hasil Optimasi", style = MaterialTheme.typography.titleMedium)
                                result.constraintSummary.forEach { line ->
                                    Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }

                        OutlinedTextField(
                            value = versionLabel,
                            onValueChange = { versionLabel = it },
                            label = { Text("Label Versi Jadwal") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onClearResult, modifier = Modifier.weight(1f)) {
                                Text("Buang")
                            }
                            Button(
                                onClick = { onApplyResult(versionLabel) },
                                enabled = canEdit && !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color.White),
                                modifier = Modifier.weight(1.5f).testTag("apply_generated_schedule_btn")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Terapkan ke Database")
                            }
                        }
                    }
                }
            }

            if (result.unplaced.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Alokasi Belum Terpenuhi (${result.unplaced.size})",
                        subtitle = "Daftar alasan teknis mengapa slot tidak dapat ditempatkan"
                    )
                }
                items(result.unplaced) { u ->
                    Surface(
                        color = WarningAmberSoft,
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${u.subjectName} → ${u.className} (${u.missingHours} JP belum masuk)", style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                            Text("Guru: ${u.teacherName}", style = MaterialTheme.typography.bodySmall, color = DeepNavy)
                            Text("Alasan: ${u.reason}", style = MaterialTheme.typography.bodySmall, color = DeepNavy.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun ConflictsScreen(
    conflicts: List<ScheduleConflict>,
    onJumpToCalendar: (String, Int) -> Unit
) {
    var selectedType by remember { mutableStateOf<ConflictType?>(null) }
    val filtered = conflicts.filter { selectedType == null || it.type == selectedType }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                color = if (conflicts.isEmpty()) SuccessGreenSoft else DangerRedSoft,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (conflicts.isEmpty()) SuccessGreen.copy(alpha = 0.4f) else DangerRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (conflicts.isEmpty()) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = if (conflicts.isEmpty()) SuccessGreen else DangerRed,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text(
                            text = if (conflicts.isEmpty()) "Jadwal Bebas Bentrok" else "${conflicts.size} Konflik Ditemukan",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepNavy
                        )
                        Text(
                            text = if (conflicts.isEmpty()) "Tidak ada bentrok guru, kelas, ruangan, maupun waktu jeda." else "Ketuk konflik di bawah untuk membuka kalender dan memperbaiki.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DeepNavy.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        if (conflicts.isNotEmpty()) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedType == null, onClick = { selectedType = null }, label = { Text("Semua (${conflicts.size})") })
                    FilterChip(
                        selected = selectedType == ConflictType.TEACHER_CONFLICT,
                        onClick = { selectedType = ConflictType.TEACHER_CONFLICT },
                        label = { Text("Guru") }
                    )
                    FilterChip(
                        selected = selectedType == ConflictType.CLASS_CONFLICT,
                        onClick = { selectedType = ConflictType.CLASS_CONFLICT },
                        label = { Text("Kelas") }
                    )
                    FilterChip(
                        selected = selectedType == ConflictType.ROOM_CONFLICT,
                        onClick = { selectedType = ConflictType.ROOM_CONFLICT },
                        label = { Text("Ruang") }
                    )
                }
            }
        }

        items(filtered, key = { it.id }) { c ->
            val critical = c.severity == ConflictSeverity.CRITICAL
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onJumpToCalendar(c.dayOfWeek, c.periodNumber) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, if (critical) DangerRed.copy(alpha = 0.5f) else WarningAmber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (critical) Icons.Outlined.ErrorOutline else Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = if (critical) DangerRed else WarningAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall)
                        Text(c.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${c.type.label} • ${c.dayOfWeek} Jam ${c.periodNumber}", style = MaterialTheme.typography.labelSmall, color = if (critical) DangerRed else WarningAmber)
                    }
                }
            }
        }
    }
}
