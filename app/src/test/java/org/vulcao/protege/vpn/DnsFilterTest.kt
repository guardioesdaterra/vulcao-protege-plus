package org.vulcao.protege.vpn

import org.junit.Assert.*
import org.junit.Test

class DnsFilterTest {
    private val filter = DnsFilter(setOf("ads.example"), setOf("metrics.example", "ads.example"))

    @Test fun suffixesRespectLabelBoundaries() {
        assertTrue(filter.isBlocked("a.AdS.ExAmPlE.", false))
        assertFalse(filter.isBlocked("notads.example", true))
        assertFalse(filter.isBlocked("ads.example.org", true))
    }

    @Test fun trackersCanBeTurnedOffWithoutTurningOffAds() {
        assertTrue(filter.isBlocked("a.metrics.example", true))
        assertFalse(filter.isBlocked("a.metrics.example", false))
        assertTrue(filter.isBlocked("ads.example", false))
        assertEquals(2, filter.size(true))
        assertEquals(1, filter.size(false))
    }

    @Test fun localReplyHasOnlyTheQuestionAndPreservesTheId() {
        val query = questionBytes() + ByteArray(11)
        query[11] = 1 // um registro adicional EDNS
        val question = requireNotNull(DnsPacket.question(query))
        val reply = DnsPacket.localResponse(query, question, DnsPacket.NXDOMAIN)
        assertEquals("example.org", question.name)
        assertArrayEquals(byteArrayOf(0x23, 0x45, 0x81.toByte(), 0x83.toByte(), 0, 1, 0, 0, 0, 0, 0, 0), reply.copyOf(12))
        assertArrayEquals(questionBytes().copyOfRange(12, questionBytes().size), reply.copyOfRange(12, reply.size))
    }

    @Test fun incompleteQuestionIsNotParsed() {
        val query = questionBytes()
        for (end in 0 until query.size) assertNull(DnsPacket.question(query.copyOf(end)))
        assertNotNull(DnsPacket.question(query))
    }

    @Test fun normalReplyMatchesTransaction() {
        val query = questionBytes()
        val q = requireNotNull(DnsPacket.question(query))
        val failure = DnsPacket.localResponse(query, q, DnsPacket.SERVFAIL)
        assertEquals(2, failure[3].toInt() and 15)
        assertTrue(DnsPacket.isReplyTo(query, failure))
        failure[1] = 0
        assertFalse(DnsPacket.isReplyTo(query, failure))
        assertFalse(DnsPacket.isReplyTo(query, query))
    }

    private fun questionBytes() = byteArrayOf(0x23, 0x45, 0x01, 0, 0, 1, 0, 0, 0, 0, 0, 0) +
        byteArrayOf(7) + "example".toByteArray() + byteArrayOf(3) + "org".toByteArray() + byteArrayOf(0, 0, 1, 0, 1)
}
