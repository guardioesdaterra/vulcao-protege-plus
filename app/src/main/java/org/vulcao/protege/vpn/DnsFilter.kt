package org.vulcao.protege.vpn

import android.content.Context

/** As listas cobrem o domínio informado e seus subdomínios. */
class DnsFilter(private val ads: Set<String>, private val trackers: Set<String>) {
    fun isBlocked(domain: String, blockTrackers: Boolean): Boolean {
        var candidate = domain.lowercase().trimEnd('.')
        while (candidate.isNotEmpty()) {
            if (candidate in ads || (blockTrackers && candidate in trackers)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0) break
            candidate = candidate.substring(dot + 1)
        }
        return false
    }

    fun size(blockTrackers: Boolean): Int = if (blockTrackers) (ads union trackers).size else ads.size

    companion object {
        fun load(context: Context): DnsFilter = DnsFilter(
            loadList(context, "blocklist/ads.txt"),
            loadList(context, "blocklist/trackers.txt"),
        )

        private fun loadList(context: Context, path: String): Set<String> =
            context.assets.open(path).bufferedReader().useLines { lines ->
                lines.map { it.substringBefore('#').trim().lowercase().removePrefix("*.").trimEnd('.') }
                    .filter { it.isNotEmpty() }.toSet()
            }
    }
}

/** Leitura de consultas DNS simples e montagem de respostas locais. */
object DnsPacket {
    data class Question(val name: String, internal val end: Int)

    fun question(dns: ByteArray): Question? {
        if (dns.size < 17) return null
        if ((dns[2].toInt() and 0xF8) != 0 || dns[4].toInt() != 0 || dns[5].toInt() != 1) return null
        val labels = mutableListOf<String>()
        var pos = 12
        while (pos < dns.size) {
            val len = dns[pos++].toInt() and 0xFF
            if (len == 0) {
                if (pos + 4 > dns.size || pos - 12 > 255) return null
                return Question(labels.joinToString("."), pos + 4)
            }
            if (len > 63 || pos + len > dns.size || pos + len - 12 >= 255) return null
            labels += String(dns, pos, len, Charsets.US_ASCII)
            pos += len
        }
        return null
    }

    fun isReplyTo(query: ByteArray, reply: ByteArray): Boolean =
        query.size >= 2 && reply.size >= 12 && query[0] == reply[0] && query[1] == reply[1] &&
            (reply[2].toInt() and 0x80) != 0

    /** Envia a pergunta original sem carregar registros extras da consulta (como EDNS). */
    fun localResponse(query: ByteArray, question: Question, rcode: Int): ByteArray =
        query.copyOf(question.end).apply {
            this[2] = (0x80 or (query[2].toInt() and 1)).toByte()
            this[3] = (0x80 or rcode).toByte()
            fill(0, 6, 12)
        }

    const val NXDOMAIN = 3
    const val SERVFAIL = 2
}
