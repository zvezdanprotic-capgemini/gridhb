package com.antihb.ui

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.antihb.AntiHBApplication
import com.antihb.data.backup.StagedBackup
import com.antihb.domain.Entry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppViewModel(application: Application) : AndroidViewModel(application) {
    val container = (application as AntiHBApplication).container
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries = _entries.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded = _loaded.asStateFlow()
    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()
    private val _staged = MutableStateFlow<StagedBackup?>(null)
    val staged = _staged.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                container.entries.changes.collect { _entries.value = it; _loaded.value = true }
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                _message.value = "Cannot load entries: ${error.message ?: "storage unavailable"}. Free storage space if necessary and restart the app. Existing data has not been replaced."
            }
        }
        work("Clean up unused photos", { container.entries.cleanup() }) {}
    }

    fun notify(message: String) { _message.value = message }
    fun clearMessage() { _message.value = null }

    fun discardPending(reference: String?) {
        if (reference == null || !reference.startsWith("pending-")) return
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { container.photos.delete(reference) } }
            catch (error: Exception) {
                if (error is CancellationException) throw error
                notify("Cannot remove the unused photo: ${error.message}")
            }
        }
    }

    fun <T> work(label: String, action: suspend () -> T, success: (T) -> Unit) {
        if (_busy.value) {
            notify("Please wait for the current operation to finish.")
            return
        }
        _busy.value = true
        viewModelScope.launch {
            try {
                val value = withContext(Dispatchers.IO) { action() }
                success(value)
            } catch (error: Exception) {
                if (error is CancellationException) throw error
                notify("$label failed: ${error.message ?: "please retry"}")
            } finally { _busy.value = false }
        }
    }

    fun save(entry: Entry, done: () -> Unit) = work("Save", { container.entries.save(entry) }) { warning ->
        notify("Saved.${warning?.let { "\n$it" }.orEmpty()}")
        done()
    }

    fun delete(entry: Entry, done: () -> Unit) = work("Delete", { container.entries.delete(entry.id) }) { warning ->
        notify("Deleted.${warning?.let { "\n$it" }.orEmpty()}")
        done()
    }

    fun export(uri: Uri, name: String) = work("Backup", {
        val resolver = getApplication<Application>().contentResolver
        try {
            val actualName = if (uri.scheme == "file") uri.lastPathSegment ?: name else {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                } ?: uri.lastPathSegment ?: name
            }
            val output = resolver.openOutputStream(uri, "wt") ?: error("Cannot open the selected destination.")
            actualName to output.use { container.backup.write(it) }
        } catch (error: Exception) {
            try {
                if (DocumentsContract.isDocumentUri(getApplication(), uri)) DocumentsContract.deleteDocument(resolver, uri)
            } catch (cleanup: Exception) { error.addSuppressed(cleanup) }
            throw java.io.IOException("No backup was created. An incomplete file may remain at the selected destination; delete it before retrying. ${error.message}", error)
        }
    }) { (actualName, missing) -> notify("Backup created: $actualName\nPhotos not included: $missing") }

    fun stage(uri: Uri) = work("Read backup", {
        val input = getApplication<Application>().contentResolver.openInputStream(uri) ?: error("Cannot open the selected file.")
        input.use { container.backup.stage(it) }
    }) { _staged.value = it }

    fun cancelRestore() {
        val staged = _staged.value ?: return
        work("Discard restore", { container.backup.discard(staged) }) { _staged.value = null }
    }

    fun restore() {
        val staged = _staged.value ?: return
        work("Restore", { container.backup.restore(staged) }) { warning ->
            _staged.value = null
            notify("Backup restored.${warning?.let { "\n$it" }.orEmpty()}")
        }
    }
}
