package org.vulcao.protege.monitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.vulcao.protege.risk.AppSignals
import org.vulcao.protege.risk.RiskLevel
import org.vulcao.protege.risk.RiskStore

/**
 * Monitor de instalação: avisa quando um aplicativo novo entra no aparelho,
 * venha da Play Store ou de fora dela (sideload). Não impede a instalação
 * (o Android não permite a um app comum fazer isso) — ele informa e pontua.
 */
class InstallMonitorReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_PACKAGE_ADDED &&
            intent.action != Intent.ACTION_PACKAGE_REPLACED
        ) return
        // Atualização do próprio app / substituição simples: só pacote novo interessa.
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false) &&
            intent.action == Intent.ACTION_PACKAGE_ADDED
        ) return

        val pkg = intent.data?.schemeSpecificPart ?: return
        if (pkg == context.packageName) return

        val pm = context.packageManager
        val installer = installerOf(context, pkg)
        val trusted = installer in TRUSTED_INSTALLERS
        val dangerous = dangerousPermissionsOf(context, pkg)
        val label = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        }.getOrDefault(pkg)

        val signals = AppSignals(
            packageName = pkg,
            dangerousPermissions = dangerous.size,
            trustedInstaller = trusted,
            unknownInstaller = installer == null,
        )
        val store = RiskStore(context)
        store.recordInstall(signals)
        val risk = store.scorer().score(signals)

        val originText = when {
            trusted -> "veio da loja oficial"
            installer == null -> "veio de origem desconhecida, fora da loja oficial"
            else -> "não veio da Play Store (instalado por outro aplicativo)"
        }
        val permText = if (dangerous.isEmpty()) ""
        else " Ele pede permissões perigosas: ${dangerous.joinToString(", ")}."

        // Só interrompe a pessoa se houver motivo; instalação normal é silenciosa
        // no histórico, para o alerta continuar significando alguma coisa.
        if (risk.level != RiskLevel.BAIXO || !trusted) {
            Alerts.show(
                context,
                id = 1000 + (pkg.hashCode() and 0x3FF),
                title = if (risk.level == RiskLevel.ALTO)
                    "⚠️ Aplicativo novo pode ser perigoso"
                else "Aplicativo novo instalado",
                body = "\"$label\" foi instalado e $originText.$permText " +
                    "Risco: ${risk.score}/100. Se não foi você que instalou, " +
                    "não abra e peça ajuda a um familiar."
            )
        }
    }

    private fun installerOf(context: Context, pkg: String): String? =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(pkg)
            }
        }.getOrNull()

    private fun dangerousPermissionsOf(context: Context, pkg: String): List<String> {
        val requested = runCatching {
            context.packageManager
                .getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)
                .requestedPermissions?.toList().orEmpty()
        }.getOrDefault(emptyList())
        return DANGEROUS.entries
            .filter { (permission, _) -> permission in requested }
            .map { it.value }
    }

    companion object {
        // Instalador do sistema (packageinstaller) NÃO é confiável por si:
        // é o caminho típico do sideload, então conta como origem não oficial.
        private val TRUSTED_INSTALLERS = setOf(
            "com.android.vending",  // Google Play Store
            "org.fdroid.fdroid",    // F-Droid (loja de código aberto)
        )

        // Permissão técnica -> explicação que a avó entende.
        private val DANGEROUS = mapOf(
            "android.permission.READ_SMS" to "ler mensagens SMS",
            "android.permission.RECEIVE_SMS" to "receber SMS",
            "android.permission.SEND_SMS" to "enviar SMS",
            "android.permission.BIND_ACCESSIBILITY_SERVICE" to "controlar a tela (acessibilidade)",
            "android.permission.SYSTEM_ALERT_WINDOW" to "aparecer por cima de outros aplicativos",
            "android.permission.REQUEST_INSTALL_PACKAGES" to "instalar outros aplicativos",
            "android.permission.READ_CONTACTS" to "ler contatos",
            "android.permission.RECORD_AUDIO" to "gravar áudio",
            "android.permission.CAMERA" to "usar a câmera",
            "android.permission.ACCESS_FINE_LOCATION" to "saber sua localização exata",
            "android.permission.READ_CALL_LOG" to "ler histórico de chamadas",
            "android.permission.CALL_PHONE" to "fazer ligações",
        )
    }
}
