package com.antihb.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.antihb.domain.Entry
import com.antihb.domain.EntryKind

@Entity(tableName = "consumption")
data class ConsumptionEntity(
    @PrimaryKey val id: Long,
    val kind: String,
    val occurredAt: Long,
    val description: String,
    val size: String,
    val photo: String?,
) {
    fun entry() = Entry(id, EntryKind.valueOf(kind), occurredAt, description = description, size = size, photo = photo)
}

@Entity(tableName = "heartburn")
data class HeartburnEntity(
    @PrimaryKey val id: Long,
    val start: Long,
    val end: Long?,
    val severity: Int,
    val description: String,
) {
    fun entry() = Entry(id, EntryKind.HEARTBURN, start, end, description, severity = severity)
}
