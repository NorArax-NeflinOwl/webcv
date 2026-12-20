package com.pokerkotlin.server.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.filter.OncePerRequestFilter

/**
 * Response headers that limit what a page may load and who may frame it, mirroring the deployed .NET backend's
 * SecurityHeaders. The gateway adds HSTS, nosniff and Referrer-Policy for the public site; these come from the
 * application so that they hold behind any proxy and whichever backend serves the request.
 */
class SecurityHeadersFilter : OncePerRequestFilter() {

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, filterChain: FilterChain) {
        response.setHeader("Content-Security-Policy", CONTENT_SECURITY_POLICY)
        response.setHeader("X-Frame-Options", "DENY") // frame-ancestors for browsers without CSP 2
        response.setHeader("X-Content-Type-Options", "nosniff")
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin")
        filterChain.doFilter(request, response)
    }

    companion object {
        /**
         * The pages load their own scripts and styles only (no inline script, style element or style attribute),
         * Google Fonts' stylesheet and fonts, images from the site and data: URLs (the favicon), and talk only to
         * their own origin: REST and the poker WebSocket (ws:/wss: on the same host).
         */
        const val CONTENT_SECURITY_POLICY =
            "default-src 'self'; " +
                "script-src 'self'; " +
                "style-src 'self' https://fonts.googleapis.com; " +
                "font-src 'self' https://fonts.gstatic.com; " +
                "img-src 'self' data:; " +
                "connect-src 'self'; " +
                "object-src 'none'; " +
                "base-uri 'self'; " +
                "form-action 'self'; " +
                "frame-ancestors 'none'"
    }
}
