package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType

/**
 * Oculta "escribiendo..." y "grabando audio...".
 *
 * Busca el metodo que envia el aviso de que el usuario escribe
 * (HandleMeComposing/sendComposing). El tipo 0 es escribir y el tipo 1 es
 * grabar. El gancho anula el envio.
 */
object TypingHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        val candidates = find.findMethods {
            matcher {
                addUsingString("HandleMeComposing/sendComposing", StringMatchType.Contains)
            }
        }.mapNotNull { runCatching { it.getMethodInstance(classLoader) }.getOrNull() }

        val target = candidates.firstOrNull { method ->
            method.parameterTypes.any {
                it == Int::class.javaPrimitiveType || it == Int::class.javaObjectType
            }
        } ?: error("no se encontro el metodo de escribiendo")

        XposedBridge.hookMethod(target, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val type = param.args.filterIsInstance<Int>().firstOrNull() ?: return
                if (type == 0 || type == 1) {
                    param.setResult(null)
                }
            }
        })
        return "escribiendo: ${target.declaringClass.name}#${target.name}"
    }
}
