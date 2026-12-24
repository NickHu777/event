package com.hwt.event.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.hwt.event.MainActivity
import com.hwt.event.R

/**
 * Update push: checks the update feed in the background (JobScheduler) and posts a
 * system notification when a newer release is available. Tapping the notification
 * opens the app and brings up the existing update dialog.
 */
object UpdatePush {
    const val EXTRA_OPEN_UPDATE = "com.hwt.event.action.OPEN_UPDATE"

    private const val CHANNEL_ID = "update_push"
    private const val NOTIFICATION_ID = 4200
    private const val JOB_ID = 4201
    private const val PREFS_NAME = "event_update_push"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_NOTIFIED = "last_notified_version_code"
    private const val KEY_PERMISSION_ASKED = "notification_permission_asked"
    private const val CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L
    private const val CHECK_FLEX_MS = 2L * 60L * 60L * 1000L

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            schedule(context)
        } else {
            cancelSchedule(context)
            cancelNotification(context)
        }
    }

    fun needsNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED

    fun shouldAutoRequestPermission(context: Context): Boolean =
        isEnabled(context) &&
            needsNotificationPermission(context) &&
            !prefs(context).getBoolean(KEY_PERMISSION_ASKED, false)

    fun markPermissionAsked(context: Context) {
        prefs(context).edit().putBoolean(KEY_PERMISSION_ASKED, true).apply()
    }

    fun schedule(context: Context) {
        if (!isEnabled(context)) return
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        if (scheduler.getPendingJob(JOB_ID) != null) return
        val job = JobInfo.Builder(
            JOB_ID,
            ComponentName(context, UpdatePushJobService::class.java)
        )
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(CHECK_INTERVAL_MS, CHECK_FLEX_MS)
            .setPersisted(true)
            .build()
        runCatching { scheduler.schedule(job) }
    }

    private fun cancelSchedule(context: Context) {
        context.getSystemService(JobScheduler::class.java)?.cancel(JOB_ID)
    }

    /** Returns the latest feed info when fetched successfully, regardless of whether we notified. */
    fun checkAndNotify(context: Context): UpdateInfo? {
        if (!isEnabled(context)) return null
        val update = runCatching { UpdateClient.fetchUpdateInfo() }.getOrNull() ?: return null
        val current = UpdateClient.currentVersionCode(context)
        if (update.versionCode <= current) return update
        val lastNotified = prefs(context).getLong(KEY_LAST_NOTIFIED, 0L)
        if (update.versionCode > lastNotified && postUpdateNotification(context, update)) {
            prefs(context).edit().putLong(KEY_LAST_NOTIFIED, update.versionCode).apply()
        }
        return update
    }

    private fun postUpdateNotification(context: Context, update: UpdateInfo): Boolean {
        if (needsNotificationPermission(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        val channel = NotificationChannel(
            CHANNEL_ID,
            "更新推送",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "发现新版本时提醒"
        }
        manager.createNotificationChannel(channel)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_OPEN_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = update.changelog.ifBlank { "点击查看更新详情" }
        val notification = Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Event v${update.versionName} 可用")
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_SYSTEM)
            .build()
        return runCatching {
            manager.notify(NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    private fun cancelNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}
