package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import com.masap.xposed.HookTargets
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType

/**
 * Oculta los ticks azules (confirmacion de lectura).
 *
 * Busca la clase del trabajo que envia la confirmacion de lectura
 * (algun sufijo de HookTargets.readReceiptJobClassSuffixes) y anula su metodo
 * de envio (el que usa algun texto de HookTargets.receiptMethodStrings).
 * WhatsApp no manda el aviso de lectura y los ticks se quedan grises.
 */
object TicksHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        var jobClass = find.findClasses {
            matcher {
                for (suffix in HookTargets.readReceiptJobClassSuffixes) {
                    className(suffix, StringMatchType.EndsWith)
                }
            }
        }.firstOrNull() ?: error("no se encontro la clase de ticks")

        var matched = ""
        var methods = emptyList<org.luckypray.dexkit.result.MethodData>()
        for (text in HookTargets.receiptMethodStrings) {
            val query = {
                jobClass.findMethod { matcher { addUsingString(text, StringMatchType.Equals) } }
            }
            var result = query()
            if (result.isEmpty()) {
                val parent = jobClass.superClass
                if (parent != null) {
                    result = parent.findMethod { matcher { addUsingString(text, StringMatchType.Equals) } }
                }
            }
            if (result.isNotEmpty()) {
                methods = result
                matched = text
                break
            }
        }
        if (methods.isEmpty()) error("no se encontro el metodo de envio de recibos")

        val target = methods.first().getMethodInstance(classLoader)
        XposedBridge.hookMethod(target, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.setResult(null)
            }
        })
        return "ticks: ${target.declaringClass.name}#${target.name} con \"$matched\""
    }
}
