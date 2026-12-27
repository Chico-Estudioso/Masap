package com.masap.app.plugins.status

import android.app.Activity
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import com.masap.app.core.MasapPlugin
import com.masap.app.core.PluginCategory
import com.masap.app.core.PluginSetup
import com.masap.app.core.SetupAction

/**
 * Plugin guardador de estados.
 *
 * El usuario elige la carpeta oculta `.Statuses` de WhatsApp con el selector de
 * carpetas de Android. Cada vez que la app vuelve a primer plano, el plugin copia
 * a la galería (Pictures/Masap Estados o Movies/Masap Estados) los estados que
 * ya estaban en esa carpeta y que aún no había copiado.
 */
class StatusSaverPlugin : MasapPlugin {

    override val id = ID
    override val name = "Guardador de estados"
    override val description =
        "Copia a tu galería los estados de WhatsApp que ya viste. Elige la carpeta " +
            ".Statuses de WhatsApp y abre Masap para copiarlos."
    override val category = PluginCategory.MEDIA

    override fun setup(context: Context): PluginSetup {
        val prefs = prefs(context)
        val uri = prefs.getString(KEY_URI, null)
        val action = SetupAction.LaunchForResult(openFolderPicker())
        return if (uri == null) {
            PluginSetup(
                statusText = "Sin carpeta elegida.",
                actionLabel = "Elegir carpeta",
                action = action
            )
        } else {
            val count = prefs.getInt(KEY_COUNT, 0)
            PluginSetup(
                statusText = "Carpeta lista. Estados copiados: $count.",
                actionLabel = "Cambiar carpeta",
                action = action
            )
        }
    }

    override fun onSetupResult(context: Context, resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK) return
        val uri = data?.data ?: return
        val flags = data.flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (t: SecurityException) {
            Log.w(TAG, "No se pudo conservar el permiso de la carpeta: ${t.message}")
        }
        prefs(context).edit()
            .putString(KEY_URI, uri.toString())
            .putStringSet(KEY_SEEN, emptySet())
            .apply()
    }

    override fun onForeground(context: Context) {
        sync(context)
    }

    private fun openFolderPicker(): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
            putExtra("android.content.extra.SHOW_ADVANCED", true)
        }

    private fun sync(context: Context) {
        val prefs = prefs(context)
        val uriString = prefs.getString(KEY_URI, null) ?: return
        val tree = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(uriString)) }
            .getOrNull() ?: return
        val seen = (prefs.getStringSet(KEY_SEEN, null) ?: emptySet()).toMutableSet()
        val resolver = context.contentResolver
        var copied = 0

        val files = runCatching { tree.listFiles() }.getOrDefault(emptyArray())
        for (doc in files) {
            if (!doc.isFile) continue
            val fileName = doc.name ?: continue
            val mime = mimeFor(fileName) ?: continue
            val key = "$fileName:${doc.length()}:${doc.lastModified()}"
            if (key in seen) continue
            if (copyToGallery(resolver, doc.uri, fileName, mime)) {
                seen += key
                copied++
            }
        }

        if (copied > 0) {
            prefs.edit()
                .putStringSet(KEY_SEEN, seen)
                .putInt(KEY_COUNT, prefs.getInt(KEY_COUNT, 0) + copied)
                .apply()
        }
    }

    private fun copyToGallery(
        resolver: ContentResolver,
        source: Uri,
        fileName: String,
        mime: String
    ): Boolean {
        val isVideo = mime.startsWith("video/")
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val relativePath = if (isVideo) "Movies/Masap Estados" else "Pictures/Masap Estados"

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val item = runCatching { resolver.insert(collection, values) }.getOrNull() ?: return false
        return try {
            val input = resolver.openInputStream(source) ?: return false
            input.use { sourceStream ->
                val output = resolver.openOutputStream(item) ?: return false
                output.use { out -> sourceStream.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(item, done, null, null)
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "No se pudo copiar $fileName: ${t.message}")
            runCatching { resolver.delete(item, null, null) }
            false
        }
    }

    private fun mimeFor(fileName: String): String? {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".mp4") -> "video/mp4"
            else -> null
        }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val ID = "status_saver"
        private const val TAG = "Masap"
        private const val PREFS_NAME = "masap_status_saver"
        private const val KEY_URI = "tree_uri"
        private const val KEY_SEEN = "copied_files"
        private const val KEY_COUNT = "copied_count"
    }
}
