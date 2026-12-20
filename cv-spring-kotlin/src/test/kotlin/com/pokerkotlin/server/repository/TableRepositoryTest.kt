package com.pokerkotlin.server.repository

import com.pokerkotlin.server.config.PokerProperties
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class TableRepositoryTest {

    /** A clock the test can move forward. */
    private class MutableClock(var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = now
    }

    @Test
    fun `refuses to create beyond the table limit`() {
        val clock = MutableClock(Instant.parse("2026-01-01T00:00:00Z"))
        val repo = TableRepository(PokerProperties(maxTables = 3), clock)

        repeat(3) { assertNotNull(repo.create()) }

        assertNull(repo.create(), "the fourth table is refused")
        assertEquals(3, repo.count())
    }

    @Test
    fun `sweeps only tables idle past the timeout, and get refreshes activity`() {
        val clock = MutableClock(Instant.parse("2026-01-01T00:00:00Z"))
        val repo = TableRepository(PokerProperties(maxTables = 10, idleTableMinutes = 30), clock)
        val stale = repo.create()!!
        val active = repo.create()!!

        // 29 minutes later, interact with `active`; neither is idle past 30 minutes yet.
        clock.now = clock.now.plusSeconds(29 * 60)
        assertNotNull(repo.get(active))
        assertTrue(repo.removeExpired().isEmpty())

        // 2 more minutes: `stale` is now 31 minutes idle, `active` only 2.
        clock.now = clock.now.plusSeconds(2 * 60)
        assertEquals(listOf(stale), repo.removeExpired())
        assertNull(repo.get(stale))
        assertNotNull(repo.get(active))
    }
}
