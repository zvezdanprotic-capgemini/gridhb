package com.antihb.data.backup

import com.antihb.testing.Datasets
import org.junit.Assert.*
import org.junit.Test

class BackupFormatTest {
    private val manifest = BackupManifest(createdAt = Datasets.clock.instant().toString(), entryCount = 9, photoCount = 0)
    @Test fun U29_roundtrip() {
        assertEquals(Datasets.ds1, BackupFormat.entries(BackupFormat.encode(Datasets.ds1), manifest, emptySet()))
    }
    @Test fun U30_newerInvalidOverlappingAndMissingPhotos() {
        assertThrows(IllegalArgumentException::class.java) {
            BackupFormat.manifest("""{"createdAt":"x","entryCount":0,"photoCount":0}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            BackupFormat.manifest("""{"application":"AntiHB","formatVersion":2,"createdAt":"x","entryCount":0,"photoCount":0}""")
        }
        val invalid = Datasets.ds1.toMutableList()
        invalid[3] = invalid[3].copy(severity = 11)
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.entries(BackupFormat.encode(invalid), manifest, emptySet()) }
        invalid[3] = Datasets.ds1[3].copy(end = null)
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.entries(BackupFormat.encode(invalid), manifest, emptySet()) }
        invalid[3] = Datasets.ds1[3]
        invalid[0] = invalid[0].copy(photo = "photo-abc.jpg")
        assertThrows(IllegalArgumentException::class.java) { BackupFormat.entries(BackupFormat.encode(invalid), manifest, emptySet()) }
    }
}
