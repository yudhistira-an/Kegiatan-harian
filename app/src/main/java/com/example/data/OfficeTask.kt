package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TaskCategory(val label: String) {
    RAPAT("Rapat"),
    LAPORAN("Laporan"),
    ADMINISTRASI("Administrasi"),
    KOORDINASI("Koordinasi"),
    LAINNYA("Lainnya");

    companion object {
        fun fromWire(raw: String?): TaskCategory =
            entries.firstOrNull { it.name == raw } ?: LAINNYA
    }
}

enum class TaskPriority(val label: String, val sortOrder: Int) {
    TINGGI("Tinggi", 0),
    SEDANG("Sedang", 1),
    RENDAH("Rendah", 2);

    companion object {
        fun fromWire(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: SEDANG
    }
}

@Keep
@IgnoreExtraProperties
data class OfficeTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = TaskCategory.RAPAT.name,
    val priority: String = TaskPriority.SEDANG.name,
    val completed: Boolean = false,
    val reminderEnabled: Boolean = false,
    val reminderTimeMillis: Long? = null,
    val dueDateMillis: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val hasPendingWrites: Boolean = false,
) {
    @get:Exclude
    val categoryEnum: TaskCategory
        get() = TaskCategory.fromWire(category)

    @get:Exclude
    val priorityEnum: TaskPriority
        get() = TaskPriority.fromWire(priority)
}
