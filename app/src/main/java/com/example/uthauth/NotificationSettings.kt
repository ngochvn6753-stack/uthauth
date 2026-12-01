
package com.example.uthauth

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationManagerCompat

object NotificationSettings {

    private const val PREFS = "app_settings"
    private const val KEY_ENABLED = "reminders_enabled"

    fun isEnabled(context: Context): Boolean {
        val userEnabled = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, true)

        val systemEnabled =
            NotificationManagerCompat.from(context)
                .areNotificationsEnabled()

        val permissionGranted =
            Build.VERSION.SDK_INT < 33 ||
                    context.checkSelfPermission(
                        android.Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED

        return userEnabled && systemEnabled && permissionGranted
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun openSystemSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APP_NOTIFICATION_SETTINGS
        ).apply {
            putExtra(
                Settings.EXTRA_APP_PACKAGE,
                context.packageName
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
