package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.YuvImage
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.ZorvexSettingsState
import com.example.ui.ToolsHubViewModel
import com.example.ui.components.GlassCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldPulse
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CodeStudioWorkspace(vm: ToolsHubViewModel, settings: ZorvexSettingsState) {
    val output by vm.codeOutput.collectAsStateWithLifecycle()
    val project by vm.codeProject.collectAsStateWithLifecycle()
    val history by vm.codeHistory.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    var language by rememberSaveable { mutableStateOf("Kotlin") }
    var action by rememberSaveable { mutableStateOf("Generate") }
    var input by rememberSaveable { mutableStateOf("") }
    var selectedFileIndex by rememberSaveable { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("code_studio_workspace"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Multi-Language Code Studio", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Kotlin", "Python", "JavaScript", "Java", "C++", "HTML/CSS", "SQL").forEach { lang ->
                        FilterChip(selected = language == lang, onClick = { language = lang }, label = { Text(lang) })
                    }
                }
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Generate", "Debug", "Explain", "Format & Optimize").forEach { act ->
                        FilterChip(selected = action == act, onClick = { action = act }, label = { Text(act) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Describe app/feature or paste source code") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("code_prompt_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.runCodeTask(language, action, input, settings) },
                        enabled = input.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.weight(1f)
                    ) { Text("Run $action") }
                    FilledTonalButton(
                        onClick = { vm.generateCodeProject(language, input, settings) },
                        enabled = input.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    ) { Text("Build Multi-File Project") }
                }
            }
        }

        if (output.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Generated Output", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(output)) }) { Text("Copy") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(output, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        project?.let { proj ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Project Explorer (${proj.files.size} files)", color = EmeraldPulse, fontWeight = FontWeight.Bold)
                        Button(onClick = { vm.exportProjectZip() }) { Text("Export ZIP") }
                    }
                    Text(proj.summary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        proj.files.forEachIndexed { idx, f ->
                            FilterChip(
                                selected = selectedFileIndex == idx,
                                onClick = { selectedFileIndex = idx },
                                label = { Text(f.path.substringAfterLast('/')) }
                            )
                        }
                    }
                    proj.files.getOrNull(selectedFileIndex)?.let { file ->
                        Spacer(Modifier.height(8.dp))
                        Text(file.path, color = ElectricCyan, style = MaterialTheme.typography.labelMedium)
                        Text(file.content, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Recent Code History (${history.size})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    history.take(4).forEach { h ->
                        Text("• ${h.title}: ${h.inputSummary}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
fun PdfStudioWorkspace(vm: ToolsHubViewModel, settings: ZorvexSettingsState) {
    val pdfBitmap by vm.pdfBitmap.collectAsStateWithLifecycle()
    val pageCount by vm.pdfPageCount.collectAsStateWithLifecycle()
    val currentPage by vm.pdfCurrentPage.collectAsStateWithLifecycle()
    val pdfUri by vm.pdfUri.collectAsStateWithLifecycle()
    val aiSummary by vm.pdfAiSummary.collectAsStateWithLifecycle()
    val exportedFile by vm.lastExportedFile.collectAsStateWithLifecycle()

    var splitStart by rememberSaveable { mutableStateOf("1") }
    var splitEnd by rememberSaveable { mutableStateOf("1") }

    val openPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openPdfUri(uri, 0)
    }

    val mergePdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.size >= 2) vm.mergePdfUris(uris)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("pdf_studio_workspace"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("PDF Studio (View, Merge, Split, Compress & AI)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { openPdfLauncher.launch(arrayOf("application/pdf")) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                        modifier = Modifier.weight(1f)
                    ) { Text("Open PDF") }
                    FilledTonalButton(
                        onClick = { mergePdfLauncher.launch(arrayOf("application/pdf")) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Merge 2+ PDFs") }
                }
            }
        }

        pdfBitmap?.let { bmp ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { pdfUri?.let { vm.openPdfUri(it, (currentPage - 1).coerceAtLeast(0)) } },
                            enabled = currentPage > 0
                        ) { Text("Prev") }
                        Text("Page ${currentPage + 1} / $pageCount", color = ElectricCyan, fontWeight = FontWeight.Bold)
                        OutlinedButton(
                            onClick = { pdfUri?.let { vm.openPdfUri(it, (currentPage + 1).coerceAtMost(pageCount - 1)) } },
                            enabled = currentPage < pageCount - 1
                        ) { Text("Next") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "PDF page preview",
                        modifier = Modifier.fillMaxWidth().height(340.dp).clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = splitStart, onValueChange = { splitStart = it.filter(Char::isDigit) }, label = { Text("From") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = splitEnd, onValueChange = { splitEnd = it.filter(Char::isDigit) }, label = { Text("To") }, modifier = Modifier.weight(1f))
                        FilledTonalButton(onClick = { vm.splitCurrentPdf(splitStart.toIntOrNull() ?: 1, splitEnd.toIntOrNull() ?: 1) }) { Text("Split") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.compressCurrentPdf() }, modifier = Modifier.weight(1f)) { Text("Compress PDF") }
                        Button(onClick = { vm.analyzeCurrentPdfPage("OCR & Summarize", settings) }, modifier = Modifier.weight(1f)) { Text("AI OCR & Summary") }
                    }
                }
            }
        }

        exportedFile?.let { f ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("PDF Ready: ${f.name} (${f.length() / 1024} KB)", color = EmeraldPulse)
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { vm.engine.shareFile(f, "application/pdf") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Share / Export PDF")
                    }
                }
            }
        }

        if (aiSummary.isNotBlank()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("AI Extracted Text & Summary", color = ElectricCyan, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(aiSummary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrStudioWorkspace(vm: ToolsHubViewModel) {
    val context = LocalContext.current
    val qrBitmap by vm.qrBitmap.collectAsStateWithLifecycle()
    val qrFile by vm.qrFile.collectAsStateWithLifecycle()
    val decodedResult by vm.qrDecodedResult.collectAsStateWithLifecycle()
    val history by vm.qrHistory.collectAsStateWithLifecycle()

    var qrCategory by rememberSaveable { mutableStateOf("Text / URL") }
    var primaryInput by rememberSaveable { mutableStateOf("") }
    var secondaryInput by rememberSaveable { mutableStateOf("") }
    var showLiveCameraScanner by rememberSaveable { mutableStateOf(false) }

    val galleryQrPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.decodeQrUri(uri)
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) showLiveCameraScanner = true
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("qr_studio_workspace"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("QR Code Generator", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Text / URL", "Wi-Fi", "Contact").forEach { cat ->
                        FilterChip(selected = qrCategory == cat, onClick = { qrCategory = cat }, label = { Text(cat) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = primaryInput,
                    onValueChange = { primaryInput = it },
                    label = {
                        Text(
                            when (qrCategory) {
                                "Wi-Fi" -> "Wi-Fi Network Name (SSID)"
                                "Contact" -> "Contact Full Name"
                                else -> "Text or URL"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("qr_primary_input")
                )
                if (qrCategory != "Text / URL") {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = secondaryInput,
                        onValueChange = { secondaryInput = it },
                        label = { Text(if (qrCategory == "Wi-Fi") "Wi-Fi Password" else "Phone / Email") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val payload = when (qrCategory) {
                            "Wi-Fi" -> "WIFI:T:WPA;S:$primaryInput;P:$secondaryInput;;"
                            "Contact" -> "BEGIN:VCARD\nVERSION:3.0\nFN:$primaryInput\nTEL:$secondaryInput\nEND:VCARD"
                            else -> primaryInput
                        }
                        vm.generateQr(qrCategory, payload)
                    },
                    enabled = primaryInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                    modifier = Modifier.fillMaxWidth().testTag("qr_generate_button")
                ) { Text("Generate QR Code") }
            }
        }

        qrBitmap?.let { bmp ->
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Generated QR code",
                        modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(8.dp))
                    qrFile?.let { file ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { vm.saveQrToGallery(file) }, modifier = Modifier.weight(1f)) { Text("Save PNG") }
                            FilledTonalButton(onClick = { vm.engine.shareFile(file, "image/png") }, modifier = Modifier.weight(1f)) { Text("Share QR") }
                        }
                    }
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("QR Scanner (Live Camera & Gallery)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) showLiveCameraScanner = !showLiveCameraScanner
                            else camPermLauncher.launch(Manifest.permission.CAMERA)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(if (showLiveCameraScanner) "Close Camera" else "Live Camera Scan") }
                    OutlinedButton(
                        onClick = { galleryQrPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Scan Gallery") }
                }
                if (showLiveCameraScanner) {
                    Spacer(Modifier.height(8.dp))
                    LiveQrCameraPreview(
                        onDetected = { code ->
                            vm.onLiveQrScanned(code)
                            showLiveCameraScanner = false
                        },
                        decodeFrame = { bmp -> vm.engine.decodeQrFromBitmap(bmp) }
                    )
                }
                if (decodedResult.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text("Decoded QR Result:", color = EmeraldPulse, fontWeight = FontWeight.Bold)
                    Text(decodedResult, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("QR History (${history.size})", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                    history.take(5).forEach { h ->
                        Text("• ${h.title}: ${h.outputContent.take(60)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveQrCameraPreview(
    onDetected: (String) -> Unit,
    decodeFrame: (Bitmap) -> String?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { executor.shutdown() }
    }

    Box(modifier = Modifier.fillMaxWidth().height(230.dp).clip(RoundedCornerShape(12.dp))) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().apply {
                        setSurfaceProvider(previewView.surfaceProvider)
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                    analysis.setAnalyzer(executor) { imageProxy ->
                        try {
                            val yBuf = imageProxy.planes[0].buffer
                            val uBuf = imageProxy.planes[1].buffer
                            val vBuf = imageProxy.planes[2].buffer
                            val ySize = yBuf.remaining()
                            val uSize = uBuf.remaining()
                            val vSize = vBuf.remaining()
                            val nv21 = ByteArray(ySize + uSize + vSize)
                            yBuf.get(nv21, 0, ySize)
                            vBuf.get(nv21, ySize, vSize)
                            uBuf.get(nv21, ySize + vSize, uSize)
                            val yuv = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
                            val out = ByteArrayOutputStream()
                            yuv.compressToJpeg(android.graphics.Rect(0, 0, imageProxy.width, imageProxy.height), 70, out)
                            val bytes = out.toByteArray()
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) {
                                val decoded = decodeFrame(bmp)
                                bmp.recycle()
                                if (!decoded.isNullOrBlank()) {
                                    ContextCompat.getMainExecutor(ctx).execute { onDetected(decoded) }
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            imageProxy.close()
                        }
                    }
                    runCatching {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}
