package com.masap.app.service

import android.app.Notification
import android.content.ComponentName
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.masap.app.core.IncomingMessage
import com.masap.app.core.NotificationEvent
import com.masap.app.core.PluginManager
import java.util.concurrent.Executors

/**
 * Escucha las notificaciones de WhatsApp y WhatsApp Business.
 * Convierte cada notificación en un [NotificationEvent] y lo pasa al núcleo de plugins.
 */
class MasapNotificationListener : NotificationListenerService() {

    private val worker = Executors.newSingleThreadExecutor()

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val notification = sbn ?: return
        if (notification.packageName != WHATSAPP && notification.packageName != WHATSAPP_BUSINESS) {
            return
        }
        val event = parse(notification) ?: return
        worker.execute {
            PluginManager.getInstance(applicationContext).dispatchNotification(event)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // Android puede reconectar el servicio solo. Pedimos reconexión explícita.
        requestRebind(ComponentName(this, MasapNotificationListener::class.java))
    }

    override fun onDestroy() {
        super.onDestroy()
        worker.shutdown()
    }

    @Suppress("DEPRECATION")
    private fun parse(sbn: StatusBarNotification): NotificationEvent? {
        val notification: Notification = sbn.notification ?: return null
        val extras: Bundle = notification.extras ?: return null
        val isSummary = notification.flags and Notification.FLAG_GROUP_SUMMARY != 0
        val chat = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()

        val messages = mutableListOf<IncomingMessage>()
        val rawMessages = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
        if (rawMessages != null) {
            for (item in rawMessages) {
                val bundle = item as? Bundle ?: continue
                val text = bundle.getCharSequence("text")?.toString()?.trim().orEmpty()
                if (text.isEmpty()) continue
                val sender = bundle.getCharSequence("sender")?.toString()?.trim().orEmpty()
                val time = bundle.getLong("time", sbn.postTime)
                messages += IncomingMessage(chat = chat, sender = sender, text = text, time = time)
            }
        }

        if (messages.isEmpty() && !isSummary) {
            val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
            val content = if (text.isNotEmpty()) text else bigText
            if (content.isNotEmpty()) {
                messages += IncomingMessage(chat = chat, sender = "", text = content, time = sbn.postTime)
            }
        }

        if (chat.isEmpty() && messages.isEmpty()) return null

        return NotificationEvent(
            packageName = sbn.packageName,
            notificationKey = sbn.key.orEmpty(),
            chat = chat,
            messages = messages,
            isSummary = isSummary
        )
    }

    companion object {
        private const val WHATSAPP = "com.whatsapp"
        private const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    }
}
