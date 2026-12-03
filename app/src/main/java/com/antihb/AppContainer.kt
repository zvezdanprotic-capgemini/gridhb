package com.antihb

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.antihb.data.Entries
import com.antihb.data.EntryRepository
import com.antihb.data.PhotoStore
import com.antihb.data.Photos
import com.antihb.data.TimeChangeMonitor
import com.antihb.data.backup.BackupService
import com.antihb.data.db.AppDatabase
import java.io.File
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

class AppContainer(
    context: Context,
    val clock: Clock = Clock.systemUTC(),
    val timeZone: () -> ZoneId = { ZoneId.systemDefault() },
    val photos: Photos = PhotoStore(File(context.filesDir, "photos")),
    val database: AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, "antihb.db").build(),
    val entries: Entries = EntryRepository(database, photos),
    val timeChanges: Flow<Unit> = TimeChangeMonitor(context.applicationContext).changes,
) {
    val backup = BackupService(entries, photos, File(context.cacheDir, "restore"), clock)
}

class AntiHBApplication : Application() {
    var testContainer: AppContainer? = null
    val container: AppContainer get() = testContainer ?: production
    private val production by lazy { AppContainer(this) }
}
