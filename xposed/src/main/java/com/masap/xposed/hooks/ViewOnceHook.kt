package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import com.masap.xposed.HookTargets
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType
import org.luckypray.dexkit.result.MethodData
import java.lang.reflect.Method

/**
 * Ver una vez sin limite.
 *
 * WhatsApp guarda el estado "ya visto" de un mensaje de ver una vez. La
 * consulta busca el metodo que escribe ese estado (marcado con un texto de
 * HookTargets.viewOnceAnchors) y luego busca las clases que implementan la
 * interfaz que usa para cambiarlo. El gancho cambia el valor 1 (visto) por
 * 0 (no visto).
 */
object ViewOnceHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        var anchor: MethodData? = null
        var matched = ""
        for (text in HookTargets.viewOnceAnchors) {
            anchor = find.findMethods {
                matcher {
                    addUsingString(text, StringMatchType.Contains)
                }
            }.firstOrNull()
            if (anchor != null) {
                matched = text
                break
            }
        }
        val found = anchor ?: error("no se encontro el metodo de ver una vez")

        val targets = LinkedHashSet<Method>()
        for (invoked in found.invokes) {
            val method = runCatching { invoked.getMethodInstance(classLoader) }.getOrNull() ?: continue
            val iface = method.declaringClass
            if (!iface.isInterface || iface.methods.size != 2) continue

            val implementations = find.findClasses {
                matcher {
                    addInterface(iface.name)
                }
            }
            for (classData in implementations) {
                val clazz = runCatching { classData.getInstance(classLoader) }.getOrNull() ?: continue
                for (candidate in clazz.declaredMethods) {
                    if (candidate.parameterCount == 1 &&
                        candidate.parameterTypes[0] == Int::class.javaPrimitiveType &&
                        candidate.returnType == Void.TYPE
                    ) {
                        targets.add(candidate)
                    }
                }
            }
            if (targets.isNotEmpty()) break
        }

        if (targets.isEmpty()) error("no se encontraron metodos de ver una vez")

        val hook = object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                val value = param.args.getOrNull(0) as? Int ?: return
                if (value == 1) {
                    param.args[0] = 0
                }
            }
        }
        for (target in targets) {
            XposedBridge.hookMethod(target, hook)
        }
        return "ver una vez: ${targets.size} metodo(s) con \"$matched\""
    }
}
