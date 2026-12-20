package com.pokerkotlin.server.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Per-visitor limits on the anonymous requests that create something (configuration section "ratelimits"),
 * mirroring the deployed .NET backend's RateLimits: a poker table, a seat, a Panda score. Beyond a limit the
 * answer is 429 with {"error": "…"}, which both pages show. The visitor is the client address, which behind the
 * gateway comes from X-Forwarded-For (see application.properties: server.forward-headers-strategy).
 */
@ConfigurationProperties(prefix = "ratelimits")
data class RateLimitProperties(
    val pokerTablesPerMinute: Int = 10,
    val pokerJoinsPerMinute: Int = 20,
    val pandaScoresPerMinute: Int = 10,
)
