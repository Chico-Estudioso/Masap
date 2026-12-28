package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import com.masap.xposed.HookTargets
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType

/**
 * Oculta la ultima vez y el "en linea".
 *
 * Anula el metodo que avisa a los servidores que el usuario esta disponible
 * (con algun texto de HookTargets.lastSeenAnchors). Asi no se envia el cambio
 * de presencia y los contactos ven la ultima vez congelada.
 */
object LastSeenHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        var target: java.lang.reflect.Method? = null
        var matched = ""
        for (text in HookTargets.lastSeenAnchors) {
            target = find.findMethods {
                matcher {
                    addUsingString(text, StringMatchType.Contains)
                }
            }.mapNotNull { runCatching { it.getMethodInstance(classLoader) }.getOrNull() }
                .firstOrNull()
            if (target != null) {
                matched = text
                break
            }
        }
        val found = target ?: error("no se encontro el metodo de ultima vez")

        XposedBridge.hookMethod(found, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.setResult(null)
            }
        })
        return "ultima vez: ${found.declaringClass.name}#${found.name} con \"$matched\""
    }
}
