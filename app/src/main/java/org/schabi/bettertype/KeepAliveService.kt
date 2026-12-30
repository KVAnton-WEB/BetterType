package org.schabi.bettertype

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Process
import android.util.Log

/**
 * Keeps the process, and with it the loaded LanguageTool languages, in memory. Without it Android drops the
 * spell checker process soon after the last text field closes, and the next check reloads the language
 * (German: over a minute on a phone). Only a foreground service is reliably kept alive.
 * Load progress is shown separately by [StartingNotification].
 */
class KeepAliveService : Service() {

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        StartingNotification.attach(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.keep_alive_channel), NotificationManager.IMPORTANCE_MIN),
        )
        val keepAlive = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle(getString(R.string.keep_alive_text))
            .build()
        startForeground(ID, keepAlive, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        val languages = intent?.getStringArrayExtra(EXTRA_LANGUAGES)?.toSet()
        if (languages != null) {
            if ((LtLanguages.enabled(this) - languages).isNotEmpty()) {
                // LanguageTool can't unload a language from its global caches, so restart the engine process.
                // START_STICKY restarts this service with a null intent; it then loads only the enabled languages.
                Process.killProcess(Process.myPid())
                return START_STICKY
            }
            LtLanguages.setEnabled(this, languages)
        } else {
            LtLanguages.warmUpEnabled(this)
        }
        return START_STICKY
    }

    companion object {
        private const val CHANNEL = "keep_alive"
        private const val ID = 1

        private const val EXTRA_LANGUAGES = "languages"

        /** Android only allows this while the app is in the foreground or right after boot or an update. */
        fun start(context: Context, intent: Intent = Intent(context, KeepAliveService::class.java)) {
            try {
                context.startForegroundService(intent)
            } catch (e: IllegalStateException) {
                Log.w("BetterType", "Could not start the keep-alive service: ${e.message}")
            }
        }

        /** Saves the language choice and hands it to the engine process, which restarts itself if one was removed. */
        fun applyLanguages(context: Context, codes: Set<String>) {
            LtLanguages.saveEnabled(context, codes)
            start(context, Intent(context, KeepAliveService::class.java).putExtra(EXTRA_LANGUAGES, codes.toTypedArray()))
        }
    }
}

class StartKeepAliveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = KeepAliveService.start(context)
}
