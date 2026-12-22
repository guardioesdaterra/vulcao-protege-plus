package org.vulcao.protege.vpn

import android.content.Context

/**
 * Listas de domínios bloqueados (anúncios, rastreadores, golpes),
 * carregadas dos assets. Um domínio bloqueado também bloqueia subdomínios:
 * bloquear "doubleclick.net" bloqueia "ads.doubleclick.net".
 */
class DnsFilter(private val blocked: Set<String>) {

    fun isBlocked(domain: String): Boolean {
        var candidate = domain.lowercase().trimEnd('.')
        while (candidate.isNotEmpty()) {
            if (candidate in blocked) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) break
            candidate = candidate.substring(dot + 1)
        }
        return false
    }

    val size: Int get() = blocked.size

    companion object {
        private val FILES = listOf(
            "blocklist/ads.txt",
            "blocklist/trackers.txt",
            "blocklist/scam.txt",
        )

        fun load(context: Context): DnsFilter {
            val domains = mutableSetOf<String>()
            for (file in FILES) {
                runCatching {
                    context.assets.open(file).bufferedReader().useLines { lines ->
                        lines.map { it.trim().lowercase() }
                            .filter { it.isNotEmpty() && !it.startsWith("#") }
                            .forEach { domains += it.removePrefix("*.") }
                    }
                }
            }
            return DnsFilter(domains)
        }
    }
}

/** Utilidades mínimas de pacote DNS (UDP/IPv4), sem bibliotecas externas. */
object DnsPacket {

    /** Extrai o nome consultado (QNAME) de uma consulta DNS, ou null. */
    fun queryName(dns: ByteArray, length: Int): String? {
        if (length < 13) return null
        val qdCount = ((dns[4].toInt() and 0xFF) shl 8) or (dns[5].toInt() and 0xFF)
        if (qdCount < 1) return null
        val labels = mutableListOf<String>()
        var pos = 12
        while (pos < length) {
            val len = dns[pos].toInt() and 0xFF
            if (len == 0) break
            if (len and 0xC0 != 0) return null // ponteiro de compressão: não esperado em consulta
            pos++
            if (pos + len > length) return null
            labels += String(dns, pos, len, Charsets.US_ASCII)
            pos += len
        }
        return labels.joinToString(".").ifEmpty { null }
    }

    /**
     * Monta resposta NXDOMAIN ("esse endereço não existe") para a consulta,
     * copiando ID e pergunta. É assim que o anúncio some sem travar o app:
     * ele entende que o domínio não existe e segue a vida.
     */
    fun nxDomainResponse(query: ByteArray, length: Int): ByteArray {
        val response = query.copyOf(length)
        // Flags: resposta, recursão disponível, NXDOMAIN (rcode=3)
        response[2] = 0x81.toByte()
        response[3] = 0x83.toByte()
        // ANCOUNT/NSCOUNT/ARCOUNT = 0
        for (i in 6..11) response[i] = 0
        return response
    }
}
