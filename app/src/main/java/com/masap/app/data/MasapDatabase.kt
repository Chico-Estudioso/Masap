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

/** Un cambio de texto detectado en un mensaje ya guardado. */
data class CapturedEdit(
    val id: Long,
    val chat: String,
    val sender: String,
    val oldText: String,
    val newText: String,
    val editedAt: Long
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
        createEditsTable(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createEditsTable(db)
    }

    private fun createEditsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS edits (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                chat TEXT NOT NULL,
                sender TEXT NOT NULL DEFAULT '',
                old_text TEXT NOT NULL,
                new_text TEXT NOT NULL,
                edited_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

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

    /**
     * Detecta si un mensaje con el mismo chat, remitente y hora cambió de texto.
     * Si es así, guarda el texto anterior en el historial y deja una sola fila
     * con el texto nuevo. Devuelve el cambio o null si no hay cambio.
     */
    @Synchronized
    fun recordEdit(chat: String, sender: String, time: Long, newText: String): CapturedEdit? {
        val db = writableDatabase
        val rows = mutableListOf<CapturedMessage>()
        db.query(
            "messages",
            COLUMNS,
            "chat = ? AND sender = ? AND time = ?",
            arrayOf(chat, sender, time.toString()),
            null,
            null,
            "id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) rows += cursor.toMessage()
        }
        if (rows.isEmpty()) return null
        // Si ya existe una fila con el texto nuevo, el cambio ya se registró.
        if (rows.any { it.text == newText }) return null

        val keep = rows.last()
        val oldText = keep.text
        val now = System.currentTimeMillis()

        for (row in rows) {
            if (row.id != keep.id) db.delete("messages", "id = ?", arrayOf(row.id.toString()))
        }
        val values = ContentValues().apply { put("text", newText) }
        db.update("messages", values, "id = ?", arrayOf(keep.id.toString()))

        val editValues = ContentValues().apply {
            put("chat", chat)
            put("sender", sender)
            put("old_text", oldText)
            put("new_text", newText)
            put("edited_at", now)
        }
        val editId = db.insert("edits", null, editValues)
        bump()
        return CapturedEdit(
            id = editId,
            chat = chat,
            sender = sender,
            oldText = oldText,
            newText = newText,
            editedAt = now
        )
    }

    /** Historial de mensajes editados. Los más recientes primero. */
    fun getEdits(): List<CapturedEdit> {
        val result = mutableListOf<CapturedEdit>()
        readableDatabase.query(
            "edits",
            arrayOf("id", "chat", "sender", "old_text", "new_text", "edited_at"),
            null,
            null,
            null,
            null,
            "edited_at DESC, id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += CapturedEdit(
                    id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    chat = cursor.getString(cursor.getColumnIndexOrThrow("chat")),
                    sender = cursor.getString(cursor.getColumnIndexOrThrow("sender")),
                    oldText = cursor.getString(cursor.getColumnIndexOrThrow("old_text")),
                    newText = cursor.getString(cursor.getColumnIndexOrThrow("new_text")),
                    editedAt = cursor.getLong(cursor.getColumnIndexOrThrow("edited_at"))
                )
            }
        }
        return result
    }

    @Synchronized
    fun clearEdits() {
        writableDatabase.delete("edits", null, null)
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
        private const val DB_VERSION = 2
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
