package com.antihb.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID

@Serializable
enum class EntryKind { FOOD, DRINK, HEARTBURN }

@Serializable
data class Entry(
    val id: Long = UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE,
    val kind: EntryKind,
    val start: Long,
    val end: Long? = null,
    val description: String = "",
    val size: String = "",
    val severity: Int? = null,
    val photo: String? = null,
) {
    val instant: Instant get() = Instant.ofEpochMilli(start)
    val endInstant: Instant? get() = end?.let(Instant::ofEpochMilli)
    val label: String get() = when (kind) {
        EntryKind.FOOD -> "Food"
        EntryKind.DRINK -> "Drink"
        EntryKind.HEARTBURN -> "Heartburn"
    }

    fun normalized(): Entry {
        require(id > 0) { "Invalid entry identifier." }
        return if (kind == EntryKind.HEARTBURN) {
            require(photo == null && size.isEmpty()) { "Heartburn cannot have a photo or size." }
            val result = EntryValidation.heartburn(instant, endInstant, severity, description)
            val value = result.value ?: throw EntryValidationException(result.errors)
            copy(start = value.start.toEpochMilli(), end = value.end?.toEpochMilli(), severity = value.severity, description = value.description)
        } else {
            require(end == null && severity == null) { "Food and drinks cannot have an end or severity." }
            val result = EntryValidation.consumption(instant, description, size)
            val value = result.value ?: throw EntryValidationException(result.errors)
            copy(start = value.occurredAt.toEpochMilli(), description = value.description, size = value.size)
        }
    }
}

class EntryValidationException(val fields: Map<String, String>) :
    IllegalArgumentException(fields.values.joinToString("\n"))

fun validateAttacks(entries: List<Entry>) {
    val attacks = entries.filter { it.kind == EntryKind.HEARTBURN }.sortedBy { it.start }
    attacks.zipWithNext().forEach { (first, second) ->
        require(!AttackOverlapRule.conflicts(
            AttackInterval(first.id, first.instant, first.endInstant),
            AttackInterval(second.id, second.instant, second.endInstant),
        )) { "Only one heartburn attack can happen at a time. End the ongoing attack or adjust the times." }
    }
}
