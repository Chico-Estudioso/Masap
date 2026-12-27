package com.masap.app.plugins.edited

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
import com.masap.app.data.CapturedEdit
import com.masap.app.ui.MainActivity

/**
 * Plugin de historial de editados.
 *
 * WhatsApp no avisa de una edición en la notificación: solo cambia el texto del
 * mensaje. Este plugin compara el mensaje que llega con el guardado para el mismo
 * chat, remitente y hora. Si el texto cambió, guarda el texto anterior y el nuevo.
 */
class EditedMessagesPlugin : MasapPlugin {

    override val id = ID
    override val name = "Historial de editados"
    override val description =
        "Guarda el texto anterior cuando alguien edita un mensaje. Necesita que " +
            "WhatsApp muestre la vista previa en las notificaciones y puede fallar " +
            "si WhatsApp cambia la hora del mensaje al editarlo."
    override val category = PluginCategory.PRIVACY

    override fun onNotification(event: NotificationEvent, context: PluginContext) {
        if (event.isSummary || event.chat.isBlank() || event.messages.isEmpty()) return

        val database = context.database
        val edits = mutableListOf<CapturedEdit>()

        for (message in event.messages) {
            val sender = message.sender.ifBlank { event.chat }
            val text = message.text.trim()
            if (text.isEmpty() || isDeletionPlaceholder(text)) continue

            val edit = database.recordEdit(event.chat, sender, message.time, text)
            if (edit != null) {
                edits += edit
            } else {
                database.addMessage(
                    chat = event.chat,
                    sender = sender,
                    text = text,
                    time = message.time
                )
            }
        }

        if (edits.isNotEmpty()) {
            notifyEdited(context.appContext, edits)
        }
    }

    private fun isDeletionPlaceholder(text: String): Boolean {
        val normalized = text.lowercase()
        return PLACEHOLDERS.any { normalized.contains(it) }
    }

    private fun notifyEdited(context: Context, edits: List<CapturedEdit>) {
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
                putExtra(MainActivity.EXTRA_OPEN_TAB, MainActivity.TAB_EDITED)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        edits.forEachIndexed { index, edit ->
            val notification = NotificationCompat.Builder(context, MasapApp.CHANNEL_EDITS)
                .setSmallIcon(R.drawable.ic_alert)
                .setContentTitle("Mensaje editado en ${edit.chat}")
                .setContentText(edit.newText)
                .setStyle(
                    NotificationCompat.BigTextStyle()
                        .bigText("Antes: ${edit.oldText}\nAhora: ${edit.newText}")
                )
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
            manager.notify(ALERT_ID_BASE + index, notification)
        }
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            MasapApp.CHANNEL_EDITS,
            "Mensajes editados",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos cuando alguien edita un mensaje en WhatsApp"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ID = "edited_messages"
        private const val ALERT_ID_BASE = 2000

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
