package com.antihb.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antihb.ui.AppViewModel
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun BackupScreen(vm: AppViewModel, onBack: () -> Unit) {
    val busy by vm.busy.collectAsStateWithLifecycle()
    val staged by vm.staged.collectAsStateWithLifecycle()
    var filename by rememberSaveable { mutableStateOf("") }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) vm.export(uri, filename)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.stage(uri)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Backup and restore", style = MaterialTheme.typography.headlineSmall)
        Text("Backup files are not encrypted. Anyone with the file can read your entries and photos. Keep them safe.")
        Text("Create a file on your phone, then copy it to your laptop over USB. To restore, copy it back to the phone and select it here.")
        Button(enabled = !busy && staged == null, onClick = {
            filename = "antihb-backup-${vm.container.clock.instant().atZone(vm.container.timeZone()).format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.UK))}.zip"
            create.launch(filename)
        }) { Text("Create backup") }
        OutlinedButton(enabled = !busy && staged == null, onClick = { open.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) { Text("Restore backup") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        OutlinedButton(enabled = !busy, onClick = onBack) { Text("Back") }
    }
    if (staged != null) AlertDialog(
        onDismissRequest = { if (!busy) vm.cancelRestore() },
        title = { Text("Replace all current data?") },
        text = { Text("This backup contains ${staged!!.entries.size} entries. All current entries and photos will be replaced. This cannot be undone. Create a backup of your current data first if you need to keep it.") },
        confirmButton = { TextButton(enabled = !busy, onClick = { vm.restore() }) { Text("Replace all data") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { vm.cancelRestore() }) { Text("Cancel") } },
    )
}
