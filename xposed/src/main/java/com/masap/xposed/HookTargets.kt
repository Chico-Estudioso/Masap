package com.masap.xposed

/**
 * Textos y nombres internos de WhatsApp que usan los ganchos para encontrar
 * sus objetivos con DexKit.
 *
 * Si WhatsApp cambia su codigo y un gancho deja de funcionar, agrega aqui
 * textos nuevos al principio de la lista correspondiente. Los ganchos prueban
 * cada valor en orden y usan el primero que encuentre algo. No hace falta
 * tocar el codigo de los ganchos.
 */
object HookTargets {

    /** Texto de la consulta que guarda el estado "visto" de ver una vez. */
    val viewOnceAnchors = listOf(
        "INSERT_VIEW_ONCE_SQL"
    )

    /** Texto del metodo que envia el aviso de "escribiendo..." o "grabando...". */
    val typingAnchors = listOf(
        "HandleMeComposing/sendComposing"
    )

    /** Texto del metodo que envia el cambio de presencia (ultima vez / en linea). */
    val lastSeenAnchors = listOf(
        "presencestatemanager/setAvailable/new-state"
    )

    /** Final del nombre de la clase del trabajo que envia la confirmacion de lectura. */
    val readReceiptJobClassSuffixes = listOf(
        "SendReadReceiptJob"
    )

    /** Texto exacto del metodo que envia el recibo dentro de esa clase. */
    val receiptMethodStrings = listOf(
        "receipt"
    )

    /** Textos que identifican la clase de la clave de un estado. */
    val statusKeyStrings = listOf(
        "Key(id=",
        "senderJid"
    )

    /** Textos que identifican la clase que procesa el borrado de estados. */
    val revokeStatusStrings = listOf(
        "RevokeStatusManager/failed",
        "RevokeStatusManager/cannot resolve authenticated revoke poster"
    )
}
