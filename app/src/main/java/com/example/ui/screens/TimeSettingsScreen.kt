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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.ScheduleConflict
import com.example.data.SchoolUnit
import com.example.data.SlotType
import com.example.data.TimeSlot
import com.example.data.Workspace
import com.example.ui.components.ConflictAlertBanner
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UnitBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.UnitBothSoft

@Composable
fun TimeSettingsScreen(
    workspace: Workspace,
    timeSlots: List<TimeSlot>,
    conflicts: List<ScheduleConflict>,
    canEdit: Boolean,
    onSaveSlot: (TimeSlot) -> Unit,
    onDeleteSlot: (TimeSlot) -> Unit,
    onResetDefault: () -> Unit,
    onUpdateWorkspace: (Workspace) -> Unit
) {
    var editing by remember { mutableStateOf<TimeSlot?>(null) }
    val sorted = remember(timeSlots) {
        timeSlots.sortedWith(compareBy({ it.startTime }, { it.periodNumber }))
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { editing = TimeSlot(dayOfWeek = "ALL", periodNumber = 1L) },
                    containerColor = DeepNavy,
                    contentColor = ChampagneGold
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah jam KBM")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 90.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(
                            title = "Hari Efektif & Batas Guru",
                            subtitle = "Maksimal ${workspace.maxTeacherHoursPerDay} JP/hari per guru"
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(DefaultSchoolConfig.EFFECTIVE_DAYS) { day ->
                                val active = workspace.effectiveDays.contains(day)
                                FilterChip(
                                    selected = active,
                                    enabled = canEdit,
                                    onClick = {
                                        val next = if (active && workspace.effectiveDays.size > 1) {
                                            workspace.effectiveDays - day
                                        } else if (!active) {
                                            workspace.effectiveDays + day
                                        } else workspace.effectiveDays
                                        onUpdateWorkspace(workspace.copy(effectiveDays = next))
                                    },
                                    label = { Text(day) }
                                )
                            }
                        }
                        if (canEdit) {
                            OutlinedButton(onClick = onResetDefault) {
                                Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kembalikan Pola Default Al-Hidayah")
                            }
                        }
                    }
                }
            }

            if (conflicts.any { it.type.name == "TIME_CONFLICT" }) {
                item {
                    ConflictAlertBanner(conflicts.filter { it.type.name == "TIME_CONFLICT" })
                }
            }

            item {
                SectionHeader(
                    title = "Daftar Jam Pelajaran & Jeda",
                    subtitle = "Perubahan jam KBM tidak menghapus jadwal tersimpan"
                )
            }

            items(sorted, key = { it.id }) { slot ->
                val type = SlotType.fromRaw(slot.slotType)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (type.blocksLesson) UnitBothSoft.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (type.blocksLesson) ChampagneGold else RoyalBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (type.blocksLesson) type.name.take(3) else "JP${slot.periodNumber}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (type.blocksLesson) DeepNavy else Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(slot.label, style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                            Text(
                                text = "${slot.startTime} - ${slot.endTime} • ${if (slot.dayOfWeek == "ALL") "Semua Hari" else slot.dayOfWeek}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (type.blocksLesson) DeepNavy.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                UnitBadge(slot.unit)
                                StatusPill(type.label, positive = !type.blocksLesson)
                            }
                        }
                        if (canEdit) {
                            Row {
                                IconButton(onClick = { editing = slot }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                IconButton(onClick = { onDeleteSlot(slot) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = DangerRed) }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { init ->
        var label by remember { mutableStateOf(init.label) }
        var period by remember { mutableStateOf(init.periodNumber.toString()) }
        var start by remember { mutableStateOf(init.startTime) }
        var end by remember { mutableStateOf(init.endTime) }
        var day by remember { mutableStateOf(init.dayOfWeek.ifBlank { "ALL" }) }
        var type by remember { mutableStateOf(SlotType.fromRaw(init.slotType)) }
        var unit by remember { mutableStateOf(SchoolUnit.fromRaw(init.unit)) }
        var active by remember { mutableStateOf(init.active) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (init.id.isBlank()) "Tambah Jam KBM" else "Edit Jam KBM") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (mis. Jam Ke-1 / Istirahat I)*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = start, onValueChange = { start = it }, label = { Text("Mulai (07:30)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = end, onValueChange = { end = it }, label = { Text("Selesai (08:10)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = period, onValueChange = { period = it.filter(Char::isDigit) }, label = { Text("Nomor Urut JP (0 jika jeda)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Jenis Waktu", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SlotType.entries) { st -> FilterChip(selected = type == st, onClick = { type = st }, label = { Text(st.label) }) }
                    }
                    Text("Hari Berlaku", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = day == "ALL", onClick = { day = "ALL" }, label = { Text("Semua") }) }
                        items(DefaultSchoolConfig.EFFECTIVE_DAYS) { d -> FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) }) }
                    }
                    Text("Unit", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SchoolUnit.entries.forEach { u -> FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) }) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Slot Aktif")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveSlot(
                        init.copy(
                            label = label.trim(),
                            periodNumber = if (type.blocksLesson) 0L else (period.toLongOrNull() ?: 1L),
                            startTime = start.trim(),
                            endTime = end.trim(),
                            dayOfWeek = day,
                            slotType = type.name,
                            unit = unit.name,
                            active = active
                        )
                    )
                    editing = null
                }, enabled = label.isNotBlank() && start.isNotBlank() && end.isNotBlank()) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } }
        )
    }
}
