package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConnectivityMonitor
import com.example.data.OfficeTask
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRepository
import com.example.data.TaskSnapshotState
import com.example.notifications.TaskReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskFilter(val label: String) {
    SEMUA("Semua"),
    AKTIF("Aktif"),
    SELESAI("Selesai"),
    TERTUNDA("Tertunda Sync"),
}

sealed interface TaskUiState {
    data object Loading : TaskUiState
    data class Success(
        val allTasks: List<OfficeTask>,
        val filteredTasks: List<OfficeTask>,
        val totalCount: Int,
        val completedCount: Int,
        val pendingSyncCount: Int,
        val activeReminderCount: Int,
        val categoryCounts: Map<TaskCategory, Int>,
        val highPriorityActiveTasks: List<OfficeTask>,
        val nextReminderTask: OfficeTask?,
        val hasPendingWrites: Boolean,
        val isFromCache: Boolean,
    ) : TaskUiState

    data class Error(val message: String) : TaskUiState
}

class TaskViewModel(
    private val repository: TaskRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val reminderScheduler: TaskReminderScheduler,
    private val currentUserId: String,
) : ViewModel() {

    private val _selectedFilter = MutableStateFlow(TaskFilter.SEMUA)
    val selectedFilter: StateFlow<TaskFilter> = _selectedFilter.asStateFlow()

    private val _selectedCategory = MutableStateFlow<TaskCategory?>(null)
    val selectedCategory: StateFlow<TaskCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncedMillis = MutableStateFlow<Long?>(null)
    val lastSyncedMillis: StateFlow<Long?> = _lastSyncedMillis.asStateFlow()

    val isOnline: StateFlow<Boolean> = connectivityMonitor.observeOnlineStatus()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = connectivityMonitor.isCurrentlyOnline(),
        )

    private val snapshotFlow = repository.observeTasks(currentUserId)
        .onEach { state ->
            reminderScheduler.syncReminders(state.tasks)
            if (!state.hasPendingWrites && !state.isFromCache) {
                _lastSyncedMillis.value = System.currentTimeMillis()
            }
        }

    val uiState: StateFlow<TaskUiState> = combine(
        snapshotFlow,
        _selectedFilter,
        _selectedCategory,
        _searchQuery,
    ) { snapshot: TaskSnapshotState, filter, category, query ->
        val trimmedQuery = query.trim().lowercase()
        val filtered = snapshot.tasks.filter { task ->
            val matchesFilter = when (filter) {
                TaskFilter.SEMUA -> true
                TaskFilter.AKTIF -> !task.completed
                TaskFilter.SELESAI -> task.completed
                TaskFilter.TERTUNDA -> task.hasPendingWrites
            }
            val matchesCategory = category == null || task.categoryEnum == category
            val matchesQuery = trimmedQuery.isEmpty() ||
                task.title.lowercase().contains(trimmedQuery) ||
                task.description.lowercase().contains(trimmedQuery)
            matchesFilter && matchesCategory && matchesQuery
        }

        val now = System.currentTimeMillis()
        val categoryCounts = TaskCategory.entries.associateWith { cat ->
            snapshot.tasks.count { it.categoryEnum == cat }
        }
        val highPriorityActive = snapshot.tasks
            .filter { !it.completed && it.priorityEnum == TaskPriority.TINGGI }
            .take(4)
        val upcomingReminders = snapshot.tasks
            .filter { it.reminderEnabled && !it.completed && (it.reminderTimeMillis ?: 0L) > now }
            .sortedBy { it.reminderTimeMillis }

        TaskUiState.Success(
            allTasks = snapshot.tasks,
            filteredTasks = filtered,
            totalCount = snapshot.tasks.size,
            completedCount = snapshot.tasks.count { it.completed },
            pendingSyncCount = snapshot.tasks.count { it.hasPendingWrites },
            activeReminderCount = upcomingReminders.size,
            categoryCounts = categoryCounts,
            highPriorityActiveTasks = highPriorityActive,
            nextReminderTask = upcomingReminders.firstOrNull(),
            hasPendingWrites = snapshot.hasPendingWrites,
            isFromCache = snapshot.isFromCache,
        ) as TaskUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing tasks", rootError)
            emit(TaskUiState.Error(rootError.message ?: "Gagal memuat daftar tugas harian."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TaskUiState.Loading,
        )

    fun setFilter(filter: TaskFilter) {
        _selectedFilter.value = filter
    }

    fun setCategory(category: TaskCategory?) {
        _selectedCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun saveTask(
        editingTaskId: String?,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        completed: Boolean,
        reminderEnabled: Boolean,
        reminderTimeMillis: Long?,
        dueDateMillis: Long?,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = if (editingTaskId == null) {
                repository.createTask(
                    userId = currentUserId,
                    title = title,
                    description = description,
                    category = category,
                    priority = priority,
                    reminderEnabled = reminderEnabled,
                    reminderTimeMillis = reminderTimeMillis,
                    dueDateMillis = dueDateMillis,
                )
            } else {
                repository.updateTask(
                    userId = currentUserId,
                    taskId = editingTaskId,
                    title = title,
                    description = description,
                    category = category,
                    priority = priority,
                    completed = completed,
                    reminderEnabled = reminderEnabled,
                    reminderTimeMillis = reminderTimeMillis,
                    dueDateMillis = dueDateMillis,
                )
            }

            result.onSuccess { savedTask ->
                if (savedTask.reminderEnabled && !savedTask.completed && savedTask.reminderTimeMillis != null) {
                    reminderScheduler.scheduleReminder(savedTask)
                } else {
                    reminderScheduler.cancelReminder(savedTask.id)
                }
                _snackbarMessage.value = if (isOnline.value) {
                    if (editingTaskId == null) "Tugas ditambahkan & tersinkron" else "Perubahan tugas disimpan"
                } else {
                    "Disimpan offline • Akan disinkronkan saat online"
                }
                onComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menyimpan tugas."
            }
        }
    }

    fun toggleTaskCompleted(task: OfficeTask) {
        viewModelScope.launch {
            val newCompleted = !task.completed
            val result = repository.toggleTaskCompleted(
                userId = currentUserId,
                taskId = task.id,
                completed = newCompleted,
            )
            result.onSuccess {
                if (newCompleted) {
                    reminderScheduler.cancelReminder(task.id)
                } else if (task.reminderEnabled) {
                    reminderScheduler.scheduleReminder(task.copy(completed = false))
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal memperbarui status tugas."
            }
        }
    }

    fun deleteTask(task: OfficeTask) {
        viewModelScope.launch {
            val result = repository.deleteTask(currentUserId, task.id)
            result.onSuccess {
                reminderScheduler.cancelReminder(task.id)
                _snackbarMessage.value = if (isOnline.value) {
                    "Tugas dihapus"
                } else {
                    "Tugas dihapus offline • Akan disinkronkan saat online"
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Gagal menghapus tugas."
            }
        }
    }

    fun syncNow() {
        if (!isOnline.value) {
            _snackbarMessage.value = "Perangkat sedang offline. Data lokal otomatis tersinkron saat terhubung internet."
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncPendingWrites()
            _isSyncing.value = false
            result.onSuccess {
                _lastSyncedMillis.value = System.currentTimeMillis()
                _snackbarMessage.value = "Semua tugas sudah tersinkron dengan cloud"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Sinkronisasi tertunda, coba lagi."
            }
        }
    }

    fun sendTestNotification() {
        reminderScheduler.showImmediateTestNotification()
        _snackbarMessage.value = "Notifikasi pengingat uji dikirim"
    }

    private companion object {
        const val TAG = "TaskVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
