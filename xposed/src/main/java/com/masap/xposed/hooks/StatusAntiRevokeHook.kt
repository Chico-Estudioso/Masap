package com.masap.xposed.hooks

import com.masap.xposed.DexFinder
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import org.luckypray.dexkit.query.enums.StringMatchType
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/**
 * Evita que desaparezcan los estados borrados por su autor.
 *
 * Busca la clase que procesa el borrado de estados (RevokeStatusManager) y su
 * metodo que marca el resultado. El gancho devuelve "no guardado" para que
 * WhatsApp no quite el estado de la lista local.
 */
object StatusAntiRevokeHook {

    private const val DIDNT_STORE_INT = 3

    fun install(find: DexFinder, classLoader: ClassLoader): String {
        val statusKeyClass = find.findClasses {
            matcher {
                addUsingString("Key(id=")
                addUsingString("senderJid")
            }
        }.firstOrNull()?.getInstance(classLoader)
            ?: error("no se encontro la clave de estado")

        val revokeClass = find.findClasses {
            matcher {
                anyOf {
                    match { usingStrings("RevokeStatusManager/failed") }
                    match {
                        addUsingString(
                            "RevokeStatusManager/cannot resolve authenticated revoke poster",
                            StringMatchType.StartsWith
                        )
                    }
                }
            }
        }.firstOrNull()?.getInstance(classLoader)
            ?: error("no se encontro RevokeStatusManager")

        val candidates = revokeClass.declaredMethods.filter { method ->
            (Enum::class.java.isAssignableFrom(method.returnType) ||
                method.returnType == Int::class.javaObjectType) &&
                method.parameterTypes.count { statusKeyClass.isAssignableFrom(it) } >= 2
        }
        val target = candidates.firstOrNull { Modifier.isStatic(it.modifiers) }
            ?: candidates.firstOrNull()
            ?: error("no se encontro el metodo de borrado de estados")

        XposedBridge.hookMethod(target, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                param.setResult(didntStoreValue(target))
            }
        })
        return "anti-borrado de estados: ${target.declaringClass.name}#${target.name}"
    }

    private fun didntStoreValue(method: Method): Any? {
        val type = method.returnType
        return when {
            type.isEnum -> {
                val constants = type.enumConstants?.filterIsInstance<Enum<*>>().orEmpty()
                constants.firstOrNull { it.name == "DIDNT_STORE" }
                    ?: constants.getOrNull(DIDNT_STORE_INT)
                    ?: constants.lastOrNull()
            }
            type == Int::class.javaObjectType -> DIDNT_STORE_INT
            type == Int::class.javaPrimitiveType -> 0
            type == Boolean::class.javaPrimitiveType || type == Boolean::class.javaObjectType -> false
            else -> null
        }
    }
}
