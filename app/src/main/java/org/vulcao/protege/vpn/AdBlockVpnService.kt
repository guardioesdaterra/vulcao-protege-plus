package org.vulcao.protege.vpn

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import org.vulcao.protege.MainActivity
import org.vulcao.protege.monitor.Alerts
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

/**
 * VPN **local** de filtragem DNS.
 *
 * Como funciona (e por que é uma "VPN"): o Android só deixa um aplicativo
 * filtrar tráfego de outros por VpnService. Aqui a VPN não manda o tráfego geral para
 * servidor remoto: ela só captura as consultas DNS (rota apenas para o
 * servidor DNS fictício 10.0.0.1), bloqueia domínios de anúncios/
 * rastreadores com NXDOMAIN e encaminha o resto ao resolvedor
 * público configurado. O restante do tráfego nem passa por aqui.
 *
 * Limites: DNS criptografado (DoH) de alguns apps/navegadores escapa;
 * anúncios do mesmo domínio do conteúdo não são separáveis por DNS;
 * consultas DNS via TCP não são tratadas nesta versão (raras no Android).
 */
class AdBlockVpnService : VpnService() {

    private class Session(val descriptor: ParcelFileDescriptor) {
        @Volatile var open = true
        var reader: Thread? = null
        val blocked = AtomicLong()
        val answered = AtomicLong()
        val failed = AtomicLong()
        val requests = ThreadPoolExecutor(
            4, 4, 0, TimeUnit.SECONDS, ArrayBlockingQueue(8),
            { job -> Thread(job, "vulcao-resolver").apply { isDaemon = true } },
        )

        fun close() {
            open = false
            requests.shutdownNow()
            reader?.interrupt()
            runCatching { descriptor.close() }
        }
    }

