package com.antihb.data.backup

import com.antihb.domain.Entry
import com.antihb.domain.validateAttacks
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonArray

@Serializable
data class BackupManifest(
    val application: String = "AntiHB",
    val formatVersion: Int = 1,
    val appVersion: String = "1.0",
    val createdAt: String,
    val entryCount: Int,
    val photoCount: Int,
    val omittedPhotos: Int = 0,
)

object BackupFormat {
    val json = Json { prettyPrint = true; encodeDefaults = true }
    fun manifest(text: String): BackupManifest {
        val fields = json.parseToJsonElement(text).jsonObject
        require("application" in fields && "formatVersion" in fields) { "This file is not an identified AntiHB backup." }
        val manifest = json.decodeFromString<BackupManifest>(text)
        require(manifest.application == "AntiHB") { "This is not an AntiHB backup." }
        require(manifest.formatVersion == 1) { "Unsupported backup version. Update the app before restoring this file." }
        require(manifest.entryCount in 0..100000 && manifest.photoCount >= 0 && manifest.omittedPhotos >= 0) { "Invalid backup counts." }
        return manifest
    }

    fun entries(text: String, manifest: BackupManifest, photos: Set<String>): List<Entry> {
        require(json.parseToJsonElement(text).jsonArray.all { element ->
            element.jsonObject.keys.containsAll(listOf("id", "kind", "start", "end", "description", "size", "severity", "photo"))
        }) { "The backup contains an incomplete entry." }
        val entries = json.decodeFromString<List<Entry>>(text)
        require(entries.size == manifest.entryCount) { "The backup entry count does not match." }
        require(entries.map { it.id }.distinct().size == entries.size) { "The backup has duplicate identifiers." }
        entries.forEach {
            require(it == it.normalized()) { "The backup contains invalid or non-minute entry values." }
            it.photo?.let { reference ->
                require(reference.matches(Regex("photo-[a-f0-9-]+\\.jpg")) && reference in photos) { "A photo listed by an entry is missing or invalid." }
            }
        }
        require(entries.mapNotNull { it.photo }.toSet() == photos && photos.size == manifest.photoCount) { "The backup photo count does not match." }
        validateAttacks(entries)
        return entries
    }

    fun encode(entries: List<Entry>): String = json.encodeToString(entries)
}
