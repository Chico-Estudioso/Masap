package com.masap.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.masap.app.core.PluginManager
import com.masap.app.plugins.deleted.DeletedMessagesPlugin
import com.masap.app.plugins.edited.EditedMessagesPlugin
import com.masap.app.plugins.pin.PinLockPlugin
import com.masap.app.plugins.status.StatusSaverPlugin

class MasapApp : Application() {

    override fun onCreate() {
        super.onCreate()
        PluginManager.getInstance(this).apply {
            register(DeletedMessagesPlugin())
            register(EditedMessagesPlugin())
            register(StatusSaverPlugin())
            register(PinLockPlugin())
        }
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val deleted = NotificationChannel(
            CHANNEL_DELETED,
            getString(R.string.channel_deleted_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.channel_deleted_desc)
        }
        val edits = NotificationChannel(
            CHANNEL_EDITS,
            getString(R.string.channel_edits_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(R.string.channel_edits_desc)
        }
        manager.createNotificationChannel(deleted)
        manager.createNotificationChannel(edits)
    }

    companion object {
        const val CHANNEL_DELETED = "deleted_alerts"
        const val CHANNEL_EDITS = "edit_alerts"
    }
}
