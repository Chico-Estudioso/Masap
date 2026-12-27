package com.masap.app.plugins.deleted

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.masap.app.MasapApp
import com.masap.app.R
import com.masap.app.core.MasapPlugin
import com.masap.app.core.NotificationEvent
import com.masap.app.core.PluginCategory
import com.masap.app.core.PluginContext
import com.masap.app.data.CapturedMessage
import com.masap.app.ui.MainActivity

/**
 * Plugin de mensajes borrados.
 *
 * Guarda cada mensaje que llega por notificación. Cuando WhatsApp avisa que un
 * mensaje fue eliminado, busca el original guardado, lo marca como borrado y
 * muestra un aviso.
 */
class DeletedMessagesPlugin : MasapPlugin {

    override val id = ID
    override val name = "Mensajes borrados"
    override val description =
        "Guarda los mensajes que llegan y te avisa cuando alguien los borra. " +
            "Necesita que WhatsApp muestre la vista previa en las notificaciones."
    override val category = PluginCategory.PRIVACY

    override fun onNotification(event: NotificationEvent, context: PluginContext) {
        if (event.isSummary || event.chat.isBlank() || event.messages.isEmpty()) return

        val database = context.database
        val deletedNow = mutableListOf<CapturedMessage>()

        for (message in event.messages) {
            val sender = message.sender.ifBlank { event.chat }
            val text = message.text.trim()
            if (text.isEmpty()) continue

            if (isDeletionPlaceholder(text)) {
                val original = database.markLatestDeleted(event.chat, sender)
                if (original != null && deletedNow.none { it.id == original.id }) {
                    deletedNow += original
                }
            } else {
                database.addMessage(
                    chat = event.chat,
                    sender = sender,
                    text = text,
                    time = message.time
                )
            }
        }

        if (deletedNow.isNotEmpty()) {
            notifyDeleted(context.appContext, deletedNow)
        }
    }

    private fun isDeletionPlaceholder(text: String): Boolean {
        val normalized = text.lowercase()
        return PLACEHOLDERS.any { normalized.contains(it) }
    }

    private fun notifyDeleted(context: Context, messages: List<CapturedMessage>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)

        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_DELETED)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        messages.forEachIndexed { index, message ->
            val notification = NotificationCompat.Builder(context, MasapApp.CHANNEL_DELETED)
                .setSmallIcon(R.drawable.ic_alert)
                .setContentTitle("Mensaje borrado en ${message.chat}")
                .setContentText(message.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message.text))
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
            manager.notify(ALERT_ID_BASE + index, notification)
        }
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            MasapApp.CHANNEL_DELETED,
            "Mensajes borrados",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos cuando alguien borra un mensaje en WhatsApp"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ID = "deleted_messages"
        private const val ALERT_ID_BASE = 1000

        private val PLACEHOLDERS = listOf(
            "this message was deleted",
            "message was deleted",
            "se eliminó este mensaje",
            "se elimino este mensaje",
            "este mensaje fue eliminado",
            "mensaje eliminado",
            "esta mensagem foi apagada",
            "mensagem apagada",
            "ce message a été supprimé",
            "questo messaggio è stato eliminato"
        )
    }
}
