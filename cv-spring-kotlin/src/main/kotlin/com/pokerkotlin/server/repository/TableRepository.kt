package com.pokerkotlin.server.repository

import com.pokerkotlin.core.engine.GameEngine
import com.pokerkotlin.core.model.TableId
import com.pokerkotlin.server.config.PokerProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Repository
import java.time.Clock
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * In-memory repository of active poker tables.
 *
 * Each table is a [GameEngine] instance identified by a [TableId].
 * Uses [ConcurrentHashMap]  safe under concurrent HTTP/WebSocket requests
 * without a global lock (each [GameEngine] has its own per-table Mutex).
 *
 * The API is public and anonymous, so the number of tables is capped ([PokerProperties.maxTables]) and tables that
 * see no interaction for [PokerProperties.idleTableMinutes] are reclaimed by the sweeper. Every access through [get]
 * refreshes the table's last-touched time, so a table in play is never swept.
 */
@Repository
class TableRepository(
    private val properties: PokerProperties,
    private val clock: Clock,
) {

    private val log = LoggerFactory.getLogger(TableRepository::class.java)

    private class Entry(val engine: GameEngine, @Volatile var lastTouched: Instant)

    private val tables = ConcurrentHashMap<String, Entry>()

    private val createLock = Any()

    //
    // Create / retrieve
    //

    /**
     * Creates a new table with a random UUID and returns its [TableId], or null when the table limit is reached
     * (the caller answers 503). The table has one human seat: the page seats its player against bots.
     */
    fun create(blindAmount: Int = 10): TableId? {
        val id = TableId(UUID.randomUUID().toString())
        val engine = GameEngine(tableId = id, blindAmount = blindAmount, maxHumanSeats = 1)
        synchronized(createLock) {
            if (tables.size >= properties.maxTables) {
                if (log.isWarnEnabled) log.warn("Table limit reached [max={}]; creation refused", properties.maxTables)
                return null
            }
            tables[id.value] = Entry(engine, clock.instant())
        }
        if (log.isInfoEnabled) log.info("Table created [tableId={}] (blind={})", id.value, blindAmount)
        return id
    }

    /**
     * Returns the [GameEngine] for the given table, or null if not found. Refreshes the table's last-touched time,
     * so any interaction (REST or WebSocket) keeps it from being swept.
     */
    fun get(tableId: TableId): GameEngine? {
        val entry = tables[tableId.value]
        if (entry == null) {
            if (log.isWarnEnabled) log.warn("Table not found [tableId={}]", tableId.value)
            return null
        }
        entry.lastTouched = clock.instant()
        return entry.engine
    }

    /**
     * Returns the [GameEngine] or throws [NoSuchElementException]  convenient in routing.
     */
    fun getOrThrow(tableId: TableId): GameEngine =
        get(tableId) ?: throw NoSuchElementException("Table not found: ${tableId.value}")

    //
    // Remove
    //

    /**
     * Removes a table (e.g. when all players have left).
     * Returns true if the table existed and was removed.
     */
    fun remove(tableId: TableId): Boolean {
        val removed = tables.remove(tableId.value) != null
        if (removed && log.isInfoEnabled) {
            log.info("Table removed [tableId={}]", tableId.value)
        } else if (!removed && log.isWarnEnabled) {
            log.warn("Attempted to remove non-existent table [tableId={}]", tableId.value)
        }
        return removed
    }

    /**
     * Removes every table whose last interaction is older than [PokerProperties.idleTableMinutes] and returns their
     * ids, so the caller can revoke their sessions. Called by the sweeper.
     */
    fun removeExpired(): List<TableId> {
        val cutoff = clock.instant().minus(properties.idleTableTimeout)
        val expired = tables.entries
            .filter { it.value.lastTouched.isBefore(cutoff) }
            .map { it.key }
        expired.forEach { key ->
            if (tables.remove(key) != null && log.isInfoEnabled) {
                log.info("Idle table removed [tableId={}]", key)
            }
        }
        return expired.map { TableId(it) }
    }

    //
    // Utilities
    //

    /** Number of currently active tables  useful for metrics / actuator. */
    fun count(): Int = tables.size
}
