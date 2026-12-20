package com.pokerkotlin.server.config

import com.cvspringkotlin.model.ErrorResponse
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.web.filter.OncePerRequestFilter
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Per-client fixed-window rate limiter on the anonymous requests that create something, mirroring the deployed
 * .NET backend's RateLimits: POST /api/pokertable, POST /api/pokertable/{id}/join, POST /api/pandagame/scores.
 * Beyond the limit the answer is 429 with {"error": "…"} and a Retry-After header, which both pages show.
 *
 * The client is [HttpServletRequest.getRemoteAddr], which behind the gateway is the real caller when
 * server.forward-headers-strategy=framework is set (Spring's ForwardedHeaderFilter runs first). Stale buckets are
 * reclaimed by [cleanUp], called from the poker sweeper, so the map cannot grow without bound.
 */
class RateLimitFilter(
    private val limits: RateLimitProperties,
    private val objectMapper: ObjectMapper,
    private val clock: Clock,
) : OncePerRequestFilter() {

    private class Window(@Volatile var minute: Long, val count: AtomicInteger)

    private val buckets = ConcurrentHashMap<String, Window>()

    override fun doFilterInternal(request: HttpServletRequest, response: HttpServletResponse, filterChain: FilterChain) {
        val limit = limitFor(request)
        if (limit != null && !allow(limit.policy, limit.perMinute, request.remoteAddr ?: "unknown")) {
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            response.setHeader("Retry-After", secondsToNextMinute().toString())
            objectMapper.writeValue(response.writer, ErrorResponse("Too many requests, please try again in a minute"))
            return
        }
        filterChain.doFilter(request, response)
    }

    private data class Limit(val policy: String, val perMinute: Int)

    private fun limitFor(request: HttpServletRequest): Limit? {
        if (!request.method.equals("POST", ignoreCase = true)) {
            return null
        }
        val path = request.requestURI.trimEnd('/')
        return when {
            path == "/api/pokertable" -> Limit("poker-tables", limits.pokerTablesPerMinute)
            path.matches(JOIN_PATH) -> Limit("poker-joins", limits.pokerJoinsPerMinute)
            path == "/api/pandagame/scores" -> Limit("panda-scores", limits.pandaScoresPerMinute)
            else -> null
        }
    }

    private fun allow(policy: String, perMinute: Int, client: String): Boolean {
        val minute = clock.instant().epochSecond / 60
        val window = buckets.computeIfAbsent("$policy|$client") { Window(minute, AtomicInteger(0)) }
        synchronized(window) {
            if (window.minute != minute) {
                window.minute = minute
                window.count.set(0)
            }
            return window.count.incrementAndGet() <= perMinute
        }
    }

    private fun secondsToNextMinute(): Long = 60 - (clock.instant().epochSecond % 60)

    /** Drops buckets whose window is no longer the current minute, so distinct clients do not pile up forever. */
    fun cleanUp() {
        val minute = clock.instant().epochSecond / 60
        buckets.entries.removeIf { it.value.minute < minute }
    }

    private companion object {
        val JOIN_PATH = Regex("^/api/pokertable/[^/]+/join$")
    }
}
