package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType

/**
 * Oculta la ultima vez y el "en linea".
 *
 * Anula el metodo que avisa a los servidores que el usuario esta disponible
 * (presencestatemanager/setAvailable/new-state). Asi no se envia el cambio de
 * presencia y los contactos ven la ultima vez congelada.
 */
object LastSeenHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        val target = find.findMethods {
            matcher {
                addUsingString("presencestatemanager/setAvailable/new-state", StringMatchType.Contains)
            }
        }.mapNotNull { runCatching { it.getMethodInstance(classLoader) }.getOrNull() }
            .firstOrNull() ?: error("no se encontro el metodo de ultima vez")

        XposedBridge.hookMethod(target, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.setResult(null)
            }
        })
        return "ultima vez: ${target.declaringClass.name}#${target.name}"
    }
}
