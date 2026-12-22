package org.vulcao.protege.monitor

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.vulcao.protege.risk.RiskStore

/**
 * Monitor de notificações suspeitas.
 *
 * Só funciona se o usuário ativar manualmente o "acesso a notificações"
 * nas configurações do Android. O texto é analisado na memória pelas
 * [AntiGolpeRules]; nada é enviado para fora do aparelho e o conteúdo
 * não é gravado — só contadores por aplicativo (ver RiskStore).
 */
class ScamNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = true
    }

    override fun onListenerDisconnected() {
        connected = false
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    companion object {
        @Volatile var connected = false
            private set
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return // não analisar os próprios alertas

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()

        val verdict = AntiGolpeRules.evaluate(title, text, pkg)
        val store = RiskStore(this)
        val signals = store.recordNotification(pkg, verdict.isSuspicious)

        // App que inunda de notificação (anúncio disfarçado) também pontua.
        val scorer = store.scorer()
        val risk = scorer.score(signals)

        when {
            verdict.isHighRisk -> Alerts.show(
                this,
                id = 2000 + (pkg.hashCode() and 0x3FF),
                title = "⚠️ Cuidado: isto pode ser golpe",
                body = "Uma notificação de outro aplicativo parece golpe. " +
                    "Não clique nela. " +
                    verdict.reasonsPtBr.firstOrNull().orEmpty() +
                    " Pergunte a um familiar antes de fazer qualquer coisa."
            )
            verdict.isSuspicious -> Alerts.show(
                this,
                id = 3000 + (pkg.hashCode() and 0x3FF),
                title = "Fique de olho nesta notificação",
                body = "Ela tem sinais de golpe: " +
                    verdict.reasonsPtBr.firstOrNull().orEmpty() +
                    " Na dúvida, não clique e pergunte a um familiar."
            )
            signals.notificationsPerDay == 20 -> Alerts.show(
                this,
                id = 4000 + (pkg.hashCode() and 0x3FF),
                title = "Um aplicativo está mandando notificação demais",
                body = "Já são 20 notificações de um mesmo aplicativo. " +
                    "Isso costuma ser anúncio disfarçado. Risco atual: ${risk.score}/100. " +
                    "Um familiar pode ajudar a silenciar ou desinstalar."
            )
        }
    }
}
