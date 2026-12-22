package org.vulcao.protege.risk

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Pontuação de risco adaptativa por aplicativo (0 = tranquilo, 100 = perigo).
 *
 * Sinais combinados (cada um normalizado para 0..1):
 *  - anúncios/notificações em excesso (volume);
 *  - notificações suspeitas detectadas pelas regras anti-golpe;
 *  - permissões perigosas pedidas;
 *  - origem da instalação (Play Store x sideload/desconhecida).
 *
 * Adaptação: quando o usuário/familiar responde "confiável" ou "suspeito"
 * para um app, os pesos são ajustados um pouco na direção que teria acertado
 * aquela resposta (regra simples tipo perceptron com taxa de aprendizado que
 * diminui conforme chegam mais exemplos). Tudo fica no aparelho; nenhum dado
 * sai daqui. Os pesos são limitados para o sistema nunca "desaprender" um
 * sinal por completo nem exagerar um único sinal.
 */
data class AppSignals(
    val packageName: String,
    /** Notificações (quaisquer) nas últimas 24h. */
    val notificationsPerDay: Int = 0,
    /** Notificações marcadas como suspeitas pelas regras anti-golpe. */
    val suspiciousNotifications: Int = 0,
    /** Permissões perigosas concedidas/pedidas (ver InstallMonitorReceiver). */
    val dangerousPermissions: Int = 0,
    /** true se veio da Play Store ou de loja conhecida; false = sideload/outro. */
    val trustedInstaller: Boolean = true,
    /** true se a origem é desconhecida (sinal mais forte que sideload comum). */
    val unknownInstaller: Boolean = false,
)

enum class RiskLevel(val labelPtBr: String) {
    BAIXO("Risco baixo"),
    MEDIO("Fique de olho"),
    ALTO("Risco alto — peça ajuda a um familiar"),
}

data class RiskResult(
    val score: Int,               // 0..100
    val level: RiskLevel,
    val reasonsPtBr: List<String>,
)

class RiskScorer(
    initialWeights: Weights = Weights(),
    initialFeedbackCount: Int = 0,
) {
    data class Weights(
        var volume: Double = 0.25,
        var suspicious: Double = 0.35,
        var permissions: Double = 0.25,
        var origin: Double = 0.15,
    )

    var weights: Weights = initialWeights
        private set
    var feedbackCount: Int = initialFeedbackCount
        private set

    /** Normaliza cada sinal para 0..1 (log para volume: 5/dia já incomoda). */
    private fun features(s: AppSignals): DoubleArray {
        val volume = min(1.0, ln(1.0 + s.notificationsPerDay) / ln(1.0 + 50.0))
        val suspicious = min(1.0, s.suspiciousNotifications / 3.0)
        val permissions = min(1.0, s.dangerousPermissions / 5.0)
        val origin = when {
            s.unknownInstaller -> 1.0
            !s.trustedInstaller -> 0.7
            else -> 0.0
        }
        return doubleArrayOf(volume, suspicious, permissions, origin)
    }

    fun score(s: AppSignals): RiskResult {
        val f = features(s)
        val w = doubleArrayOf(weights.volume, weights.suspicious, weights.permissions, weights.origin)
        val weightSum = w.sum().takeIf { it > 0 } ?: 1.0
        val raw = f.indices.sumOf { f[it] * w[it] } / weightSum
        val score = (raw * 100).toInt().coerceIn(0, 100)

        val reasons = mutableListOf<String>()
        if (s.notificationsPerDay >= 10)
            reasons += "Manda muitas notificações (${s.notificationsPerDay} por dia) — pode ser anúncio disfarçado."
        if (s.suspiciousNotifications > 0)
            reasons += "Já mandou ${s.suspiciousNotifications} notificação(ões) com cara de golpe."
        if (s.dangerousPermissions >= 3)
            reasons += "Pede ${s.dangerousPermissions} permissões perigosas."
        if (s.unknownInstaller)
            reasons += "Foi instalado de origem desconhecida (fora da Play Store)."
        else if (!s.trustedInstaller)
            reasons += "Não veio da Play Store."
        if (reasons.isEmpty())
            reasons += "Nada estranho detectado até agora."

        val level = when {
            score >= 60 -> RiskLevel.ALTO
            score >= 30 -> RiskLevel.MEDIO
            else -> RiskLevel.BAIXO
        }
        return RiskResult(score, level, reasons)
    }

    /**
     * Feedback do usuário: [userSaysSuspicious] = true ("é suspeito") ou
     * false ("é confiável"). Ajusta os pesos na direção do acerto, com passo
     * pequeno e decrescente. Retorna a nova pontuação daquele app.
     */
    fun learnFromFeedback(s: AppSignals, userSaysSuspicious: Boolean): RiskResult {
        val f = features(s)
        val target = if (userSaysSuspicious) 1.0 else 0.0
        val current = score(s).score / 100.0
        val error = target - current
        // Taxa que diminui com a experiência, sem nunca zerar de vez.
        val lr = max(0.01, 0.10 / (1.0 + feedbackCount * 0.05))

        weights.volume = clampWeight(weights.volume + lr * error * f[0])
        weights.suspicious = clampWeight(weights.suspicious + lr * error * f[1])
        weights.permissions = clampWeight(weights.permissions + lr * error * f[2])
        weights.origin = clampWeight(weights.origin + lr * error * f[3])
        feedbackCount++

        return score(s)
    }

    private fun clampWeight(v: Double): Double = v.coerceIn(0.05, 0.80)
}
