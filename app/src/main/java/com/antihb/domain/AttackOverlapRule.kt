package com.antihb.domain

import java.time.Instant

data class AttackInterval(val id: Long?, val start: Instant, val end: Instant?)

object AttackOverlapRule {
    fun conflicts(first: AttackInterval, second: AttackInterval): Boolean {
        if (first.id != null && first.id == second.id) return false
        if (first.start == second.start) return true
        return (second.end == null || first.start < second.end) &&
            (first.end == null || second.start < first.end)
    }
}
