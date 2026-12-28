package com.masap.xposed

import com.masap.xposed.hooks.LastSeenHook
import com.masap.xposed.hooks.StatusAntiRevokeHook
import com.masap.xposed.hooks.TicksHook
import com.masap.xposed.hooks.TypingHook
import com.masap.xposed.hooks.ViewOnceHook
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XSharedPreferences
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Entrada del modulo LSPosed. Se ejecuta dentro del proceso de WhatsApp.
 */
class MasapXposed : IXposedHookLoadPackage {

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != WHATSAPP && lpparam.packageName != WHATSAPP_BUSINESS) return

        val config = readConfig()
        val apkPath = lpparam.appInfo?.sourceDir
        if (apkPath.isNullOrEmpty()) {
            log("no se encontro la ruta del APK de ${lpparam.packageName}")
            return
        }

        val finder = try {
            DexFinder.open(apkPath)
        } catch (t: Throwable) {
            log("DexKit no se pudo iniciar: ${t.message}")
            return
        }

        try {
            if (config.viewOnce) install("ver una vez") { ViewOnceHook.install(finder, lpparam.classLoader) }
            if (config.hideTyping) install("escribiendo") { TypingHook.install(finder, lpparam.classLoader) }
            if (config.hideLastSeen) install("ultima vez") { LastSeenHook.install(finder, lpparam.classLoader) }
            if (config.hideTicks) install("ticks") { TicksHook.install(finder, lpparam.classLoader) }
            if (config.antiRevokeStatus) install("estados") { StatusAntiRevokeHook.install(finder, lpparam.classLoader) }
        } finally {
            runCatching { finder.close() }
        }
    }

    private fun readConfig(): ModuleConfig {
        val prefs = XSharedPreferences(ModulePrefs.MODULE_PACKAGE, ModulePrefs.PREFS_NAME)
        runCatching { prefs.reload() }
        return ModuleConfig(
            viewOnce = prefs.getBoolean(ModulePrefs.KEY_VIEW_ONCE, true),
            hideTyping = prefs.getBoolean(ModulePrefs.KEY_HIDE_TYPING, true),
            hideLastSeen = prefs.getBoolean(ModulePrefs.KEY_HIDE_LAST_SEEN, true),
            hideTicks = prefs.getBoolean(ModulePrefs.KEY_HIDE_TICKS, true),
            antiRevokeStatus = prefs.getBoolean(ModulePrefs.KEY_ANTI_REVOKE_STATUS, true)
        )
    }

    private fun install(name: String, block: () -> String) {
        try {
            log("${name}: ${block()}")
        } catch (t: Throwable) {
            log("${name} fallo: ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    private fun log(message: String) {
        XposedBridge.log("$TAG $message")
    }

    companion object {
        private const val TAG = "Masap:"
        private const val WHATSAPP = "com.whatsapp"
        private const val WHATSAPP_BUSINESS = "com.whatsapp.w4b"
    }
}
