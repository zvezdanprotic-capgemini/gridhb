package com.antihb.domain

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeFormats {
    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.UK)
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.UK)
    fun date(date: LocalDate): String = date.format(dateFormatter)
    fun time(time: LocalTime): String = time.format(timeFormatter)
}
