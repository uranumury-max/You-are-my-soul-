package com.karam.youaremysoul

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Entity(
    tableName = "sync_outbox",
    indices = [Index(value = ["worldId", "nextAttemptAtEpochMs", "queuedAtEpochMs"])]
)
data class SyncOutboxEntity(
    @PrimaryKey val eventId: String,
    val worldId: String,
    val actorUserId: String,
    val eventType: String,
    val ciphertextBase64: String,
    val clientCreatedAtEpochMs: Long,
    val queuedAtEpochMs: Long,
    val attemptCount: Int,
    val nextAttemptAtEpochMs: Long,
    val lastFailureCode: String?
)

@Entity(
    tableName = "sync_events",
    primaryKeys = ["worldId", "eventId"],
    indices = [Index(value = ["worldId", "serverSequence"], unique = true)]
)
data class SyncedEventEntity(
    val worldId: String,
    val eventId: String,
    val actorUserId: String,
    val eventType: String,
    val ciphertextBase64: String,
    val clientCreatedAtEpochMs: Long,
    val serverSequence: Long
)

@Entity(tableName = "sync_cursors")
data class SyncCursorEntity(
    @PrimaryKey val worldId: String,
    val serverSequence: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "local_world_snapshot")
data class LocalWorldSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val encryptedPayload: String,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "local_sync_baseline")
data class LocalSyncBaselineEntity(
    @PrimaryKey val id: Int = 1,
    val encryptedPayload: String,
    val updatedAtEpochMs: Long
)

@Dao
interface LocalSyncBaselineDao {
    @Query("SELECT * FROM local_sync_baseline WHERE id = 1 LIMIT 1")
    suspend fun load(): LocalSyncBaselineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(baseline: LocalSyncBaselineEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(baseline: LocalSyncBaselineEntity)
}

@Dao
interface LocalWorldSnapshotDao {
    @Query("SELECT * FROM local_world_snapshot WHERE id = 1 LIMIT 1")
    fun load(): LocalWorldSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun save(snapshot: LocalWorldSnapshotEntity)
}

@Dao
interface SyncDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueue(record: SyncOutboxEntity)

    @Transaction
    suspend fun enqueueBatch(records: List<SyncOutboxEntity>) {
        records.forEach { enqueue(it) }
    }

