package org.vulcao.protege

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.vulcao.protege.monitor.Alerts
import org.vulcao.protege.monitor.AntiGolpeRules
import org.vulcao.protege.monitor.ScamNotificationListener
import org.vulcao.protege.risk.RiskStore
import org.vulcao.protege.vpn.AdBlockVpnService
import org.vulcao.protege.vpn.DnsFilter
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var volcano: VolcanoView
    private lateinit var headline: TextView
    private lateinit var summary: TextView
    private lateinit var vpnState: TextView
    private lateinit var vpnButton: Button
    private lateinit var alertState: TextView
    private lateinit var alertButton: Button
    private lateinit var riskState: TextView
    private lateinit var riskButtons: LinearLayout
    private var pendingVpn: Boolean? = null
    private var until = 0L
    private var lastUiState: List<Any>? = null
    private val refresh = object : Runnable {
        override fun run() { refreshStatus(); ui.postDelayed(this, 700) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Alerts.ensureChannels(this)
        val root = column().apply { setPadding(dp(22), dp(13), dp(22), dp(40)) }
        val brand = label("VULCÃO PROTEGE+", 14f, ORANGE, true).apply { letterSpacing = .15f }
        root.addView(brand)
        root.addView(rule(), space(14, 1))

        volcano = VolcanoView(this)
        root.addView(volcano, space(12, 151))
        headline = label("", 29f, WHITE, true, center = true).apply {
            accessibilityHeading(this)
        }
        root.addView(headline, space(0))
        summary = label("", 16f, MUTED, center = true)
        root.addView(summary, space(5))
        root.addView(action("Testar agora", quiet = true) { findViewById<View>(TEST_SECTION_ID).requestFocus(); scrollToTests() }, space(12))

        root.addView(sectionTitle("Suas proteções"), space(23))
        root.addView(rule(), space(9, 1))
        val dns = column()
        dns.addView(label("Filtro de anúncios", 20f, WHITE, true))
        vpnState = label("", 15f, MUTED, true)
        dns.addView(vpnState, space(3))
        dns.addView(label("A VPN local filtra domínios de anúncios e rastreadores. Ligado indica que o túnel está aberto, não que todo anúncio foi bloqueado.", 16f, MUTED), space(6))
        vpnButton = action("", quiet = false) {
            if (AdBlockVpnService.isTunnelActive) requestStop() else requestStart()
        }
        dns.addView(vpnButton, space(10))
        root.addView(dns, space(14))

        root.addView(rule(), space(15, 1))
        val alerts = column()
        alerts.addView(label("Alertas de golpe", 20f, WHITE, true))
        alertState = label("", 15f, MUTED, true)
        alerts.addView(alertState, space(3))
        alerts.addView(label("Lê o título e o texto das notificações com sua permissão. Nunca apaga a notificação original.", 16f, MUTED), space(6))
        alertButton = action("", quiet = true) { configureAlerts() }
        alerts.addView(alertButton, space(10))
        root.addView(alerts, space(14))

        root.addView(rule(), space(15, 1))
        root.addView(label("Apps recém-instalados", 20f, WHITE, true), space(14))
        root.addView(label("Cobertura limitada. Só avalia quando o Android avisa da instalação e libera os dados do app. Não impede instalações.", 16f, MUTED), space(6))
        riskState = label("", 15f, MUTED)
        root.addView(riskState, space(8))
        riskButtons = column().apply {
            addView(action("Marcar último app como confiável", quiet = true) { feedback(false) }, space(8))
            addView(action("Marcar último app como suspeito", quiet = true) { feedback(true) }, space(8))
        }
        root.addView(riskButtons)

        val tests = sectionTitle("Teste você mesmo").apply { id = TEST_SECTION_ID; isFocusableInTouchMode = true }
        root.addView(tests, space(28))
        root.addView(label("Exemplos sem links, pagamentos ou leitura de notificações reais.", 16f, MUTED), space(6))
        root.addView(disclosure("01  Simular um aviso de golpe", """Exemplo fictício: “Seu celular está com vírus. Clique aqui imediatamente.”

O teste roda a mesma regra usada nas notificações. Se o Android permitir, você também verá um aviso marcado “TESTE”. Isso não testa se o app recebe notificações de outros apps.""", "Rodar simulação", ::simulateAlert), space(11))
        root.addView(disclosure("02  Conferir o filtro de anúncios", """1. Toque em “Testar a lista DNS”. O teste compara um domínio de anúncio cadastrado e um domínio de exemplo. Não abre sites nem envia consultas.

2. Para conferir o túnel, ligue o filtro e veja “Ligado” aqui e a VPN do Vulcão nas configurações do Android. Depois desligue: o estado deve voltar a “Desligado”. Isso não mede quantos anúncios somem.""", "Testar a lista DNS", ::testDns), space(8))
        root.addView(disclosure("03  Entender um aviso real", """Se aparecer um aviso de golpe, não toque na mensagem suspeita. Abra o app oficial por conta própria ou fale com alguém de confiança. Um aviso é um sinal para verificar, não prova de golpe. A ausência de aviso não prova que uma mensagem é segura."""), space(8))

        root.addView(sectionTitle("O que fica de fora"), space(28))
        root.addView(label("Não é antivírus. Não bloqueia todo anúncio, inclusive quando ele vem do mesmo domínio que o conteúdo. Apps com DNS criptografado próprio podem ignorar o filtro. O Android usa uma VPN por vez.", 16f, MUTED), space(7))
        root.addView(disclosure("Privacidade", """O app não tem conta ou métricas. O texto das notificações é analisado no celular e não é salvo nem enviado. As consultas DNS permitidas seguem, sem criptografia, para o resolvedor público da Cloudflare (1.1.1.1)."""), space(15))
        setContentView(ScrollView(this).apply {
            id = SCROLL_ID
            setBackgroundColor(Color.BLACK)
            addView(root)
        })
        refreshStatus()
    }

    override fun onResume() { super.onResume(); ui.post(refresh) }
    override fun onPause() { ui.removeCallbacks(refresh); super.onPause() }

    @Deprecated("Usa a API do Android sem AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_VPN && resultCode == RESULT_OK) startVpn()
        refreshStatus()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_ALERTS && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED && !listenerAccess()) {
            openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        refreshStatus()
    }

    private fun listenerAccess(): Boolean {
        val listener = ComponentName(this, ScamNotificationListener::class.java)
        return if (Build.VERSION.SDK_INT >= 27) manager().isNotificationListenerAccessGranted(listener)
        else Settings.Secure.getString(contentResolver, "enabled_notification_listeners").orEmpty()
            .split(':').any { ComponentName.unflattenFromString(it) == listener }
    }
    private fun canPost(): Boolean = manager().areNotificationsEnabled() &&
        manager().getNotificationChannel(Alerts.CHANNEL_ALERTS)?.importance?.let { it != NotificationManager.IMPORTANCE_NONE } == true
    private fun manager() = getSystemService(NotificationManager::class.java)!!

    private fun configureAlerts() {
        when {
            !canPost() && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                (!getPreferences(MODE_PRIVATE).getBoolean("asked-alerts", false) || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) -> {
                getPreferences(MODE_PRIVATE).edit().putBoolean("asked-alerts", true).apply()
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQUEST_ALERTS)
            }
            !canPost() -> openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
            else -> openSettings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }

    private fun openSettings(intent: Intent) {
        runCatching { startActivity(intent) }.onFailure { toast("Abra as configurações do Android e procure por notificações.") }
    }

    @Suppress("DEPRECATION")
    private fun requestStart() {
        runCatching {
            val consent = VpnService.prepare(this)
            if (consent == null) startVpn() else startActivityForResult(consent, REQUEST_VPN)
        }.onFailure { toast("Não foi possível abrir a configuração da VPN.") }
    }

    private fun startVpn() {
        runCatching {
            startForegroundService(Intent(this, AdBlockVpnService::class.java))
            RiskStore(this).restartProtectionOnBoot = true
            waitForTunnel(true)
        }.onFailure { toast("Não foi possível ligar a VPN.") }
    }

    private fun requestStop() {
        RiskStore(this).restartProtectionOnBoot = false
        startService(Intent(this, AdBlockVpnService::class.java).setAction(AdBlockVpnService.ACTION_STOP))
        waitForTunnel(false)
    }

    private fun waitForTunnel(expected: Boolean) {
        pendingVpn = expected
        until = android.os.SystemClock.elapsedRealtime() + 7_000
        refreshStatus()
    }

    private fun refreshStatus() {
        val dnsOn = AdBlockVpnService.isTunnelActive
        if (pendingVpn == dnsOn) pendingVpn = null
        if (pendingVpn != null && android.os.SystemClock.elapsedRealtime() >= until) {
            toast(if (pendingVpn == true) "O filtro não ligou. Verifique se há outra VPN ativa." else "O filtro ainda está ativo.")
            pendingVpn = null
        }
        val access = listenerAccess()
        val post = canPost()
        val connected = access && ScamNotificationListener.connected
        val alertsOn = connected && post
        val store = RiskStore(this)
        val pkg = store.lastPackage()
        val active = listOf(dnsOn, alertsOn).count { it }
        val risk = pkg?.let { store.scorer().score(store.signalsFor(it)) }
        val snapshot = listOf(dnsOn, access, post, connected, pendingVpn ?: "idle", risk ?: "none")
        if (snapshot == lastUiState) return
        lastUiState = snapshot
        volcano.show(active > 0)
        headline.text = when (active) { 2 -> "Proteções ligadas"; 1 -> "Proteção parcial"; else -> "Proteções desligadas" }
        headline.setTextColor(if (active > 0) ORANGE else WHITE)
        summary.text = when (active) {
            2 -> "Filtro DNS e alertas de golpe ativos."
            1 -> if (dnsOn) "Só o filtro DNS está ativo." else "Só os alertas de golpe estão ativos."
            else -> "Ligue o filtro ou configure os alertas abaixo."
        }
        vpnState.text = when (pendingVpn) { true -> "Ligando…"; false -> "Desligando…"; null -> if (dnsOn) "Ligado · VPN local" else "Desligado" }
        vpnState.setTextColor(if (dnsOn) ORANGE else MUTED)
        vpnButton.text = if (dnsOn) "Desligar filtro" else "Ligar filtro"
        vpnButton.isEnabled = pendingVpn == null
        alertState.text = when {
            !post -> if (access) "Não envia avisos · notificações bloqueadas" else "Desligado · permissões necessárias"
            !access -> "Desligado · falta acesso às notificações"
            !connected -> "Acesso concedido · aguardando Android"
            else -> "Ligados · monitor conectado"
        }
        alertState.setTextColor(if (alertsOn) ORANGE else MUTED)
        alertButton.text = when { !post -> "Permitir avisos"; !access -> "Configurar alertas"; else -> "Gerenciar alertas" }
        riskState.text = if (risk == null) "Nenhum app avaliado ainda." else "Último app: ${risk.score}/100 (${risk.level.labelPtBr}).\n" + risk.reasonsPtBr.joinToString("\n") { "• $it" }
        riskButtons.visibility = if (pkg == null) View.GONE else View.VISIBLE
    }

    private fun feedback(suspicious: Boolean) {
        val store = RiskStore(this)
        val pkg = store.lastPackage() ?: return
        val scorer = store.scorer()
        scorer.learnFromFeedback(store.signalsFor(pkg), suspicious)
        store.saveScorer(scorer)
        toast("Obrigado. Sua avaliação foi salva neste celular.")
        lastUiState = null
        refreshStatus()
    }

    private fun simulateAlert(): String {
        val verdict = AntiGolpeRules.evaluate("Seu celular está com vírus", "Clique aqui imediatamente", null)
        if (!verdict.isHighRisk) return "Resultado inesperado: a regra não marcou o exemplo como alto risco."
        if (!canPost()) return "A regra marcou alto risco. O Android está bloqueando os avisos do app."
        val sent = runCatching { Alerts.show(this, TEST_ALERT_ID, "TESTE: possível golpe", "Simulação do Vulcão Protege+. Não há link nem risco real neste exemplo.") }.isSuccess
        return if (sent) "A regra marcou alto risco. Confira o aviso TESTE nas notificações." else "A regra marcou alto risco, mas o aviso de teste não pôde ser enviado."
    }

    private fun testDns(): String {
        val filter = DnsFilter.load(this)
        return if (filter.isBlocked("ads.doubleclick.net") && !filter.isBlocked("example.org"))
            "Lista OK: domínio de anúncio bloqueado e domínio de exemplo permitido. Nenhuma consulta foi enviada."
        else "A lista não retornou o resultado esperado. Isso não confirma o funcionamento da VPN."
    }

    private fun scrollToTests() {
        val scroll = findViewById<ScrollView>(SCROLL_ID)
        val anchor = findViewById<View>(TEST_SECTION_ID)
        scroll.smoothScrollTo(0, anchor.top - dp(12))
    }

    private fun disclosure(title: String, description: String, testLabel: String? = null, test: (() -> String)? = null): View = column().apply {
        val content = column().apply {
            visibility = View.GONE
            addView(label(description, 16f, MUTED), space(10))
            if (testLabel != null && test != null) {
                val result = label("", 16f, ORANGE, true).apply {
                    visibility = View.GONE
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                }
                addView(action(testLabel, quiet = false) { result.text = test(); result.visibility = View.VISIBLE }, space(12))
                addView(result, space(8))
            }
        }
        val toggle = action(getString(R.string.guide_toggle, title, "+"), quiet = true) {}
        toggle.setOnClickListener {
            val expand = content.visibility != View.VISIBLE
            content.visibility = if (expand) View.VISIBLE else View.GONE
            toggle.text = getString(R.string.guide_toggle, title, if (expand) "−" else "+")
            if (Build.VERSION.SDK_INT >= 30) toggle.stateDescription = if (expand) "Aberto" else "Fechado"
        }
        if (Build.VERSION.SDK_INT >= 30) toggle.stateDescription = "Fechado"
        addView(toggle)
        addView(content)
    }

    private fun sectionTitle(text: String) = label(text, 23f, WHITE, true).also { accessibilityHeading(it) }
    private fun accessibilityHeading(view: View) { if (Build.VERSION.SDK_INT >= 28) view.isAccessibilityHeading = true }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun rule() = View(this).apply { setBackgroundColor(0xFF292929.toInt()) }
    private fun space(top: Int, height: Int = -2) = LinearLayout.LayoutParams(-1, if (height < 0) height else dp(height)).apply { topMargin = dp(top) }
    private fun label(text: String, sp: Float, color: Int, bold: Boolean = false, center: Boolean = false) = TextView(this).apply {
        this.text = text
        textSize = sp
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        gravity = if (center) Gravity.CENTER else Gravity.START
        setLineSpacing(dp(2).toFloat(), 1f)
    }

    private fun action(title: String, quiet: Boolean, onClick: () -> Unit) = Button(this).apply {
        text = title
        isAllCaps = false
        textSize = 16f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (quiet) WHITE else Color.BLACK)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        minHeight = dp(50)
        minimumHeight = dp(50)
        setPadding(dp(14), dp(9), dp(14), dp(9))
        stateListAnimator = null
        val shape = GradientDrawable().apply {
            setColor(if (quiet) 0xFF141414.toInt() else ORANGE)
            cornerRadius = dp(10).toFloat()
            if (quiet) setStroke(dp(1), 0xFF424242.toInt())
        }
        background = RippleDrawable(ColorStateList.valueOf(0x55777777), shape, null)
        setOnClickListener { onClick() }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    companion object {
        private val ORANGE = 0xFFFF985F.toInt()
        private val WHITE = 0xFFF7F4F1.toInt()
        private val MUTED = 0xFFBEB9B5.toInt()
        private const val SCROLL_ID = 0x1210
        private const val TEST_SECTION_ID = 0x1211
        private const val REQUEST_VPN = 10
        private const val REQUEST_ALERTS = 11
        private const val TEST_ALERT_ID = 5001
    }
}
