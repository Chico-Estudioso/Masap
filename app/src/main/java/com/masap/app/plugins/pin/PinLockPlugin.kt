package com.masap.app.plugins.pin

import android.content.Context
import com.masap.app.core.MasapPlugin
import com.masap.app.core.PluginCategory
import com.masap.app.core.PluginSetup
import com.masap.app.core.SetupAction
import java.security.MessageDigest

/**
 * Plugin bloqueo con PIN.
 *
 * No hace nada con las notificaciones. Su función es que Masap pida un PIN
 * cuando la app se abre. El PIN se guarda como hash, nunca en texto plano.
 */
class PinLockPlugin : MasapPlugin {

    override val id = ID
    override val name = "Bloqueo con PIN"
    override val description = "Pide un PIN de 4 a 6 dígitos al abrir Masap."
    override val category = PluginCategory.TOOLS

    override fun setup(context: Context): PluginSetup {
        val hasPin = PinLock.hasPin(context)
        return PluginSetup(
            statusText = if (hasPin) "PIN configurado."
            else "Sin PIN. Crea uno para usar el bloqueo.",
            actionLabel = if (hasPin) "Cambiar PIN" else "Crear PIN",
            action = SetupAction.Pin
        )
    }

    companion object {
        const val ID = "pin_lock"
    }
}

/** Guarda y comprueba el PIN del bloqueo. */
object PinLock {
    private const val PREFS_NAME = "masap_pin_lock"
    private const val KEY_HASH = "pin_hash"
    private const val SALT = "com.masap.app.pin"

    fun hasPin(context: Context): Boolean = prefs(context).getString(KEY_HASH, null) != null

    fun setPin(context: Context, pin: String) {
        prefs(context).edit().putString(KEY_HASH, hash(pin)).apply()
    }

    fun clearPin(context: Context) {
        prefs(context).edit().remove(KEY_HASH).apply()
    }

    fun verify(context: Context, pin: String): Boolean {
        val stored = prefs(context).getString(KEY_HASH, null) ?: return false
        return stored == hash(pin)
    }

    private fun hash(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest((SALT + pin).toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