    @Query(
        """
        SELECT * FROM sync_outbox
        WHERE worldId = :worldId
          AND nextAttemptAtEpochMs <= :nowEpochMs
          AND attemptCount <= :maxAttempts
        ORDER BY queuedAtEpochMs ASC
        LIMIT :limit
        """
    )
    suspend fun loadDueOutbox(
        worldId: String,
        nowEpochMs: Long,
        maxAttempts: Int,
        limit: Int
    ): List<SyncOutboxEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM sync_outbox WHERE worldId = :worldId)")
    suspend fun hasPendingOutbox(worldId: String): Boolean

    @Query("SELECT * FROM sync_outbox WHERE eventId = :eventId LIMIT 1")
    suspend fun findPending(eventId: String): SyncOutboxEntity?

    @Query(
        """
        UPDATE sync_outbox
        SET attemptCount = :attemptCount,
            nextAttemptAtEpochMs = :nextAttemptAtEpochMs,
            lastFailureCode = :failureCode
        WHERE eventId = :eventId
        """
    )
    suspend fun recordAttempt(
        eventId: String,
        attemptCount: Int,
        nextAttemptAtEpochMs: Long,
        failureCode: String?
    )

    @Query("DELETE FROM sync_outbox WHERE eventId = :eventId")
    suspend fun markDelivered(eventId: String)

    @Query("SELECT * FROM sync_cursors WHERE worldId = :worldId LIMIT 1")
    suspend fun getCursor(worldId: String): SyncCursorEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCursorIfMissing(cursor: SyncCursorEntity)

    @Query(
        """
        UPDATE sync_cursors
        SET serverSequence = MAX(serverSequence, :serverSequence),
            updatedAtEpochMs = :updatedAtEpochMs
        WHERE worldId = :worldId
        """
    )
    suspend fun updateCursorMonotonically(
        worldId: String,
        serverSequence: Long,
        updatedAtEpochMs: Long
    )

    @Query("SELECT * FROM sync_events WHERE worldId = :worldId AND eventId = :eventId LIMIT 1")
    suspend fun findRemoteById(worldId: String, eventId: String): SyncedEventEntity?

    @Query("SELECT * FROM sync_events WHERE worldId = :worldId AND serverSequence = :sequence LIMIT 1")
    suspend fun findRemoteBySequence(worldId: String, sequence: Long): SyncedEventEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRemoteEvent(event: SyncedEventEntity)

    @Query(
        """
        SELECT * FROM sync_events
        WHERE worldId = :worldId AND serverSequence > :afterSequence
        ORDER BY serverSequence ASC
        LIMIT :limit
        """
    )
    suspend fun loadRemoteEvents(
        worldId: String,
        afterSequence: Long,
        limit: Int
    ): List<SyncedEventEntity>

    @Query("SELECT * FROM sync_events WHERE worldId = :worldId ORDER BY serverSequence ASC LIMIT :limit")
    suspend fun loadAllRemoteEvents(worldId: String, limit: Int): List<SyncedEventEntity>

    @Query("SELECT * FROM sync_events WHERE worldId = :worldId AND eventType = 'world_update' ORDER BY serverSequence DESC LIMIT 1")
    suspend fun latestCheckpoint(worldId: String): SyncedEventEntity?

    @Transaction
    suspend fun applyRemotePage(
        worldId: String,
        events: List<SyncedEventEntity>,
        nextCursor: Long,
        updatedAtEpochMs: Long
    ) {
        // Replayed pages are safe, but a reused event ID or server sequence
        // with different contents is treated as corruption, not ignored.
        for (event in events) {
            val byId = findRemoteById(worldId, event.eventId)
            val bySequence = findRemoteBySequence(worldId, event.serverSequence)
            check((byId == null || byId == event) && (bySequence == null || bySequence == event)) {
                "Conflicting event ID or server sequence in sync database"
            }
            if (byId == null && bySequence == null) insertRemoteEvent(event)
        }
        insertCursorIfMissing(
            SyncCursorEntity(worldId, serverSequence = 0L, updatedAtEpochMs = updatedAtEpochMs)
        )
        updateCursorMonotonically(worldId, nextCursor, updatedAtEpochMs)
    }
}

@Database(
    entities = [SyncOutboxEntity::class, SyncedEventEntity::class, SyncCursorEntity::class, LocalWorldSnapshotEntity::class, LocalSyncBaselineEntity::class],
    version = 3,
    exportSchema = false
)
abstract class SyncDatabase : RoomDatabase() {
    abstract fun syncDao(): SyncDao
    abstract fun worldSnapshotDao(): LocalWorldSnapshotDao
    abstract fun syncBaselineDao(): LocalSyncBaselineDao

    companion object {
        @Volatile
        private var instance: SyncDatabase? = null

        fun get(context: Context): SyncDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SyncDatabase::class.java,
                    "you_are_my_soul_sync.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_world_snapshot` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`encryptedPayload` TEXT NOT NULL, " +
                        "`updatedAtEpochMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_sync_baseline` (" +
                        "`id` INTEGER NOT NULL, " +
                        "`encryptedPayload` TEXT NOT NULL, " +
                        "`updatedAtEpochMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }
    }
}

/**
 * Durable local sync queue and atomic local checkpoint/baseline commits.
 */
class RoomSyncStore(context: Context) {
    private val database = SyncDatabase.get(context)
    private val dao = database.syncDao()

    suspend fun loadBaseline(): LocalSyncBaselineEntity? =
        database.syncBaselineDao().load()

    suspend fun insertBaselineIfMissing(baseline: LocalSyncBaselineEntity) {
        database.syncBaselineDao().insertIfMissing(baseline)
    }

    suspend fun updateBaseline(baseline: LocalSyncBaselineEntity) {
        database.withTransaction { database.syncBaselineDao().save(baseline) }
    }

    suspend fun commitRemoteState(
        snapshot: LocalWorldSnapshotEntity,
        baseline: LocalSyncBaselineEntity
    ) {
        database.withTransaction {
            database.worldSnapshotDao().save(snapshot)
            database.syncBaselineDao().save(baseline)
        }
    }

