package org.vulcao.protege.vpn

import android.content.Context

/** Preferências locais. A versão antiga armava o boot sem uma escolha explícita. */
class DnsPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("protege_dns", Context.MODE_PRIVATE)

    var blockTrackers: Boolean
        get() = prefs.getBoolean("block_trackers", true)
        set(value) = prefs.edit().putBoolean("block_trackers", value).apply()

    var restartOnBoot: Boolean
        get() = prefs.getBoolean("restart_on_boot", false)
        set(value) = prefs.edit().putBoolean("restart_on_boot", value).apply()

    var resumeAfterReboot: Boolean
        get() = prefs.getBoolean("resume_after_reboot", false)
        set(value) = prefs.edit().putBoolean("resume_after_reboot", value).apply()
}
