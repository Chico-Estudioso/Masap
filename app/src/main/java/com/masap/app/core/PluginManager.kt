package com.masap.app.core

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Núcleo de plugins de Masap.
 *
 * Mantiene el registro de plugins, el estado activo/inactivo de cada uno y reparte
 * las notificaciones entre los plugins activos.
 */
class PluginManager private constructor(appContext: Context) {

    private val appContext = appContext.applicationContext
    private val prefs: SharedPreferences =
        this.appContext.getSharedPreferences("masap_plugins", Context.MODE_PRIVATE)

    private val registry = LinkedHashMap<String, MasapPlugin>()

    private val _enabled = MutableStateFlow(loadEnabled())
    val enabled: StateFlow<Set<String>> = _enabled.asStateFlow()

    /** Añade un plugin al núcleo. Si ya existe uno con el mismo id, lo reemplaza. */
    fun register(plugin: MasapPlugin) {
        registry[plugin.id] = plugin
    }

    fun plugins(): List<MasapPlugin> = registry.values.toList()

    fun isEnabled(id: String): Boolean = id in _enabled.value

    fun setEnabled(id: String, enabled: Boolean) {
        val updated = _enabled.value.toMutableSet()
        if (enabled) updated.add(id) else updated.remove(id)
        _enabled.value = updated
        prefs.edit().putStringSet(KEY_ENABLED, updated).apply()
    }

    /** Pasa el evento a todos los plugins activos. Un fallo en un plugin no afecta a los demás. */
    fun dispatchNotification(event: NotificationEvent) {
        for (plugin in registry.values) {
            if (!isEnabled(plugin.id)) continue
            try {
                plugin.onNotification(event, PluginContext(appContext))
            } catch (t: Throwable) {
                Log.e(TAG, "El plugin ${plugin.id} falló: ${t.message}", t)
            }
        }
    }

    /** Avisa a los plugins activos de que la app volvió a primer plano. */
    fun dispatchForeground() {
        for (plugin in registry.values) {
            if (!isEnabled(plugin.id)) continue
            try {
                plugin.onForeground(appContext)
            } catch (t: Throwable) {
                Log.e(TAG, "El plugin ${plugin.id} falló: ${t.message}", t)
            }
        }
    }

    private fun loadEnabled(): Set<String> {
        val stored = prefs.getStringSet(KEY_ENABLED, null) ?: return DEFAULT_ENABLED
        return stored.toSet()
    }

    companion object {
        private const val TAG = "Masap"
        private const val KEY_ENABLED = "enabled_plugin_ids"
        private val DEFAULT_ENABLED = setOf("deleted_messages", "edited_messages")

        @Volatile
        private var instance: PluginManager? = null

        fun getInstance(context: Context): PluginManager =
            instance ?: synchronized(this) {
                instance ?: PluginManager(context).also { instance = it }
            }
    }
}
