package com.rvazidnazm.catatin.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SseTest {

    @Test
    fun `content delta is returned`() {
        assertEquals(
            "halo",
            Sse.parseLine("""data: {"choices":[{"delta":{"content":"halo"}}]}"""),
        )
    }

    @Test
    fun `done marker ends the stream`() {
        assertNull(Sse.parseLine("data: [DONE]"))
    }

    @Test
    fun `blank and comment lines are ignored`() {
        assertNull(Sse.parseLine(""))
        assertNull(Sse.parseLine(": keep-alive"))
    }

    @Test
    fun `broken json is ignored`() {
        assertNull(Sse.parseLine("data: {rusak"))
    }

    @Test
    fun `delta without content is ignored`() {
        assertNull(Sse.parseLine("""data: {"choices":[{"delta":{}}]}"""))
        assertNull(Sse.parseLine("""data: {"choices":[]}"""))
    }
}
