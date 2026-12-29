package com.example.scoutface.brain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder

class ScoutReplyReportTest {
    private val fields = ScoutReplyReport.Fields("entry.1", "entry.2", "entry.3", "entry.4")

    private fun decode(body: String) = body.split("&").map { part ->
        part.split("=", limit = 2).map { URLDecoder.decode(it, "UTF-8") }.let { it[0] to it[1] }
    }

    @Test fun `sends exactly the four approved boxes and nothing else`() {
        val sent = decode(ScoutReplyReport("Unsafe advice", "Hi", "", "1.0 (1010)").formBody(fields))
        assertEquals(
            listOf("entry.1" to "Unsafe advice", "entry.2" to "Hi", "entry.3" to "", "entry.4" to "1.0 (1010)"),
            sent
        )
    }

    @Test fun `text cannot break out of its own box`() {
        val tricky = "50% off & entry.4=fake?\nCafé 😀 +1"
        val sent = decode(ScoutReplyReport("Other", tricky, "", "1").formBody(fields))
        assertEquals(4, sent.size)
        assertEquals(tricky, sent[1].second)
    }

    @Test fun `very long text is shortened`() {
        val sent = decode(ScoutReplyReport("Other", "a".repeat(9000), "", "1").formBody(fields))
        assertTrue(sent[1].second.length == ScoutReplyReport.MAX_CHARS)
    }
}
