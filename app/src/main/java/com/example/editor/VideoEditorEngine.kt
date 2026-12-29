package com.example.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.ai.GeminiAiEngine
import com.example.core.FileShareHelper
import com.example.data.local.EditorProjectDao
import com.example.data.local.EditorProjectEntity
import com.example.data.preferences.ZorvexSettingsState
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.math.abs

private const val TAG = "VideoEditorEngine"

@Serializable
private data class AiCaptionListPayload(
    val captions: List<AiCaptionRow> = emptyList()
)

@Serializable
private data class AiCaptionRow(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

class VideoEditorEngine(
    private val context: Context,
    private val editorProjectDao: EditorProjectDao,
    private val geminiAiEngine: GeminiAiEngine
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    val savedProjectsFlow: Flow<List<EditorProjectEntity>> = editorProjectDao.observeProjects()

    private val editorDir: File
        get() = File(context.filesDir, "zorvex_editor").apply { mkdirs() }

    private var activeRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null

    suspend fun probeDurationMs(uri: Uri, isImage: Boolean): Long = withContext(Dispatchers.IO) {
        if (isImage) return@withContext 5000L
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            durStr?.toLongOrNull()?.coerceAtLeast(1000L) ?: 5000L
        } catch (e: Exception) {
            Log.w(TAG, "Unable to probe media duration for $uri", e)
            5000L
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun extractTimelineThumbnails(uri: Uri, isImage: Boolean, count: Int = 5): List<Bitmap> =
        withContext(Dispatchers.IO) {
            if (isImage) return@withContext emptyList()
            val retriever = MediaMetadataRetriever()
            val out = mutableListOf<Bitmap>()
            try {
                retriever.setDataSource(context, uri)
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 4000L
                val stepUs = (durMs * 1000L) / count.coerceAtLeast(1)
                for (i in 0 until count) {
                    val frame = retriever.getFrameAtTime(i * stepUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    if (frame != null) {
                        val scaled = Bitmap.createScaledBitmap(frame, 120, 72, true)
                        out.add(scaled)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Thumbnail strip extraction skipped: ${e.message}")
            } finally {
                runCatching { retriever.release() }
            }
            out
        }

    suspend fun extractAudioWaveform(uri: Uri, barCount: Int = 36): List<Float> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        val bars = mutableListOf<Float>()
        try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    break
                }
            }
            val buffer = ByteBuffer.allocate(8192)
            var samples = 0
            while (bars.size < barCount && samples < barCount * 4) {
                val read = extractor.readSampleData(buffer, 0)
                if (read <= 0) break
                var peak = 0
                for (idx in 0 until read step 16) {
                    val v = abs(buffer.get(idx).toInt())
                    if (v > peak) peak = v
                }
                bars.add((peak / 128f).coerceIn(0.12f, 1f))
                buffer.clear()
                extractor.advance()
                samples++
            }
        } catch (e: Exception) {
            Log.w(TAG, "Waveform extraction fallback", e)
        } finally {
            runCatching { extractor.release() }
        }
        if (bars.isEmpty()) List(barCount) { idx -> 0.25f + (idx % 5) * 0.14f } else bars
    }

    fun startVoiceoverRecording(): Result<File> {
        return try {
            stopVoiceoverRecording()
            val out = File(editorDir, "voiceover_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(128000)
                setOutputFile(out.absolutePath)
                prepare()
                start()
            }
            activeRecorder = recorder
            activeRecordingFile = out
            Result.success(out)
        } catch (e: Exception) {
            Log.e(TAG, "Voiceover record failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Microphone recording failed."))
        }
    }

    fun stopVoiceoverRecording(): File? {
        val file = activeRecordingFile
        try {
            activeRecorder?.stop()
        } catch (_: Exception) {
        } finally {
            runCatching { activeRecorder?.release() }
            activeRecorder = null
            activeRecordingFile = null
        }
        return file?.takeIf { it.exists() && it.length() > 128 }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    fun buildEffectsForClip(
        clip: EditorClip,
        snapshot: EditorProjectSnapshot,
        targetHeightPx: Int? = null
    ): Effects {
        val videoEffects = mutableListOf<Effect>()
        val audioProcessors = mutableListOf<AudioProcessor>()

        if (clip.rotationDeg != 0f || clip.keyframeZoomEnd != 1.0f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(clip.rotationDeg)
                    .setScale(clip.keyframeZoomEnd.coerceIn(0.5f, 2f), clip.keyframeZoomEnd.coerceIn(0.5f, 2f))
                    .build()
            )
        }

        if (clip.contrast != 0f) {
            videoEffects.add(Contrast(clip.contrast.coerceIn(-0.9f, 0.9f)))
        }

        if (clip.hue != 0f || clip.saturation != 0f || clip.lightness != 0f) {
            videoEffects.add(
                HslAdjustment.Builder()
                    .adjustHue(clip.hue)
                    .adjustSaturation(clip.saturation)
                    .adjustLightness(clip.lightness)
                    .build()
            )
        }

        when (clip.filterPreset) {
            EditorFilterPreset.MONOCHROME -> videoEffects.add(RgbFilter.createGrayscaleFilter())
            EditorFilterPreset.NEON_INVERT -> videoEffects.add(RgbFilter.createInvertedFilter())
            EditorFilterPreset.CYBER_CYAN -> {
                videoEffects.add(HslAdjustment.Builder().adjustHue(12f).adjustSaturation(28f).build())
            }
            EditorFilterPreset.WARM_CINEMA -> {
                videoEffects.add(HslAdjustment.Builder().adjustHue(-12f).adjustSaturation(18f).build())
                videoEffects.add(Contrast(0.18f))
            }
            EditorFilterPreset.VINTAGE_LUT -> {
                videoEffects.add(HslAdjustment.Builder().adjustSaturation(-22f).adjustLightness(-6f).build())
                videoEffects.add(Contrast(0.12f))
            }
            EditorFilterPreset.HIGH_CONTRAST -> videoEffects.add(Contrast(0.32f))
            EditorFilterPreset.NONE -> {}
        }

        if (targetHeightPx != null) {
            videoEffects.add(Presentation.createForHeight(targetHeightPx))
        } else {
            when (clip.cropPreset) {
                EditorCropPreset.RATIO_16_9 -> videoEffects.add(Presentation.createForAspectRatio(16f / 9f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
                EditorCropPreset.RATIO_9_16 -> videoEffects.add(Presentation.createForAspectRatio(9f / 16f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
                EditorCropPreset.RATIO_1_1 -> videoEffects.add(Presentation.createForAspectRatio(1f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
                EditorCropPreset.RATIO_4_5 -> videoEffects.add(Presentation.createForAspectRatio(4f / 5f, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
                EditorCropPreset.ORIGINAL -> {}
            }
        }

        if (snapshot.textOverlays.isNotEmpty() || snapshot.stickers.isNotEmpty() || snapshot.captions.isNotEmpty()) {
            val bitmap = renderHudOverlayBitmap(snapshot)
            val bitmapOverlay = androidx.media3.effect.BitmapOverlay.createStaticBitmapOverlay(bitmap)
            videoEffects.add(OverlayEffect(listOf<TextureOverlay>(bitmapOverlay)))
        }

        if (clip.speed != 1.0f) {
            val sonic = SonicAudioProcessor().apply {
                setSpeed(clip.speed.coerceIn(0.25f, 4f))
            }
            audioProcessors.add(sonic)
        }

        return Effects(audioProcessors, videoEffects)
    }

    private fun renderHudOverlayBitmap(snapshot: EditorProjectSnapshot): Bitmap {
        val w = 1080
        val h = 1080
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        snapshot.textOverlays.forEach { t ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = t.colorHex.toInt()
                textSize = t.fontSizeSp * 1.9f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                if (t.is3dBevel) {
                    setShadowLayer(10f, 4f, 4f, Color.BLACK)
                }
            }
            canvas.drawText(t.text, w / 2f, h * t.positionYFraction, paint)
        }

        snapshot.stickers.forEach { st ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 72f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(st.label, w * st.positionXFraction, h * st.positionYFraction, paint)
        }

        snapshot.captions.firstOrNull()?.let { cap ->
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(170, 4, 8, 18)
            }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 42f
                textAlign = Paint.Align.CENTER
            }
            val y = h * 0.88f
            canvas.drawRoundRect(80f, y - 50f, w - 80f, y + 20f, 18f, 18f, bgPaint)
            canvas.drawText(cap.text.take(48), w / 2f, y, textPaint)
        }
        return bmp
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    suspend fun exportToMp4(
        snapshot: EditorProjectSnapshot,
        exportConfig: EditorExportConfig,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        if (snapshot.clips.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Add at least one video clip or photo before exporting."))
        }

        val safeName = snapshot.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "zorvex_edit" }
        val outFile = File(editorDir, "${safeName}_${System.currentTimeMillis()}.mp4")

        val editedClips = snapshot.clips.map { clip ->
            val uri = Uri.parse(clip.uriString)
            val builder = MediaItem.Builder().setUri(uri)
            if (clip.isImage) {
                builder.setImageDurationMs((clip.trimEndMs - clip.trimStartMs).coerceAtLeast(1000L))
                builder.setMimeType(MimeTypes.IMAGE_PNG)
            } else {
                builder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 300L))
                        .build()
                )
            }
            val fx = buildEffectsForClip(clip, snapshot, exportConfig.resolution.heightPx)
            val itemBuilder = EditedMediaItem.Builder(builder.build())
                .setEffects(fx)
                .setRemoveAudio(!exportConfig.includeAudio || clip.muteAudio)
            if (clip.isImage) {
                itemBuilder.setFrameRate(exportConfig.fps.coerceIn(24, 60))
            }
            itemBuilder.build()
        }

        val sequences = mutableListOf(EditedMediaItemSequence.withAudioAndVideoFrom(editedClips))
        if (exportConfig.includeAudio && snapshot.audioTracks.isNotEmpty()) {
            val audioItems = snapshot.audioTracks.map { tr ->
                EditedMediaItem.Builder(MediaItem.fromUri(Uri.parse(tr.uriString))).build()
            }
            sequences.add(EditedMediaItemSequence.withAudioFrom(audioItems))
        }

        val composition = Composition.Builder(sequences).build()
        val handler = Handler(Looper.getMainLooper())
        val progressHolder = ProgressHolder()

        val result = suspendCancellableCoroutine<Result<File>> { cont ->
            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        handler.removeCallbacksAndMessages(null)
                        onProgress(1f)
                        if (cont.isActive) cont.resume(Result.success(outFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        handler.removeCallbacksAndMessages(null)
                        Log.e(TAG, "Media3 export failed", exportException)
                        if (cont.isActive) {
                            cont.resume(
                                Result.failure(
                                    IllegalStateException(
                                        "Export failed (${exportConfig.resolution.label} @ ${exportConfig.fps}fps): ${exportException.localizedMessage ?: "Try 1080p 30fps on this device codec."}"
                                    )
                                )
                            )
                        }
                    }
                })
                .build()

            transformer.start(composition, outFile.absolutePath)

            val poll = object : Runnable {
                override fun run() {
                    if (!cont.isActive) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress / 100f)
                    }
                    handler.postDelayed(this, 250L)
                }
            }
            handler.post(poll)

            cont.invokeOnCancellation {
                handler.removeCallbacksAndMessages(null)
                transformer.cancel()
            }
        }

        if (result.isSuccess) {
            saveProjectBackup(snapshot, outFile.absolutePath)
        }
        result
    }

    suspend fun saveProjectBackup(snapshot: EditorProjectSnapshot, exportedPath: String = ""): Long {
        val payload = json.encodeToString(snapshot)
        return editorProjectDao.upsertProject(
            EditorProjectEntity(
                id = snapshot.projectId,
                name = snapshot.name,
                projectJson = payload,
                exportedPath = exportedPath,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    fun restoreProjectBackup(entity: EditorProjectEntity): EditorProjectSnapshot? {
        return runCatching {
            json.decodeFromString<EditorProjectSnapshot>(entity.projectJson).copy(projectId = entity.id)
        }.getOrNull()
    }

    suspend fun deleteProjectBackup(entity: EditorProjectEntity) {
        editorProjectDao.deleteProject(entity.id)
    }

    suspend fun saveMp4ToGallery(file: File): Result<String> = FileShareHelper.saveVideoToGallery(context, file, file.name)
    fun shareMp4(file: File) = FileShareHelper.shareFile(context, file, "video/mp4", "Share ZORVEX Video")

    suspend fun runAiAutoEditSuggestions(
        snapshot: EditorProjectSnapshot,
        settings: ZorvexSettingsState
    ): Result<String> {
        val summary = buildString {
            appendLine("Project '${snapshot.name}': ${snapshot.clips.size} video/image clips, total ${snapshot.totalDurationMs / 1000.0}s, ${snapshot.audioTracks.size} audio tracks.")
            snapshot.clips.forEachIndexed { idx, c ->
                appendLine("Clip ${idx + 1}: '${c.label}' (${c.effectiveDurationMs}ms, filter=${c.filterPreset.label}, speed=${c.speed}x)")
            }
            appendLine("Provide: (1) AI Auto-Edit pacing plan & cut timestamps, (2) Beat Sync & Silence removal recommendation, (3) Scene Detection & Color Grading recommendation.")
        }
        return try {
            val out = geminiAiEngine.chatWithTools(summary, emptyList(), settings) {}
            Result.success(out.text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateAiCaptions(
        scriptHint: String,
        targetDurationMs: Long,
        settings: ZorvexSettingsState
    ): Result<List<EditorCaptionSegment>> {
        val schema = Schema.obj(
            mapOf(
                "captions" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "startMs" to Schema.integer("Start timestamp in ms"),
                            "endMs" to Schema.integer("End timestamp in ms"),
                            "text" to Schema.string("Short subtitle phrase in ${settings.language.displayName}")
                        )
                    )
                )
            )
        )
        val prompt = "Create timed subtitle caption segments up to ${targetDurationMs}ms in ${settings.language.displayName} for this video context:\n$scriptHint"
        return try {
            val raw = geminiAiEngine.generateStructuredJson(prompt, schema, settings)
            val parsed = json.decodeFromString<AiCaptionListPayload>(raw)
            val segments = parsed.captions.map {
                EditorCaptionSegment(
                    startMs = it.startMs.coerceAtLeast(0L),
                    endMs = it.endMs.coerceAtLeast(it.startMs + 500L),
                    text = it.text
                )
            }
            Result.success(segments)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
