package com.antihb.ui.dashboard

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.antihb.domain.*
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun DayTimeline(items: List<TimelineItem>, date: LocalDate, zone: ZoneId, initialMinute: Float, onEntry: (Entry) -> Unit) {
    val day = CalendarRules.day(date, zone)
    val dayMinutes = day.duration.toMinutes().toFloat()
    var span by rememberSaveable(date.toString(), zone.id) { mutableFloatStateOf(360f) }
    var offset by rememberSaveable(date.toString(), zone.id) { mutableFloatStateOf((initialMinute - 180).coerceIn(0f, dayMinutes - 360)) }
    var chooser by remember { mutableStateOf<List<Entry>>(emptyList()) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Timeline: ${span.toInt()} minutes visible. Drag to scroll; pinch to zoom.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { span = TimelineLayout.span(span / 2, dayMinutes); offset = offset.coerceIn(0f, dayMinutes - span) }) { Text("Zoom in") }
            OutlinedButton(onClick = { span = TimelineLayout.span(span * 2, dayMinutes); offset = offset.coerceIn(0f, dayMinutes - span) }) { Text("Zoom out") }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val viewport = maxWidth.value
            val totalWidth = viewport * dayMinutes / span
            val targets = remember(items, totalWidth, day) { TimelineLayout.targets(items, day.start, totalWidth, dayMinutes) }
            Canvas(
                Modifier.fillMaxWidth().height(220.dp).clipToBounds().semantics {
                    contentDescription = "Timeline for ${DateTimeFormats.date(date)}. Food, drinks and heartburn. Every event is also available in the list below."
                }.pointerInput(dayMinutes, viewport) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val anchor = (centroid.x / density / viewport).coerceIn(0f, 1f)
                        val newSpan = TimelineLayout.span(span / zoom, dayMinutes)
                        offset = (offset + span * anchor - newSpan * anchor - pan.x / density / viewport * span).coerceIn(0f, dayMinutes - newSpan)
                        span = newSpan
                    }
                }.pointerInput(targets, offset, span) {
                    detectTapGestures { point ->
                        val x = point.x / density + offset / dayMinutes * totalWidth
                        val hits = targets.find { x >= it.left && x <= it.right }?.items.orEmpty().map { it.entry }
                        if (hits.size == 1) onEntry(hits.single()) else if (hits.isNotEmpty()) chooser = hits
                    }
                },
            ) {
                val pxPerMinute = size.width / span
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.DKGRAY; textSize = 12.dp.toPx() }
                val step = if (span <= 60) 10 else if (span <= 360) 60 else 120
                for (minute in 0..dayMinutes.toInt() step step) {
                    val x = (minute - offset) * pxPerMinute
                    if (x in -20f..size.width + 20f) {
                        drawLine(Color.LightGray, Offset(x, 30.dp.toPx()), Offset(x, size.height), 1.dp.toPx())
                        val instant = day.start.plusSeconds(minute * 60L).atZone(zone)
                        val label = DateTimeFormats.time(instant.toLocalTime())
                        drawContext.canvas.nativeCanvas.drawText(label, x + 2.dp.toPx(), 20.dp.toPx(), labelPaint)
                        if (dayMinutes != 1440f) drawContext.canvas.nativeCanvas.drawText(instant.offset.id, x + 2.dp.toPx(), 34.dp.toPx(), labelPaint)
                    }
                }
                items.forEach { item ->
                    val start = Duration.between(day.start, item.start).toMinutes()
                    val end = Duration.between(day.start, item.end).toMinutes()
                    val x = (start - offset) * pxPerMinute
                    val width = maxOf(4.dp.toPx(), (end - start) * pxPerMinute)
                    val row = when (item.entry.kind) { EntryKind.HEARTBURN -> 55; EntryKind.FOOD -> 110; EntryKind.DRINK -> 165 }
                    drawRect(kindColor(item.entry.kind), Offset(x, row.dp.toPx()), Size(width, 38.dp.toPx()))
                    drawContext.canvas.nativeCanvas.drawText(item.entry.label, x + 4.dp.toPx(), (row + 25).dp.toPx(), labelPaint)
                }
            }
        }
    }
    if (chooser.isNotEmpty()) AlertDialog(
        onDismissRequest = { chooser = emptyList() },
        title = { Text("Choose an entry") },
        text = {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                chooser.forEach { entry ->
                    TextButton(onClick = { chooser = emptyList(); onEntry(entry) }) { Text("${entry.label}: ${entry.description.ifEmpty { "Severity ${entry.severity}" }}") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { chooser = emptyList() }) { Text("Cancel") } },
    )
}
