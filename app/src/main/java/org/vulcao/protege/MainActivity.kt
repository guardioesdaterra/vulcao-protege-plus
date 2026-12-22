package org.vulcao.protege

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.vulcao.protege.monitor.Alerts
import org.vulcao.protege.risk.RiskStore
import org.vulcao.protege.vpn.AdBlockVpnService

/**
 * Tela única, fonte grande, poucos botões, linguagem simples.
 * Pensada para uma pessoa idosa usar sem medo — e para um familiar
 * configurar em dois minutos.
 */
class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var riskText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Alerts.ensureChannels(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }

        root.addView(bigText("🛡️ VULCÃO PROTEGE+", 34f, bold = true))
        root.addView(bigText(
            "Proteção contra anúncios abusivos e golpes, " +
                "feita para cuidar de quem a gente ama.",
            20f
        ))

        statusText = bigText("", 20f)
        root.addView(statusText)

        root.addView(bigButton("1) Ativar proteção contra anúncios") {
            val consent = VpnService.prepare(this)
            if (consent != null) {
                @Suppress("DEPRECATION")
                startActivityForResult(consent, REQUEST_VPN)
            } else {
                startVpn()
            }
        })
        root.addView(bigButton("Desativar proteção contra anúncios") {
            startService(
                Intent(this, AdBlockVpnService::class.java)
                    .setAction(AdBlockVpnService.ACTION_STOP)
            )
            toast("Proteção contra anúncios desligada.")
            refreshStatus()
        })

        root.addView(bigButton("2) Ativar alerta de golpes") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_ALERTS)
            } else {
                openNotificationAccessSettings()
            }
        })

        root.addView(bigText(
            "Se aparecer um alerta vermelho, NÃO clique na notificação " +
                "suspeita. Chame um familiar.",
            20f, bold = true
        ))

        riskText = bigText("", 19f)
        root.addView(riskText)

        root.addView(bigButton("O último aplicativo é confiável") { feedback(suspicious = false) })
        root.addView(bigButton("O último aplicativo é suspeito") { feedback(suspicious = true) })

        root.addView(bigText(
            "Privacidade: o texto das notificações é analisado neste celular, " +
                "sem ser gravado ou enviado. O filtro envia as consultas DNS permitidas " +
                "ao resolvedor público da Cloudflare, sem criptografia. " +
                "Não há conta, anúncio nem rastreador no app.\n\n" +
                "Honestidade: nenhum aplicativo bloqueia 100% dos anúncios " +
                "sem root. Este tenta ao máximo e avisa quando algo parece golpe.",
            17f
        ))

        setContentView(ScrollView(this).apply { addView(root) })
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    @Deprecated("Mantido simples e sem AndroidX de propósito")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VPN && resultCode == RESULT_OK) startVpn()
        refreshStatus()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_ALERTS) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            openNotificationAccessSettings()
        } else {
            toast("Sem permissão para mostrar notificações, os alertas não aparecem.")
        }
    }

    private fun openNotificationAccessSettings() {
        toast("Na próxima tela, toque em VULCÃO PROTEGE+ e permita o acesso.")
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun startVpn() {
        RiskStore(this).restartProtectionOnBoot = true
        startService(Intent(this, AdBlockVpnService::class.java))
        toast("Proteção ligada. Anúncios e rastreadores serão bloqueados.")
        refreshStatus()
    }

    private fun feedback(suspicious: Boolean) {
        val store = RiskStore(this)
        val pkg = store.lastPackage()
        if (pkg == null) {
            toast("Ainda não há aplicativo avaliado.")
            return
        }
        val scorer = store.scorer()
        val result = scorer.learnFromFeedback(store.signalsFor(pkg), suspicious)
        store.saveScorer(scorer)
        toast(
            if (suspicious) "Entendido: vamos ficar mais atentos a esse tipo de aplicativo."
            else "Entendido: esse aplicativo é confiável."
        )
        riskText.text = "Último aplicativo avaliado: risco ${result.score}/100 " +
            "(${result.level.labelPtBr})."
    }

    private fun refreshStatus() {
        val vpnNeedsConsent = VpnService.prepare(this) != null
        statusText.text = if (vpnNeedsConsent) {
            "Estado: proteção contra anúncios DESLIGADA.\nToque no botão 1 para ligar."
        } else {
            "Estado: permissão de proteção concedida.\n" +
                "Se o escudo estiver na barra do topo, está protegendo."
        }
        val store = RiskStore(this)
        val pkg = store.lastPackage()
        riskText.text = if (pkg == null) {
            "Nenhum aplicativo novo avaliado ainda."
        } else {
            val risk = store.scorer().score(store.signalsFor(pkg))
            "Último aplicativo observado: risco ${risk.score}/100 " +
                "(${risk.level.labelPtBr}).\n" +
                risk.reasonsPtBr.joinToString("\n") { "• $it" }
        }
    }

    private fun bigText(text: String, sizeSp: Float, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(Color.rgb(0x2B, 0x1A, 0x12))
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, 18, 0, 18)
            gravity = Gravity.START
        }

    private fun bigButton(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 21f
            minHeight = 160 // alvo de toque grande, mão trêmula agradece
            setPadding(24, 24, 24, 24)
            setOnClickListener { onClick() }
        }

    private fun toast(message: String) =
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val REQUEST_VPN = 10
        private const val REQUEST_ALERTS = 11
    }
}