    suspend fun commitLocalChange(
        snapshot: LocalWorldSnapshotEntity,
        baseline: LocalSyncBaselineEntity,
        events: List<WorldSyncEvent>,
        queuedAtEpochMs: Long = System.currentTimeMillis()
    ) {
        val records = toOutboxRecords(events, queuedAtEpochMs)
        database.withTransaction {
            database.worldSnapshotDao().save(snapshot)
            database.syncBaselineDao().save(baseline)
            database.syncDao().enqueueBatch(records)
            records.forEach { record ->
                val stored = requireNotNull(database.syncDao().findPending(record.eventId)) {
                    "Sync outbox insert did not persist"
                }
                check(stored == record) { "Sync event ID was reused with different content" }
            }
        }
    }

    suspend fun enqueue(event: WorldSyncEvent, queuedAtEpochMs: Long = System.currentTimeMillis()) {
        enqueueAll(listOf(event), queuedAtEpochMs)
    }

    suspend fun enqueueAll(
        events: List<WorldSyncEvent>,
        queuedAtEpochMs: Long = System.currentTimeMillis()
    ) {
        val records = toOutboxRecords(events, queuedAtEpochMs)
        if (records.isEmpty()) return
        dao.enqueueBatch(records)
        records.forEach { record ->
            val stored = requireNotNull(dao.findPending(record.eventId)) {
                "Sync outbox insert did not persist"
            }
            check(
                stored.worldId == record.worldId &&
                    stored.actorUserId == record.actorUserId &&
                    stored.eventType == record.eventType &&
                    stored.ciphertextBase64 == record.ciphertextBase64 &&
                    stored.clientCreatedAtEpochMs == record.clientCreatedAtEpochMs
            ) { "Sync event ID was reused with different content" }
        }
    }

    private fun toOutboxRecords(
        events: List<WorldSyncEvent>,
        queuedAtEpochMs: Long
    ): List<SyncOutboxEntity> {
        require(queuedAtEpochMs > 0L)
        require(events.size <= MAX_LOCAL_MUTATION_EVENTS)
        return events.map { event ->
            require(SyncProtocolRules.validate(event) == null) { "Invalid encrypted sync event" }
            SyncOutboxEntity(
                eventId = event.eventId.toString(),
                worldId = event.worldId.toString(),
                actorUserId = event.actorUserId.toString(),
                eventType = event.type.wireValue,
                ciphertextBase64 = event.ciphertextBase64,
                clientCreatedAtEpochMs = event.clientCreatedAtEpochMs,
                queuedAtEpochMs = queuedAtEpochMs,
                attemptCount = 0,
                nextAttemptAtEpochMs = queuedAtEpochMs,
                lastFailureCode = null
            )
        }
    }

    suspend fun hasPendingEvents(worldId: java.util.UUID): Boolean =
        dao.hasPendingOutbox(worldId.toString())

    suspend fun dueEvents(
        worldId: java.util.UUID,
        nowEpochMs: Long = System.currentTimeMillis(),
        limit: Int = SyncProtocolRules.MAX_EVENTS_PER_PAGE
    ): List<PendingSyncEvent> {
        require(limit in 1..SyncProtocolRules.MAX_EVENTS_PER_PAGE)
        return dao.loadDueOutbox(
            worldId = worldId.toString(),
            nowEpochMs = nowEpochMs,
            maxAttempts = SyncProtocolRules.MAX_PENDING_ATTEMPTS,
            limit = limit
        ).map { row ->
            val type = requireNotNull(SyncEventType.fromWire(row.eventType)) {
                "Unknown persisted sync event type"
            }
            PendingSyncEvent(
                event = WorldSyncEvent(
                    eventId = java.util.UUID.fromString(row.eventId),
                    worldId = java.util.UUID.fromString(row.worldId),
                    actorUserId = java.util.UUID.fromString(row.actorUserId),
                    type = type,
                    ciphertextBase64 = row.ciphertextBase64,
                    clientCreatedAtEpochMs = row.clientCreatedAtEpochMs
                ),
                queuedAtEpochMs = row.queuedAtEpochMs,
                attemptCount = row.attemptCount,
                nextAttemptAtEpochMs = row.nextAttemptAtEpochMs
            )
        }
    }

