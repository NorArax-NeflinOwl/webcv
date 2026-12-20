package com.pokerkotlin.server.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * Limits of the in-memory poker tables (configuration section "poker"), mirroring the deployed .NET
 * backend's PokerOptions. The API is public and anonymous, so nothing a visitor starts may live or grow
 * without bound.
 */
@ConfigurationProperties(prefix = "poker")
data class PokerProperties(
    /** Tables in play at once; creating one more is answered with 503. */
    val maxTables: Int = 200,

    /** A table whose last interaction was longer ago than this is removed with its sessions. */
    val idleTableMinutes: Long = 30,

    /** Open WebSockets in total; one more is refused. */
    val maxConnections: Int = 600,

    /** Open WebSockets per session token; one more is refused. */
    val maxConnectionsPerSession: Int = 3,
) {
    val idleTableTimeout: Duration get() = Duration.ofMinutes(idleTableMinutes)
}
