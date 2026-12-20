package com.myspace

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

object Reminders {
    const val CH = "reminders"
    const val A_REMIND = "com.myspace.REMIND"
    const val A_DONE = "com.myspace.DONE"
    const val A_SNOOZE = "com.myspace.SNOOZE"
    const val A_TOMORROW = "com.myspace.TOMORROW"

    private fun pi(c: Context, id: String, action: String): PendingIntent = PendingIntent.getBroadcast(
        c, id.hashCode(), Intent(c, ReminderReceiver::class.java).setAction(action).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** One independent alarm per task, keyed by the task id. */
    fun schedule(c: Context, t: Task) {
        cancel(c, t.id)
        if (t.done || t.reminderMin < 0) return
        val at = t.dueAt - t.reminderMin * 60_000L
        if (at > System.currentTimeMillis()) setAt(c, t.id, at)
    }

    fun setAt(c: Context, id: String, at: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val p = pi(c, id, A_REMIND)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms())
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
    }

    fun cancel(c: Context, id: String) {
        c.getSystemService(AlarmManager::class.java).cancel(pi(c, id, A_REMIND))
    }

    /** Completes a task. Repeating tasks keep a history copy and move to the next date. */
    suspend fun complete(c: Context, dao: TaskDao, t: Task) {
        val now = System.currentTimeMillis()
        if (t.repeat == "none") {
            dao.upsert(t.copy(done = true, completedAt = now)); cancel(c, t.id)
        } else {
            dao.upsert(t.copy(id = UUID.randomUUID().toString(), repeat = "none", reminderMin = -1, done = true, completedAt = now))
            val cal = Calendar.getInstance().apply { timeInMillis = t.dueAt }
            do {
                when (t.repeat) {
                    "daily" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                    "weekly" -> cal.add(Calendar.DAY_OF_YEAR, 7)
                    else -> cal.add(Calendar.MONTH, 1)
                }
            } while (cal.timeInMillis <= now)
            val next = t.copy(dueAt = cal.timeInMillis)
            dao.upsert(next); schedule(c, next)
        }
    }

    fun notify(c: Context, t: Task) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Task reminders", NotificationManager.IMPORTANCE_HIGH))
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(t.title)
            .setContentText(if (t.description.isBlank()) "Time for your task" else t.description)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(0, "Done", pi(c, t.id, A_DONE))
            .addAction(0, "Snooze 10 min", pi(c, t.id, A_SNOOZE))
            .addAction(0, "Tomorrow", pi(c, t.id, A_TOMORROW))
            .build()
        nm.notify(t.id.hashCode(), n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getStringExtra("id") ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDb.get(c).tasks()
                val t = dao.get(id)
                val nm = c.getSystemService(NotificationManager::class.java)
                when (i.action) {
                    Reminders.A_DONE -> { nm.cancel(id.hashCode()); if (t != null) Reminders.complete(c, dao, t) }
                    Reminders.A_SNOOZE -> { nm.cancel(id.hashCode()); Reminders.setAt(c, id, System.currentTimeMillis() + 10 * 60_000L) }
                    Reminders.A_TOMORROW -> {
                        nm.cancel(id.hashCode())
                        if (t != null) {
                            val n = t.copy(dueAt = maxOf(t.dueAt, System.currentTimeMillis()) + 86_400_000L)
                            dao.upsert(n); Reminders.schedule(c, n)
                        }
                    }
                    else -> if (t != null && !t.done) Reminders.notify(c, t)
                }
            } finally { pending.finish() }
        }
    }
}

/** Re-registers all alarms after reboot, time change, timezone change or app update. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { AppDb.get(c).tasks().pending().forEach { Reminders.schedule(c, it) } }
            finally { pending.finish() }
        }
    }
}
