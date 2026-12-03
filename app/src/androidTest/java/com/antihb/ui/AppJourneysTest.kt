package com.antihb.ui

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.antihb.AntiHBApplication
import com.antihb.AppContainer
import com.antihb.MainActivity
import com.antihb.data.PhotoStore
import com.antihb.data.db.AppDatabase
import com.antihb.testing.Datasets
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AppJourneysTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var container: AppContainer
    private lateinit var directory: File
    private var scenario: ActivityScenario<MainActivity>? = null
    private val app get() = ApplicationProvider.getApplicationContext<AntiHBApplication>()

    @Before fun setup() {
        directory = File(app.cacheDir, "ui-${UUID.randomUUID()}").apply { mkdirs() }
        container = AppContainer(app, Datasets.clock, { Datasets.zone }, PhotoStore(File(directory, "photos")),
            Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build())
        app.testContainer = container
    }

    private fun start() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("Add data")
    }

    private fun waitFor(text: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun tap(text: String) { compose.onNodeWithText(text).performClick() }
    private fun scrollTap(text: String) { compose.onNodeWithText(text).performScrollTo().performClick() }
    private fun dismissUpdate() { waitFor("OK"); tap("OK") }

    @After fun cleanup() {
        scenario?.close()
        app.testContainer = null
        container.database.close()
        directory.deleteRecursively()
    }

    @Test fun UI02_UI03_UI27_UI28_foodValidationSaveRecreationAndDiscard() {
        start()
        tap("Add data"); tap("Add food")
        scrollTap("Save")
        compose.onNodeWithText("Enter a description.").assertExists()
        compose.onNodeWithText("Description").performScrollTo().performTextInput("Apple")
        compose.onNodeWithText("Size (optional)").performScrollTo().performTextInput("One")
        scenario!!.recreate()
        compose.onNodeWithText("Apple").assertExists()
        scrollTap("Back")
        compose.onNodeWithText("Discard unsaved changes?").assertExists()
        tap("Keep editing")
        scrollTap("Save"); dismissUpdate()
        waitFor("Add data")
        runBlocking {
            assertEquals("Apple", container.entries.snapshot().single().description)
            assertEquals("One", container.entries.snapshot().single().size)
        }
        tap("Add data"); tap("Add drinks")
        compose.onNodeWithText("Description").performTextInput("Discard me")
        scrollTap("Back"); tap("Discard")
        runBlocking { assertEquals(1, container.entries.snapshot().size) }
    }

    @Test fun UI04_UI05_UI06_UI24_UI25_ongoingAttackAndShortcut() {
        start()
        tap("Add data"); tap("Add heartburn")
        scrollTap("Save")
        compose.onNodeWithText("Choose a severity from 1 to 10.").assertExists()
        compose.onNodeWithText("10").performScrollTo().performClick()
        scrollTap("Save"); dismissUpdate()
        waitFor("End heartburn")
        tap("Add data"); tap("Add heartburn")
        compose.onNodeWithText("5").performScrollTo().performClick()
        scrollTap("Save")
        waitFor("Journal update")
        compose.onNodeWithText("Only one heartburn", substring = true).assertExists()
        tap("OK"); scrollTap("Back"); tap("Discard"); tap("Back")
        tap("End heartburn")
        compose.onNodeWithText("Ended at: 10.03.2026 12:00").assertExists()
        scrollTap("Save"); dismissUpdate()
        compose.onNodeWithText("End heartburn").assertDoesNotExist()
        runBlocking { assertNotNull(container.entries.snapshot().single().end) }
    }

    @Test fun UI09_UI10_UI11_UI12_UI15_UI16_UI17_UI29_UI31_dashboardDetailsEditDelete() {
        runBlocking { container.entries.replace(Datasets.ds1) }
        start()
        tap("Dashboard"); tap("Hybrid cadence")
        compose.onNodeWithContentDescription("10.03.2026, Food, 0").assertExists().performClick()
        waitFor("Entries in time order")
        compose.onNodeWithText("10.03.2026").assertExists()
        tap("Previous day")
        compose.onNodeWithText("09.03.2026").assertExists()
        tap("Zoom in"); tap("Zoom out")
        compose.onNodeWithText("Food: F3").performScrollTo().performClick()
        compose.onNodeWithText("Description: F3").assertExists()
        scrollTap("Edit")
        compose.onNodeWithText("Description").performScrollTo().performTextReplacement("Updated lunch")
        scrollTap("Save"); dismissUpdate()
        compose.onNodeWithText("Description: Updated lunch").assertExists()
        scrollTap("Delete"); tap("Cancel")
        scrollTap("Delete"); tap("Delete entry"); dismissUpdate()
        waitFor("Entries in time order")
        runBlocking { assertFalse(container.entries.snapshot().any { it.id == 5L }) }
    }

    @Test fun UI08_UI33_emptyDashboardAndBackupNotice() {
        start()
        tap("Dashboard"); tap("Heartburn cadence")
        compose.onNodeWithText("No data yet.", substring = true).assertExists()
        tap("Back"); tap("Back"); tap("Backup and restore")
        compose.onNodeWithText("Backup files are not encrypted.", substring = true).assertExists()
        compose.onNodeWithText("Create backup").assertIsDisplayed()
        compose.onNodeWithText("Restore backup").assertIsDisplayed()
    }

    @Test fun UI36_emulatorCameraCaptureAndSave() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant ${app.packageName} android.permission.CAMERA").close()
        start()
        tap("Add data"); tap("Add food")
        compose.onNodeWithText("Description").performTextInput("Camera test")
        scrollTap("Take photo")
        waitFor("Capture photo")
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Capture photo").fetchSemanticsNodes().any {
                !it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Disabled)
            }
        }
        tap("Capture photo")
        waitFor("Retake photo")
        scrollTap("Save"); dismissUpdate()
        runBlocking {
            val saved = container.entries.snapshot().single()
            assertNotNull(saved.photo)
            assertTrue(container.photos.file(requireNotNull(saved.photo)).isFile)
        }
    }

    @Test fun UI34_restoreConfirmationCancelAndReplace() {
        runBlocking { container.entries.replace(Datasets.ds1) }
        val archive = File(directory, "backup.zip")
        runBlocking { archive.outputStream().use { container.backup.write(it) } }
        runBlocking { container.entries.replace(listOf(Datasets.ds1.last())) }
        start()
        tap("Backup and restore")
        fun stage() {
            scenario!!.onActivity {
                androidx.lifecycle.ViewModelProvider(it)[AppViewModel::class.java].stage(android.net.Uri.fromFile(archive))
            }
            waitFor("Replace all current data?")
        }
        stage(); tap("Cancel")
        compose.waitUntil(10000) { compose.onAllNodesWithText("Replace all current data?").fetchSemanticsNodes().isEmpty() }
        runBlocking { assertEquals(1, container.entries.snapshot().size) }
        stage(); tap("Replace all data"); dismissUpdate()
        runBlocking { assertEquals(9, container.entries.snapshot().size) }
        val invalid = File(directory, "invalid.zip").apply { writeText("Not a backup") }
        scenario!!.onActivity {
            androidx.lifecycle.ViewModelProvider(it)[AppViewModel::class.java].stage(android.net.Uri.fromFile(invalid))
        }
        waitFor("Journal update")
        compose.onNodeWithText("Read backup failed:", substring = true).assertExists()
        runBlocking { assertEquals(9, container.entries.snapshot().size) }
    }

    @Test fun UI33_systemFilePickerCreatesReadableBackup() {
        runBlocking { container.entries.replace(Datasets.ds1) }
        start()
        tap("Backup and restore"); tap("Create backup")
        val device = androidx.test.uiautomator.UiDevice.getInstance(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation())
        val save = device.wait(androidx.test.uiautomator.Until.findObject(
            androidx.test.uiautomator.By.res("android:id/button1").text("SAVE"),
        ), 10000)
        assertNotNull("The Android file picker did not open", save)
        val filename = "antihb-saf-${UUID.randomUUID()}.zip"
        device.findObject(androidx.test.uiautomator.By.res("android:id/title").clazz("android.widget.EditText")).text = filename
        save!!.click()
        waitFor("Journal update")
        compose.onNodeWithText("Backup created: $filename", substring = true).assertExists()
        compose.onNodeWithText("Photos not included: 0", substring = true).assertExists()
        tap("OK")
        runBlocking { container.entries.replace(listOf(Datasets.ds1.last())) }
        tap("Restore backup")
        val archive = device.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(filename)), 10000)
        assertNotNull("The exported backup is not available in the Android file picker", archive)
        archive!!.click()
        waitFor("Replace all current data?")
        tap("Replace all data"); dismissUpdate()
        runBlocking { assertEquals(9, container.entries.snapshot().size) }
    }

    @Test fun UI29_UI30_pinchAndClusterChooser() {
        val events = Datasets.ds1.filter { it.id in setOf(5L, 6L) }.map { it.copy(start = Datasets.time("2026-03-10T12:00")) }
        runBlocking { container.entries.replace(events) }
        start()
        tap("Dashboard"); tap("Hybrid cadence")
        compose.onNodeWithContentDescription("10.03.2026, Food, 1").performClick()
        waitFor("Entries in time order")
        val timeline = compose.onNodeWithContentDescription("Timeline for 10.03.2026.", substring = true)
        timeline.performTouchInput { click(center) }
        waitFor("Choose an entry")
        compose.onNode(hasText("Food: F3") and hasAnyAncestor(isDialog())).assertExists()
        compose.onNode(hasText("Drink: D2") and hasAnyAncestor(isDialog())).assertExists()
        tap("Cancel")
        timeline.performTouchInput {
            down(0, center - androidx.compose.ui.geometry.Offset(40f, 0f))
            down(1, center + androidx.compose.ui.geometry.Offset(40f, 0f))
            moveTo(0, center - androidx.compose.ui.geometry.Offset(150f, 0f))
            moveTo(1, center + androidx.compose.ui.geometry.Offset(150f, 0f))
            up(0); up(1)
        }
        compose.onNodeWithText("Timeline: 360 minutes visible.", substring = true).assertDoesNotExist()
    }

    @Test fun UI18_failedSaveKeepsInputAndAllowsRetry() {
        val real = container.entries
        var failWrites = true
        val failing = object : com.antihb.data.Entries by real {
            override suspend fun save(entry: com.antihb.domain.Entry): String? {
                if (failWrites) throw java.io.IOException("Test storage unavailable")
                return real.save(entry)
            }
        }
        container = AppContainer(app, Datasets.clock, { Datasets.zone }, container.photos, container.database, failing)
        app.testContainer = container
        start()
        tap("Add data"); tap("Add food")
        compose.onNodeWithText("Description").performTextInput("Keep my input")
        scrollTap("Save")
        waitFor("Journal update")
        compose.onNodeWithText("Save failed: Test storage unavailable").assertExists()
        tap("OK")
        compose.onNodeWithText("Keep my input").assertExists()
        runBlocking { assertTrue(real.snapshot().isEmpty()) }
        failWrites = false
        scrollTap("Save"); dismissUpdate()
        runBlocking { assertEquals("Keep my input", real.snapshot().single().description) }
    }

    @Test fun UI20_timeAndTimeZoneRefreshWithoutEditing() {
        val instant = java.util.concurrent.atomic.AtomicReference(Datasets.clock.instant())
        val zone = java.util.concurrent.atomic.AtomicReference(Datasets.zone)
        val changes = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
        val clock = object : java.time.Clock() {
            override fun instant() = instant.get()
            override fun getZone() = zone.get()
            override fun withZone(zone: java.time.ZoneId): java.time.Clock = java.time.Clock.fixed(instant(), zone)
        }
        container = AppContainer(app, clock, { zone.get() }, container.photos, container.database, timeChanges = changes)
        app.testContainer = container
        runBlocking { container.entries.replace(Datasets.ds2) }
        start()
        compose.onNodeWithText("End heartburn").assertDoesNotExist()
        instant.set(java.time.Instant.ofEpochMilli(Datasets.time("2026-03-12T15:00")))
        changes.tryEmit(Unit)
        waitFor("End heartburn")
        tap("Dashboard"); tap("Hybrid cadence")
        compose.onNodeWithContentDescription("12.03.2026, Heartburn, 1").performClick()
        waitFor("Entries in time order")
        zone.set(java.time.ZoneId.of("America/New_York"))
        changes.tryEmit(Unit)
        waitFor("12.03.2026 10:00")
        compose.onNodeWithText("12.03.2026 10:00").assertExists()
    }

    @Test fun UI22_cameraCancellationPreservesForm() {
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("pm grant ${app.packageName} android.permission.CAMERA").close()
        start()
        tap("Add data"); tap("Add drinks")
        compose.onNodeWithText("Description").performTextInput("Water")
        scrollTap("Take photo")
        waitFor("Cancel camera")
        tap("Cancel camera")
        compose.onNodeWithText("Water").assertExists()
        scrollTap("Save"); dismissUpdate()
        runBlocking { assertNull(container.entries.snapshot().single().photo) }
    }
}
