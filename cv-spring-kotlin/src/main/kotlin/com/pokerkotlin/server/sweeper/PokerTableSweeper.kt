package com.pokerkotlin.server.sweeper

import com.pokerkotlin.server.config.RateLimitFilter
import com.pokerkotlin.server.repository.TableRepository
import com.pokerkotlin.server.session.SessionRegistry
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * Periodically removes idle poker tables and revokes their sessions so the in-memory state cannot grow forever,
 * mirroring the deployed .NET backend's PokerTableSweeper, then reclaims stale rate-limit buckets. Turn-timeout
 * auto-fold is intentionally not ported here (it needs engine support) and is tracked as a follow-up.
 */
@Component
class PokerTableSweeper(
    private val tableRepository: TableRepository,
    private val sessionRegistry: SessionRegistry,
    private val rateLimitFilter: RateLimitFilter,
) {
    private val log = LoggerFactory.getLogger(PokerTableSweeper::class.java)

    /** Runs every poker.sweep-interval-ms (default 30s). */
    @Scheduled(fixedDelayString = "\${poker.sweep-interval-ms:30000}")
    fun sweep() {
        try {
            val removed = tableRepository.removeExpired()
            removed.forEach { sessionRegistry.revokeTable(it) }
            if (removed.isNotEmpty() && log.isInfoEnabled) {
                log.info("Swept {} idle poker table(s)", removed.size)
            }
            rateLimitFilter.cleanUp()
        } catch (ex: Exception) {
            log.error("Poker table sweep failed", ex)
        }
    }
}
