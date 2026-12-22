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
import kotlin.concurrent.thread

/**
 * VPN **local** de filtragem DNS.
 *
 * Como funciona (e por que é uma "VPN"): o Android só deixa um aplicativo
 * filtrar tráfego de outros por VpnService. Aqui a VPN não manda nada para
 * servidor remoto: ela só captura as consultas DNS (rota apenas para o
 * servidor DNS fictício 10.0.0.1), bloqueia domínios de anúncios/
 * rastreadores/golpes com NXDOMAIN e encaminha o resto ao resolvedor
 * público configurado. O restante do tráfego nem passa por aqui.
 *
 * Limites: DNS criptografado (DoH) de alguns apps/navegadores escapa;
 * anúncios do mesmo domínio do conteúdo não são separáveis por DNS;
 * consultas DNS via TCP não são tratadas nesta versão (raras no Android).
 */
class AdBlockVpnService : VpnService() {

    @Volatile private var running = false
    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    private val mainExecutorCompat = android.os.Handler(android.os.Looper.getMainLooper())

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopProtection()
            return START_NOT_STICKY
        }
        startProtection()
        return START_STICKY
    }

    private fun startProtection() {
        if (running) return
        Alerts.ensureChannels(this)
        startForeground(NOTIFICATION_ID, buildNotification())

        val filter = DnsFilter.load(this)
        val descriptor = runCatching {
            Builder()
                .setSession("VULCÃO PROTEGE+")
                .addAddress(TUN_ADDRESS, 32)
                .addDnsServer(DNS_ADDRESS)
                .addRoute(DNS_ADDRESS, 32)
                .setMtu(MTU)
                .establish()
        }.getOrNull()

        if (descriptor == null) {
            stopProtection()
            return
        }
        tun = descriptor
        running = true
        isTunnelActive = true
        worker = thread(name = "vulcao-dns", isDaemon = true) { packetLoop(descriptor, filter) }
    }

    private fun packetLoop(descriptor: ParcelFileDescriptor, filter: DnsFilter) {
        try {
            val fd = descriptor.fileDescriptor
            val output = FileOutputStream(fd)
            val poll = StructPollfd().apply { this.fd = fd; events = OsConstants.POLLIN.toShort() }
            val buffer = ByteArray(MTU)
            while (running) {
                if (Os.poll(arrayOf(poll), 300) <= 0) continue
                if (poll.revents.toInt() and OsConstants.POLLIN == 0 || !running) break
                val length = try { Os.read(fd, buffer, 0, buffer.size) } catch (e: ErrnoException) {
                    if (e.errno == OsConstants.EAGAIN || e.errno == OsConstants.EINTR) continue
                    throw e
                }
                if (length <= 0) break
                val packet = buffer.copyOf(length)
                thread(isDaemon = true) {
                    runCatching { handlePacket(packet, filter, output) }
                }
            }
        } catch (_: ErrnoException) {
            // Fechamento normal ou perda do túnel.
        } catch (_: java.io.InterruptedIOException) {
            // Fechamento solicitado pelo app.
        } finally {
            mainExecutorCompat.post { if (tun === descriptor) stopProtection() }
        }
    }

    /** Trata um pacote IPv4/UDP destinado à porta 53 (DNS). */
    private fun handlePacket(packet: ByteArray, filter: DnsFilter, output: FileOutputStream) {
        if (packet.size < 28) return
        val version = (packet[0].toInt() shr 4) and 0xF
        if (version != 4) return // IPv6: fora do escopo desta versão
        val ipHeaderLen = (packet[0].toInt() and 0xF) * 4
        if (packet[9].toInt() != PROTOCOL_UDP) return
        val srcPort = readShort(packet, ipHeaderLen)
        val dstPort = readShort(packet, ipHeaderLen + 2)
        if (dstPort != 53) return

        val dnsStart = ipHeaderLen + 8
        val dnsLength = packet.size - dnsStart
        if (dnsLength <= 0) return
        val dnsQuery = packet.copyOfRange(dnsStart, packet.size)

        val domain = DnsPacket.queryName(dnsQuery, dnsLength)
        val dnsResponse: ByteArray = if (domain != null && filter.isBlocked(domain)) {
            DnsPacket.nxDomainResponse(dnsQuery, dnsLength)
        } else {
            forwardToResolver(dnsQuery) ?: return
        }

        val responsePacket = buildUdpPacket(
            srcIp = packet.copyOfRange(16, 20),   // destino original vira origem
            dstIp = packet.copyOfRange(12, 16),
            srcPort = dstPort,
            dstPort = srcPort,
            payload = dnsResponse,
        )
        synchronized(output) { output.write(responsePacket) }
    }

    /** Encaminha a consulta permitida ao resolvedor público, fora do túnel. */
    private fun forwardToResolver(query: ByteArray): ByteArray? {
        DatagramSocket().use { socket ->
            protect(socket) // essencial: sem isso a consulta volta para o túnel
            socket.soTimeout = 5_000
            val address = InetAddress.getByName(UPSTREAM_DNS)
            socket.send(DatagramPacket(query, query.size, address, 53))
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

    private fun stopProtection() {
        running = false
        isTunnelActive = false
        worker?.interrupt()
        runCatching { tun?.close() }
        tun = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        // Usuário desligou a VPN nas configurações ou outra VPN assumiu.
        stopProtection()
        super.onRevoke()
    }

    override fun onDestroy() {
        running = false
        isTunnelActive = false
        runCatching { tun?.close() }
        super.onDestroy()
    }

    companion object {
        @Volatile var isTunnelActive = false
            private set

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
