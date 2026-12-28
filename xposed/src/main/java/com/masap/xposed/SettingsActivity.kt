package com.masap.xposed

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/**
 * Ajustes del modulo. Cada interruptor se guarda al instante en las
 * preferencias que lee el proceso de WhatsApp.
 */
class SettingsActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(ModulePrefs.PREFS_NAME, MODE_PRIVATE)
        val padding = dp(20)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, padding, padding, padding)
        }

        content.addView(TextView(this).apply {
            text = "Masap Fase 2"
            textSize = 22f
        })
        content.addView(TextView(this).apply {
            text = "Activa el modulo en LSPosed y marca WhatsApp. " +
                "Despues de cambiar algo, fuerza la detencion de WhatsApp y abrelo de nuevo."
            textSize = 14f
            setPadding(0, dp(8), 0, dp(16))
        })

        addSwitch(content, prefs, ModulePrefs.KEY_VIEW_ONCE, "Ver una vez sin limite")
        addSwitch(content, prefs, ModulePrefs.KEY_HIDE_TYPING, "Ocultar \"escribiendo...\" y \"grabando...\"")
        addSwitch(content, prefs, ModulePrefs.KEY_HIDE_LAST_SEEN, "Ocultar ultima vez y \"en linea\"")
        addSwitch(content, prefs, ModulePrefs.KEY_HIDE_TICKS, "Ocultar ticks azules (confirmacion de lectura)")
        addSwitch(content, prefs, ModulePrefs.KEY_ANTI_REVOKE_STATUS, "Conservar estados borrados por su autor")

        val version = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "?"
        content.addView(TextView(this).apply {
            text = "Version $version. " +
                "Si un cambio no funciona, revisa el registro de LSPosed y busca las lineas con \"Masap:\"."
            textSize = 12f
            setPadding(0, dp(16), 0, 0)
        })

        val scroll = ScrollView(this).apply { addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT) }
        setContentView(scroll)
    }

    private fun addSwitch(parent: LinearLayout, prefs: android.content.SharedPreferences, key: String, label: String) {
        val switch = Switch(this).apply {
            text = label
            textSize = 16f
            gravity = Gravity.START
            isChecked = prefs.getBoolean(key, true)
            setPadding(0, dp(12), 0, dp(12))
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
            }
        }
        parent.addView(switch)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
