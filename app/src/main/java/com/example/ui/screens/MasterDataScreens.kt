package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.RoomType
import com.example.data.ScheduleEntry
import com.example.data.SchoolClass
import com.example.data.SchoolUnit
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeachingAllocation
import com.example.ui.components.EmptyDataState
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectColorPicker
import com.example.ui.components.TeacherAvatar
import com.example.ui.components.UnitBadge
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.SubjectPalette

// -------------------- 1. DATA GURU --------------------

@Composable
fun TeachersScreen(
    teachers: List<Teacher>,
    subjects: List<Subject>,
    schedules: List<ScheduleEntry>,
    canEdit: Boolean,
    onSave: (Teacher) -> Unit,
    onDelete: (Teacher) -> Unit,
    onOpenTeacherSchedule: (Teacher) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var unitFilter by remember { mutableStateOf<SchoolUnit?>(null) }
    var editing by remember { mutableStateOf<Teacher?>(null) }

    val filtered = remember(teachers, query, unitFilter) {
        teachers.filter { t ->
            val qOk = query.isBlank() || t.name.contains(query, true) || t.code.contains(query, true) || t.nip.contains(query, true)
            val uOk = unitFilter == null || t.unit == unitFilter?.name || t.unit == SchoolUnit.BOTH.name
            qOk && uOk
        }.sortedBy { it.code }
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(
                    onClick = { editing = Teacher() },
                    containerColor = DeepNavy,
                    contentColor = ChampagneGold,
                    modifier = Modifier.testTag("add_teacher_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah guru")
                }
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            SearchFieldBar(query, { query = it }, "Cari nama, kode (KD), atau NIP guru...")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = unitFilter == null, onClick = { unitFilter = null }, label = { Text("Semua (${teachers.size})") })
                FilterChip(selected = unitFilter == SchoolUnit.SMP, onClick = { unitFilter = SchoolUnit.SMP }, label = { Text("SMP") })
                FilterChip(selected = unitFilter == SchoolUnit.SMA, onClick = { unitFilter = SchoolUnit.SMA }, label = { Text("SMA") })
            }

            if (filtered.isEmpty()) {
                EmptyDataState(
                    title = "Belum Ada Data Guru",
                    message = "Tambahkan guru secara manual atau gunakan fitur Import Excel untuk membaca kode guru (KD) dari workbook 2026/2027.",
                    actionLabel = if (canEdit) "Tambah Guru" else null,
                    onAction = if (canEdit) ({ editing = Teacher() }) else null,
                    showIllustration = false
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp)
                ) {
                    items(filtered, key = { it.id }) { t ->
                        val jp = schedules.filter { it.teacherId == t.id }.sumOf { it.durationPeriods.toInt().coerceAtLeast(1) }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTeacherSchedule(t) },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                TeacherAvatar(code = t.code, name = t.name)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(t.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UnitBadge(t.unit)
                                        Text("KD: ${t.code}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (t.nip.isNotBlank()) {
                                            Text("• ${t.nip}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Beban: $jp/${t.maxHoursPerWeek} JP", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        StatusPill(if (t.active) "Aktif" else "Nonaktif", positive = t.active)
                                    }
                                }
                                if (canEdit) {
                                    Column {
                                        IconButton(onClick = { editing = t }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit guru")
                                        }
                                        IconButton(onClick = { onDelete(t) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus guru", tint = DangerRed)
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

    editing?.let { initial ->
        TeacherFormDialog(
            initial = initial,
            subjects = subjects,
            onSave = { onSave(it); editing = null },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun TeacherFormDialog(
    initial: Teacher,
    subjects: List<Subject>,
    onSave: (Teacher) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var code by remember { mutableStateOf(initial.code) }
    var nip by remember { mutableStateOf(initial.nip) }
    var unit by remember { mutableStateOf(SchoolUnit.fromRaw(initial.unit)) }
    var maxWeek by remember { mutableStateOf(initial.maxHoursPerWeek.toString()) }
    var maxDay by remember { mutableStateOf(initial.maxHoursPerDay.toString()) }
    var active by remember { mutableStateOf(initial.active) }
    var selectedSubjs by remember { mutableStateOf(initial.subjectIds.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Tambah Data Guru" else "Edit Data Guru") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap & Gelar*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Kode (KD)*") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = nip, onValueChange = { nip = it }, label = { Text("NIP / ID") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }
                Text("Unit Sekolah", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SchoolUnit.entries.forEach { u ->
                        FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = maxWeek, onValueChange = { maxWeek = it.filter(Char::isDigit) }, label = { Text("Maks JP/Mgg") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxDay, onValueChange = { maxDay = it.filter(Char::isDigit) }, label = { Text("Maks JP/Hari") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                if (subjects.isNotEmpty()) {
                    Text("Mapel Diampu", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { s ->
                            val picked = s.id in selectedSubjs
                            FilterChip(
                                selected = picked,
                                onClick = { selectedSubjs = if (picked) selectedSubjs - s.id else selectedSubjs + s.id },
                                label = { Text(s.code) }
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Status Aktif Mengajar")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name.trim(),
                            code = code.trim().uppercase(),
                            nip = nip.trim(),
                            unit = unit.name,
                            maxHoursPerWeek = maxWeek.toLongOrNull()?.coerceIn(1L, 60L) ?: 24L,
                            maxHoursPerDay = maxDay.toLongOrNull()?.coerceIn(1L, 14L) ?: 6L,
                            active = active,
                            subjectIds = selectedSubjs.toList()
                        )
                    )
                },
                enabled = name.isNotBlank() && code.isNotBlank()
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

// -------------------- 2. DATA KELAS --------------------

@Composable
fun ClassesScreen(
    classes: List<SchoolClass>,
    teachers: List<Teacher>,
    rooms: List<Room>,
    canEdit: Boolean,
    onSave: (SchoolClass) -> Unit,
    onDelete: (SchoolClass) -> Unit
) {
    var unitFilter by remember { mutableStateOf<SchoolUnit?>(null) }
    var editing by remember { mutableStateOf<SchoolClass?>(null) }
    val teacherMap = remember(teachers) { teachers.associateBy { it.id } }
    val roomMap = remember(rooms) { rooms.associateBy { it.id } }

    val filtered = classes.filter { unitFilter == null || it.unit == unitFilter?.name }.sortedWith(compareBy({ it.unit }, { it.grade }, { it.name }))

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(onClick = { editing = SchoolClass() }, containerColor = DeepNavy, contentColor = ChampagneGold) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah kelas")
                }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = unitFilter == null, onClick = { unitFilter = null }, label = { Text("Semua (${classes.size})") })
                FilterChip(selected = unitFilter == SchoolUnit.SMP, onClick = { unitFilter = SchoolUnit.SMP }, label = { Text("SMP (VII–IX)") })
                FilterChip(selected = unitFilter == SchoolUnit.SMA, onClick = { unitFilter = SchoolUnit.SMA }, label = { Text("SMA (X–XII)") })
            }
            if (filtered.isEmpty()) {
                EmptyDataState("Belum Ada Data Kelas", "Tambahkan rombel SMP (VII, VIII, IX) atau SMA (X, XI, XII).", if (canEdit) "Tambah Kelas" else null, if (canEdit) ({ editing = SchoolClass() }) else null, showIllustration = false)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(filtered, key = { it.id }) { c ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(DeepNavy),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(c.grade, style = MaterialTheme.typography.titleMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(c.name, style = MaterialTheme.typography.titleMedium)
                                        UnitBadge(c.unit)
                                    }
                                    Text("Siswa: ${c.studentCount} • Wali: ${teacherMap[c.homeroomTeacherId]?.name ?: "Belum ditentukan"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (c.defaultRoomId.isNotBlank()) {
                                        Text("Ruang: ${roomMap[c.defaultRoomId]?.name ?: "-"}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editing = c }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { onDelete(c) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = DangerRed) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { init ->
        var name by remember { mutableStateOf(init.name) }
        var unit by remember { mutableStateOf(SchoolUnit.fromRaw(init.unit).let { if (it == SchoolUnit.BOTH) SchoolUnit.SMP else it }) }
        var grade by remember { mutableStateOf(init.grade) }
        var count by remember { mutableStateOf(init.studentCount.toString()) }
        var waliId by remember { mutableStateOf(init.homeroomTeacherId) }
        var roomId by remember { mutableStateOf(init.defaultRoomId) }
        val gradeOptions = if (unit == SchoolUnit.SMP) DefaultSchoolConfig.SMP_GRADES else DefaultSchoolConfig.SMA_GRADES

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (init.id.isBlank()) "Tambah Kelas" else "Edit Kelas") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SchoolUnit.SMP, SchoolUnit.SMA).forEach { u ->
                            FilterChip(selected = unit == u, onClick = {
                                unit = u
                                if (grade !in (if (u == SchoolUnit.SMP) DefaultSchoolConfig.SMP_GRADES else DefaultSchoolConfig.SMA_GRADES)) {
                                    grade = if (u == SchoolUnit.SMP) "VII" else "X"
                                }
                            }, label = { Text(u.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        gradeOptions.forEach { g ->
                            FilterChip(selected = grade == g, onClick = { grade = g }, label = { Text("Kelas $g") })
                        }
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Kelas (mis. VII A / X IPA 1)*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = count, onValueChange = { count = it.filter(Char::isDigit) }, label = { Text("Jumlah Siswa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    if (teachers.isNotEmpty()) {
                        Text("Wali Kelas", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(selected = waliId.isBlank(), onClick = { waliId = "" }, label = { Text("Kosong") }) }
                            items(teachers) { t -> FilterChip(selected = waliId == t.id, onClick = { waliId = t.id }, label = { Text(t.code) }) }
                        }
                    }
                    if (rooms.isNotEmpty()) {
                        Text("Ruang Default", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { FilterChip(selected = roomId.isBlank(), onClick = { roomId = "" }, label = { Text("Kosong") }) }
                            items(rooms) { r -> FilterChip(selected = roomId == r.id, onClick = { roomId = r.id }, label = { Text(r.name) }) }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(init.copy(name = name.trim(), unit = unit.name, grade = grade, studentCount = count.toLongOrNull() ?: 30L, homeroomTeacherId = waliId, defaultRoomId = roomId))
                    editing = null
                }, enabled = name.isNotBlank()) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } }
        )
    }
}

// -------------------- 3. MATA PELAJARAN --------------------

@Composable
fun SubjectsScreen(
    subjects: List<Subject>,
    canEdit: Boolean,
    onSave: (Subject) -> Unit,
    onDelete: (Subject) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<Subject?>(null) }
    val filtered = subjects.filter { query.isBlank() || it.name.contains(query, true) || it.code.contains(query, true) }.sortedBy { it.code }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(onClick = { editing = Subject(colorHex = SubjectPalette.first()) }, containerColor = DeepNavy, contentColor = ChampagneGold) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah mapel")
                }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(4.dp))
            SearchFieldBar(query, { query = it }, "Cari mata pelajaran atau kode...")
            if (filtered.isEmpty()) {
                EmptyDataState("Belum Ada Mata Pelajaran", "Tambahkan daftar mapel beserta kode, alokasi JP/minggu, dan warna kalender.", if (canEdit) "Tambah Mapel" else null, if (canEdit) ({ editing = Subject() }) else null, showIllustration = false)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(filtered, key = { it.id }) { s ->
                        val color = parseColorSafe(s.colorHex)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(color), contentAlignment = Alignment.Center) {
                                    Text(s.code.take(4), style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(s.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UnitBadge(s.unit)
                                        Text("${s.weeklyHours} JP/mgg", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (s.heavy) StatusPill("Berat", positive = false)
                                        if (s.requiresSpecialRoom) StatusPill(s.specialRoomType.ifBlank { "Lab" }, positive = true)
                                    }
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editing = s }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { onDelete(s) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = DangerRed) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { init ->
        var name by remember { mutableStateOf(init.name) }
        var code by remember { mutableStateOf(init.code) }
        var unit by remember { mutableStateOf(SchoolUnit.fromRaw(init.unit)) }
        var hours by remember { mutableStateOf(init.weeklyHours.toString()) }
        var grade by remember { mutableStateOf(init.grade) }
        var colorHex by remember { mutableStateOf(init.colorHex) }
        var heavy by remember { mutableStateOf(init.heavy) }
        var reqRoom by remember { mutableStateOf(init.requiresSpecialRoom) }
        var roomType by remember { mutableStateOf(init.specialRoomType.ifBlank { RoomType.LAB_IPA.name }) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (init.id.isBlank()) "Tambah Mata Pelajaran" else "Edit Mata Pelajaran") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Mata Pelajaran*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Kode*") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = hours, onValueChange = { hours = it.filter(Char::isDigit) }, label = { Text("JP/Minggu") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = grade, onValueChange = { grade = it }, label = { Text("Jenjang/Kelas (mis. VII–IX)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SchoolUnit.entries.forEach { u -> FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) }) }
                    }
                    Text("Warna Kalender", style = MaterialTheme.typography.labelLarge)
                    SubjectColorPicker(selectedHex = colorHex, onSelect = { colorHex = it })
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Mata pelajaran berat (MTK/IPA/dll)")
                        Switch(checked = heavy, onCheckedChange = { heavy = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Butuh ruangan khusus (Lab/dll)")
                        Switch(checked = reqRoom, onCheckedChange = { reqRoom = it })
                    }
                    if (reqRoom) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(RoomType.entries) { rt ->
                                FilterChip(selected = roomType == rt.name, onClick = { roomType = rt.name }, label = { Text(rt.label) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(init.copy(name = name.trim(), code = code.trim().uppercase(), unit = unit.name, weeklyHours = hours.toLongOrNull()?.coerceIn(1L, 20L) ?: 2L, grade = grade.trim(), colorHex = colorHex, heavy = heavy, requiresSpecialRoom = reqRoom, specialRoomType = if (reqRoom) roomType else ""))
                    editing = null
                }, enabled = name.isNotBlank() && code.isNotBlank()) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } }
        )
    }
}

// -------------------- 4. DATA RUANGAN --------------------

@Composable
fun RoomsScreen(
    rooms: List<Room>,
    canEdit: Boolean,
    onSave: (Room) -> Unit,
    onDelete: (Room) -> Unit
) {
    var editing by remember { mutableStateOf<Room?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canEdit) {
                FloatingActionButton(onClick = { editing = Room() }, containerColor = DeepNavy, contentColor = ChampagneGold) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah ruangan")
                }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(4.dp))
            if (rooms.isEmpty()) {
                EmptyDataState("Belum Ada Data Ruangan", "Tambahkan ruang kelas, laboratorium, masjid, atau lapangan olahraga yang dipakai SMP/SMA.", if (canEdit) "Tambah Ruangan" else null, if (canEdit) ({ editing = Room() }) else null, showIllustration = false)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(rooms.sortedBy { it.name }, key = { it.id }) { r ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UnitBadge(r.unit)
                                        Text(RoomType.fromRaw(r.roomType).label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("• Kapasitas ${r.capacity}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    StatusPill(if (r.available) "Tersedia" else "Tidak Tersedia", positive = r.available)
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editing = r }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { onDelete(r) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = DangerRed) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { init ->
        var name by remember { mutableStateOf(init.name) }
        var capacity by remember { mutableStateOf(init.capacity.toString()) }
        var type by remember { mutableStateOf(RoomType.fromRaw(init.roomType)) }
        var unit by remember { mutableStateOf(SchoolUnit.fromRaw(init.unit)) }
        var available by remember { mutableStateOf(init.available) }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (init.id.isBlank()) "Tambah Ruangan" else "Edit Ruangan") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Ruangan*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = capacity, onValueChange = { capacity = it.filter(Char::isDigit) }, label = { Text("Kapasitas Siswa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Jenis Ruangan", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RoomType.entries) { rt -> FilterChip(selected = type == rt, onClick = { type = rt }, label = { Text(rt.label) }) }
                    }
                    Text("Unit Pengguna", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SchoolUnit.entries.forEach { u -> FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u.label) }) }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Ruangan Tersedia")
                        Switch(checked = available, onCheckedChange = { available = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(init.copy(name = name.trim(), capacity = capacity.toLongOrNull()?.coerceIn(1L, 500L) ?: 32L, roomType = type.name, unit = unit.name, available = available))
                    editing = null
                }, enabled = name.isNotBlank()) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } }
        )
    }
}

// -------------------- 5. ALOKASI JAM MENGAJAR --------------------

@Composable
fun AllocationsScreen(
    allocations: List<TeachingAllocation>,
    teachers: List<Teacher>,
    classes: List<SchoolClass>,
    subjects: List<Subject>,
    rooms: List<Room>,
    canEdit: Boolean,
    onSave: (TeachingAllocation) -> Unit,
    onDelete: (TeachingAllocation) -> Unit
) {
    var editing by remember { mutableStateOf<TeachingAllocation?>(null) }
    val tMap = remember(teachers) { teachers.associateBy { it.id } }
    val cMap = remember(classes) { classes.associateBy { it.id } }
    val sMap = remember(subjects) { subjects.associateBy { it.id } }
    val rMap = remember(rooms) { rooms.associateBy { it.id } }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (canEdit && teachers.isNotEmpty() && classes.isNotEmpty() && subjects.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        editing = TeachingAllocation(
                            teacherId = teachers.first().id,
                            classId = classes.first().id,
                            subjectId = subjects.first().id,
                            unit = classes.first().unit
                        )
                    },
                    containerColor = DeepNavy,
                    contentColor = ChampagneGold
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah alokasi")
                }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Spacer(Modifier.height(4.dp))
            if (allocations.isEmpty()) {
                EmptyDataState(
                    "Belum Ada Alokasi Jam Mengajar",
                    "Pastikan data Guru, Kelas, dan Mata Pelajaran sudah diisi, lalu hubungkan di sini untuk dipakai Generator Jadwal Otomatis.",
                    showIllustration = false
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(allocations, key = { it.id }) { a ->
                        val t = tMap[a.teacherId]
                        val c = cMap[a.classId]
                        val s = sMap[a.subjectId]
                        val r = rMap[a.roomId]
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(parseColorSafe(s?.colorHex)), contentAlignment = Alignment.Center) {
                                    Text("${a.weeklyHours}", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${s?.name ?: "-"} → ${c?.name ?: "-"}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${t?.name ?: "-"} (${t?.code ?: "-"})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        UnitBadge(a.unit)
                                        Text("${a.weeklyHours} JP/mgg • maks ${a.maxPerDay} JP/hari", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (r != null) Text("• ${r.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editing = a }) { Icon(Icons.Outlined.Edit, contentDescription = "Edit") }
                                        IconButton(onClick = { onDelete(a) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus", tint = DangerRed) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editing?.let { init ->
        var teacherId by remember { mutableStateOf(init.teacherId) }
        var classId by remember { mutableStateOf(init.classId) }
        var subjectId by remember { mutableStateOf(init.subjectId) }
        var roomId by remember { mutableStateOf(init.roomId) }
        var weeklyHours by remember { mutableStateOf(init.weeklyHours.toString()) }
        var maxPerDay by remember { mutableStateOf(init.maxPerDay.toString()) }
        val cls = classes.firstOrNull { it.id == classId }

        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (init.id.isBlank()) "Tambah Alokasi Jam" else "Edit Alokasi Jam") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Guru Pengampu", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(teachers) { t -> FilterChip(selected = teacherId == t.id, onClick = { teacherId = t.id }, label = { Text("${t.code} • ${t.name.substringBefore(",")}") }) }
                    }
                    Text("Kelas", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classes) { c -> FilterChip(selected = classId == c.id, onClick = { classId = c.id }, label = { Text(c.name) }) }
                    }
                    Text("Mata Pelajaran", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(subjects) { s -> FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id; weeklyHours = s.weeklyHours.toString() }, label = { Text(s.code) }) }
                    }
                    Text("Ruangan (Opsional)", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item { FilterChip(selected = roomId.isBlank(), onClick = { roomId = "" }, label = { Text("Default Kelas") }) }
                        items(rooms) { r -> FilterChip(selected = roomId == r.id, onClick = { roomId = r.id }, label = { Text(r.name) }) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = weeklyHours, onValueChange = { weeklyHours = it.filter(Char::isDigit) }, label = { Text("JP/Minggu") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = maxPerDay, onValueChange = { maxPerDay = it.filter(Char::isDigit) }, label = { Text("Maks JP/Hari") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSave(init.copy(teacherId = teacherId, classId = classId, subjectId = subjectId, roomId = roomId, unit = cls?.unit ?: init.unit, weeklyHours = weeklyHours.toLongOrNull()?.coerceIn(1L, 20L) ?: 2L, maxPerDay = maxPerDay.toLongOrNull()?.coerceIn(1L, 10L) ?: 2L))
                    editing = null
                }, enabled = teacherId.isNotBlank() && classId.isNotBlank() && subjectId.isNotBlank()) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal") } }
        )
    }
}
