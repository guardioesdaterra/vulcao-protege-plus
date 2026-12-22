package org.vulcao.protege.risk

import android.content.Context
import android.content.SharedPreferences

/**
 * Guarda, só no aparelho, contadores por aplicativo e os pesos aprendidos
 * da pontuação adaptativa. Nenhum texto de notificação é persistido.
 */
class RiskStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vulcao_protege_risco", Context.MODE_PRIVATE)

    fun scorer(): RiskScorer = RiskScorer(
        initialWeights = RiskScorer.Weights(
            volume = prefs.getFloat("w_volume", 0.25f).toDouble(),
            suspicious = prefs.getFloat("w_suspicious", 0.35f).toDouble(),
            permissions = prefs.getFloat("w_permissions", 0.25f).toDouble(),
            origin = prefs.getFloat("w_origin", 0.15f).toDouble(),
        ),
        initialFeedbackCount = prefs.getInt("feedback_count", 0),
    )

    fun saveScorer(scorer: RiskScorer) {
        prefs.edit()
            .putFloat("w_volume", scorer.weights.volume.toFloat())
            .putFloat("w_suspicious", scorer.weights.suspicious.toFloat())
            .putFloat("w_permissions", scorer.weights.permissions.toFloat())
            .putFloat("w_origin", scorer.weights.origin.toFloat())
            .putInt("feedback_count", scorer.feedbackCount)
            .apply()
    }

    /** Registra uma notificação (suspeita ou não) e devolve os sinais atuais. */
    fun recordNotification(packageName: String, suspicious: Boolean): AppSignals {
        val totalKey = "notif_total_$packageName"
        val suspKey = "notif_susp_$packageName"
        val total = prefs.getInt(totalKey, 0) + 1
        val susp = prefs.getInt(suspKey, 0) + if (suspicious) 1 else 0
        prefs.edit().putInt(totalKey, total).putInt(suspKey, susp)
            .putString("ultimo_pacote", packageName).apply()
        return signalsFor(packageName)
    }

    fun recordInstall(signals: AppSignals) {
        prefs.edit()
            .putInt("perm_${signals.packageName}", signals.dangerousPermissions)
            .putBoolean("confiavel_${signals.packageName}", signals.trustedInstaller)
            .putBoolean("desconhecido_${signals.packageName}", signals.unknownInstaller)
            .putString("ultimo_pacote", signals.packageName)
            .apply()
    }

    fun signalsFor(packageName: String): AppSignals = AppSignals(
        packageName = packageName,
        notificationsPerDay = prefs.getInt("notif_total_$packageName", 0),
        suspiciousNotifications = prefs.getInt("notif_susp_$packageName", 0),
        dangerousPermissions = prefs.getInt("perm_$packageName", 0),
        trustedInstaller = prefs.getBoolean("confiavel_$packageName", true),
        unknownInstaller = prefs.getBoolean("desconhecido_$packageName", false),
    )

    fun lastPackage(): String? = prefs.getString("ultimo_pacote", null)

    /** Liga/desliga retomar a VPN após reiniciar (escolha do usuário). */
    var restartProtectionOnBoot: Boolean
        get() = prefs.getBoolean("retomar_no_boot", false)
        set(value) = prefs.edit().putBoolean("retomar_no_boot", value).apply()
}
