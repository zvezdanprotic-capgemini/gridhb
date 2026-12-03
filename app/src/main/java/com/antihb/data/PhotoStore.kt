package com.antihb.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.roundToInt

interface Photos {
    fun file(reference: String): File
    fun newCapture(): File
    fun reduceCapture(file: File): String
    fun validate(reference: String)
    fun promote(reference: String): String
    fun delete(reference: String)
    fun cleanup(references: Set<String>)
}

class PhotoStore(private val root: File) : Photos {
    init { if (!root.isDirectory && !root.mkdirs()) throw IOException("Cannot create private photo storage.") }

    override fun file(reference: String): File {
        require(reference.matches(Regex("(photo|pending)-[a-f0-9-]+\\.jpg"))) { "Invalid photo reference." }
        return File(root, reference)
    }

    override fun newCapture(): File = file("pending-${UUID.randomUUID()}.jpg")

    override fun reduceCapture(file: File): String {
        require(file.parentFile?.canonicalFile == root.canonicalFile) { "Invalid capture path." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("The captured photo cannot be read. Retake it.")
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3200) sample *= 2
        val source = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: throw IOException("The captured photo cannot be read.")
        // CameraX writes orientation into EXIF; bake it into pixels before discarding metadata.
        val exif = android.media.ExifInterface(file.path)
        val matrix = android.graphics.Matrix()
        when (exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
            2 -> matrix.setScale(-1f, 1f)
            3 -> matrix.setRotate(180f)
            4 -> matrix.setScale(1f, -1f)
            5 -> { matrix.setRotate(90f); matrix.postScale(-1f, 1f) }
            6 -> matrix.setRotate(90f)
            7 -> { matrix.setRotate(270f); matrix.postScale(-1f, 1f) }
            8 -> matrix.setRotate(270f)
        }
        val oriented = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        val ratio = minOf(1.0, 1600.0 / maxOf(oriented.width, oriented.height))
        val resized = Bitmap.createScaledBitmap(oriented, (oriented.width * ratio).roundToInt().coerceAtLeast(1), (oriented.height * ratio).roundToInt().coerceAtLeast(1), true)
        try {
            file.outputStream().use { if (!resized.compress(Bitmap.CompressFormat.JPEG, 85, it)) throw IOException("Cannot save the photo.") }
        } finally {
            if (resized !== oriented) resized.recycle()
            if (oriented !== source) oriented.recycle()
            source.recycle()
        }
        return file.name
    }

    override fun promote(reference: String): String {
        val source = file(reference)
        if (!source.isFile) throw IOException("The photo is missing. Retake it or remove it.")
        validate(reference)
        val name = "photo-${UUID.randomUUID()}.jpg"
        source.copyTo(file(name))
        return name
    }

    override fun validate(reference: String) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file(reference).path, options)
        if (options.outWidth !in 1..1600 || options.outHeight !in 1..1600 || options.outMimeType != "image/jpeg") {
            throw IOException("A photo is unreadable or is not a reduced AntiHB JPEG image.")
        }
    }

    override fun delete(reference: String) {
        val target = file(reference)
        if (target.exists() && !target.delete()) throw IOException("Cannot remove an unused photo. Restart the app to retry cleanup.")
    }

    override fun cleanup(references: Set<String>) {
        val files = root.listFiles() ?: throw IOException("Cannot inspect private photo storage.")
        files.filter { it.name.startsWith("photo-") && it.name !in references }.forEach { delete(it.name) }
        // Pending files can belong to a form restored after process death.
        files.filter { it.name.startsWith("pending-") && it.lastModified() < System.currentTimeMillis() - 7 * 86400000L }
            .forEach { delete(it.name) }
    }
}
