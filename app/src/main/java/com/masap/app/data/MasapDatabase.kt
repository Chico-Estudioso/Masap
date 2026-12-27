package com.masap.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow

/** Un mensaje capturado de una notificación de WhatsApp. */
data class CapturedMessage(
    val id: Long,
    val chat: String,
    val sender: String,
    val text: String,
    val time: Long,
    val capturedAt: Long,
    val deleted: Boolean,
    val deletedAt: Long?
)

/** Base de datos local de Masap. Guarda los mensajes capturados por los plugins. */
class MasapDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    /** Cambia cada vez que se escribe en la base. La interfaz lo observa para refrescarse. */
    val dataVersion = MutableStateFlow(0)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                chat TEXT NOT NULL,
                sender TEXT NOT NULL DEFAULT '',
                text TEXT NOT NULL,
                time INTEGER NOT NULL,
                captured_at INTEGER NOT NULL,
                deleted INTEGER NOT NULL DEFAULT 0,
                deleted_at INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE UNIQUE INDEX idx_messages_unique ON messages(chat, sender, text, time)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Guarda un mensaje. Devuelve false si ya existía. */
    @Synchronized
    fun addMessage(chat: String, sender: String, text: String, time: Long): Boolean {
        val values = ContentValues().apply {
            put("chat", chat)
            put("sender", sender)
            put("text", text)
            put("time", time)
            put("captured_at", System.currentTimeMillis())
            put("deleted", 0)
        }
        val row = writableDatabase.insertWithOnConflict(
            "messages", null, values, SQLiteDatabase.CONFLICT_IGNORE
        )
        if (row != -1L) {
            bump()
            return true
        }
        return false
    }

    /**
     * Marca como borrado el último mensaje no borrado de un chat y remitente.
     * Devuelve el mensaje original o null si no hay ninguno guardado.
     */
    @Synchronized
    fun markLatestDeleted(chat: String, sender: String): CapturedMessage? {
        val db = writableDatabase
        var found: CapturedMessage? = null
        db.query(
            "messages",
            COLUMNS,
            "chat = ? AND sender = ? AND deleted = 0",
            arrayOf(chat, sender),
            null,
            null,
            "id DESC",
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) found = cursor.toMessage()
        }
        val target = found ?: return null
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("deleted", 1)
            put("deleted_at", now)
        }
        db.update("messages", values, "id = ?", arrayOf(target.id.toString()))
        bump()
        return target.copy(deleted = true, deletedAt = now)
    }

    /** Mensajes que estaban guardados y su remitente borró. Los más recientes primero. */
    fun getDeletedMessages(): List<CapturedMessage> {
        val result = mutableListOf<CapturedMessage>()
        readableDatabase.query(
            "messages",
            COLUMNS,
            "deleted = 1",
            null,
            null,
            null,
            "deleted_at DESC, id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) result += cursor.toMessage()
        }
        return result
    }

    @Synchronized
    fun clearDeleted() {
        writableDatabase.delete("messages", "deleted = 1", null)
        bump()
    }

    private fun bump() {
        dataVersion.value = dataVersion.value + 1
    }

    private fun Cursor.toMessage() = CapturedMessage(
        id = getLong(getColumnIndexOrThrow("id")),
        chat = getString(getColumnIndexOrThrow("chat")),
        sender = getString(getColumnIndexOrThrow("sender")),
        text = getString(getColumnIndexOrThrow("text")),
        time = getLong(getColumnIndexOrThrow("time")),
        capturedAt = getLong(getColumnIndexOrThrow("captured_at")),
        deleted = getInt(getColumnIndexOrThrow("deleted")) == 1,
        deletedAt = if (isNull(getColumnIndexOrThrow("deleted_at"))) null
        else getLong(getColumnIndexOrThrow("deleted_at"))
    )

    companion object {
        private const val DB_NAME = "masap.db"
        private const val DB_VERSION = 1
        private val COLUMNS = arrayOf(
            "id", "chat", "sender", "text", "time", "captured_at", "deleted", "deleted_at"
        )

        @Volatile
        private var instance: MasapDatabase? = null

        fun getInstance(context: Context): MasapDatabase =
            instance ?: synchronized(this) {
                instance ?: MasapDatabase(context).also { instance = it }
            }
    }
}
