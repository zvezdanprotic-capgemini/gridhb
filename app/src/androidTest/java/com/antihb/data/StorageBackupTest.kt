package com.antihb.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.antihb.data.backup.BackupService
import com.antihb.data.db.AppDatabase
import com.antihb.testing.Datasets
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class StorageBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var directory: File
    private lateinit var db: AppDatabase
    private lateinit var photos: PhotoStore
    private lateinit var repo: EntryRepository
    private lateinit var backup: BackupService

    @Before fun setup() {
        directory = File(context.cacheDir, "test-${UUID.randomUUID()}").apply { mkdirs() }
        open()
    }

    private fun open() {
        db = Room.databaseBuilder(context, AppDatabase::class.java, File(directory, "entries.db").path).build()
        photos = PhotoStore(File(directory, "photos"))
        repo = EntryRepository(db, photos)
        backup = BackupService(repo, photos, File(directory, "staging"), Datasets.clock)
    }

    @After fun close() { db.close(); assertTrue(directory.deleteRecursively()) }

    private fun pendingPhoto(width: Int = 40, height: Int = 60): String {
        val file = photos.newCapture()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
        bitmap.recycle()
        return photos.reduceCapture(file)
    }

    private fun failInserts() {
        db.openHelper.writableDatabase.execSQL("CREATE TRIGGER fail_insert BEFORE INSERT ON consumption BEGIN SELECT RAISE(ABORT, 'Test write failure'); END")
    }

    @Test fun I01_I02_reopenEditDelete() = runBlocking {
        Datasets.ds1.forEach { repo.save(it.copy(start = it.start + 37000)) }
        db.close(); open()
        assertEquals(9, repo.snapshot().size)
        assertTrue(repo.snapshot().all { it.start % 60000L == 0L })
        val food = repo.snapshot().first { it.id == 1L }
        repo.save(food.copy(description = "Edited"))
        repo.delete(2)
        db.close(); open()
        assertEquals("Edited", repo.snapshot().first { it.id == 1L }.description)
        assertFalse(repo.snapshot().any { it.id == 2L })
        assertNull(repo.snapshot().first { it.id == 8L }.end)
    }

    @Test fun I03_I06_I07_photoLifecycle() = runBlocking<Unit> {
        val pending = pendingPhoto()
        repo.save(Datasets.ds1.first().copy(photo = pending))
        val saved = repo.snapshot().single()
        val old = requireNotNull(saved.photo)
        assertTrue(photos.file(old).isFile)
        repo.save(saved.copy(photo = pendingPhoto()))
        assertFalse(photos.file(old).exists())
        val updated = repo.snapshot().single()
        repo.save(updated.copy(photo = null))
        assertFalse(photos.file(requireNotNull(updated.photo)).exists())
        repo.save(updated.copy(photo = pendingPhoto()))
        val last = repo.snapshot().single()
        repo.delete(last.id)
        assertFalse(photos.file(requireNotNull(last.photo)).exists())
        assertThrows(IllegalArgumentException::class.java) { photos.file("../escape.jpg") }
    }

    @Test fun I04_I05_I08_failedWritesKeepOldDataAndPhotos() = runBlocking {
        repo.save(Datasets.ds1.first().copy(photo = pendingPhoto()))
        val before = repo.snapshot().single()
        failInserts()
        var failed = false
        try { repo.save(before.copy(photo = pendingPhoto(), description = "Changed")) } catch (_: android.database.sqlite.SQLiteException) { failed = true }
        assertTrue(failed)
        assertEquals(before, repo.snapshot().single())
        assertTrue(photos.file(requireNotNull(before.photo)).isFile)
        repo.cleanup()
        assertEquals(1, File(directory, "photos").listFiles()!!.count { it.name.startsWith("photo-") })
    }

    @Test fun I10_observerReceivesEdits() = runBlocking {
        val observation = async { withTimeout(10000) { repo.changes.first { events -> events.any { it.description == "Observed" } } } }
        repo.save(Datasets.ds1.first().copy(description = "Observed"))
        assertEquals("Observed", observation.await().single().description)
    }

    @Test fun I11_overlapRejectedInsideRepository() = runBlocking {
        val ongoing = Datasets.ds1.first { it.id == 8L }
        repo.save(ongoing)
        try {
            repo.save(ongoing.copy(id = 123, start = ongoing.start + 60000))
            fail("Overlapping attack was accepted")
        } catch (_: IllegalArgumentException) { }
        assertEquals(listOf(ongoing), repo.snapshot())
    }

    @Test fun I12_photoIsReducedAndPortraitPreserved() {
        val name = pendingPhoto(3000, 4000)
        val image = android.graphics.BitmapFactory.decodeFile(photos.file(name).path)
        assertEquals(1200, image.width)
        assertEquals(1600, image.height)
        image.recycle()
    }

    @Test fun I13_I14_roundtripReplacesDataAndPhotos() = runBlocking {
        val original = Datasets.ds1.map { if (it.id in listOf(1L, 3L)) it.copy(photo = pendingPhoto()) else it }
        original.forEach { repo.save(it) }
        val before = repo.snapshot().sortedBy { it.id }
        val originalPhotos = before.mapNotNull { it.photo }.map { photos.file(it).readBytes().toList() }.toSet()
        val bytes = ByteArrayOutputStream()
        assertEquals(0, backup.write(bytes))
        val oldPhotos = before.mapNotNull { it.photo }
        repo.replace(listOf(Datasets.ds1.last()))
        val staged = backup.stage(ByteArrayInputStream(bytes.toByteArray()))
        backup.restore(staged)
        val after = repo.snapshot().sortedBy { it.id }
        assertEquals(before.map { it.copy(photo = null) }, after.map { it.copy(photo = null) })
        assertEquals(2, after.count { it.photo != null })
        assertTrue(after.mapNotNull { it.photo }.all { photos.file(it).isFile })
        assertEquals(originalPhotos, after.mapNotNull { it.photo }.map { photos.file(it).readBytes().toList() }.toSet())
        assertTrue(oldPhotos.all { !photos.file(it).exists() })
        assertTrue(File(directory, "staging").listFiles().orEmpty().isEmpty())
    }

    @Test fun I15_malformedAndUnsafeArchivesPreserveData() = runBlocking {
        repo.save(Datasets.ds1.first())
        val before = repo.snapshot()
        val unsafe = ByteArrayOutputStream().apply {
            ZipOutputStream(this).use { it.putNextEntry(ZipEntry("../outside")); it.write(1); it.closeEntry() }
        }.toByteArray()
        for (bytes in listOf(byteArrayOf(1, 2, 3), unsafe)) {
            try { backup.stage(ByteArrayInputStream(bytes)); fail("Invalid archive accepted") }
            catch (_: IOException) { }
            catch (_: IllegalArgumentException) { }
            assertEquals(before, repo.snapshot())
        }
        assertTrue(File(directory, "staging").listFiles().orEmpty().isEmpty())
    }

    @Test fun I16_restoreTransactionFailureRollsBack() = runBlocking {
        repo.save(Datasets.ds1.first().copy(photo = pendingPhoto()))
        val output = ByteArrayOutputStream()
        backup.write(output)
        val before = repo.snapshot()
        failInserts()
        val staged = backup.stage(ByteArrayInputStream(output.toByteArray()))
        var failed = false
        try { backup.restore(staged) } catch (_: android.database.sqlite.SQLiteException) { failed = true }
        assertTrue(failed)
        assertEquals(before, repo.snapshot())
        assertTrue(photos.file(requireNotNull(before.single().photo)).isFile)
        assertEquals(1, File(directory, "photos").listFiles()!!.count { it.name.startsWith("photo-") })
    }

    @Test fun I17_missingPhotoIsReportedAndReferenceOmitted() = runBlocking {
        repo.save(Datasets.ds1.first().copy(photo = pendingPhoto()))
        photos.delete(requireNotNull(repo.snapshot().single().photo))
        val output = ByteArrayOutputStream()
        assertEquals(1, backup.write(output))
        val staged = backup.stage(ByteArrayInputStream(output.toByteArray()))
        assertNull(staged.entries.single().photo)
        backup.discard(staged)
    }

    @Test fun I18_backupWriteFailureDoesNotChangeEntries() = runBlocking {
        repo.save(Datasets.ds1.first())
        val before = repo.snapshot()
        var failed = false
        try {
            backup.write(object : OutputStream() { override fun write(value: Int) { throw IOException("Test destination full") } })
        } catch (_: IOException) { failed = true }
        assertTrue(failed)
        assertEquals(before, repo.snapshot())
    }
}
