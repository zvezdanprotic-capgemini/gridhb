package com.antihb.ui.entry

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.antihb.domain.CalendarRules
import com.antihb.domain.DateTimeFormats
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Calendar

fun formatMoment(value: Long, zone: ZoneId): String {
    val local = Instant.ofEpochMilli(value).atZone(zone)
    return "${DateTimeFormats.date(local.toLocalDate())} ${DateTimeFormats.time(local.toLocalTime())}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DateTimeInput(label: String, value: Long?, clock: Clock, zone: ZoneId, enabled: Boolean, onChange: (Long?) -> Unit) {
    val context = LocalContext.current
    var adjusted by remember { mutableStateOf(false) }
    Column {
        Text("$label: ${value?.let { formatMoment(it, zone) } ?: "Not set (ongoing)"}")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = enabled, onClick = {
                onChange(CalendarRules.now(clock).toEpochMilli()); adjusted = false
            }) { Text("Now") }
            OutlinedButton(enabled = enabled, onClick = {
                val local = Instant.ofEpochMilli(value ?: CalendarRules.now(clock).toEpochMilli()).atZone(zone).toLocalDateTime()
                val dialog = DatePickerDialog(context, { _, year, month, day ->
                    TimePickerDialog(context, { _, hour, minute ->
                        val resolved = CalendarRules.resolve(LocalDateTime.of(year, month + 1, day, hour, minute), zone)
                        adjusted = resolved.adjusted
                        onChange(resolved.instant.toEpochMilli())
                    }, local.hour, local.minute, true).show()
                }, local.year, local.monthValue - 1, local.dayOfMonth)
                dialog.datePicker.firstDayOfWeek = Calendar.MONDAY
                dialog.show()
            }) { Text("Select date and time") }
        }
        if (adjusted) Text("This time did not exist because the clocks changed. It has been moved forward.")
    }
}