    suspend fun recordFailure(eventId: java.util.UUID, nowEpochMs: Long, safeFailureCode: String?) {
        require(nowEpochMs > 0L)
        val row = dao.findPending(eventId.toString()) ?: return
        val nextAttempt = (row.attemptCount + 1).coerceAtMost(SyncProtocolRules.MAX_PENDING_ATTEMPTS)
        val multiplier = 1L shl (nextAttempt - 1).coerceAtLeast(0)
        val delayMs = (15_000L * multiplier).coerceAtMost(MAX_RETRY_DELAY_MS)
        dao.recordAttempt(
            eventId = eventId.toString(),
            attemptCount = nextAttempt,
            nextAttemptAtEpochMs = nowEpochMs + delayMs,
            failureCode = safeFailureCode?.filter { it.isLetterOrDigit() || it == '_' }?.take(64)
        )
    }

    suspend fun markDelivered(eventId: java.util.UUID) {
        dao.markDelivered(eventId.toString())
    }

    suspend fun cursor(worldId: java.util.UUID): SyncCursor =
        SyncCursor(dao.getCursor(worldId.toString())?.serverSequence ?: 0L)

    suspend fun allRemoteEvents(worldId: java.util.UUID): List<SequencedWorldEvent> {
        val checkpoint = dao.latestCheckpoint(worldId.toString()) ?: return emptyList()
        val rows = mutableListOf(checkpoint)
        var cursor = checkpoint.serverSequence
        while (rows.size < MAX_REPLAY_EVENTS) {
            val page = dao.loadRemoteEvents(
                worldId = worldId.toString(),
                afterSequence = cursor,
                limit = minOf(REPLAY_PAGE_SIZE, MAX_REPLAY_EVENTS - rows.size)
            )
            if (page.isEmpty()) break
            rows += page
            cursor = page.last().serverSequence
            if (page.size < REPLAY_PAGE_SIZE) break
        }
        check(
            dao.loadRemoteEvents(worldId.toString(), cursor, 1).isEmpty()
        ) { "World event history exceeds the safe replay limit" }
        return rows.distinctBy { it.eventId }.sortedBy { it.serverSequence }.map { row ->
            val type = requireNotNull(SyncEventType.fromWire(row.eventType)) {
                "Unknown persisted remote event type"
            }
            SequencedWorldEvent(
                serverSequence = row.serverSequence,
                event = WorldSyncEvent(
                    eventId = java.util.UUID.fromString(row.eventId),
                    worldId = java.util.UUID.fromString(row.worldId),
                    actorUserId = java.util.UUID.fromString(row.actorUserId),
                    type = type,
                    ciphertextBase64 = row.ciphertextBase64,
                    clientCreatedAtEpochMs = row.clientCreatedAtEpochMs
                )
            )
        }
    }

    suspend fun applyRemotePage(
        worldId: java.util.UUID,
        page: SyncPage,
        requestedAfter: SyncCursor,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        require(SyncProtocolRules.validatePage(page, requestedAfter) == null) {
            "Rejected invalid synchronization page"
        }
        require(cursor(worldId) == requestedAfter) {
            "Local synchronization cursor changed; discard this stale page"
        }
        require(page.events.all { it.event.worldId == worldId }) {
            "Synchronization page contains an event from another world"
        }
        val entities = page.events.map { item ->
            SyncedEventEntity(
                worldId = item.event.worldId.toString(),
                eventId = item.event.eventId.toString(),
                actorUserId = item.event.actorUserId.toString(),
                eventType = item.event.type.wireValue,
                ciphertextBase64 = item.event.ciphertextBase64,
                clientCreatedAtEpochMs = item.event.clientCreatedAtEpochMs,
                serverSequence = item.serverSequence
            )
        }
        dao.applyRemotePage(
            worldId = worldId.toString(),
            events = entities,
            nextCursor = page.nextCursor.serverSequence,
            updatedAtEpochMs = nowEpochMs
        )
    }

    private companion object {
        const val MAX_REPLAY_EVENTS = 10_000
        const val REPLAY_PAGE_SIZE = 500
        const val MAX_RETRY_DELAY_MS = 6 * 60 * 60 * 1000L
        const val MAX_LOCAL_MUTATION_EVENTS = 500
    }
}
