package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType

/**
 * Oculta los ticks azules (confirmacion de lectura).
 *
 * Busca la clase del trabajo que envia la confirmacion de lectura
 * (SendReadReceiptJob) y anula su metodo de envio (el que usa el texto
 * "receipt"). WhatsApp no manda el aviso de lectura y los ticks se quedan grises.
 */
object TicksHook {

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        val jobClass = find.findClasses {
            matcher {
                className("SendReadReceiptJob", StringMatchType.EndsWith)
            }
        }.firstOrNull() ?: error("no se encontro SendReadReceiptJob")

        val query = {
            jobClass.findMethod { matcher { addUsingString("receipt", StringMatchType.Equals) } }
        }
        val methods = query().ifEmpty {
            val parent = jobClass.superClass ?: return@ifEmpty query()
            parent.findMethod { matcher { addUsingString("receipt", StringMatchType.Equals) } }
        }
        if (methods.isEmpty()) error("no se encontro el metodo de envio de recibos")

        val target = methods.first().getMethodInstance(classLoader)
        XposedBridge.hookMethod(target, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.setResult(null)
            }
        })
        return "ticks: ${target.declaringClass.name}#${target.name}"
    }
}