    data class Counts(val blocked: Long, val answered: Long, val failed: Long)
    private val mainExecutorCompat = android.os.Handler(android.os.Looper.getMainLooper())
    private val preferences by lazy { DnsPreferences(this) }
    private var ownedSession: Session? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            preferences.resumeAfterReboot = false
            stopProtection()
            return START_NOT_STICKY
        }
        startProtection()
        return if (ownedSession == null) START_NOT_STICKY else START_STICKY
    }

    private fun startProtection() {
        if (ownedSession != null) return
        Alerts.ensureChannels(this)
        startForeground(NOTIFICATION_ID, buildNotification())

        val filter = runCatching { DnsFilter.load(this) }.getOrNull()
        if (filter == null || filter.size(false) == 0) {
            stopProtection()
            return
        }
        val descriptor = runCatching {
            Builder()
                .setSession("VULCÃO PROTEGE+")
                .addAddress(TUN_ADDRESS, 32)
                .addDnsServer(DNS_ADDRESS)
                .addRoute(DNS_ADDRESS, 32)
                .allowFamily(OsConstants.AF_INET6)
                .setMtu(MTU)
                .establish()
        }.getOrNull()

        if (descriptor == null) {
            stopProtection()
            return
        }
        val session = Session(descriptor)
        ownedSession = session
        activeSession = session
        preferences.resumeAfterReboot = true
        session.reader = thread(name = "vulcao-dns", isDaemon = true) { packetLoop(session, filter) }
    }

    private fun packetLoop(session: Session, filter: DnsFilter) {
        try {
            val fd = session.descriptor.fileDescriptor
            // O descritor pertence à sessão, não ao stream usado para escrever.
            val output = FileOutputStream(fd)
            val poll = StructPollfd().apply { this.fd = fd; events = OsConstants.POLLIN.toShort() }
            val buffer = ByteArray(MTU)
            while (session.open) {
                if (Os.poll(arrayOf(poll), 300) <= 0) continue
                if (poll.revents.toInt() and OsConstants.POLLIN == 0 || !session.open) break
                val length = try { Os.read(fd, buffer, 0, buffer.size) } catch (e: ErrnoException) {
                    if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) continue
                    throw e
                }
                if (length <= 0) break
                handlePacket(buffer, length, filter, output, session)
            }
        } catch (_: ErrnoException) {
            // Fechamento normal ou perda do túnel.
        } catch (_: java.io.InterruptedIOException) {
            // Fechamento solicitado pelo app.
        } finally {
            mainExecutorCompat.post { if (ownedSession === session) stopProtection() }
        }
    }

    private fun handlePacket(packet: ByteArray, length: Int, filter: DnsFilter, output: FileOutputStream, session: Session) {
        if (length < 28 || (packet[0].toInt() ushr 4 and 0xF) != 4) return
        val ipHeaderLen = (packet[0].toInt() and 0xF) * 4
        val ipLength = readShort(packet, 2)
        if (ipHeaderLen < 20 || ipLength !in (ipHeaderLen + 8)..length) return
        if (packet[9].toInt() != PROTOCOL_UDP || (readShort(packet, 6) and 0x3FFF) != 0) return
        val srcPort = readShort(packet, ipHeaderLen)
        val dstPort = readShort(packet, ipHeaderLen + 2)
        if (dstPort != 53 || readShort(packet, ipHeaderLen + 4) != ipLength - ipHeaderLen) return
        val query = packet.copyOfRange(ipHeaderLen + 8, ipLength)
        val question = DnsPacket.question(query) ?: return
        val src = packet.copyOfRange(16, 20)
        val dst = packet.copyOfRange(12, 16)

        fun send(payload: ByteArray): Boolean = synchronized(output) {
            if (!session.open) return@synchronized false
            val response = buildUdpPacket(src, dst, dstPort, srcPort, payload)
            runCatching { output.write(response) }.isSuccess
        }
        fun failQuery() {
            if (!session.open) return
            session.failed.incrementAndGet()
            send(DnsPacket.localResponse(query, question, DnsPacket.SERVFAIL))
        }
        if (filter.isBlocked(question.name, preferences.blockTrackers)) {
            if (send(DnsPacket.localResponse(query, question, DnsPacket.NXDOMAIN))) session.blocked.incrementAndGet()
            return
        }
        val queuedAt = android.os.SystemClock.elapsedRealtime()
        try {
            session.requests.execute {
                if (!session.open) return@execute
                if (android.os.SystemClock.elapsedRealtime() - queuedAt >= 2_500) {
                    failQuery()
                    return@execute
                }
                val reply = runCatching { forwardToResolver(query) }.getOrNull()
                if (reply == null || reply.size > MTU - 28 || !DnsPacket.isReplyTo(query, reply)) {
                    failQuery()
                } else if (send(reply)) {
                    val code = reply[3].toInt() and 0xF
                    if (code == 0 || code == DnsPacket.NXDOMAIN) session.answered.incrementAndGet()
                    else if (session.open) session.failed.incrementAndGet()
                }
            }
        } catch (_: RejectedExecutionException) {
            failQuery()
        }
    }

    /** Encaminha DNS permitido, apenas ao resolvedor configurado e fora do túnel. */
    private fun forwardToResolver(query: ByteArray): ByteArray? {
        DatagramSocket().use { socket ->
            if (!protect(socket)) return null
            socket.soTimeout = 2_500
            socket.connect(InetAddress.getByName(UPSTREAM_DNS), 53)
            socket.send(DatagramPacket(query, query.size))
            val buf = ByteArray(4096)
            val response = DatagramPacket(buf, buf.size)
            socket.receive(response)
            return buf.copyOf(response.length)
        }
    }

    private fun buildUdpPacket(
        srcIp: ByteArray, dstIp: ByteArray,
        srcPort: Int, dstPort: Int, payload: ByteArray,
    ): ByteArray {
        val totalLen = 20 + 8 + payload.size
        val packet = ByteArray(totalLen)
        packet[0] = 0x45 // IPv4, cabeçalho de 20 bytes
        writeShort(packet, 2, totalLen)
        packet[8] = 64   // TTL
        packet[9] = PROTOCOL_UDP.toByte()
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        writeShort(packet, 10, ipChecksum(packet, 20))
        writeShort(packet, 20, srcPort)
        writeShort(packet, 22, dstPort)
        writeShort(packet, 24, 8 + payload.size)
        writeShort(packet, 26, 0) // checksum UDP 0 = não calculado (válido em IPv4)
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }

    private fun ipChecksum(packet: ByteArray, headerLen: Int): Int {
        var sum = 0
        var i = 0
        while (i < headerLen) {
            sum += readShort(packet, i)
            i += 2
        }
        while (sum shr 16 != 0) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv() and 0xFFFF
    }

    private fun readShort(b: ByteArray, offset: Int): Int =
        ((b[offset].toInt() and 0xFF) shl 8) or (b[offset + 1].toInt() and 0xFF)

    private fun writeShort(b: ByteArray, offset: Int, value: Int) {
        b[offset] = (value shr 8).toByte()
        b[offset + 1] = value.toByte()
    }

    private fun buildNotification(): Notification {
        val pending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, Alerts.CHANNEL_VPN)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Filtro DNS do Vulcão Protege+")
            .setContentText("Toque para ver o estado do filtro.")
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
    }

    private fun closeSession() {
        val session = ownedSession
        ownedSession = null
        if (activeSession === session) activeSession = null
        session?.close()
    }

    private fun stopProtection() {
        closeSession()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        mainExecutorCompat.post {
            preferences.resumeAfterReboot = false
            stopProtection()
        }
    }

    override fun onDestroy() {
        closeSession()
        super.onDestroy()
    }

    companion object {
        @Volatile private var activeSession: Session? = null
        val isTunnelActive: Boolean get() = activeSession != null
        fun counts(): Counts? = activeSession?.let { Counts(it.blocked.get(), it.answered.get(), it.failed.get()) }

        const val ACTION_STOP = "org.vulcao.protege.PARAR_PROTECAO"
        private const val NOTIFICATION_ID = 1
        private const val MTU = 1500
        private const val PROTOCOL_UDP = 17
        private const val TUN_ADDRESS = "10.0.0.2"
        private const val DNS_ADDRESS = "10.0.0.1"

        /** Resolvedor público para consultas permitidas (trocável no código). */
        private const val UPSTREAM_DNS = "1.1.1.1"
    }
}
