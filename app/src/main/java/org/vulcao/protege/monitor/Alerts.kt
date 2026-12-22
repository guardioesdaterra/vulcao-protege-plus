package org.vulcao.protege.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.vulcao.protege.MainActivity
import org.vulcao.protege.R

/** Alertas próprios, em linguagem simples. Nunca apaga a notificação alheia. */
object Alerts {
    const val CHANNEL_ALERTS = "alertas_golpe"
    const val CHANNEL_VPN = "protecao_anuncios"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERTS,
                context.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Avisos de possível golpe ou aplicativo suspeito" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_VPN,
                context.getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Mostra que o filtro de anúncios está ligado" }
        )
    }

    fun show(context: Context, id: Int, title: String, body: String) {
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = Notification.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }
}
