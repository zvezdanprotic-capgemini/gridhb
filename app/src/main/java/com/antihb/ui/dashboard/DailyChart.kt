package com.antihb.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.antihb.domain.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

@Composable
fun DailyChart(entries: List<Entry>, range: ChartRange, today: LocalDate, zone: ZoneId, hybrid: Boolean, onDay: (LocalDate) -> Unit) {
    val count = (ChronoUnit.DAYS.between(range.first, range.last) + 1).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    val todayIndex = ChronoUnit.DAYS.between(range.first, today).toInt().coerceIn(0, count - 1)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = todayIndex)
    LaunchedEffect(zone, range.first) { state.scrollToItem(todayIndex) }
    val byDate = remember(entries, zone) { entries.groupBy { it.instant.atZone(zone).toLocalDate() } }
    val max = remember(byDate) {
        byDate.values.maxOfOrNull { list -> EntryKind.entries.maxOf { kind -> list.count { it.kind == kind } } }?.coerceAtLeast(1) ?: 1
    }
    Text("Swipe left or right to explore days. Tap a bar to see that day.")
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
        items(count, key = { range.first.plusDays(it.toLong()).toEpochDay() }) { index ->
            val date = range.first.plusDays(index.toLong())
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(DateTimeFormats.date(date), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    val kinds = if (hybrid) listOf(EntryKind.HEARTBURN, EntryKind.FOOD, EntryKind.DRINK) else listOf(EntryKind.HEARTBURN)
                    kinds.forEach { kind ->
                        val value = byDate[date].orEmpty().count { it.kind == kind }
                        val label = when (kind) { EntryKind.FOOD -> "Food"; EntryKind.DRINK -> "Drinks"; EntryKind.HEARTBURN -> "Heartburn" }
                        Column(
                            Modifier.widthIn(min = 88.dp).semantics(mergeDescendants = true) {
                                contentDescription = "${DateTimeFormats.date(date)}, $label, $value"
                            }.clickable { onDay(date) }.padding(4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.height(180.dp).width(72.dp), contentAlignment = Alignment.BottomCenter) {
                                Box(Modifier.fillMaxWidth().height((48 + 132f * value / max).dp).background(kindColor(kind)), contentAlignment = Alignment.Center) {
                                    Text(value.toString(), color = Color.Black, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                            Text(label)
                        }
                    }
                }
            }
        }
    }
}

fun kindColor(kind: EntryKind): Color = when (kind) {
    EntryKind.FOOD -> Color(0xFFA5D6A7)
    EntryKind.DRINK -> Color(0xFF90CAF9)
    EntryKind.HEARTBURN -> Color(0xFFFFAB91)
}
