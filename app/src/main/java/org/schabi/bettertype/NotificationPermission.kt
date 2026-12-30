package org.schabi.bettertype

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity

/** Asks once for the notification permission the keep-alive and loading notifications need on Android 13+. */
internal fun ComponentActivity.requestNotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < 33 ||
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    ) return
    // Own file: Android's SharedPreferences don't sync between processes, so don't share one with the settings.
    val prefs = getSharedPreferences("permission", Context.MODE_PRIVATE)
    if (prefs.getBoolean("asked_notifications", false)) return
    prefs.edit().putBoolean("asked_notifications", true).apply()
    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
}
