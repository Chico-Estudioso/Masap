package com.masap.xposed

data class ModuleConfig(
    val viewOnce: Boolean,
    val hideTyping: Boolean,
    val hideLastSeen: Boolean,
    val hideTicks: Boolean,
    val antiRevokeStatus: Boolean
)

object ModulePrefs {
    const val MODULE_PACKAGE = "com.masap.xposed"
    const val PREFS_NAME = "masap_xposed"

    const val KEY_VIEW_ONCE = "view_once"
    const val KEY_HIDE_TYPING = "hide_typing"
    const val KEY_HIDE_LAST_SEEN = "hide_last_seen"
    const val KEY_HIDE_TICKS = "hide_ticks"
    const val KEY_ANTI_REVOKE_STATUS = "anti_revoke_status"
}
