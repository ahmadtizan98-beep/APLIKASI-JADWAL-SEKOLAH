package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.ScheduleConflict
import com.example.data.ScheduleEntry
import com.example.data.ScheduleStatus
import com.example.data.SchoolClass
import com.example.data.SchoolUnit
import com.example.data.SlotType
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TimeSlot
import com.example.data.Workspace
import com.example.ui.components.ConflictAlertBanner
import com.example.ui.components.EmptyDataState
import com.example.ui.components.UnitBadge
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.UnitBothSoft

enum class CalendarViewMode(val label: String) {
    BY_CLASS("Per Kelas"),
    BY_TEACHER("Per Guru"),
    BY_ROOM("Per Ruangan"),
    ALL_SCHOOL("Seluruh Sekolah"),
    COMBINED("Gabungan SMP & SMA")
}

@Composable
fun CalendarScreen(
    workspace: Workspace,
    teachers: List<Teacher>,
    classes: List<SchoolClass>,
    subjects: List<Subject>,
    rooms: List<Room>,
    timeSlots: List<TimeSlot>,
    schedules: List<ScheduleEntry>,
    conflicts: List<ScheduleConflict>,
    canEdit: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    forcedUnitFilter: SchoolUnit? = null,
    initialViewMode: CalendarViewMode = CalendarViewMode.BY_CLASS,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onCheckConflicts: (ScheduleEntry) -> List<ScheduleConflict>,
    onSaveEntry: (ScheduleEntry) -> Unit,
    onDeleteEntry: (ScheduleEntry) -> Unit,
    onMoveOrSwap: (ScheduleEntry, String, Int, String, ScheduleEntry?) -> Unit,
    onOpenImport: () -> Unit
) {
    val teacherMap = remember(teachers) { teachers.associateBy { it.id } }
    val classMap = remember(classes) { classes.associateBy { it.id } }
    val subjectMap = remember(subjects) { subjects.associateBy { it.id } }
    val roomMap = remember(rooms) { rooms.associateBy { it.id } }

    var viewMode by remember(initialViewMode) { mutableStateOf(initialViewMode) }
    var unitFilter by remember(forcedUnitFilter) { mutableStateOf(forcedUnitFilter ?: SchoolUnit.BOTH) }
    var selectedClassId by remember(classes) { mutableStateOf(classes.firstOrNull()?.id.orEmpty()) }
    var selectedTeacherId by remember(teachers) { mutableStateOf(teachers.firstOrNull()?.id.orEmpty()) }
    var selectedRoomId by remember(rooms) { mutableStateOf(rooms.firstOrNull()?.id.orEmpty()) }

    // Move/Swap interactive drag-mode state
    var movingEntry by remember { mutableStateOf<ScheduleEntry?>(null) }
    // Editor dialog state
    var editorDraft by remember { mutableStateOf<ScheduleEntry?>(null) }

    val days = workspace.effectiveDays.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS }
    val dailySlots = remember(timeSlots) {
        timeSlots
            .filter { it.dayOfWeek == "ALL" || it.dayOfWeek.equals(days.firstOrNull() ?: "Senin", true) }
            .sortedWith(compareBy({ it.startTime }, { it.periodNumber }))
            .distinctBy { "${it.startTime}_${it.slotType}_${it.periodNumber}" }
            .ifEmpty {
                DefaultSchoolConfig.DEFAULT_DAILY_SLOTS.mapIndexed { i, t ->
                    TimeSlot(
                        id = "def_$i", periodNumber = t.periodNumber.toLong(),
                        label = t.label, startTime = t.startTime, endTime = t.endTime,
                        slotType = t.slotType.name, active = true
                    )
                }
            }
    }

    val filteredClasses = classes.filter { unitFilter == SchoolUnit.BOTH || it.unit == unitFilter.name }
    if (viewMode == CalendarViewMode.BY_CLASS && filteredClasses.isNotEmpty() && filteredClasses.none { it.id == selectedClassId }) {
        selectedClassId = filteredClasses.first().id
    }

    val visibleSchedules = remember(schedules, viewMode, unitFilter, selectedClassId, selectedTeacherId, selectedRoomId) {
        schedules.filter { entry ->
            val unitOk = unitFilter == SchoolUnit.BOTH || entry.unit == unitFilter.name
            val scopeOk = when (viewMode) {
                CalendarViewMode.BY_CLASS -> selectedClassId.isBlank() || entry.classId == selectedClassId
                CalendarViewMode.BY_TEACHER -> selectedTeacherId.isBlank() || entry.teacherId == selectedTeacherId
                CalendarViewMode.BY_ROOM -> selectedRoomId.isBlank() || entry.roomId == selectedRoomId
                CalendarViewMode.ALL_SCHOOL, CalendarViewMode.COMBINED -> true
            }
            unitOk && scopeOk
        }
    }

    val conflictScheduleIds = remember(conflicts) { conflicts.flatMap { it.scheduleIds }.toSet() }

    Column(modifier = Modifier.fillMaxSize()) {
        // Toolbar: View Mode + Undo/Redo + Move hint
        Surface(
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(CalendarViewMode.entries) { mode ->
                            FilterChip(
                                selected = viewMode == mode,
                                onClick = { viewMode = mode },
                                label = { Text(mode.label, maxLines = 1) }
                            )
                        }
                    }
                    if (canEdit) {
                        Row {
                            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.testTag("calendar_undo_btn")) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                            }
                            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.testTag("calendar_redo_btn")) {
                                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                            }
                        }
                    }
                }

                // Unit Filter + Entity picker chips
                if (forcedUnitFilter == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SchoolUnit.BOTH to "Gabungan", SchoolUnit.SMP to "SMP", SchoolUnit.SMA to "SMA").forEach { (u, lbl) ->
                            FilterChip(
                                selected = unitFilter == u,
                                onClick = { unitFilter = u },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }

                when (viewMode) {
                    CalendarViewMode.BY_CLASS -> if (filteredClasses.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredClasses) { c ->
                                FilterChip(
                                    selected = selectedClassId == c.id,
                                    onClick = { selectedClassId = c.id },
                                    label = { Text("${c.name} (${c.unit})") }
                                )
                            }
                        }
                    }
                    CalendarViewMode.BY_TEACHER -> if (teachers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(teachers) { t ->
                                FilterChip(
                                    selected = selectedTeacherId == t.id,
                                    onClick = { selectedTeacherId = t.id },
                                    label = { Text("${t.code} • ${t.name.substringBefore(",")}") }
                                )
                            }
                        }
                    }
                    CalendarViewMode.BY_ROOM -> if (rooms.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(rooms) { r ->
                                FilterChip(
                                    selected = selectedRoomId == r.id,
                                    onClick = { selectedRoomId = r.id },
                                    label = { Text(r.name) }
                                )
                            }
                        }
                    }
                    else -> {}
                }

                // Interactive Move/Swap Banner
                if (movingEntry != null) {
                    val m = movingEntry!!
                    Surface(
                        color = ChampagneGold.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ChampagneGold)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = DeepNavy, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Mode Pindah: ${subjectMap[m.subjectId]?.code ?: "-"} → ketuk sel tujuan untuk pindah/tukar",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DeepNavy,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            TextButton(onClick = { movingEntry = null }) {
                                Text("Batal")
                            }
                        }
                    }
                }
            }
        }

        if (classes.isEmpty() && teachers.isEmpty() && schedules.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyDataState(
                    title = "Kalender Jadwal Masih Kosong",
                    message = "Impor file Excel 2026/2027 atau tambahkan data guru, kelas, dan mata pelajaran untuk menyusun jadwal mingguan.",
                    actionLabel = "Import Excel",
                    onAction = onOpenImport
                )
            }
        } else {
            // Horizontally scrollable weekly timetable matrix
            val hScroll = rememberScrollState()
            val dayColWidth = 128.dp
            val timeColWidth = 84.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header row
                item {
                    Row(modifier = Modifier.horizontalScroll(hScroll)) {
                        Box(
                            modifier = Modifier
                                .width(timeColWidth)
                                .height(42.dp)
                                .clip(RoundedCornerShape(topStart = 10.dp))
                                .background(DeepNavy),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("WAKTU", style = MaterialTheme.typography.labelSmall, color = ChampagneGold, fontWeight = FontWeight.Bold)
                        }
                        days.forEachIndexed { idx, day ->
                            Box(
                                modifier = Modifier
                                    .width(dayColWidth)
                                    .height(42.dp)
                                    .background(if (idx % 2 == 0) RoyalBlue else DeepNavy)
                                    .border(0.5.dp, Color.White.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(day.uppercase(), style = MaterialTheme.typography.labelLarge, color = Color.White)
                            }
                        }
                    }
                }

                // Time slot rows
                items(dailySlots) { slot ->
                    val type = SlotType.fromRaw(slot.slotType)
                    Row(
                        modifier = Modifier.horizontalScroll(hScroll),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Time column
                        Surface(
                            modifier = Modifier
                                .width(timeColWidth)
                                .height(if (type.blocksLesson) 42.dp else 78.dp),
                            color = if (type.blocksLesson) UnitBothSoft else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = if (type.blocksLesson) type.label.take(9) else "Jam ${slot.periodNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (type.blocksLesson) DeepNavy else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${slot.startTime}\n${slot.endTime}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (type.blocksLesson) {
                            // Full-width break/prayer/ceremony strip
                            Surface(
                                modifier = Modifier
                                    .width(dayColWidth * days.size)
                                    .height(42.dp),
                                color = UnitBothSoft,
                                border = BorderStroke(0.5.dp, ChampagneGold.copy(alpha = 0.45f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${slot.label}  (${slot.startTime} - ${slot.endTime})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = DeepNavy
                                    )
                                }
                            }
                        } else {
                            val pNum = slot.periodNumber.toInt()
                            days.forEach { day ->
                                val cellEntries = visibleSchedules.filter { e ->
                                    e.dayOfWeek.equals(day, true) &&
                                        pNum in e.periodNumber.toInt() until (e.periodNumber.toInt() + e.durationPeriods.toInt().coerceAtLeast(1))
                                }
                                val primary = cellEntries.firstOrNull()
                                val hasConflict = cellEntries.any { it.id in conflictScheduleIds }

                                Surface(
                                    modifier = Modifier
                                        .width(dayColWidth)
                                        .height(78.dp)
                                        .clickable(enabled = canEdit || primary != null) {
                                            val moveSrc = movingEntry
                                            if (moveSrc != null && canEdit) {
                                                val targetCls = if (viewMode == CalendarViewMode.BY_CLASS && selectedClassId.isNotBlank()) selectedClassId else moveSrc.classId
                                                onMoveOrSwap(moveSrc, day, pNum, targetCls, primary)
                                                movingEntry = null
                                            } else if (primary != null) {
                                                editorDraft = primary
                                            } else if (canEdit) {
                                                val cls = classMap[selectedClassId] ?: filteredClasses.firstOrNull()
                                                editorDraft = ScheduleEntry(
                                                    academicYear = workspace.academicYear,
                                                    semester = workspace.activeSemester,
                                                    unit = cls?.unit ?: SchoolUnit.SMP.name,
                                                    dayOfWeek = day,
                                                    periodNumber = pNum.toLong(),
                                                    durationPeriods = 1L,
                                                    classId = cls?.id.orEmpty(),
                                                    teacherId = teachers.firstOrNull()?.id.orEmpty(),
                                                    subjectId = subjects.firstOrNull()?.id.orEmpty(),
                                                    roomId = cls?.defaultRoomId.orEmpty(),
                                                    status = ScheduleStatus.ACTIVE.name
                                                )
                                            }
                                        },
                                    color = if (primary == null) {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)
                                    } else {
                                        parseColorSafe(subjectMap[primary.subjectId]?.colorHex, RoyalBlue).copy(alpha = 0.14f)
                                    },
                                    border = BorderStroke(
                                        width = if (hasConflict || movingEntry?.id == primary?.id) 2.dp else 0.5.dp,
                                        color = when {
                                            hasConflict -> DangerRed
                                            movingEntry?.id == primary?.id -> ChampagneGold
                                            else -> MaterialTheme.colorScheme.outline
                                        }
                                    )
                                ) {
                                    if (primary == null) {
                                        Box(contentAlignment = Alignment.Center) {
                                            if (canEdit) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = "Tambah jadwal",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        val subj = subjectMap[primary.subjectId]
                                        val tch = teacherMap[primary.teacherId]
                                        val cls = classMap[primary.classId]
                                        val rm = roomMap[primary.roomId]
                                        val barColor = parseColorSafe(subj?.colorHex, RoyalBlue)
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            Box(
                                                modifier = Modifier
                                                    .width(4.dp)
                                                    .fillMaxSize()
                                                    .background(barColor)
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(6.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = subj?.code?.ifBlank { subj.name } ?: "-",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (hasConflict) {
                                                        Icon(Icons.Outlined.WarningAmber, contentDescription = "Konflik", tint = DangerRed, modifier = Modifier.size(13.dp))
                                                    } else if (primary.locked) {
                                                        Icon(Icons.Outlined.Lock, contentDescription = "Terkunci", tint = ChampagneGold, modifier = Modifier.size(12.dp))
                                                    }
                                                }
                                                Text(
                                                    text = when (viewMode) {
                                                        CalendarViewMode.BY_TEACHER -> cls?.name ?: "-"
                                                        CalendarViewMode.BY_ROOM -> "${cls?.name ?: "-"} • ${tch?.code ?: "-"}"
                                                        else -> "${tch?.code ?: "-"} • ${cls?.name ?: "-"}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = rm?.name?.take(10) ?: if (cellEntries.size > 1) "+${cellEntries.size - 1} lain" else primary.unit,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = barColor,
                                                        maxLines = 1
                                                    )
                                                    if (cellEntries.size > 1) {
                                                        Surface(color = DangerRed, shape = RoundedCornerShape(4.dp)) {
                                                            Text("${cellEntries.size}", style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 4.dp))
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
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    // Schedule Entry Editor Dialog with Real-Time Conflict Checking
    editorDraft?.let { initial ->
        ScheduleEditorDialog(
            initial = initial,
            days = days,
            teachers = teachers,
            classes = classes,
            subjects = subjects,
            rooms = rooms,
            canEdit = canEdit,
            onCheckConflicts = onCheckConflicts,
            onStartMove = {
                movingEntry = initial
                editorDraft = null
            },
            onSave = {
                onSaveEntry(it)
                editorDraft = null
            },
            onDelete = {
                onDeleteEntry(it)
                editorDraft = null
            },
            onDismiss = { editorDraft = null }
        )
    }
}

@Composable
private fun ScheduleEditorDialog(
    initial: ScheduleEntry,
    days: List<String>,
    teachers: List<Teacher>,
    classes: List<SchoolClass>,
    subjects: List<Subject>,
    rooms: List<Room>,
    canEdit: Boolean,
    onCheckConflicts: (ScheduleEntry) -> List<ScheduleConflict>,
    onStartMove: () -> Unit,
    onSave: (ScheduleEntry) -> Unit,
    onDelete: (ScheduleEntry) -> Unit,
    onDismiss: () -> Unit
) {
    var day by remember { mutableStateOf(initial.dayOfWeek) }
    var period by remember { mutableIntStateOf(initial.periodNumber.toInt().coerceAtLeast(1)) }
    var duration by remember { mutableIntStateOf(initial.durationPeriods.toInt().coerceIn(1, 4)) }
    var classId by remember { mutableStateOf(initial.classId) }
    var subjectId by remember { mutableStateOf(initial.subjectId) }
    var teacherId by remember { mutableStateOf(initial.teacherId) }
    var roomId by remember { mutableStateOf(initial.roomId) }
    var locked by remember { mutableStateOf(initial.locked) }
    var notes by remember { mutableStateOf(initial.notes) }

    val selectedClass = classes.firstOrNull { it.id == classId }
    val draft = initial.copy(
        dayOfWeek = day,
        periodNumber = period.toLong(),
        durationPeriods = duration.toLong(),
        classId = classId,
        subjectId = subjectId,
        teacherId = teacherId,
        roomId = roomId,
        unit = selectedClass?.unit ?: initial.unit,
        locked = locked,
        notes = notes
    )
    val liveConflicts = remember(draft) { onCheckConflicts(draft) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (initial.id.isBlank()) "Tambah Jadwal" else "Edit Jadwal")
                UnitBadge(draft.unit)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConflictAlertBanner(liveConflicts)

                Text("Hari", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(days) { d ->
                        FilterChip(selected = day == d, onClick = { day = d }, label = { Text(d) }, enabled = canEdit)
                    }
                }

                Text("Jam Ke- / Durasi", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LazyRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items((1..10).toList()) { p ->
                            FilterChip(selected = period == p, onClick = { period = p }, label = { Text("$p") }, enabled = canEdit)
                        }
                    }
                    OutlinedButton(onClick = { if (canEdit) duration = if (duration >= 4) 1 else duration + 1 }) {
                        Text("${duration} JP")
                    }
                }

                Text("Kelas", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(classes) { c ->
                        FilterChip(selected = classId == c.id, onClick = { classId = c.id }, label = { Text(c.name) }, enabled = canEdit)
                    }
                }

                Text("Mata Pelajaran", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(subjects) { s ->
                        FilterChip(selected = subjectId == s.id, onClick = { subjectId = s.id }, label = { Text(s.code) }, enabled = canEdit)
                    }
                }

                Text("Guru Pengampu", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(teachers) { t ->
                        FilterChip(selected = teacherId == t.id, onClick = { teacherId = t.id }, label = { Text(t.code) }, enabled = canEdit)
                    }
                }

                Text("Ruangan", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = roomId.isBlank(), onClick = { roomId = "" }, label = { Text("Default") }, enabled = canEdit)
                    }
                    items(rooms) { r ->
                        FilterChip(selected = roomId == r.id, onClick = { roomId = r.id }, label = { Text(r.name) }, enabled = canEdit)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(if (locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("Kunci saat Generate Otomatis", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = locked, onCheckedChange = { locked = it }, enabled = canEdit)
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan (opsional)") },
                    enabled = canEdit,
                    modifier = Modifier.fillMaxWidth()
                )

                if (canEdit && initial.id.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onStartMove, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pindah/Tukar")
                        }
                        OutlinedButton(
                            onClick = { onDelete(initial) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canEdit) {
                Button(
                    onClick = { onSave(draft) },
                    enabled = classId.isNotBlank() && subjectId.isNotBlank() && teacherId.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (liveConflicts.isNotEmpty()) DangerRed else DeepNavy,
                        contentColor = Color.White
                    )
                ) {
                    Text(if (liveConflicts.isNotEmpty()) "Simpan (Ada Konflik)" else "Simpan")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
