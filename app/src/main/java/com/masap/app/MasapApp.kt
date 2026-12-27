package com.masap.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.masap.app.core.PluginManager
import com.masap.app.plugins.deleted.DeletedMessagesPlugin
import com.masap.app.plugins.status.StatusSaverPlugin

class MasapApp : Application() {

    override fun onCreate() {
        super.onCreate()
        PluginManager.getInstance(this).apply {
            register(DeletedMessagesPlugin())
            register(StatusSaverPlugin())
        }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_DELETED,
            getString(R.string.channel_deleted_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.channel_deleted_desc)
        }
        (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_DELETED = "deleted_alerts"
    }
}
