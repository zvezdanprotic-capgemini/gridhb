package com.antihb.ui.camera

import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.antihb.ui.AppViewModel

@Composable
fun CameraScreen(vm: AppViewModel, onCaptured: (String) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val capture = remember { ImageCapture.Builder().build() }
    var ready by remember { mutableStateOf(false) }
    var taking by remember { mutableStateOf(false) }
    val processing by vm.busy.collectAsStateWithLifecycle()
    var error by remember { mutableStateOf<String?>(null) }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    DisposableEffect(lifecycle) {
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (!disposed) {
                try {
                    val cameraProvider = future.get()
                    provider = cameraProvider
                    val preview = Preview.Builder().build().apply { setSurfaceProvider(previewView.surfaceProvider) }
                    cameraProvider.bindToLifecycle(lifecycle, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                    ready = true
                } catch (failure: Exception) {
                    error = "Cannot open the camera: ${failure.cause?.message ?: failure.message}. You can save without a photo."
                }
            }
        }, executor)
        onDispose { disposed = true; provider?.unbindAll() }
    }
    BackHandler { if (!taking && !processing) onCancel() }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Take a photo")
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().weight(1f))
        error?.let { Text(it) }
        Button(enabled = ready && !taking && !processing, onClick = {
            taking = true
            capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
            val file = vm.container.photos.newCapture()
            capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), executor, object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    vm.work("Prepare photo", { vm.container.photos.reduceCapture(file) }) {
                        taking = false
                        onCaptured(it)
                    }
                    // Work failures are displayed by the app; allow cancellation or a retake.
                    taking = false
                }
                override fun onError(exception: ImageCaptureException) {
                    taking = false
                    error = "Photo capture failed: ${exception.message}. Try again or save without a photo."
                }
            })
        }) { Text(if (taking) "Taking photo..." else "Capture photo") }
        OutlinedButton(enabled = !taking && !processing, onClick = onCancel) { Text("Cancel camera") }
    }
}
