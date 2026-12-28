package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Screenshot
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.services.ZorvexScreenCaptureService
import com.example.ui.AsyncTaskState
import com.example.ui.components.GlassCard
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.vision.VisionRepository

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraVisionScreen(
    cameraPermissionGranted: Boolean,
    selectedBitmap: Bitmap?,
    capturedScreenshot: Bitmap?,
    visionState: AsyncTaskState,
    visionRepository: VisionRepository,
    onBitmapSelected: (Bitmap) -> Unit,
    onUriSelected: (android.net.Uri) -> Unit,
    onAnalyze: (String) -> Unit,
    onRefreshPermissions: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showCameraPreview by remember { mutableStateOf(false) }
    var customQuestion by remember { mutableStateOf("") }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) showCameraPreview = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            showCameraPreview = false
            onUriSelected(uri)
        }
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            val svcIntent = Intent(context, ZorvexScreenCaptureService::class.java).apply {
                putExtra(ZorvexScreenCaptureService.EXTRA_RESULT_CODE, res.resultCode)
                putExtra(ZorvexScreenCaptureService.EXTRA_RESULT_DATA, res.data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(svcIntent)
            } else {
                context.startService(svcIntent)
            }
        }
    }

    LaunchedEffect(capturedScreenshot) {
        if (capturedScreenshot != null) {
            showCameraPreview = false
            onBitmapSelected(capturedScreenshot)
            ZorvexScreenCaptureService.clearCapturedScreenshot()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Camera Vision & Screen Capture", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (cameraPermissionGranted) {
                                showCameraPreview = !showCameraPreview
                            } else {
                                camPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("vision_camera_btn")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(if (showCameraPreview) "Hide Cam" else "Camera")
                    }
                    FilledTonalButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).testTag("vision_picker_btn")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            screenCaptureLauncher.launch(mgr.createScreenCaptureIntent())
                        },
                        modifier = Modifier.weight(1f).testTag("vision_screen_btn")
                    ) {
                        Icon(Icons.Default.Screenshot, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("Screen")
                    }
                }
            }
        }

        if (showCameraPreview && cameraPermissionGranted) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(14.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val provider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder().build()
                                    imageCapture = capture
                                    try {
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            capture
                                        )
                                    } catch (_: Exception) {
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            val cap = imageCapture ?: return@Button
                            cap.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val buffer = image.planes[0].buffer
                                        val bytes = ByteArray(buffer.remaining())
                                        buffer.get(bytes)
                                        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                        val rotated = raw?.let {
                                            visionRepository.rotateBitmap(it, image.imageInfo.rotationDegrees.toFloat())
                                        }
                                        image.close()
                                        if (rotated != null) {
                                            showCameraPreview = false
                                            onBitmapSelected(rotated)
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        // Handled gracefully
                                    }
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Capture Frame for AI Analysis")
                    }
                }
            }
        }

        if (selectedBitmap != null) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = selectedBitmap.asImageBitmap(),
                        contentDescription = "Selected vision frame",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(
                            onClick = { onAnalyze("Identify all main objects, context, and key details in this image.") },
                            label = { Text("Identify Objects") }
                        )
                        AssistChip(
                            onClick = { onAnalyze("Extract and transcribe all visible text accurately (OCR).") },
                            label = { Text("Extract Text") }
                        )
                        AssistChip(
                            onClick = { onAnalyze("Explain what is shown in this screenshot or interface and suggest next steps.") },
                            label = { Text("Explain Screenshot") }
                        )
                        AssistChip(
                            onClick = { onAnalyze("Translate all text in this image into the user's preferred response language.") },
                            label = { Text("Translate Text") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = customQuestion,
                            onValueChange = { customQuestion = it },
                            placeholder = { Text("Ask a question about this image...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (customQuestion.isNotBlank()) {
                                    onAnalyze(customQuestion)
                                    customQuestion = ""
                                }
                            }
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Ask about image", tint = ElectricCyan)
                        }
                    }
                }
            }
        }

        when (visionState) {
            is AsyncTaskState.Loading -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan)
                        Text(visionState.status, color = ElectricCyan)
                    }
                }
            }
            is AsyncTaskState.Streaming -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Vision Output", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        Text(visionState.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AsyncTaskState.Success -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Gemini Vision Result", style = MaterialTheme.typography.labelLarge, color = ElectricCyan)
                        Spacer(Modifier.height(6.dp))
                        Text(visionState.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is AsyncTaskState.Error -> {
                item {
                    Text(visionState.message, color = CrimsonAlert, style = MaterialTheme.typography.bodyMedium)
                }
            }
            AsyncTaskState.Idle -> {}
        }
    }
}
