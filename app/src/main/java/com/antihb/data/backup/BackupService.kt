package com.antihb.data.backup

import com.antihb.data.Entries
import com.antihb.data.Photos
import com.antihb.domain.Entry
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.FilterOutputStream
import java.time.Clock
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.util.zip.CheckedInputStream
import java.util.zip.CRC32

data class StagedBackup(val directory: File, val entries: List<Entry>)

class BackupService(
    private val entries: Entries,
    private val photos: Photos,
    private val stagingRoot: File,
    private val clock: Clock,
) {
    suspend fun write(output: OutputStream): Int = entries.readSnapshot { snapshot ->
        require(snapshot.size <= 100000) { "Too many entries for this backup format (maximum 100,000)." }
        val readable = snapshot.mapNotNull { it.photo }.toSet().filter { reference ->
            val file = photos.file(reference)
            if (!file.isFile || !file.canRead()) false else {
                try { photos.validate(reference); true } catch (_: IOException) { false }
            }
        }.toSet()
        val missing = snapshot.count { it.photo != null && it.photo !in readable }
        val safeEntries = snapshot.map { if (it.photo != null && it.photo !in readable) it.copy(photo = null) else it }
        val encoded = BackupFormat.encode(safeEntries).toByteArray(Charsets.UTF_8)
        require(encoded.size <= 32L * 1024 * 1024) { "Entries exceed the supported 32 MiB backup size." }
        require(readable.all { photos.file(it).length() <= 20L * 1024 * 1024 }) { "A photo exceeds the supported 20 MiB backup size." }
        require(readable.sumOf { photos.file(it).length() } <= 512L * 1024 * 1024) { "Photos exceed the supported backup size." }
        val manifest = BackupManifest(createdAt = clock.instant().toString(), entryCount = snapshot.size, photoCount = readable.size, omittedPhotos = missing)
        val bounded = object : FilterOutputStream(output) {
            private var written = 0L
            private fun count(size: Int) {
                written += size
                require(written <= 512L * 1024 * 1024) { "The backup exceeds the supported 512 MiB archive size." }
            }
            override fun write(value: Int) { count(1); out.write(value) }
            override fun write(buffer: ByteArray, offset: Int, length: Int) { count(length); out.write(buffer, offset, length) }
        }
        ZipOutputStream(bounded).use { zip ->
            fun add(name: String, write: (OutputStream) -> Unit) {
                zip.putNextEntry(ZipEntry(name))
                write(zip)
                zip.closeEntry()
            }
            add("manifest.json") { it.write(BackupFormat.json.encodeToString(manifest).toByteArray(Charsets.UTF_8)) }
            add("entries.json") { it.write(encoded) }
            readable.forEach { reference ->
                add("photos/$reference") { target -> photos.file(reference).inputStream().use { it.copyTo(target) } }
            }
        }
        missing
    }

    fun stage(input: InputStream): StagedBackup {
        val directory = File(stagingRoot, UUID.randomUUID().toString())
        if (!directory.mkdirs()) throw IOException("Cannot prepare private restore storage.")
        try {
            val archive = File(directory, "backup.zip")
            input.use { source -> archive.outputStream().use { copyLimited(source, it, 512L * 1024 * 1024) } }
            val extracted = File(directory, "photos")
            if (!extracted.mkdir()) throw IOException("Cannot prepare restore photos.")
            ZipFile(archive).use { zip ->
                val items = zip.entries().asSequence().toList()
                require(items.size <= 100002 && items.map { it.name }.distinct().size == items.size) { "Invalid or duplicate backup files." }
                require(items.all {
                    !it.isDirectory && (it.name in setOf("manifest.json", "entries.json") ||
                        it.name.matches(Regex("photos/photo-[a-f0-9-]+\\.jpg")))
                }) { "The archive contains unexpected or unsafe paths." }
                fun text(name: String, limit: Long): String {
                    val item = zip.getEntry(name) ?: throw IllegalArgumentException("The backup is missing $name.")
                    val buffer = java.io.ByteArrayOutputStream()
                    CheckedInputStream(zip.getInputStream(item), CRC32()).use {
                        copyLimited(it, buffer, limit)
                        require(it.checksum.value == item.crc) { "The backup is damaged ($name)." }
                    }
                    return buffer.toString(Charsets.UTF_8.name())
                }
                val manifest = BackupFormat.manifest(text("manifest.json", 65536))
                var total = 0L
                val photoNames = items.filter { it.name.startsWith("photos/") }.map { item ->
                    val target = File(extracted, item.name.removePrefix("photos/"))
                    CheckedInputStream(zip.getInputStream(item), CRC32()).use { source ->
                        target.outputStream().use { total += copyLimited(source, it, 20L * 1024 * 1024) }
                        require(source.checksum.value == item.crc) { "The backup contains a damaged photo." }
                    }
                    require(total <= 512L * 1024 * 1024) { "The backup is too large to restore safely." }
                    target.name
                }.toSet()
                val restored = BackupFormat.entries(text("entries.json", 32L * 1024 * 1024), manifest, photoNames)
                return StagedBackup(directory, restored)
            }
        } catch (error: Exception) {
            if (!directory.deleteRecursively()) error.addSuppressed(IOException("Cannot clean up restore staging."))
            throw error
        }
    }

    suspend fun restore(staged: StagedBackup): String? {
        val copied = mutableListOf<String>()
        var committed = false
        try {
            val restored = staged.entries.map { entry ->
                val reference = entry.photo
                if (reference == null) entry else {
                    val pending = photos.newCapture()
                    File(staged.directory, "photos/$reference").copyTo(pending)
                    copied += pending.name
                    photos.validate(pending.name)
                    val permanent = photos.promote(pending.name)
                    copied += permanent
                    entry.copy(photo = permanent)
                }
            }
            val warning = entries.replace(restored)
            committed = true
            // After commit only temporary files are disposable; restored photos are now referenced.
            copied.removeAll { it.startsWith("photo-") }
            val cleanupWarnings = copied.mapNotNull {
                try { photos.delete(it); null } catch (error: IOException) { error.message }
            }
            val stageWarning = if (!staged.directory.deleteRecursively()) "Restored, but temporary restore files could not be removed." else null
            return (listOfNotNull(warning, stageWarning) + cleanupWarnings).takeIf { it.isNotEmpty() }?.joinToString("\n")
        } catch (error: Exception) {
            if (committed) return "Data restored, but cleanup could not finish: ${error.message}. Restart the app to retry unused-photo cleanup."
            copied.forEach {
                try { photos.delete(it) } catch (cleanup: IOException) { error.addSuppressed(cleanup) }
            }
            if (!staged.directory.deleteRecursively()) error.addSuppressed(IOException("Cannot clean up restore staging."))
            throw error
        }
    }

    fun discard(staged: StagedBackup) {
        if (!staged.directory.deleteRecursively()) throw IOException("Cannot remove temporary restore files.")
    }

    private fun copyLimited(input: InputStream, output: OutputStream, limit: Long): Long {
        var total = 0L
        val buffer = ByteArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= limit) { "The backup contains an oversized file." }
            output.write(buffer, 0, count)
        }
        return total
    }
}
