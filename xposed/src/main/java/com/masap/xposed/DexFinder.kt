package com.masap.xposed

import org.luckypray.dexkit.DexKitBridge
import org.luckypray.dexkit.query.FindClass
import org.luckypray.dexkit.query.FindMethod
import org.luckypray.dexkit.result.ClassDataList
import org.luckypray.dexkit.result.MethodDataList

/**
 * Envoltorio sobre DexKit. Busca clases y metodos de WhatsApp por sus textos
 * internos, porque los nombres de clases cambian en cada version.
 */
class DexFinder private constructor(private val bridge: DexKitBridge) : AutoCloseable {

    fun findMethods(query: FindMethod.() -> Unit): MethodDataList =
        bridge.findMethod(FindMethod.create().apply(query))

    fun findClasses(query: FindClass.() -> Unit): ClassDataList =
        bridge.findClass(FindClass.create().apply(query))

    override fun close() {
        bridge.close()
    }

    companion object {
        fun open(apkPath: String): DexFinder {
            System.loadLibrary("dexkit")
            return DexFinder(DexKitBridge.create(apkPath))
        }
    }
}
