package com.masap.app.core

import android.content.Context
import com.masap.app.data.MasapDatabase

/** Recursos compartidos que el núcleo entrega a cada plugin. */
class PluginContext(val appContext: Context) {
    val database: MasapDatabase by lazy { MasapDatabase.getInstance(appContext) }
}
