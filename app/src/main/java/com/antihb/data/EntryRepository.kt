package com.antihb.data

import androidx.room.withTransaction
import com.antihb.data.db.AppDatabase
import com.antihb.data.db.ConsumptionEntity
import com.antihb.data.db.HeartburnEntity
import com.antihb.domain.Entry
import com.antihb.domain.EntryKind
import com.antihb.domain.validateAttacks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

interface Entries {
    val changes: Flow<List<Entry>>
    suspend fun snapshot(): List<Entry>
    suspend fun save(entry: Entry): String?
    suspend fun delete(id: Long): String?
    suspend fun replace(entries: List<Entry>): String?
    suspend fun <T> readSnapshot(block: suspend (List<Entry>) -> T): T
    suspend fun cleanup()
}

class EntryRepository(private val db: AppDatabase, private val photos: Photos) : Entries {
    private val dao = db.entries()
    private val mutex = Mutex()
    override val changes = combine(dao.observeConsumption(), dao.observeHeartburn()) { _, _ -> Unit }
        .map { db.withTransaction { read().sortedBy { it.start } } }

    private suspend fun read() = dao.consumption().map { it.entry() } + dao.heartburn().map { it.entry() }
    override suspend fun snapshot(): List<Entry> = mutex.withLock { db.withTransaction { read() } }
    override suspend fun <T> readSnapshot(block: suspend (List<Entry>) -> T): T =
        mutex.withLock { block(db.withTransaction { read() }) }

    private suspend fun put(entry: Entry) {
        if (entry.kind == EntryKind.HEARTBURN) {
            dao.put(HeartburnEntity(entry.id, entry.start, entry.end, requireNotNull(entry.severity), entry.description))
        } else {
            dao.put(ConsumptionEntity(entry.id, entry.kind.name, entry.start, entry.description, entry.size, entry.photo))
        }
    }

    override suspend fun save(entry: Entry): String? = mutex.withLock {
        val normalized = entry.normalized()
        var oldPhoto: String? = null
        var promoted: String? = null
        db.withTransaction {
            val current = read()
            val old = current.find { it.id == entry.id }
            require(old == null || old.kind == entry.kind) { "An entry's category cannot change." }
            oldPhoto = old?.photo
            validateAttacks(current.filter { it.id != entry.id } + normalized)
            val reference = normalized.photo
            promoted = if (reference != null && reference != oldPhoto) photos.promote(reference) else null
            put(normalized.copy(photo = promoted ?: reference))
        }
        val remove = listOfNotNull(
            oldPhoto?.takeIf { it != normalized.photo },
            normalized.photo?.takeIf { promoted != null && it.startsWith("pending-") },
        )
        cleanupFiles(remove)
    }

    private fun cleanupFiles(references: List<String>): String? {
        val failures = references.mapNotNull { reference ->
            try { photos.delete(reference); null }
            catch (error: IOException) { error.message ?: "An unused photo could not be deleted." }
            catch (error: SecurityException) { "An unused photo could not be deleted: ${error.message}" }
        }
        return failures.takeIf { it.isNotEmpty() }?.joinToString("\n")
    }

    override suspend fun delete(id: Long): String? = mutex.withLock {
        val photo = db.withTransaction {
            val old = read().find { it.id == id } ?: throw IllegalArgumentException("The entry no longer exists.")
            dao.deleteConsumption(id)
            dao.deleteHeartburn(id)
            old.photo
        }
        cleanupFiles(listOfNotNull(photo))
    }

    override suspend fun replace(entries: List<Entry>): String? = mutex.withLock {
        val normalized = entries.map { it.normalized() }
        require(normalized.map { it.id }.distinct().size == normalized.size) { "Duplicate entry identifiers." }
        validateAttacks(normalized)
        val oldPhotos = db.withTransaction {
            val old = read().mapNotNull { it.photo }
            dao.clearConsumption()
            dao.clearHeartburn()
            normalized.forEach { put(it) }
            old
        }
        cleanupFiles(oldPhotos.filter { old -> normalized.none { it.photo == old } })
    }

    override suspend fun cleanup() = mutex.withLock {
        photos.cleanup(db.withTransaction { read().mapNotNull { it.photo }.toSet() })
    }
}
