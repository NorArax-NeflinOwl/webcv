package com.pokerkotlin.server.config

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class RateLimitFilterTest {

    private val clock = Clock.fixed(Instant.parse("2026-01-01T00:00:30Z"), ZoneOffset.UTC)
    private val filter = RateLimitFilter(RateLimitProperties(pokerTablesPerMinute = 2), ObjectMapper(), clock)

    private fun post(path: String, ip: String): MockHttpServletResponse {
        val request = MockHttpServletRequest("POST", path)
        request.remoteAddr = ip
        val response = MockHttpServletResponse()
        filter.doFilter(request, response, MockFilterChain())
        return response
    }

    @Test
    fun `allows up to the limit then answers 429 per client`() {
        assertEquals(200, post("/api/pokertable", "10.0.0.1").status)
        assertEquals(200, post("/api/pokertable", "10.0.0.1").status)

        val limited = post("/api/pokertable", "10.0.0.1")
        assertEquals(429, limited.status)
        assertTrue(limited.contentType?.startsWith("application/json") == true)
        assertTrue((limited.getHeader("Retry-After")?.toInt() ?: 0) in 1..60)

        // A different client has its own budget.
        assertEquals(200, post("/api/pokertable", "10.0.0.2").status)
    }

    @Test
    fun `does not limit unrelated paths`() {
        repeat(5) { assertEquals(200, post("/api/profile", "10.0.0.9").status) }
    }
}
