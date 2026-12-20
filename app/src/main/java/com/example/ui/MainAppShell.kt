package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DefaultSchoolConfig
import com.example.data.SchoolUnit
import com.example.data.Semester
import com.example.data.UserProfile
import com.example.data.UserRole
import com.example.data.signOutFromGoogle
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.MenuGroup
import com.example.ui.navigation.PrimaryBottomDestinations
import com.example.ui.screens.AllocationsScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CalendarViewMode
import com.example.ui.screens.ClassesScreen
import com.example.ui.screens.ConflictsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExcelImportScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.GeneratorScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.RoomsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.screens.TeacherPortalScreen
import com.example.ui.screens.TeachersScreen
import com.example.ui.screens.TimeSettingsScreen
import com.example.ui.screens.UsersScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.RoyalBlue
import com.example.ui.viewmodel.BootstrapState
import com.example.ui.viewmodel.SchoolViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppShell(
    viewModel: SchoolViewModel,
    darkMode: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val bootstrap by viewModel.bootstrap.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val role by viewModel.currentRole.collectAsStateWithLifecycle()
    val workspace by viewModel.workspace.collectAsStateWithLifecycle()
    val members by viewModel.members.collectAsStateWithLifecycle()
    val teachers by viewModel.teachers.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val rooms by viewModel.rooms.collectAsStateWithLifecycle()
    val timeSlots by viewModel.timeSlots.collectAsStateWithLifecycle()
    val allocations by viewModel.allocations.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val excelPreview by viewModel.excelPreview.collectAsStateWithLifecycle()
    val generationResult by viewModel.generationResult.collectAsStateWithLifecycle()
    val calendarJumpTarget by viewModel.calendarJumpTarget.collectAsStateWithLifecycle()

    var activeDestination by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var selectedTeacherForPortal by remember { mutableStateOf<String?>(null) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(calendarJumpTarget) {
        if (calendarJumpTarget != null) {
            activeDestination = AppDestination.CALENDAR
            viewModel.consumeCalendarJumpTarget()
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = !drawerState.isOpen && activeDestination != AppDestination.DASHBOARD) {
        activeDestination = AppDestination.DASHBOARD
    }

    when (val state = bootstrap) {
        BootstrapState.Loading -> {
            BootstrapLoadingView()
            return
        }
        is BootstrapState.Error -> {
            BootstrapErrorView(
                message = state.message,
                onRetry = { viewModel.initializeSession() },
                onSignOut = {
                    signOutFromGoogle(credentialManager, scope, onSignedOut)
                }
            )
            return
        }
        BootstrapState.Ready -> Unit
    }

    val linkedTeacherId = remember(members, profile) {
        val uid = profile?.userId.orEmpty()
        members.firstOrNull { it.memberUid == uid }?.linkedTeacherId
            ?.ifBlank { profile?.linkedTeacherId.orEmpty() }
            ?: profile?.linkedTeacherId.orEmpty()
    }
    val semesterLabel = remember(workspace.activeSemester) {
        Semester.fromRaw(workspace.activeSemester).label.replace("Semester ", "Sem ")
    }

    val openDestination: (AppDestination) -> Unit = { dest ->
        activeDestination = dest
        scope.launch { drawerState.close() }
    }

    val handleSignOut: () -> Unit = {
        signOutFromGoogle(credentialManager, scope, onSignedOut)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            AppDrawerSheet(
                activeDestination = activeDestination,
                profile = profile,
                role = role,
                conflictCount = conflicts.size,
                onSelect = openDestination,
                onSignOut = handleSignOut
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("open_drawer_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Menu,
                                    contentDescription = "Buka menu navigasi"
                                )
                            }
                        },
                        title = {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = activeDestination.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = workspace.academicYear.ifBlank { DefaultSchoolConfig.ACADEMIC_YEAR },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Surface(
                                        color = ChampagneGold.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = semesterLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (darkMode) ChampagneGold else DeepNavy,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { activeDestination = AppDestination.CONFLICTS },
                                modifier = Modifier.testTag("topbar_conflicts_button")
                            ) {
                                if (conflicts.isNotEmpty()) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = DangerRed,
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    text = if (conflicts.size > 99) "99+" else conflicts.size.toString()
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.WarningAmber,
                                            contentDescription = "Lihat ${conflicts.size} konflik jadwal",
                                            tint = DangerRed
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.WarningAmber,
                                        contentDescription = "Tidak ada konflik jadwal"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onToggleDarkMode(!darkMode) },
                                modifier = Modifier.testTag("toggle_theme_button")
                            ) {
                                Icon(
                                    imageVector = if (darkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    contentDescription = if (darkMode) "Ganti ke mode terang" else "Ganti ke mode gelap"
                                )
                            }
                            IconButton(
                                onClick = handleSignOut,
                                modifier = Modifier.testTag("topbar_signout_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                                    contentDescription = "Keluar akun Google"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            PrimaryBottomDestinations.forEach { dest ->
                                val selected = activeDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeDestination = dest },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.title
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.shortTitle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = if (darkMode) DeepNavy else ChampagneGold,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = if (darkMode) ChampagneGold else DeepNavy
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                )
                            }
                            NavigationBarItem(
                                selected = activeDestination !in PrimaryBottomDestinations,
                                onClick = { scope.launch { drawerState.open() } },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Menu,
                                        contentDescription = "Semua menu"
                                    )
                                },
                                label = { Text("Menu", maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = if (darkMode) DeepNavy else ChampagneGold,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = if (darkMode) ChampagneGold else DeepNavy
                                ),
                                modifier = Modifier.testTag("bottom_nav_more")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpanded) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            Spacer(Modifier.height(8.dp))
                            PrimaryBottomDestinations.forEach { dest ->
                                val selected = activeDestination == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeDestination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.shortTitle, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = if (darkMode) DeepNavy else ChampagneGold,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = if (darkMode) ChampagneGold else DeepNavy
                                    )
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            NavigationRailItem(
                                selected = activeDestination !in PrimaryBottomDestinations,
                                onClick = { scope.launch { drawerState.open() } },
                                icon = { Icon(Icons.Outlined.Menu, contentDescription = "Semua modul") },
                                label = { Text("Semua") }
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (isBusy) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(3.dp),
                                color = ChampagneGold,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (activeDestination) {
                                AppDestination.DASHBOARD -> DashboardScreen(
                                    workspace = workspace,
                                    metrics = metrics,
                                    role = role,
                                    onNavigate = { activeDestination = it }
                                )

                                AppDestination.TEACHERS -> TeachersScreen(
                                    teachers = teachers,
                                    subjects = subjects,
                                    schedules = schedules,
                                    canEdit = role.canEditMaster,
                                    onSave = viewModel::saveTeacher,
                                    onDelete = viewModel::deleteTeacher,
                                    onOpenTeacherSchedule = { teacher ->
                                        selectedTeacherForPortal = teacher.id
                                        activeDestination = AppDestination.TEACHER_SCHEDULE
                                    }
                                )

                                AppDestination.CLASSES -> ClassesScreen(
                                    classes = classes,
                                    teachers = teachers,
                                    rooms = rooms,
                                    canEdit = role.canEditMaster,
                                    onSave = viewModel::saveClass,
                                    onDelete = viewModel::deleteClass
                                )

                                AppDestination.SUBJECTS -> SubjectsScreen(
                                    subjects = subjects,
                                    canEdit = role.canEditMaster,
                                    onSave = viewModel::saveSubject,
                                    onDelete = viewModel::deleteSubject
                                )

                                AppDestination.ROOMS -> RoomsScreen(
                                    rooms = rooms,
                                    canEdit = role.canEditMaster,
                                    onSave = viewModel::saveRoom,
                                    onDelete = viewModel::deleteRoom
                                )

                                AppDestination.ALLOCATIONS -> AllocationsScreen(
                                    allocations = allocations,
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    canEdit = role.canEditMaster,
                                    onSave = viewModel::saveAllocation,
                                    onDelete = viewModel::deleteAllocation
                                )

                                AppDestination.TIME_SETTINGS -> TimeSettingsScreen(
                                    workspace = workspace,
                                    timeSlots = timeSlots,
                                    conflicts = conflicts,
                                    canEdit = role.canEditMaster,
                                    onSaveSlot = viewModel::saveTimeSlot,
                                    onDeleteSlot = viewModel::deleteTimeSlot,
                                    onResetDefault = viewModel::resetTimeSlotsDefault,
                                    onUpdateWorkspace = viewModel::saveWorkspace
                                )

                                AppDestination.EXCEL_IMPORT -> ExcelImportScreen(
                                    workspace = workspace,
                                    preview = excelPreview,
                                    isBusy = isBusy,
                                    canEdit = role.canEditSchedule,
                                    onPickExcel = { uri, name -> viewModel.loadExcelUri(context, uri, name) },
                                    onResolveUnmapped = viewModel::updateUnmappedResolution,
                                    onCommitImport = viewModel::commitExcelPreview,
                                    onClearPreview = viewModel::clearExcelPreview,
                                    onNotify = viewModel::postFeedback
                                )

                                AppDestination.GENERATOR -> GeneratorScreen(
                                    allocations = allocations,
                                    result = generationResult,
                                    isBusy = isBusy,
                                    canEdit = role.canEditSchedule,
                                    onRunGenerator = viewModel::runAutoGenerator,
                                    onApplyResult = viewModel::applyGeneratedSchedule,
                                    onClearResult = viewModel::clearGenerationResult,
                                    onOpenAllocations = { activeDestination = AppDestination.ALLOCATIONS }
                                )

                                AppDestination.CALENDAR -> CalendarScreen(
                                    workspace = workspace,
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    timeSlots = timeSlots,
                                    schedules = schedules,
                                    conflicts = conflicts,
                                    canEdit = role.canEditSchedule,
                                    canUndo = canUndo,
                                    canRedo = canRedo,
                                    forcedUnitFilter = null,
                                    initialViewMode = CalendarViewMode.BY_CLASS,
                                    onUndo = viewModel::undoScheduleEdit,
                                    onRedo = viewModel::redoScheduleEdit,
                                    onCheckConflicts = viewModel::checkCandidateConflicts,
                                    onSaveEntry = { viewModel.saveScheduleEntry(it) },
                                    onDeleteEntry = viewModel::deleteScheduleEntry,
                                    onMoveOrSwap = viewModel::moveOrSwapSchedule,
                                    onOpenImport = { activeDestination = AppDestination.EXCEL_IMPORT }
                                )

                                AppDestination.SCHEDULE_SMP -> CalendarScreen(
                                    workspace = workspace,
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    timeSlots = timeSlots,
                                    schedules = schedules,
                                    conflicts = conflicts,
                                    canEdit = role.canEditSchedule,
                                    canUndo = canUndo,
                                    canRedo = canRedo,
                                    forcedUnitFilter = SchoolUnit.SMP,
                                    initialViewMode = CalendarViewMode.BY_CLASS,
                                    onUndo = viewModel::undoScheduleEdit,
                                    onRedo = viewModel::redoScheduleEdit,
                                    onCheckConflicts = viewModel::checkCandidateConflicts,
                                    onSaveEntry = { viewModel.saveScheduleEntry(it) },
                                    onDeleteEntry = viewModel::deleteScheduleEntry,
                                    onMoveOrSwap = viewModel::moveOrSwapSchedule,
                                    onOpenImport = { activeDestination = AppDestination.EXCEL_IMPORT }
                                )

                                AppDestination.SCHEDULE_SMA -> CalendarScreen(
                                    workspace = workspace,
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    timeSlots = timeSlots,
                                    schedules = schedules,
                                    conflicts = conflicts,
                                    canEdit = role.canEditSchedule,
                                    canUndo = canUndo,
                                    canRedo = canRedo,
                                    forcedUnitFilter = SchoolUnit.SMA,
                                    initialViewMode = CalendarViewMode.BY_CLASS,
                                    onUndo = viewModel::undoScheduleEdit,
                                    onRedo = viewModel::redoScheduleEdit,
                                    onCheckConflicts = viewModel::checkCandidateConflicts,
                                    onSaveEntry = { viewModel.saveScheduleEntry(it) },
                                    onDeleteEntry = viewModel::deleteScheduleEntry,
                                    onMoveOrSwap = viewModel::moveOrSwapSchedule,
                                    onOpenImport = { activeDestination = AppDestination.EXCEL_IMPORT }
                                )

                                AppDestination.TEACHER_SCHEDULE -> TeacherPortalScreen(
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    schedules = schedules,
                                    role = role,
                                    linkedTeacherId = linkedTeacherId,
                                    initialTeacherId = selectedTeacherForPortal
                                )

                                AppDestination.ROOM_SCHEDULE -> CalendarScreen(
                                    workspace = workspace,
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    timeSlots = timeSlots,
                                    schedules = schedules,
                                    conflicts = conflicts,
                                    canEdit = role.canEditSchedule,
                                    canUndo = canUndo,
                                    canRedo = canRedo,
                                    forcedUnitFilter = null,
                                    initialViewMode = CalendarViewMode.BY_ROOM,
                                    onUndo = viewModel::undoScheduleEdit,
                                    onRedo = viewModel::redoScheduleEdit,
                                    onCheckConflicts = viewModel::checkCandidateConflicts,
                                    onSaveEntry = { viewModel.saveScheduleEntry(it) },
                                    onDeleteEntry = viewModel::deleteScheduleEntry,
                                    onMoveOrSwap = viewModel::moveOrSwapSchedule,
                                    onOpenImport = { activeDestination = AppDestination.EXCEL_IMPORT }
                                )

                                AppDestination.CONFLICTS -> ConflictsScreen(
                                    conflicts = conflicts,
                                    onJumpToCalendar = { day, period ->
                                        viewModel.setCalendarJumpTarget(day, period)
                                    }
                                )

                                AppDestination.EXPORT -> ExportScreen(
                                    workspace = workspace,
                                    teachers = teachers,
                                    classes = classes,
                                    subjects = subjects,
                                    rooms = rooms,
                                    timeSlots = timeSlots,
                                    schedules = schedules,
                                    conflicts = conflicts,
                                    onNotify = viewModel::postFeedback
                                )

                                AppDestination.HISTORY -> HistoryScreen(
                                    versions = versions,
                                    auditLogs = auditLogs
                                )

                                AppDestination.SETTINGS -> SettingsScreen(
                                    workspace = workspace,
                                    darkMode = darkMode,
                                    canEdit = role.canEditMaster,
                                    onToggleDarkMode = onToggleDarkMode,
                                    onSaveWorkspace = viewModel::saveWorkspace,
                                    onBuildBackupJson = viewModel::buildBackupJson,
                                    onNotify = viewModel::postFeedback
                                )

                                AppDestination.USERS -> UsersScreen(
                                    members = members,
                                    teachers = teachers,
                                    canManage = role.canManageUsers,
                                    onSaveMember = viewModel::saveMember,
                                    onDeleteMember = viewModel::deleteMember
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppDrawerSheet(
    activeDestination: AppDestination,
    profile: UserProfile?,
    role: UserRole,
    conflictCount: Int,
    onSelect: (AppDestination) -> Unit,
    onSignOut: () -> Unit
) {
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 310.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Branded Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepNavy)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art),
                        contentDescription = "Logo School Schedule Pro",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column {
                        Text(
                            text = "School Schedule Pro",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Al-Hidayah Mancak",
                            style = MaterialTheme.typography.bodySmall,
                            color = ChampagneGold
                        )
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val photoUrl = profile?.photoUrl.orEmpty()
                    if (photoUrl.isNotBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = "Foto profil pengguna",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(RoyalBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            val initial = profile?.displayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleSmall,
                                color = ChampagneGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank { "Pengguna" } ?: "Pengguna",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profile?.email.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB8C7E2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    color = ChampagneGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = role.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGold,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            MenuGroup.entries.forEach { group ->
                val items = AppDestination.entries.filter { it.group == group }
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                items.forEach { dest ->
                    val isSelected = dest == activeDestination
                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = dest.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = isSelected,
                        onClick = { onSelect(dest) },
                        icon = { Icon(dest.icon, contentDescription = null) },
                        badge = if (dest == AppDestination.CONFLICTS && conflictCount > 0) {
                            {
                                Badge(
                                    containerColor = DangerRed,
                                    contentColor = Color.White
                                ) {
                                    Text(if (conflictCount > 99) "99+" else conflictCount.toString())
                                }
                            }
                        } else null,
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = DeepNavy,
                            selectedIconColor = ChampagneGold,
                            selectedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 1.dp)
                            .testTag("drawer_item_${dest.route}")
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp))

            NavigationDrawerItem(
                label = { Text("Keluar Akun Google") },
                selected = false,
                onClick = onSignOut,
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = DangerRed
                    )
                },
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .testTag("drawer_signout_button")
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun BootstrapLoadingView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_art),
                contentDescription = "Logo School Schedule Pro",
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(18.dp))
            )
            CircularProgressIndicator(color = ChampagneGold)
            Text(
                text = "Menyiapkan ruang kerja sekolah…",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "SMP IT & SMA Terpadu Al-Hidayah Mancak",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BootstrapErrorView(
    message: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = DangerRed,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "Gagal Memuat Ruang Kerja",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeepNavy,
                    contentColor = ChampagneGold
                ),
                modifier = Modifier.fillMaxWidth().testTag("bootstrap_retry_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Coba Lagi")
            }
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.fillMaxWidth().testTag("bootstrap_signout_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Ganti Akun Google")
            }
        }
    }
}
