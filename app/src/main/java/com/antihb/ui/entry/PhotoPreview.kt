package com.antihb.ui.entry

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.antihb.data.Photos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun PhotoPreview(reference: String, photos: Photos) {
    var image by remember(reference) { mutableStateOf<Pair<Bitmap?, String?>>(null to null) }
    LaunchedEffect(reference) {
        image = withContext(Dispatchers.IO) {
            try {
                val bitmap = BitmapFactory.decodeFile(photos.file(reference).path)
                    ?: throw IOException("The photo is missing or unreadable. Edit this entry to retake or remove it.")
                bitmap to null
            } catch (error: IOException) { null to error.message }
        }
    }
    val bitmap = image.first
    if (bitmap != null) {
        Image(bitmap.asImageBitmap(), "Entry photo", Modifier.fillMaxWidth().heightIn(max = 280.dp))
    } else Text(image.second ?: "Loading photo...")
}
