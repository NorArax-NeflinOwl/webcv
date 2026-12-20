package com.pokerkotlin.server.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse

class SecurityHeadersFilterTest {

    @Test
    fun `sets the security headers on the response`() {
        val response = MockHttpServletResponse()
        SecurityHeadersFilter().doFilter(MockHttpServletRequest("GET", "/"), response, MockFilterChain())

        assertEquals(SecurityHeadersFilter.CONTENT_SECURITY_POLICY, response.getHeader("Content-Security-Policy"))
        assertEquals("DENY", response.getHeader("X-Frame-Options"))
        assertEquals("nosniff", response.getHeader("X-Content-Type-Options"))
        assertEquals("strict-origin-when-cross-origin", response.getHeader("Referrer-Policy"))
    }
}
