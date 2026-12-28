package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import com.masap.xposed.HookTargets
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType

/**
 * Oculta "escribiendo..." y "grabando audio...".
 *
 * Busca el metodo que envia el aviso de que el usuario escribe (con algun
 * texto de HookTargets.typingAnchors). El tipo 0 es escribir y el tipo 1 es
 * grabar. El gancho anula el envio.
 */
object TypingHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        var target: java.lang.reflect.Method? = null
        var matched = ""
        for (text in HookTargets.typingAnchors) {
            val candidates = find.findMethods {
                matcher {
                    addUsingString(text, StringMatchType.Contains)
                }
            }.mapNotNull { runCatching { it.getMethodInstance(classLoader) }.getOrNull() }

            target = candidates.firstOrNull { method ->
                method.parameterTypes.any {
                    it == Int::class.javaPrimitiveType || it == Int::class.javaObjectType
                }
            }
            if (target != null) {
                matched = text
                break
            }
        }
        val found = target ?: error("no se encontro el metodo de escribiendo")

        XposedBridge.hookMethod(found, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val type = param.args.filterIsInstance<Int>().firstOrNull() ?: return
                if (type == 0 || type == 1) {
                    param.setResult(null)
                }
            }
        })
        return "escribiendo: ${found.declaringClass.name}#${found.name} con \"$matched\""
    }
}
