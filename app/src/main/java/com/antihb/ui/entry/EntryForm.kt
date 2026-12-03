package com.antihb.ui.entry

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antihb.domain.*
import com.antihb.ui.AppViewModel
import com.antihb.ui.camera.CameraScreen
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EntryForm(vm: AppViewModel, kind: EntryKind, existing: Entry?, endNow: Boolean, onSaved: () -> Unit, onBack: () -> Unit) {
    val clock = vm.container.clock
    val zone = vm.container.timeZone()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val id = rememberSaveable { existing?.id ?: (UUID.randomUUID().mostSignificantBits and Long.MAX_VALUE) }
    val baselineStart = rememberSaveable { existing?.start ?: CalendarRules.now(clock).toEpochMilli() }
    var start by rememberSaveable { mutableLongStateOf(baselineStart) }
    var end by rememberSaveable { mutableStateOf(if (endNow) CalendarRules.now(clock).toEpochMilli() else existing?.end) }
    var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    var size by rememberSaveable { mutableStateOf(existing?.size.orEmpty()) }
    var severity by rememberSaveable { mutableIntStateOf(existing?.severity ?: 0) }
    var photo by rememberSaveable { mutableStateOf(existing?.photo) }
    var camera by rememberSaveable { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val dirty = start != baselineStart || end != existing?.end || description != existing?.description.orEmpty() ||
        size != existing?.size.orEmpty() || severity != (existing?.severity ?: 0) || photo != existing?.photo
    val leave = { if (!busy) { if (dirty) discard = true else onBack() } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) camera = true else permissionDenied = true
    }
    BackHandler(enabled = !camera) { leave() }
    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("Discard unsaved changes?") },
            text = { Text("Your changes have not been saved.") },
            confirmButton = { TextButton(onClick = { vm.discardPending(photo); discard = false; onBack() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep editing") } },
        )
    }
    if (camera) {
        CameraScreen(vm, onCaptured = { vm.discardPending(photo); photo = it; camera = false }, onCancel = { camera = false })
        return
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("${if (existing == null) "Add" else "Edit"} ${when (kind) { EntryKind.FOOD -> "food"; EntryKind.DRINK -> "drinks"; EntryKind.HEARTBURN -> "heartburn" }}", style = MaterialTheme.typography.headlineSmall)
        DateTimeInput(if (kind == EntryKind.HEARTBURN) "Started at" else "When", start, clock, zone, !busy) { if (it != null) start = it }
        errors["start"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (kind == EntryKind.HEARTBURN) {
            DateTimeInput("Ended at", end, clock, zone, !busy) { end = it }
            if (end != null) TextButton(enabled = !busy, onClick = { end = null }) { Text("Clear end (ongoing)") }
            errors["end"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Text("Severity (1-10)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..10).forEach { value ->
                    FilterChip(selected = severity == value, onClick = { severity = value }, enabled = !busy, label = { Text(value.toString()) })
                }
            }
            errors["severity"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        val max = if (kind == EntryKind.HEARTBURN) 1000 else 200
        OutlinedTextField(
            value = description, onValueChange = { description = it.take(max) },
            enabled = !busy, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text(errors["description"] ?: "${description.length}/$max") },
            isError = "description" in errors,
        )
        if (kind != EntryKind.HEARTBURN) {
            OutlinedTextField(
                value = size, onValueChange = { size = it.take(100) },
                enabled = !busy, label = { Text("Size (optional)") }, modifier = Modifier.fillMaxWidth(),
                supportingText = { Text(errors["size"] ?: "${size.length}/100") }, isError = "size" in errors,
            )
            photo?.let { PhotoPreview(it, vm.container.photos) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !busy, onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) camera = true
                    else permission.launch(Manifest.permission.CAMERA)
                }) { Text(if (photo == null) "Take photo" else "Retake photo") }
                if (photo != null) TextButton(enabled = !busy, onClick = { vm.discardPending(photo); photo = null }) { Text("Remove photo") }
            }
            if (permissionDenied) {
                Text("Camera permission was denied. You can save without a photo. If permission is permanently denied, enable Camera in the app settings.")
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) }) {
                    Text("Open app settings")
                }
            }
        }
        Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
            errors = if (kind == EntryKind.HEARTBURN) EntryValidation.heartburn(java.time.Instant.ofEpochMilli(start), end?.let(java.time.Instant::ofEpochMilli), severity.takeIf { it != 0 }, description).errors
            else EntryValidation.consumption(java.time.Instant.ofEpochMilli(start), description, size).errors
            if (errors.isEmpty()) vm.save(Entry(id, kind, start, if (kind == EntryKind.HEARTBURN) end else null, description, size, severity.takeIf { it != 0 }, photo), onSaved)
        }) { Text(if (busy) "Saving..." else "Save") }
        OutlinedButton(enabled = !busy, onClick = leave) { Text("Back") }
    }
}
