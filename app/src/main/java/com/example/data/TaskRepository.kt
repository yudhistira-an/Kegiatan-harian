package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

data class TaskSnapshotState(
    val tasks: List<OfficeTask> = emptyList(),
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = false,
)

class TaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    fun observeTasks(userId: String): Flow<TaskSnapshotState> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || uid != userId) {
            throw IllegalStateException("Sesi pengguna tidak valid untuk membaca tugas.")
        }
        val path = "users/$uid/tasks"
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val tasks = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            OfficeTask::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(hasPendingWrites = doc.metadata.hasPendingWrites())
                    }.sortedWith(
                        compareBy<OfficeTask> { it.completed }
                            .thenBy { it.priorityEnum.sortOrder }
                            .thenByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                    )
                    TaskSnapshotState(
                        tasks = tasks,
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        isFromCache = snapshot.metadata.isFromCache(),
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createTask(
        userId: String,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        reminderEnabled: Boolean,
        reminderTimeMillis: Long?,
        dueDateMillis: Long?,
    ): Result<OfficeTask> {
        var docPath = "users/$userId/tasks"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah; membatalkan penulisan lintas akun." }

            val cleanTitle = title.trim()
            val cleanDescription = description.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 120) {
                "Judul tugas harus diisi (maksimal 120 karakter)."
            }
            require(cleanDescription.length <= 500) {
                "Catatan tugas maksimal 500 karakter."
            }
            if (reminderTimeMillis != null) {
                require(reminderTimeMillis > 0L) { "Waktu pengingat tidak valid." }
            }
            if (dueDateMillis != null) {
                require(dueDateMillis > 0L) { "Tanggal target tidak valid." }
            }

            val docRef = db.collection("users").document(uid).collection("tasks").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "description" to cleanDescription,
                "category" to category.name,
                "priority" to priority.name,
                "completed" to false,
                "reminderEnabled" to (reminderEnabled && reminderTimeMillis != null),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (reminderTimeMillis != null) {
                payload["reminderTimeMillis"] = reminderTimeMillis
            }
            if (dueDateMillis != null) {
                payload["dueDateMillis"] = dueDateMillis
            }

            val writeTask = docRef.set(payload)
            writeTask.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.CREATE, docPath)
            }
            // Wait briefly for server ACK if online; return immediately if offline so local cache updates UI
            withTimeoutOrNull(750L) { writeTask.await() }

            Result.success(
                OfficeTask(
                    id = docRef.id,
                    userId = uid,
                    title = cleanTitle,
                    description = cleanDescription,
                    category = category.name,
                    priority = priority.name,
                    completed = false,
                    reminderEnabled = reminderEnabled && reminderTimeMillis != null,
                    reminderTimeMillis = reminderTimeMillis,
                    dueDateMillis = dueDateMillis,
                    hasPendingWrites = true,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        userId: String,
        taskId: String,
        title: String,
        description: String,
        category: TaskCategory,
        priority: TaskPriority,
        completed: Boolean,
        reminderEnabled: Boolean,
        reminderTimeMillis: Long?,
        dueDateMillis: Long?,
    ): Result<OfficeTask> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah; membatalkan pembaruan lintas akun." }
            require(taskId.isNotBlank()) { "ID tugas tidak boleh kosong." }

            val cleanTitle = title.trim()
            val cleanDescription = description.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 120) {
                "Judul tugas harus diisi (maksimal 120 karakter)."
            }
            require(cleanDescription.length <= 500) {
                "Catatan tugas maksimal 500 karakter."
            }

            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path

            val effectiveReminderEnabled = reminderEnabled && reminderTimeMillis != null
            val updates = mutableMapOf<String, Any>(
                "title" to cleanTitle,
                "description" to cleanDescription,
                "category" to category.name,
                "priority" to priority.name,
                "completed" to completed,
                "reminderEnabled" to effectiveReminderEnabled,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            updates["reminderTimeMillis"] = if (reminderTimeMillis != null && reminderTimeMillis > 0L) {
                reminderTimeMillis
            } else {
                FieldValue.delete()
            }
            updates["dueDateMillis"] = if (dueDateMillis != null && dueDateMillis > 0L) {
                dueDateMillis
            } else {
                FieldValue.delete()
            }

            val writeTask = docRef.update(updates)
            writeTask.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            withTimeoutOrNull(750L) { writeTask.await() }

            Result.success(
                OfficeTask(
                    id = taskId,
                    userId = uid,
                    title = cleanTitle,
                    description = cleanDescription,
                    category = category.name,
                    priority = priority.name,
                    completed = completed,
                    reminderEnabled = effectiveReminderEnabled,
                    reminderTimeMillis = reminderTimeMillis,
                    dueDateMillis = dueDateMillis,
                    hasPendingWrites = true,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(userId: String, taskId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah; membatalkan perubahan status." }
            require(taskId.isNotBlank()) { "ID tugas tidak boleh kosong." }

            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path

            val writeTask = docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            writeTask.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.UPDATE, docPath)
            }
            withTimeoutOrNull(750L) { writeTask.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        var docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sesi pengguna berubah; membatalkan penghapusan." }
            require(taskId.isNotBlank()) { "ID tugas tidak boleh kosong." }

            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path

            val deleteTask = docRef.delete()
            deleteTask.addOnFailureListener { e ->
                handleFirestoreError(e, OperationType.DELETE, docPath)
            }
            withTimeoutOrNull(750L) { deleteTask.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncPendingWrites(): Result<Unit> {
        return try {
            requireUserId()
            db.waitForPendingWrites().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "waitForPendingWrites")
            Result.failure(e)
        }
    }
}
