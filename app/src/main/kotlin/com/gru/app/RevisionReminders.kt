package com.gru.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.gru.app.core.database.LearningStore
import com.gru.app.core.learning.Reminders
import com.gru.app.core.model.RevisionStatus
import java.util.concurrent.TimeUnit

private const val WORK = "revision-reminder"
private const val CHANNEL = "revision"
private const val KEY = "reminders"
private const val NOTICE = 1

/** A once-a-day look for waiting cards, only when the student has asked for it (T10.6.4). */
class RevisionReminders(
    private val context: Context,
) : Reminders {
    private val kept get() = context.getSharedPreferences("revision", Context.MODE_PRIVATE)

    override val on get() = kept.getBoolean(KEY, false)

    override fun set(on: Boolean) {
        kept.edit { putBoolean(KEY, on) }
        sync()
    }

    /** Makes the scheduled work match the choice, which a restore may have changed. */
    fun sync() {
        val work = WorkManager.getInstance(context)
        if (on) {
            val daily = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).setInitialDelay(1, TimeUnit.DAYS)
            work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, daily.build())
        } else {
            work.cancelUniqueWork(WORK)
        }
    }
}

class ReminderWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val now = System.currentTimeMillis()
        val waiting = LearningStore.open(applicationContext).items().any { it.status == RevisionStatus.ACTIVE && it.due <= now }
        if (waiting && RevisionReminders(applicationContext).on) post(applicationContext)
        return Result.success()
    }

    private fun post(context: Context) {
        val allowed = ContextCompat.checkSelfPermission(context, "android.permission.POST_NOTIFICATIONS")
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled() && allowed != PackageManager.PERMISSION_GRANTED) return
        val name = context.getString(R.string.reminder_channel)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT))
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        val notice =
            NotificationCompat
                .Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.nav_home)
                .setContentTitle(context.getString(R.string.reminder_text))
                .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true)
                .build()
        manager.notify(NOTICE, notice)
    }
}
