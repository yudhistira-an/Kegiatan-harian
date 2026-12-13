package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.OfficeTask
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityMediumColor
import com.example.ui.theme.SyncedEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DashboardTab {
    DASHBOARD,
    TASKS,
}

@Composable
fun MainDashboardScreen(
    viewModel: TaskViewModel,
    userDisplayName: String,
    userEmail: String,
    onSignOutClick: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val lastSyncedMillis by viewModel.lastSyncedMillis.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableStateOf(DashboardTab.DASHBOARD) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<OfficeTask?>(null) }
    var taskToDelete by remember { mutableStateOf<OfficeTask?>(null) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showSearchAndCategory by remember { mutableStateOf(false) }
    var quickTaskTitle by remember { mutableStateOf("") }

    BackHandler(enabled = selectedTab != DashboardTab.DASHBOARD) {
        selectedTab = DashboardTab.DASHBOARD
    }

    val testNotifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.sendTestNotification()
        }
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val onTestNotif = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            testNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.sendTestNotification()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == DashboardTab.DASHBOARD,
                            onClick = { selectedTab = DashboardTab.DASHBOARD },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == DashboardTab.DASHBOARD) {
                                        Icons.Rounded.Dashboard
                                    } else {
                                        Icons.Outlined.Dashboard
                                    },
                                    contentDescription = stringResource(R.string.nav_dashboard),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_dashboard)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            modifier = Modifier.testTag("nav_tab_dashboard"),
                        )
                        NavigationBarItem(
                            selected = selectedTab == DashboardTab.TASKS,
                            onClick = { selectedTab = DashboardTab.TASKS },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == DashboardTab.TASKS) {
                                        Icons.Rounded.Checklist
                                    } else {
                                        Icons.Outlined.Checklist
                                    },
                                    contentDescription = stringResource(R.string.nav_tasks),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_tasks)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            modifier = Modifier.testTag("nav_tab_tasks"),
                        )
                    }
                }
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingTask = null
                        showEditorSheet = true
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_task_fab)) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.testTag("add_task_fab"),
                )
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFFEFF6FF),
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.background,
                            )
                        )
                    )
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        NavigationRailItem(
                            selected = selectedTab == DashboardTab.DASHBOARD,
                            onClick = { selectedTab = DashboardTab.DASHBOARD },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == DashboardTab.DASHBOARD) {
                                        Icons.Rounded.Dashboard
                                    } else {
                                        Icons.Outlined.Dashboard
                                    },
                                    contentDescription = stringResource(R.string.nav_dashboard),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_dashboard)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            modifier = Modifier.testTag("nav_rail_dashboard"),
                        )
                        NavigationRailItem(
                            selected = selectedTab == DashboardTab.TASKS,
                            onClick = { selectedTab = DashboardTab.TASKS },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTab == DashboardTab.TASKS) {
                                        Icons.Rounded.Checklist
                                    } else {
                                        Icons.Outlined.Checklist
                                    },
                                    contentDescription = stringResource(R.string.nav_tasks),
                                )
                            },
                            label = { Text(stringResource(R.string.nav_tasks)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                            modifier = Modifier.testTag("nav_rail_tasks"),
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp),
                    ) {
                        when (selectedTab) {
                            DashboardTab.DASHBOARD -> {
                                DashboardOverviewScreen(
                                    uiState = uiState,
                                    isOnline = isOnline,
                                    isSyncing = isSyncing,
                                    lastSyncedMillis = lastSyncedMillis,
                                    onSyncClick = { viewModel.syncNow() },
                                    onOpenTasksTab = { category ->
                                        viewModel.setCategory(category)
                                        if (category != null) {
                                            showSearchAndCategory = true
                                        }
                                        selectedTab = DashboardTab.TASKS
                                    },
                                    onToggleTaskComplete = { task -> viewModel.toggleTaskCompleted(task) },
                                    onEditTask = { task ->
                                        editingTask = task
                                        showEditorSheet = true
                                    },
                                    onCreateNewTask = {
                                        editingTask = null
                                        showEditorSheet = true
                                    },
                                    headerContent = {
                                        DashboardHeader(
                                            title = stringResource(R.string.dashboard_overview_title),
                                            userDisplayName = userDisplayName,
                                            userEmail = userEmail,
                                            showSearchToggle = false,
                                            isSearchActive = false,
                                            onToggleSearch = {},
                                            onTestNotificationClick = onTestNotif,
                                            onSignOutClick = { showSignOutDialog = true },
                                        )
                                    },
                                )
                            }

                            DashboardTab.TASKS -> {
                                TaskListContent(
                                    uiState = uiState,
                                    isOnline = isOnline,
                                    isSyncing = isSyncing,
                                    lastSyncedMillis = lastSyncedMillis,
                                    selectedFilter = selectedFilter,
                                    selectedCategory = selectedCategory,
                                    searchQuery = searchQuery,
                                    showSearchAndCategory = showSearchAndCategory,
                                    quickTaskTitle = quickTaskTitle,
                                    onQuickTaskTitleChange = {
                                        if (it.length <= 120) quickTaskTitle = it
                                    },
                                    onQuickAddSubmit = {
                                        val clean = quickTaskTitle.trim()
                                        if (clean.isNotEmpty()) {
                                            viewModel.saveTask(
                                                editingTaskId = null,
                                                title = clean,
                                                description = "",
                                                category = selectedCategory ?: TaskCategory.LAINNYA,
                                                priority = TaskPriority.SEDANG,
                                                completed = false,
                                                reminderEnabled = false,
                                                reminderTimeMillis = null,
                                                dueDateMillis = null,
                                                onComplete = { quickTaskTitle = "" },
                                            )
                                        }
                                    },
                                    onOpenFullEditor = {
                                        editingTask = null
                                        showEditorSheet = true
                                    },
                                    onToggleSearch = { showSearchAndCategory = !showSearchAndCategory },
                                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                    onFilterSelect = { viewModel.setFilter(it) },
                                    onCategorySelect = { viewModel.setCategory(it) },
                                    onSyncClick = { viewModel.syncNow() },
                                    onToggleTaskComplete = { viewModel.toggleTaskCompleted(it) },
                                    onEditTask = {
                                        editingTask = it
                                        showEditorSheet = true
                                    },
                                    onDeleteTask = { taskToDelete = it },
                                    onTestNotificationClick = onTestNotif,
                                    onSignOutClick = { showSignOutDialog = true },
                                    userDisplayName = userDisplayName,
                                    userEmail = userEmail,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        TaskEditorSheet(
            editingTask = editingTask,
            onDismiss = { showEditorSheet = false },
            onSave = { title, description, category, priority, reminderEnabled, reminderMillis, dueMillis ->
                viewModel.saveTask(
                    editingTaskId = editingTask?.id,
                    title = title,
                    description = description,
                    category = category,
                    priority = priority,
                    completed = editingTask?.completed ?: false,
                    reminderEnabled = reminderEnabled,
                    reminderTimeMillis = reminderMillis,
                    dueDateMillis = dueMillis,
                    onComplete = { showEditorSheet = false },
                )
            },
            onDelete = if (editingTask != null) {
                { task ->
                    showEditorSheet = false
                    taskToDelete = task
                }
            } else {
                null
            },
        )
    }

    taskToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { taskToDelete = null },
            title = { Text("Hapus Tugas?") },
            text = { Text("Tugas \"${target.title}\" akan dihapus dari daftar harian Anda.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTask(target)
                        taskToDelete = null
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { taskToDelete = null }) {
                    Text("Batal")
                }
            },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Keluar Akun?") },
            text = { Text("Anda dapat masuk kembali kapan saja dengan akun Google untuk mengakses tugas Anda.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        onSignOutClick()
                    }
                ) {
                    Text("Keluar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun TaskListContent(
    uiState: TaskUiState,
    isOnline: Boolean,
    isSyncing: Boolean,
    lastSyncedMillis: Long?,
    selectedFilter: TaskFilter,
    selectedCategory: TaskCategory?,
    searchQuery: String,
    showSearchAndCategory: Boolean,
    quickTaskTitle: String,
    onQuickTaskTitleChange: (String) -> Unit,
    onQuickAddSubmit: () -> Unit,
    onOpenFullEditor: () -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelect: (TaskFilter) -> Unit,
    onCategorySelect: (TaskCategory?) -> Unit,
    onSyncClick: () -> Unit,
    onToggleTaskComplete: (OfficeTask) -> Unit,
    onEditTask: (OfficeTask) -> Unit,
    onDeleteTask: (OfficeTask) -> Unit,
    onTestNotificationClick: () -> Unit,
    onSignOutClick: () -> Unit,
    userDisplayName: String,
    userEmail: String,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = 96.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            DashboardHeader(
                title = stringResource(R.string.dashboard_title),
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                showSearchToggle = true,
                isSearchActive = showSearchAndCategory || searchQuery.isNotEmpty() || selectedCategory != null,
                onToggleSearch = onToggleSearch,
                onTestNotificationClick = onTestNotificationClick,
                onSignOutClick = onSignOutClick,
            )
        }

        item(key = "sync_and_summary") {
            val successState = uiState as? TaskUiState.Success
            BrightHeroOverviewCard(
                isOnline = isOnline,
                isSyncing = isSyncing,
                lastSyncedMillis = lastSyncedMillis,
                totalCount = successState?.totalCount ?: 0,
                completedCount = successState?.completedCount ?: 0,
                pendingSyncCount = successState?.pendingSyncCount ?: 0,
                activeReminderCount = successState?.activeReminderCount ?: 0,
                onSyncClick = onSyncClick,
            )
        }

        item(key = "quick_add") {
            QuickAddTaskBar(
                value = quickTaskTitle,
                onValueChange = onQuickTaskTitleChange,
                onSubmit = onQuickAddSubmit,
                onOpenFullEditor = onOpenFullEditor,
            )
        }

        item(key = "collapsible_search") {
            AnimatedVisibility(
                visible = showSearchAndCategory || searchQuery.isNotEmpty() || selectedCategory != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.search_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Bersihkan pencarian",
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_task_input"),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("Semua Kategori") },
                        )
                        TaskCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = {
                                    onCategorySelect(
                                        if (selectedCategory == cat) null else cat
                                    )
                                },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                }
            }
        }

        when (val state = uiState) {
            is TaskUiState.Loading -> {
                item(key = "loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            is TaskUiState.Error -> {
                item(key = "error") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Terjadi kendala sinkronisasi",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
            }

            is TaskUiState.Success -> {
                item(key = "status_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TaskFilter.entries.forEach { filter ->
                            if (filter == TaskFilter.TERTUNDA && state.pendingSyncCount == 0 && selectedFilter != TaskFilter.TERTUNDA) {
                                return@forEach
                            }
                            val count = when (filter) {
                                TaskFilter.SEMUA -> state.totalCount
                                TaskFilter.AKTIF -> state.totalCount - state.completedCount
                                TaskFilter.SELESAI -> state.completedCount
                                TaskFilter.TERTUNDA -> state.pendingSyncCount
                            }
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onFilterSelect(filter) },
                                label = { Text("${filter.label} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}"),
                            )
                        }
                    }
                }

                if (state.filteredTasks.isEmpty()) {
                    item(key = "empty_state") {
                        EmptyTasksCard(
                            isFiltered = state.totalCount > 0,
                            onAddClick = onOpenFullEditor,
                        )
                    }
                } else {
                    items(
                        items = state.filteredTasks,
                        key = { it.id },
                    ) { task ->
                        OfficeTaskCard(
                            task = task,
                            onToggleComplete = { onToggleTaskComplete(task) },
                            onEditClick = { onEditTask(task) },
                            onDeleteClick = { onDeleteTask(task) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    title: String,
    userDisplayName: String,
    userEmail: String,
    showSearchToggle: Boolean,
    isSearchActive: Boolean,
    onToggleSearch: () -> Unit,
    onTestNotificationClick: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    val todayLabel = remember {
        SimpleDateFormat("EEEE, dd MMM", Locale.forLanguageTag("id-ID")).format(Date())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            val firstName = userDisplayName.trim().substringBefore(" ").ifBlank {
                userEmail.substringBefore("@").ifBlank { "Rekan" }
            }
            Text(
                text = "Halo, $firstName • $todayLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showSearchToggle) {
                IconButton(
                    onClick = onToggleSearch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_search_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Cari dan filter",
                        tint = if (isSearchActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
            IconButton(
                onClick = onTestNotificationClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("test_notification_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = stringResource(R.string.test_notification),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = onSignOutClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = stringResource(R.string.sign_out),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BrightHeroOverviewCard(
    isOnline: Boolean,
    isSyncing: Boolean,
    lastSyncedMillis: Long?,
    totalCount: Int,
    completedCount: Int,
    pendingSyncCount: Int,
    activeReminderCount: Int,
    onSyncClick: () -> Unit,
) {
    val progress = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID")) }

    val syncBg: Color
    val syncFg: Color
    val syncIcon: androidx.compose.ui.graphics.vector.ImageVector
    val syncLabel: String

    when {
        !isOnline -> {
            syncBg = MaterialTheme.colorScheme.tertiaryContainer
            syncFg = MaterialTheme.colorScheme.onTertiaryContainer
            syncIcon = Icons.Rounded.CloudOff
            syncLabel = if (pendingSyncCount > 0) "Offline • $pendingSyncCount tertunda" else "Mode Offline"
        }
        pendingSyncCount > 0 || isSyncing -> {
            syncBg = MaterialTheme.colorScheme.tertiaryContainer
            syncFg = MaterialTheme.colorScheme.onTertiaryContainer
            syncIcon = Icons.Rounded.CloudUpload
            syncLabel = "Menyinkronkan..."
        }
        else -> {
            syncBg = MaterialTheme.colorScheme.secondaryContainer
            syncFg = MaterialTheme.colorScheme.onSecondaryContainer
            syncIcon = Icons.Rounded.CloudDone
            syncLabel = if (lastSyncedMillis != null) {
                "Tersinkron ${timeFormatter.format(Date(lastSyncedMillis))}"
            } else {
                "Online • Tersinkron"
            }
        }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "$completedCount dari $totalCount Tugas Selesai",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$activeReminderCount pengingat aktif hari ini",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = syncBg,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isSyncing, onClick = onSyncClick)
                        .testTag("sync_status_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = syncFg,
                            )
                        } else {
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = "Status sinkronisasi",
                                tint = syncFg,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                        Text(
                            text = syncLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = syncFg,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }
    }
}

@Composable
private fun QuickAddTaskBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenFullEditor: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("Tulis tugas cepat lalu tekan + ...") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            trailingIcon = {
                IconButton(onClick = onOpenFullEditor) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Atur kategori dan pengingat",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
                .weight(1f)
                .testTag("quick_add_input"),
        )

        FilledIconButton(
            onClick = onSubmit,
            enabled = value.trim().isNotEmpty(),
            shape = RoundedCornerShape(16.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .size(52.dp)
                .testTag("quick_add_submit"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Tambah cepat",
            )
        }
    }
}

@Composable
private fun OfficeTaskCard(
    task: OfficeTask,
    onToggleComplete: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reminderFormatter = remember {
        SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID"))
    }
    val priorityColor = when (task.priorityEnum) {
        TaskPriority.TINGGI -> PriorityHighColor
        TaskPriority.SEDANG -> PriorityMediumColor
        TaskPriority.RENDAH -> PriorityLowColor
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = if (task.completed) 0.dp else 1.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (task.completed) 0.68f else 1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEditClick)
            .testTag("task_card_${task.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_task_${task.id}"),
            ) {
                Icon(
                    imageVector = if (task.completed) {
                        Icons.Rounded.CheckCircle
                    } else {
                        Icons.Rounded.RadioButtonUnchecked
                    },
                    contentDescription = if (task.completed) "Tandai belum selesai" else "Tandai selesai",
                    tint = if (task.completed) SyncedEmerald else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(top = 6.dp, end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(priorityColor)
                    )
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (task.description.isNotBlank()) {
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = task.categoryEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    if (task.reminderEnabled && task.reminderTimeMillis != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = reminderFormatter.format(Date(task.reminderTimeMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (task.hasPendingWrites) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Menunggu sinkronisasi offline",
                                    tint = PendingAmber,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = "Tersinkron ke cloud",
                            tint = SyncedEmerald.copy(alpha = 0.8f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_task_${task.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Hapus tugas",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyTasksCard(
    isFiltered: Boolean,
    onAddClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_desk_empty_1796954134557),
                contentDescription = "Ilustrasi meja kerja cerah yang rapi",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )
            Text(
                text = if (isFiltered) {
                    stringResource(R.string.empty_filtered_title)
                } else {
                    stringResource(R.string.empty_title)
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (isFiltered) {
                    stringResource(R.string.empty_filtered_subtitle)
                } else {
                    stringResource(R.string.empty_subtitle)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!isFiltered) {
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buat Tugas Pertama")
                }
            }
        }
    }
}
