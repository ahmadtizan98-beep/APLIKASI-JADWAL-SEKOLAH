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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AuditLog
import com.example.data.ScheduleVersion
import com.example.data.Semester
import com.example.data.Teacher
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.data.WorkspaceMember
import com.example.engine.ExportEngine
import com.example.ui.components.EmptyDataState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UnitBadge
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryScreen(
    versions: List<ScheduleVersion>,
    auditLogs: List<AuditLog>
) {
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")) }
    var tab by remember { mutableStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Audit Log (${auditLogs.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Versi Jadwal (${versions.size})") })
            }
        }

        if (tab == 0) {
            if (auditLogs.isEmpty()) {
                item { EmptyDataState("Belum Ada Riwayat", "Seluruh perubahan jadwal, impor Excel, dan edit data master akan dicatat di sini.", showIllustration = false) }
            } else {
                items(auditLogs.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Outlined.History, contentDescription = null, tint = RoyalBlue, modifier = Modifier.size(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.titleSmall)
                                Text(log.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = "${log.actorName} (${UserRole.fromRaw(log.actorRole).shortLabel}) • ${log.createdAt?.toDate()?.let(fmt::format) ?: "baru saja"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            if (versions.isEmpty()) {
                item { EmptyDataState("Belum Ada Versi Jadwal", "Jalankan Generator Jadwal Otomatis dan terapkan hasilnya untuk merekam versi snapshot.", showIllustration = false) }
            } else {
                items(versions.sortedByDescending { it.createdAt?.seconds ?: 0L }, key = { it.id }) { v ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(v.label, style = MaterialTheme.typography.titleSmall)
                                StatusPill("Skor ${v.qualityScore}/100", positive = v.qualityScore >= 75)
                            }
                            Text("${v.academicYear} • ${Semester.fromRaw(v.semester).label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Terpasang: ${v.totalPlaced} • Belum: ${v.totalUnplaced} • Konflik: ${v.conflictCount}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    workspace: Workspace,
    darkMode: Boolean,
    canEdit: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSaveWorkspace: (Workspace) -> Unit,
    onBuildBackupJson: () -> String,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var smpName by remember(workspace.schoolSmpName) { mutableStateOf(workspace.schoolSmpName) }
    var smaName by remember(workspace.schoolSmaName) { mutableStateOf(workspace.schoolSmaName) }
    var foundation by remember(workspace.foundationName) { mutableStateOf(workspace.foundationName) }
    var address by remember(workspace.schoolAddress) { mutableStateOf(workspace.schoolAddress) }
    var year by remember(workspace.academicYear) { mutableStateOf(workspace.academicYear) }
    var semester by remember(workspace.activeSemester) { mutableStateOf(Semester.fromRaw(workspace.activeSemester)) }
    var maxDay by remember(workspace.maxTeacherHoursPerDay) { mutableStateOf(workspace.maxTeacherHoursPerDay.toString()) }
    var kepsekSmp by remember(workspace.principalSmpName) { mutableStateOf(workspace.principalSmpName) }
    var kepsekSma by remember(workspace.principalSmaName) { mutableStateOf(workspace.principalSmaName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = RoyalBlue)
                        Column {
                            Text("Mode Gelap (Dark Mode)", style = MaterialTheme.typography.titleSmall)
                            Text("Tampilan nyaman untuk kerja malam hari", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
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
                    SectionHeader("Identitas Lembaga & Akademik", "Digunakan di Dashboard dan Kop Laporan PDF/Excel")
                    OutlinedTextField(value = foundation, onValueChange = { foundation = it }, label = { Text("Nama Yayasan") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = smpName, onValueChange = { smpName = it }, label = { Text("Nama Unit SMP") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = smaName, onValueChange = { smaName = it }, label = { Text("Nama Unit SMA") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat Sekolah") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Tahun Ajaran") }, enabled = canEdit, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxDay, onValueChange = { maxDay = it.filter(Char::isDigit) }, label = { Text("Maks JP/Hari Guru") }, enabled = canEdit, modifier = Modifier.weight(1f))
                    }
                    Text("Semester Aktif", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Semester.entries.forEach { s ->
                            FilterChip(selected = semester == s, onClick = { if (canEdit) semester = s }, label = { Text(s.label) })
                        }
                    }
                    OutlinedTextField(value = kepsekSmp, onValueChange = { kepsekSmp = it }, label = { Text("Kepala Sekolah SMP") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = kepsekSma, onValueChange = { kepsekSma = it }, label = { Text("Kepala Sekolah SMA") }, enabled = canEdit, modifier = Modifier.fillMaxWidth())

                    if (canEdit) {
                        Button(
                            onClick = {
                                onSaveWorkspace(
                                    workspace.copy(
                                        foundationName = foundation,
                                        schoolSmpName = smpName,
                                        schoolSmaName = smaName,
                                        schoolAddress = address,
                                        academicYear = year,
                                        activeSemester = semester.name,
                                        maxTeacherHoursPerDay = maxDay.toLongOrNull()?.coerceIn(1L, 14L) ?: 8L,
                                        principalSmpName = kepsekSmp,
                                        principalSmaName = kepsekSma
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Simpan Pengaturan")
                        }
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
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Backup Database", "Unduh cadangan JSON seluruh data master dan konfigurasi")
                    OutlinedButton(
                        onClick = {
                            val json = onBuildBackupJson()
                            val file = ExportEngine.saveBackupFile(context, json, "backup_alhidayah_${System.currentTimeMillis()}.json")
                            ExportEngine.shareFile(context, file, "application/json", "Simpan Backup JSON")
                            onNotify("Backup JSON berhasil dibuat.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Backup JSON")
                    }
                }
            }
        }
    }
}

@Composable
fun UsersScreen(
    members: List<WorkspaceMember>,
    teachers: List<Teacher>,
    canManage: Boolean,
    onSaveMember: (WorkspaceMember) -> Unit,
    onDeleteMember: (WorkspaceMember) -> Unit
) {
    var editing by remember { mutableStateOf<WorkspaceMember?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canManage) {
                FloatingActionButton(
                    onClick = { editing = WorkspaceMember(role = UserRole.OPERATOR.name) },
                    containerColor = DeepNavy,
                    contentColor = ChampagneGold
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah pengguna")
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionHeader(
                    title = "Manajemen Pengguna & RBAC",
                    subtitle = "Admin Utama, Kepsek SMP, Kepsek SMA, Operator Sekolah, dan Guru"
                )
            }
            items(members, key = { it.id }) { m ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(m.displayName, style = MaterialTheme.typography.titleMedium)
                            if (m.email.isNotBlank()) {
                                Text(m.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(UserRole.fromRaw(m.role).label, positive = m.active)
                                UnitBadge(if (m.schoolUnit == "ALL") "BOTH" else m.schoolUnit)
                            }
                        }
                        if (canManage) {
                            IconButton(onClick = { editing = m }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                            if (m.memberUid != m.ownerId) {
                                IconButton(onClick = { onDeleteMember(m) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = DangerRed) }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { init ->
        var name by remember { mutableStateOf(init.displayName) }
        var email by remember { mutableStateOf(init.email) }
        var role by remember { mutableStateOf(UserRole.fromRaw(init.role)) }
        var unit by remember { mutableStateOf(init.schoolUnit) }
        var linkedTeacherId by remember { mutableStateOf(init.linkedTeacherId) }
        var active by remember { mutableStateOf(init.active) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (init.id.isBlank()) "Tambah Hak Akses" else "Edit Hak Akses") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Pengguna*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Google") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Jabatan / Role", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(UserRole.ADMIN_UTAMA, UserRole.KEPSEK_SMP, UserRole.KEPSEK_SMA, UserRole.OPERATOR, UserRole.GURU)) { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.shortLabel) })
                        }
                    }
                    Text("Akses Unit", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL" to "Semua", "SMP" to "SMP", "SMA" to "SMA").forEach { (k, l) ->
                            FilterChip(selected = unit == k, onClick = { unit = k }, label = { Text(l) })
                        }
                    }
                    if (role == UserRole.GURU && teachers.isNotEmpty()) {
                        Text("Tautkan ke Data Guru", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(teachers) { t ->
                                FilterChip(selected = linkedTeacherId == t.id, onClick = { linkedTeacherId = t.id }, label = { Text(t.code) })
                            }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Aktif")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveMember(init.copy(displayName = name.trim(), email = email.trim(), role = role.name, schoolUnit = unit, linkedTeacherId = linkedTeacherId, active = active))
                    editing = null
                }, enabled = name.isNotBlank()) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } }
        )
    }
}
