package org.vulcao.protege.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import org.vulcao.protege.vpn.DnsPreferences
import org.vulcao.protege.vpn.AdBlockVpnService

/**
 * Ao reiniciar o celular, retoma a VPN local somente se o usuário tiver
 * ativado essa opção e o consentimento de VPN continuar válido.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val preferences = DnsPreferences(context)
        if (!preferences.restartOnBoot || !preferences.resumeAfterReboot) return
        if (VpnService.prepare(context) != null) return // sem consentimento: não força
        runCatching { context.startForegroundService(Intent(context, AdBlockVpnService::class.java)) }
    }
}
