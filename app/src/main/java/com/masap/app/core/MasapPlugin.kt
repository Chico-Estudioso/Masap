package com.masap.app.core

import android.content.Context
import android.content.Intent

/** Grupo al que pertenece un plugin. Solo se usa para ordenar y mostrar en la interfaz. */
enum class PluginCategory(val label: String) {
    PRIVACY("Privacidad"),
    MEDIA("Multimedia"),
    TOOLS("Herramientas")
}

/** Un mensaje individual que viene dentro de una notificación de WhatsApp. */
data class IncomingMessage(
    val chat: String,
    val sender: String,
    val text: String,
    val time: Long
)

/** Una notificación de WhatsApp ya leída. Es el evento que reciben los plugins. */
data class NotificationEvent(
    val packageName: String,
    val notificationKey: String,
    val chat: String,
    val messages: List<IncomingMessage>,
    val isSummary: Boolean
)

/** Lo que la interfaz debe mostrar para configurar un plugin. */
data class PluginSetup(
    val statusText: String? = null,
    val actionLabel: String? = null,
    val action: SetupAction? = null
)

sealed interface SetupAction {
    /** Abre una pantalla del sistema y devuelve el resultado a [MasapPlugin.onSetupResult]. */
    data class LaunchForResult(val intent: Intent) : SetupAction

    /** La interfaz pide crear o cambiar el PIN del bloqueo. */
    data object Pin : SetupAction
}

/**
 * Contrato de un plugin de Masap.
 *
 * Un plugin es pasivo: el núcleo lo registra, guarda si está activo y le pasa cada
 * notificación de WhatsApp. El plugin decide qué hacer con ella.
 */
interface MasapPlugin {
    /** Identificador estable. Se guarda en preferencias, no cambiarlo. */
    val id: String
    val name: String
    val description: String
    val category: PluginCategory
    val version: String get() = "1.0"

    fun onNotification(event: NotificationEvent, context: PluginContext) {}

    /** Devuelve la configuración que el plugin necesita, o null si no necesita ninguna. */
    fun setup(context: Context): PluginSetup? = null

    /** Recibe el resultado de una pantalla abierta con [SetupAction.LaunchForResult]. */
    fun onSetupResult(context: Context, resultCode: Int, data: Intent?) {}

    /** Se llama cuando la app vuelve a primer plano. Útil para tareas sin notificación. */
    fun onForeground(context: Context) {}
}
