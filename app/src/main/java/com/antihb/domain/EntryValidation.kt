package com.antihb.domain

import java.time.Instant
import java.time.temporal.ChronoUnit

data class ValidationResult<T>(val value: T?, val errors: Map<String, String>)
data class ValidConsumption(val occurredAt: Instant, val description: String, val size: String)
data class ValidHeartburn(val start: Instant, val end: Instant?, val severity: Int, val description: String)

object EntryValidation {
    fun consumption(time: Instant?, description: String, size: String): ValidationResult<ValidConsumption> {
        val trimmedDescription = description.trim()
        val trimmedSize = size.trim()
        val errors = mutableMapOf<String, String>()
        if (time == null) errors["time"] = "Choose a date and time."
        if (trimmedDescription.isEmpty()) errors["description"] = "Enter a description."
        else if (trimmedDescription.length > 200) errors["description"] = "Use at most 200 characters."
        if (trimmedSize.length > 100) errors["size"] = "Use at most 100 characters."
        val value = if (errors.isEmpty() && time != null) {
            ValidConsumption(time.truncatedTo(ChronoUnit.MINUTES), trimmedDescription, trimmedSize)
        } else null
        return ValidationResult(value, errors)
    }

    fun heartburn(start: Instant?, end: Instant?, severity: Int?, description: String): ValidationResult<ValidHeartburn> {
        val normalizedStart = start?.truncatedTo(ChronoUnit.MINUTES)
        val normalizedEnd = end?.truncatedTo(ChronoUnit.MINUTES)
        val trimmedDescription = description.trim()
        val errors = mutableMapOf<String, String>()
        if (normalizedStart == null) errors["start"] = "Choose a start date and time."
        if (severity == null || severity !in 1..10) errors["severity"] = "Choose a severity from 1 to 10."
        if (normalizedStart != null && normalizedEnd != null && normalizedEnd < normalizedStart) {
            errors["end"] = "The end cannot be before the start."
        }
        if (trimmedDescription.length > 1000) errors["description"] = "Use at most 1,000 characters."
        val value = if (errors.isEmpty() && normalizedStart != null && severity != null) {
            ValidHeartburn(normalizedStart, normalizedEnd, severity, trimmedDescription)
        } else null
        return ValidationResult(value, errors)
    }
}
