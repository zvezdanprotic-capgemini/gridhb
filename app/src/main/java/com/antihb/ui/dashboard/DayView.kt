package com.antihb.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.antihb.domain.*
import com.antihb.ui.entry.formatMoment
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayView(entries: List<Entry>, date: LocalDate, zone: ZoneId, now: Instant, range: ChartRange?, onDay: (LocalDate) -> Unit, onEntry: (Entry) -> Unit, onBack: () -> Unit) {
    val items = TimelineData.items(entries, date, zone, now)
    val day = CalendarRules.day(date, zone)
    val initial = if (date == now.atZone(zone).toLocalDate()) Duration.between(day.start, now).toMinutes().toFloat()
    else items.firstOrNull()?.let { Duration.between(day.start, it.start).toMinutes().toFloat() } ?: 0f
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(DateTimeFormats.date(date), style = MaterialTheme.typography.headlineSmall)
        Text("Timeline rows: Heartburn / Food / Drink")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = range != null && date > range.first, onClick = { onDay(date.minusDays(1)) }) { Text("Previous day") }
            OutlinedButton(enabled = range != null && date < range.last, onClick = { onDay(date.plusDays(1)) }) { Text("Next day") }
        }
        DayTimeline(items, date, zone, initial, onEntry)
        Text("Entries in time order", style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) Text("No entries on this day.")
        items.forEach { item ->
            ElevatedCard(Modifier.fillMaxWidth().clickable { onEntry(item.entry) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${item.entry.label}: ${item.entry.description.ifEmpty { "Severity ${item.entry.severity}/10" }}")
                    Text(formatMoment(item.entry.start, zone))
                    if (item.entry.kind == EntryKind.HEARTBURN) Text(item.entry.end?.let { "Ended ${formatMoment(it, zone)}" } ?: "Ongoing")
                }
            }
        }
        OutlinedButton(onClick = onBack) { Text("Back") }
    }
}
