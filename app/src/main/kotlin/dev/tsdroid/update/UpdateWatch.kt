package dev.tsdroid.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import dev.tsdroid.MainActivity
import dev.tsdroid.TsDroidApp
import dev.tsdroid.han.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Looks for a new release on GitHub by itself: once as the app starts and then once a day, in the
 * background. Without a network the request just fails and is tried again an hour later. A release
 * is announced once: in the app as the update dialog (see [pending]), or, while the app is in the
 * background, as a notification that opens it.
 */
object UpdateWatch {
    private const val PREFS = "update_watch"
    private const val KEY_LAST_CHECK = "last_check"
    private const val KEY_ANNOUNCED = "announced_tag"
    private const val CHANNEL_ID = "ts_update"
    private const val NOTIFICATION_ID = 4201
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val RETRY_MS = 60 * 60 * 1000L

    private val _pending = MutableStateFlow<UpdateInfo?>(null)

    /** A release not announced yet, for the app to show; cleared by [dismiss]. */
    val pending: StateFlow<UpdateInfo?> = _pending

    private var started = false

    fun installedVersion(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""

    /** Starts the daily check for this process; later calls do nothing. */
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // shortcut: runs only while the app's process is alive (the app or its connection service),
        // so a phone that never opens the app hears of a release on its next start; move to
        // WorkManager if it must check with the app closed.
        CoroutineScope(Dispatchers.IO).launch {
            while (true) {
                if (System.currentTimeMillis() - prefs.getLong(KEY_LAST_CHECK, 0L) >= DAY_MS) {
                    val result = UpdateChecker.checkForUpdate(installedVersion(app))
                    if (result.error == null) {
                        prefs.edit().putLong(KEY_LAST_CHECK, System.currentTimeMillis()).apply()
                        val update = result.update
                        if (update != null && update.tagName != prefs.getString(KEY_ANNOUNCED, null)) announce(app, update)
                    }
                }
                delay(RETRY_MS)
            }
        }
    }

    private fun announce(context: Context, update: UpdateInfo) {
        _pending.value = update
        if (TsDroidApp.isAppForeground) return
        // In the background: a notification, which opens the app on the same dialog.
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.update_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.update_available, update.versionName))
            .setContentText(context.getString(R.string.update_notification_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        // Without the notification permission this posts nothing; the dialog still waits in the app.
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
        markAnnounced(context, update)
    }

    /** The person has seen [update]: it is not announced again (Check for updates still finds it). */
    fun dismiss(context: Context, update: UpdateInfo) {
        _pending.value = null
        markAnnounced(context, update)
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun markAnnounced(context: Context, update: UpdateInfo) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_ANNOUNCED, update.tagName).apply()
    }
}
