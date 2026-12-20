package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuditLog
import com.example.data.DefaultSchoolConfig
import com.example.data.Room
import com.example.data.ScheduleConflict
import com.example.data.ScheduleEditAction
import com.example.data.ScheduleEntry
import com.example.data.ScheduleVersion
import com.example.data.SchoolClass
import com.example.data.SchoolDashboardMetrics
import com.example.data.SchoolRepository
import com.example.data.SchoolUnit
import com.example.data.Semester
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeachingAllocation
import com.example.data.TimeSlot
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.data.WorkspaceMember
import com.example.engine.ConflictEngine
import com.example.engine.ExcelImportEngine
import com.example.engine.ExcelImportPreview
import com.example.engine.GenerationResult
import com.example.engine.SchedulingEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BootstrapState {
    data object Loading : BootstrapState
    data object Ready : BootstrapState
    data class Error(val message: String) : BootstrapState
}

private data class ScheduleContext(
    val schedules: List<ScheduleEntry>,
    val teachers: List<Teacher>,
    val classes: List<SchoolClass>,
    val subjects: List<Subject>,
    val rooms: List<Room>
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SchoolViewModel(
    private val repository: SchoolRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _bootstrap = MutableStateFlow<BootstrapState>(BootstrapState.Loading)
    val bootstrap: StateFlow<BootstrapState> = _bootstrap.asStateFlow()

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile.asStateFlow()

    private val _workspaceId = MutableStateFlow("")
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Schedule editor undo / redo stacks
    private val _undoStack = MutableStateFlow<List<ScheduleEditAction>>(emptyList())
    val canUndo: StateFlow<Boolean> = _undoStack.combine(flowOf(Unit)) { list, _ -> list.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _redoStack = MutableStateFlow<List<ScheduleEditAction>>(emptyList())
    val canRedo: StateFlow<Boolean> = _redoStack.combine(flowOf(Unit)) { list, _ -> list.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Excel import preview state
    private val _excelPreview = MutableStateFlow<ExcelImportPreview?>(null)
    val excelPreview: StateFlow<ExcelImportPreview?> = _excelPreview.asStateFlow()

    // Auto scheduler result preview
    private val _generationResult = MutableStateFlow<GenerationResult?>(null)
    val generationResult: StateFlow<GenerationResult?> = _generationResult.asStateFlow()

    // Jump target from Conflict screen to Calendar
    private val _calendarJumpTarget = MutableStateFlow<Pair<String, Int>?>(null)
    val calendarJumpTarget: StateFlow<Pair<String, Int>?> = _calendarJumpTarget.asStateFlow()

    init {
        initializeSession()
    }

    fun initializeSession() {
        viewModelScope.launch {
            _bootstrap.value = BootstrapState.Loading
            repository.ensureUserAndWorkspace()
                .onSuccess { (prof, ws) ->
                    _profile.value = prof
                    _workspaceId.value = ws.id
                    _bootstrap.value = BootstrapState.Ready
                }
                .onFailure { err ->
                    _bootstrap.value = BootstrapState.Error(
                        err.localizedMessage ?: "Gagal memuat ruang kerja sekolah."
                    )
                }
        }
    }

    private fun <T> safeWorkspaceList(
        fallback: T,
        streamBuilder: (String) -> Flow<T>
    ): StateFlow<T> = _workspaceId
        .flatMapLatest { wsId ->
            if (wsId.isBlank()) flowOf(fallback)
            else streamBuilder(wsId).catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                Log.w("SchoolVM", "Stream error", fsErr ?: error)
                _feedbackMessage.value = (fsErr ?: error).localizedMessage ?: "Gagal memuat data Firestore."
                emit(fallback)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), fallback)

    val workspace: StateFlow<Workspace> = safeWorkspaceList(
        Workspace(id = "", ownerId = currentUserId, memberUids = listOf(currentUserId))
    ) { wsId ->
        repository.observeWorkspace(wsId).combine(flowOf(wsId)) { ws, id ->
            ws ?: Workspace(id = id, ownerId = currentUserId, memberUids = listOf(currentUserId))
        }
    }

    val members: StateFlow<List<WorkspaceMember>> = safeWorkspaceList(emptyList()) { repository.observeMembers(it) }
    val teachers: StateFlow<List<Teacher>> = safeWorkspaceList(emptyList()) { repository.observeTeachers(it) }
    val classes: StateFlow<List<SchoolClass>> = safeWorkspaceList(emptyList()) { repository.observeClasses(it) }
    val subjects: StateFlow<List<Subject>> = safeWorkspaceList(emptyList()) { repository.observeSubjects(it) }
    val rooms: StateFlow<List<Room>> = safeWorkspaceList(emptyList()) { repository.observeRooms(it) }
    val timeSlots: StateFlow<List<TimeSlot>> = safeWorkspaceList(emptyList()) { repository.observeTimeSlots(it) }
    val allocations: StateFlow<List<TeachingAllocation>> = safeWorkspaceList(emptyList()) { repository.observeAllocations(it) }
    val schedules: StateFlow<List<ScheduleEntry>> = safeWorkspaceList(emptyList()) { repository.observeSchedules(it) }
    val versions: StateFlow<List<ScheduleVersion>> = safeWorkspaceList(emptyList()) { repository.observeVersions(it) }
    val auditLogs: StateFlow<List<AuditLog>> = safeWorkspaceList(emptyList()) { repository.observeAuditLogs(it) }

    val currentRole: StateFlow<UserRole> = combine(profile, members) { prof, memberList ->
        val mine = memberList.firstOrNull { it.memberUid == currentUserId }
        when {
            mine != null -> UserRole.fromRaw(mine.role)
            prof?.systemRole == UserRole.ADMIN_UTAMA.name -> UserRole.ADMIN_UTAMA
            else -> UserRole.ADMIN_UTAMA // Owner of personal workspace has full control
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserRole.ADMIN_UTAMA)

    private val scheduleContextFlow = combine(schedules, teachers, classes, subjects, rooms) { sc, t, c, s, r ->
        ScheduleContext(sc, t, c, s, r)
    }

    val conflicts: StateFlow<List<ScheduleConflict>> = combine(
        scheduleContextFlow,
        timeSlots,
        workspace
    ) { ctx, ts, ws ->
        ConflictEngine.validateAll(
            ctx.schedules, ctx.teachers, ctx.classes, ctx.subjects, ctx.rooms, ts,
            defaultMaxTeacherHoursPerDay = ws.maxTeacherHoursPerDay.toInt()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val metrics: StateFlow<SchoolDashboardMetrics> = combine(
        scheduleContextFlow,
        timeSlots,
        allocations,
        conflicts,
        workspace
    ) { ctx, ts, allocs, cf, ws ->
        ConflictEngine.computeMetrics(
            ctx.teachers, ctx.classes, ctx.subjects, ctx.rooms, ts, allocs, ctx.schedules, cf,
            ws.effectiveDays.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SchoolDashboardMetrics())

    private fun actorName(): String = _profile.value?.displayName?.ifBlank { "Admin Utama" } ?: "Admin Utama"
    private fun actorRole(): String = currentRole.value.name

    fun clearFeedback() { _feedbackMessage.value = null }
    fun postFeedback(msg: String) { _feedbackMessage.value = msg }

    fun setCalendarJumpTarget(day: String, period: Int) {
        _calendarJumpTarget.value = day to period
    }

    fun consumeCalendarJumpTarget() {
        _calendarJumpTarget.value = null
    }

    // ---- Master CRUD ----

    fun saveWorkspace(updated: Workspace) {
        if (updated.id.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateWorkspace(updated, actorName(), actorRole())
                .onSuccess { _feedbackMessage.value = "Pengaturan sekolah berhasil disimpan." }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Gagal menyimpan pengaturan." }
            _isBusy.value = false
        }
    }

    fun saveTeacher(item: Teacher) = launchMutation("Data guru disimpan.") {
        repository.saveTeacher(workspace.value, item, actorName(), actorRole()).map { Unit }
    }

    fun deleteTeacher(item: Teacher) = launchMutation("Guru ${item.name} dihapus.") {
        repository.deleteDocument(workspace.value, "teachers", item.id, "guru ${item.name}", actorName(), actorRole())
    }

    fun saveClass(item: SchoolClass) = launchMutation("Data kelas disimpan.") {
        repository.saveClass(workspace.value, item, actorName(), actorRole()).map { Unit }
    }

    fun deleteClass(item: SchoolClass) = launchMutation("Kelas ${item.name} dihapus.") {
        repository.deleteDocument(workspace.value, "schoolClasses", item.id, "kelas ${item.name}", actorName(), actorRole())
    }

    fun saveSubject(item: Subject) = launchMutation("Mata pelajaran disimpan.") {
        repository.saveSubject(workspace.value, item, actorName(), actorRole()).map { Unit }
    }

    fun deleteSubject(item: Subject) = launchMutation("Mapel ${item.name} dihapus.") {
        repository.deleteDocument(workspace.value, "subjects", item.id, "mapel ${item.name}", actorName(), actorRole())
    }

    fun saveRoom(item: Room) = launchMutation("Data ruangan disimpan.") {
        repository.saveRoom(workspace.value, item, actorName(), actorRole()).map { Unit }
    }

    fun deleteRoom(item: Room) = launchMutation("Ruangan ${item.name} dihapus.") {
        repository.deleteDocument(workspace.value, "rooms", item.id, "ruangan ${item.name}", actorName(), actorRole())
    }

    fun saveTimeSlot(item: TimeSlot) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveTimeSlot(workspace.value, item, actorName(), actorRole())
                .onSuccess {
                    val afterConflicts = ConflictEngine.validateAll(
                        schedules.value, teachers.value, classes.value, subjects.value, rooms.value,
                        timeSlots.value.filter { it.id != item.id } + item,
                        workspace.value.maxTeacherHoursPerDay.toInt()
                    ).size
                    _feedbackMessage.value = if (afterConflicts > 0) {
                        "Jam KBM disimpan. Peringatan: terdeteksi $afterConflicts konflik jadwal."
                    } else {
                        "Jam KBM berhasil disimpan."
                    }
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Gagal menyimpan jam KBM." }
            _isBusy.value = false
        }
    }

    fun deleteTimeSlot(item: TimeSlot) = launchMutation("Slot ${item.label} dihapus.") {
        repository.deleteDocument(workspace.value, "timeSlots", item.id, "slot ${item.label}", actorName(), actorRole())
    }

    fun resetTimeSlotsDefault() = launchMutation("Jam KBM dikembalikan ke pola default.") {
        repository.resetTimeSlotsToDefault(workspace.value, timeSlots.value, actorName(), actorRole())
    }

    fun saveAllocation(item: TeachingAllocation) = launchMutation("Alokasi jam mengajar disimpan.") {
        repository.saveAllocation(workspace.value, item, actorName(), actorRole()).map { Unit }
    }

    fun deleteAllocation(item: TeachingAllocation) = launchMutation("Alokasi dihapus.") {
        repository.deleteDocument(workspace.value, "allocations", item.id, "alokasi mengajar", actorName(), actorRole())
    }

    fun saveMember(item: WorkspaceMember) = launchMutation("Hak akses pengguna diperbarui.") {
        repository.saveMember(workspace.value, item, actorName(), actorRole()).map { Unit }
    }

    fun deleteMember(item: WorkspaceMember) = launchMutation("Pengguna dihapus dari ruang kerja.") {
        repository.deleteDocument(workspace.value, "members", item.id, "pengguna ${item.displayName}", actorName(), actorRole())
    }

    // ---- Schedule Editor + Real-time Validation + Undo/Redo ----

    fun checkCandidateConflicts(candidate: ScheduleEntry): List<ScheduleConflict> {
        return ConflictEngine.validateCandidate(
            candidate = candidate,
            allExisting = schedules.value,
            teachers = teachers.value,
            classes = classes.value,
            subjects = subjects.value,
            rooms = rooms.value,
            timeSlots = timeSlots.value,
            defaultMaxTeacherHoursPerDay = workspace.value.maxTeacherHoursPerDay.toInt()
        )
    }

    fun saveScheduleEntry(entry: ScheduleEntry, bypassUndo: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            val prev = schedules.value.firstOrNull { it.id == entry.id }
            repository.saveScheduleEntry(workspace.value, entry, actorName(), actorRole())
                .onSuccess { newId ->
                    if (!bypassUndo) {
                        val savedCopy = entry.copy(id = entry.id.ifBlank { newId })
                        val action = ScheduleEditAction(
                            description = if (prev == null) "Tambah jadwal" else "Ubah jadwal",
                            previousEntries = listOfNotNull(prev),
                            nextEntries = listOf(savedCopy)
                        )
                        _undoStack.value = (_undoStack.value + action).takeLast(20)
                        _redoStack.value = emptyList()
                    }
                    _feedbackMessage.value = "Jadwal berhasil disimpan."
                }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Gagal menyimpan jadwal." }
            _isBusy.value = false
        }
    }

    fun deleteScheduleEntry(entry: ScheduleEntry) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteDocument(
                workspace.value, "schedules", entry.id,
                "jadwal ${entry.dayOfWeek} jam ${entry.periodNumber}", actorName(), actorRole()
            ).onSuccess {
                _undoStack.value = (_undoStack.value + ScheduleEditAction(
                    description = "Hapus jadwal",
                    previousEntries = listOf(entry),
                    nextEntries = emptyList()
                )).takeLast(20)
                _redoStack.value = emptyList()
                _feedbackMessage.value = "Entri jadwal dihapus."
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Gagal menghapus jadwal."
            }
            _isBusy.value = false
        }
    }

    fun moveOrSwapSchedule(
        moving: ScheduleEntry,
        targetDay: String,
        targetPeriod: Int,
        targetClassId: String = moving.classId,
        occupant: ScheduleEntry? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val movedEntry = moving.copy(
                dayOfWeek = targetDay,
                periodNumber = targetPeriod.toLong(),
                classId = targetClassId
            )
            val prevList = listOfNotNull(moving, occupant)
            val nextList = mutableListOf(movedEntry)

            val res1 = repository.saveScheduleEntry(workspace.value, movedEntry, actorName(), actorRole())
            var res2: Result<String> = Result.success("")
            if (occupant != null && occupant.id != moving.id) {
                val swapped = occupant.copy(
                    dayOfWeek = moving.dayOfWeek,
                    periodNumber = moving.periodNumber,
                    classId = moving.classId
                )
                nextList.add(swapped)
                res2 = repository.saveScheduleEntry(workspace.value, swapped, actorName(), actorRole())
            }
            if (res1.isSuccess && res2.isSuccess) {
                _undoStack.value = (_undoStack.value + ScheduleEditAction(
                    description = if (occupant != null) "Tukar jadwal" else "Pindah jadwal",
                    previousEntries = prevList,
                    nextEntries = nextList
                )).takeLast(20)
                _redoStack.value = emptyList()
                _feedbackMessage.value = if (occupant != null) "Jadwal berhasil ditukar." else "Jadwal dipindahkan ke $targetDay jam ke-$targetPeriod."
            } else {
                _feedbackMessage.value = "Sebagian pemindahan gagal disimpan."
            }
            _isBusy.value = false
        }
    }

    fun undoScheduleEdit() {
        val stack = _undoStack.value
        if (stack.isEmpty()) return
        val last = stack.last()
        viewModelScope.launch {
            _isBusy.value = true
            if (last.previousEntries.isEmpty()) {
                last.nextEntries.forEach { e ->
                    if (e.id.isNotBlank()) repository.deleteDocument(workspace.value, "schedules", e.id, "undo tambah", actorName(), actorRole())
                }
            } else {
                last.previousEntries.forEach { prev ->
                    repository.saveScheduleEntry(workspace.value, prev, actorName(), actorRole())
                }
            }
            _undoStack.value = stack.dropLast(1)
            _redoStack.value = (_redoStack.value + last).takeLast(20)
            _feedbackMessage.value = "Undo: ${last.description}"
            _isBusy.value = false
        }
    }

    fun redoScheduleEdit() {
        val stack = _redoStack.value
        if (stack.isEmpty()) return
        val last = stack.last()
        viewModelScope.launch {
            _isBusy.value = true
            if (last.nextEntries.isEmpty()) {
                last.previousEntries.forEach { e ->
                    if (e.id.isNotBlank()) repository.deleteDocument(workspace.value, "schedules", e.id, "redo hapus", actorName(), actorRole())
                }
            } else {
                last.nextEntries.forEach { nxt ->
                    repository.saveScheduleEntry(workspace.value, nxt, actorName(), actorRole())
                }
            }
            _redoStack.value = stack.dropLast(1)
            _undoStack.value = (_undoStack.value + last).takeLast(20)
            _feedbackMessage.value = "Redo: ${last.description}"
            _isBusy.value = false
        }
    }

    // ---- Smart Auto Scheduler ----

    fun runAutoGenerator(unitFilter: SchoolUnit, keepLocked: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val ws = workspace.value
            val result = SchedulingEngine.generate(
                unitFilter = unitFilter,
                keepLocked = keepLocked,
                effectiveDays = ws.effectiveDays.ifEmpty { DefaultSchoolConfig.EFFECTIVE_DAYS },
                academicYear = ws.academicYear,
                semester = Semester.fromRaw(ws.activeSemester),
                teachers = teachers.value,
                classes = classes.value,
                subjects = subjects.value,
                rooms = rooms.value,
                timeSlots = timeSlots.value,
                allocations = allocations.value,
                existingSchedules = schedules.value,
                defaultMaxTeacherHoursPerDay = ws.maxTeacherHoursPerDay.toInt()
            )
            _generationResult.value = result
            _feedbackMessage.value = "Simulasi selesai — Skor kualitas ${result.qualityScore}/100 (${result.totalPlacedHours}/${result.totalRequestedHours} JP)."
            _isBusy.value = false
        }
    }

    fun applyGeneratedSchedule(versionLabel: String) {
        val gen = _generationResult.value ?: return
        val ws = workspace.value
        viewModelScope.launch {
            _isBusy.value = true
            repository.replaceSchedulesBatch(
                ws = ws,
                existingToDelete = schedules.value,
                newEntries = gen.entries,
                versionLabel = versionLabel.ifBlank { "Otomatis ${ws.academicYear}" },
                qualityScore = gen.qualityScore,
                totalUnplaced = gen.unplaced.sumOf { it.missingHours },
                conflictCount = gen.conflicts.size,
                actorName = actorName(),
                actorRole = actorRole(),
                notes = gen.constraintSummary.joinToString(" | ")
            ).onSuccess {
                _generationResult.value = null
                _feedbackMessage.value = "Jadwal otomatis berhasil diterapkan ke database!"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage ?: "Gagal menerapkan jadwal."
            }
            _isBusy.value = false
        }
    }

    fun clearGenerationResult() {
        _generationResult.value = null
    }

    // ---- Excel Import ----

    fun loadExcelUri(context: Context, uri: Uri, fileName: String) {
        viewModelScope.launch {
            _isBusy.value = true
            ExcelImportEngine.parseWorkbook(context, uri, fileName)
                .onSuccess { preview ->
                    _excelPreview.value = preview
                    _feedbackMessage.value = "Berhasil membaca ${preview.sheets.size} sheet (${preview.schedules.size} entri jadwal, ${preview.unmappedItems.size} perlu konfirmasi)."
                }
                .onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal memproses file Excel."
                }
            _isBusy.value = false
        }
    }

    fun updateUnmappedResolution(itemId: String, resolution: String) {
        val current = _excelPreview.value ?: return
        _excelPreview.value = current.copy(
            unmappedItems = current.unmappedItems.map {
                if (it.id == itemId) it.copy(resolution = resolution) else it
            }
        )
    }

    fun clearExcelPreview() {
        _excelPreview.value = null
    }

    fun commitExcelPreview() {
        val preview = _excelPreview.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.commitExcelImportBatch(
                ws = workspace.value,
                newTeachers = preview.teachers,
                newClasses = preview.classes,
                newSubjects = preview.subjects,
                newRooms = preview.rooms,
                newAllocations = preview.allocations,
                newSchedules = preview.schedules,
                actorName = actorName(),
                actorRole = actorRole(),
                sourceFileName = preview.fileName
            ).onSuccess { msg ->
                _excelPreview.value = null
                _feedbackMessage.value = msg
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan hasil impor Excel."
            }
            _isBusy.value = false
        }
    }

    fun buildBackupJson(): String = repository.buildBackupJson(
        ws = workspace.value,
        teachers = teachers.value,
        classes = classes.value,
        subjects = subjects.value,
        rooms = rooms.value,
        timeSlots = timeSlots.value,
        allocations = allocations.value,
        schedules = schedules.value
    )

    private fun launchMutation(successMsg: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            block()
                .onSuccess { _feedbackMessage.value = successMsg }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "Terjadi kesalahan saat menyimpan." }
            _isBusy.value = false
        }
    }
}
