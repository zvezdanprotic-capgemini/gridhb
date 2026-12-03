package com.antihb.ui.entry

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antihb.domain.Entry
import com.antihb.domain.EntryKind
import com.antihb.ui.AppViewModel

@Composable
fun EntryDetails(entry: Entry, vm: AppViewModel, onEdit: () -> Unit, onDeleted: () -> Unit, onBack: () -> Unit) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    var delete by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(entry.label, style = MaterialTheme.typography.headlineSmall)
        Text("${if (entry.kind == EntryKind.HEARTBURN) "Started at" else "When"}: ${formatMoment(entry.start, vm.container.timeZone())}")
        if (entry.kind == EntryKind.HEARTBURN) {
            Text("Ended at: ${entry.end?.let { formatMoment(it, vm.container.timeZone()) } ?: "Ongoing"}")
            Text("Severity: ${entry.severity}/10")
        }
        Text("Description: ${entry.description.ifEmpty { "None" }}")
        if (entry.kind != EntryKind.HEARTBURN) Text("Size: ${entry.size.ifEmpty { "Not recorded" }}")
        entry.photo?.let { PhotoPreview(it, vm.container.photos) }
        Button(enabled = !busy, onClick = onEdit) { Text(if (entry.photo == null) "Edit" else "Edit / retake / remove photo") }
        OutlinedButton(enabled = !busy, onClick = { delete = true }) { Text("Delete") }
        OutlinedButton(enabled = !busy, onClick = onBack) { Text("Back") }
    }
    if (delete) AlertDialog(
        onDismissRequest = { if (!busy) delete = false },
        title = { Text("Delete entry?") },
        text = { Text("This also deletes its photo. This cannot be undone.") },
        confirmButton = { TextButton(enabled = !busy, onClick = { vm.delete(entry) { delete = false; onDeleted() } }) { Text("Delete entry") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { delete = false }) { Text("Cancel") } },
    )
}
