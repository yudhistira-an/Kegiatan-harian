package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.OfficeTask

class TaskReminderScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleReminder(task: OfficeTask) {
        val triggerAtMillis = task.reminderTimeMillis
        if (!task.reminderEnabled || task.completed || triggerAtMillis == null || triggerAtMillis <= System.currentTimeMillis()) {
            cancelReminder(task.id)
            return
        }

        TaskReminderReceiver.ensureChannel(appContext)

        val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_SHOW_REMINDER
            putExtra(TaskReminderReceiver.EXTRA_TASK_ID, task.id)
            putExtra(TaskReminderReceiver.EXTRA_TASK_TITLE, task.title)
            putExtra(TaskReminderReceiver.EXTRA_TASK_CATEGORY, task.categoryEnum.label)
            putExtra(TaskReminderReceiver.EXTRA_TASK_PRIORITY, task.priorityEnum.label)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            task.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        try {
            val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                alarmManager.canScheduleExactAlarms()
            } else {
                true
            }
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent,
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent,
            )
        }
    }

    fun cancelReminder(taskId: String) {
        if (taskId.isBlank()) return
        val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
            action = TaskReminderReceiver.ACTION_SHOW_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun syncReminders(tasks: List<OfficeTask>) {
        val now = System.currentTimeMillis()
        tasks.forEach { task ->
            val trigger = task.reminderTimeMillis
            if (task.reminderEnabled && !task.completed && trigger != null && trigger > now) {
                scheduleReminder(task)
            } else {
                cancelReminder(task.id)
            }
        }
    }

    fun showImmediateTestNotification() {
        TaskReminderReceiver.showTaskNotification(
            context = appContext,
            taskId = "test_reminder_demo",
            title = "Siapkan Ringkasan Rapat Harian",
            category = "Rapat",
            priority = "Tinggi",
        )
    }
}
