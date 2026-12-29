package com.example.creative

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.example.ai.GeminiAiEngine
import com.example.core.FileShareHelper
import com.example.core.SupportedLanguage
import com.example.data.local.CreativeAssetDao
import com.example.data.local.CreativeAssetEntity
import com.example.data.preferences.ZorvexSettingsState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "CreativeStudioEngine"

enum class ImageStudioMode(val label: String, val requiresInputImage: Boolean) {
    TEXT_TO_IMAGE("Text-to-Image", false),
    IMAGE_TO_IMAGE("Image-to-Image", true),
    AI_EDIT("AI Edit", true),
    REMOVE_BG("BG Removal", true),
    ENHANCE("Enhance", true),
    STYLE_TRANSFER("Style Transfer", true)
}

enum class CreativeStyle(val label: String, val promptDirective: String) {
    REALISTIC("Realistic", "photorealistic ultra-detailed lighting, natural textures"),
    THREE_D("3D", "3D octane render, volumetric cinematic lighting, smooth studio shaders"),
    ANIME("Anime", "high-detail Japanese anime key visual, crisp cel shading"),
    CARTOON("Cartoon", "vibrant stylized 2D animated cartoon illustration"),
    CINEMATIC("Cinematic", "cinematic anamorphic movie still, dramatic color grading"),
    PRO_PHOTO("Pro Photo", "professional 85mm f/1.4 DSLR studio photography, crisp bokeh"),
    ARTISTIC("Artistic", "expressive futuristic digital concept art illustration")
}

enum class CreativeAspectRatio(val label: String) {
    SQUARE_1_1("1:1"),
    PORTRAIT_9_16("9:16"),
    LANDSCAPE_16_9("16:9"),
    PORTRAIT_4_5("4:5")
}

enum class CreativeQuality(val label: String, val modelName: String) {
    STANDARD_1K("1K Standard", "gemini-nano-banana-2.1"),
    HD_2K("HD 2K Studio", "gemini-3-pro-image"),
    UHD_4K("4K UHD Studio", "gemini-3-pro-image")
}

enum class VideoStudioMode(val label: String) {
    TEXT_TO_VIDEO("Text-to-Video"),
    IMAGE_TO_VIDEO("Image-to-Video"),
    AI_STORY("AI Story Video"),
    CINEMATIC("Cinematic Video"),
    CARTOON("Cartoon Video"),
    PRODUCT_AD("Product Ad"),
    YOUTUBE_SHORTS("YouTube Shorts"),
    AI_AVATAR("AI Avatar"),
    THUMBNAIL("AI Thumbnail")
}

@Serializable
data class VideoStoryboardScene(
    val sceneNumber: Int,
    val title: String,
    val visualPrompt: String,
    val narrationLine: String,
    val durationSec: Int,
    val imagePath: String = "",
    val errorMessage: String = ""
)

@Serializable
private data class StoryboardResponsePayload(
    val title: String = "ZORVEX Storyboard",
    val scenes: List<StoryboardSceneJson> = emptyList()
)

@Serializable
private data class StoryboardSceneJson(
    val title: String,
    val visualPrompt: String,
    val narrationLine: String
)

class CreativeStudioEngine(
    private val context: Context,
    private val creativeAssetDao: CreativeAssetDao,
    private val geminiAiEngine: GeminiAiEngine
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    val historyFlow: Flow<List<CreativeAssetEntity>> = creativeAssetDao.observeAssets()

    private val studioDir: File
        get() = File(context.filesDir, "creative_studio").apply { mkdirs() }

    private fun resolveAspectRatio(ratio: CreativeAspectRatio): AspectRatio {
        return when (ratio) {
            CreativeAspectRatio.SQUARE_1_1 -> AspectRatio.SQUARE_1x1
            CreativeAspectRatio.LANDSCAPE_16_9 -> AspectRatio.LANDSCAPE_16x9
            CreativeAspectRatio.PORTRAIT_9_16 -> AspectRatio.PORTRAIT_9x16
            CreativeAspectRatio.PORTRAIT_4_5 -> AspectRatio.PORTRAIT_3x4
        }
    }

    private fun resolveImageSize(quality: CreativeQuality): ImageSize {
        return when (quality) {
            CreativeQuality.STANDARD_1K -> ImageSize.SIZE_1K
            CreativeQuality.HD_2K -> ImageSize.SIZE_2K
            CreativeQuality.UHD_4K -> ImageSize.SIZE_4K
        }
    }

    private fun buildImageModel(
        aspectRatio: CreativeAspectRatio,
        quality: CreativeQuality
    ) = Firebase.ai.generativeModel(
        modelName = quality.modelName,
        generationConfig = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            val builder = ImageConfig.builder()
            resolveAspectRatio(aspectRatio)?.let { builder.setAspectRatio(it) }
            resolveImageSize(quality)?.let { builder.setImageSize(it) }
            imageConfig = builder.build()
        }
    )

    suspend fun generateOrEditImage(
        prompt: String,
        mode: ImageStudioMode,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        quality: CreativeQuality,
        inputBitmap: Bitmap?
    ): Result<Pair<Bitmap, File>> {
        if (mode.requiresInputImage && inputBitmap == null) {
            return Result.failure(IllegalArgumentException("Select or capture a source image for ${mode.label}."))
        }
        val effectivePrompt = buildString {
            when (mode) {
                ImageStudioMode.TEXT_TO_IMAGE -> append(prompt)
                ImageStudioMode.IMAGE_TO_IMAGE -> append("Reimagine this image preserving key subject structure: $prompt")
                ImageStudioMode.AI_EDIT -> append("Edit the provided image seamlessly as requested: $prompt")
                ImageStudioMode.REMOVE_BG -> append("Isolate the main subject cleanly and remove the background onto a pure clean backdrop. $prompt")
                ImageStudioMode.ENHANCE -> append("Enhance sharpness, dynamic range, lighting clarity, and fine textures while keeping fidelity. $prompt")
                ImageStudioMode.STYLE_TRANSFER -> append("Transform the provided image strictly into ${style.label} art style. $prompt")
            }
            append(". Style: ${style.promptDirective}. Target aspect ratio ${aspectRatio.label}.")
        }

        return try {
            val bitmap = withTimeout(60_000L) {
                val model = buildImageModel(aspectRatio, quality)
                val response = if (inputBitmap != null) {
                    model.generateContent(
                        content {
                            image(inputBitmap)
                            text(effectivePrompt)
                        }
                    )
                } else {
                    model.generateContent(effectivePrompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            } ?: return Result.failure(IllegalStateException("Model returned no image data. Check Firebase Blaze plan or prompt safety."))

            val file = saveBitmapToStudio(bitmap, "zorvex_img_${System.currentTimeMillis()}.png")
            creativeAssetDao.insertAsset(
                CreativeAssetEntity(
                    assetType = "IMAGE",
                    mode = mode.label,
                    style = style.label,
                    aspectRatio = aspectRatio.label,
                    prompt = prompt.take(500),
                    filePath = file.absolutePath
                )
            )
            Result.success(bitmap to file)
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds."))
        } catch (e: QuotaExceededException) {
            Result.failure(IllegalStateException("Quota exceeded or Blaze billing plan needed for Gemini Image models."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation error", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Image generation failed."))
        }
    }

    suspend fun planVideoStoryboard(
        prompt: String,
        mode: VideoStudioMode,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        totalDurationSec: Int,
        settings: ZorvexSettingsState
    ): Result<List<VideoStoryboardScene>> {
        val clampedDuration = totalDurationSec.coerceIn(5, 120)
        val sceneCount = when {
            clampedDuration <= 10 -> 2
            clampedDuration <= 25 -> 3
            clampedDuration <= 45 -> 4
            clampedDuration <= 75 -> 6
            else -> 8
        }
        val schema = Schema.obj(
            mapOf(
                "title" to Schema.string("Short video project title"),
                "scenes" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "title" to Schema.string("Scene title"),
                            "visualPrompt" to Schema.string("Detailed visual keyframe prompt matching ${style.label} style"),
                            "narrationLine" to Schema.string("Spoken voiceover line fitting this scene duration")
                        )
                    ),
                    description = "Exactly $sceneCount coherent visual scenes preserving subject & color continuity"
                )
            )
        )
        val sysPrompt = buildString {
            appendLine("Create a $sceneCount-scene ${mode.label} storyboard lasting $clampedDuration seconds total.")
            appendLine("Visual style: ${style.label} (${style.promptDirective}). Aspect ratio: ${aspectRatio.label}.")
            appendLine("Narration language: ${settings.language.displayName}.")
            appendLine("Preserve character/object consistency across all scenes.")
            appendLine("User Concept:\n${prompt.take(10_000)}")
        }
        return try {
            val rawJson = geminiAiEngine.generateStructuredJson(sysPrompt, schema, settings)
            val parsed = json.decodeFromString<StoryboardResponsePayload>(rawJson)
            if (parsed.scenes.isEmpty()) {
                return Result.failure(IllegalStateException("Gemini returned an empty storyboard."))
            }
            val baseSec = clampedDuration / parsed.scenes.size
            val remainder = clampedDuration % parsed.scenes.size
            val scenes = parsed.scenes.mapIndexed { idx, s ->
                VideoStoryboardScene(
                    sceneNumber = idx + 1,
                    title = s.title,
                    visualPrompt = s.visualPrompt,
                    narrationLine = s.narrationLine,
                    durationSec = baseSec + if (idx < remainder) 1 else 0
                )
            }
            Result.success(scenes)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Storyboard plan failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Storyboard generation failed."))
        }
    }

    suspend fun generateSceneKeyframe(
        scene: VideoStoryboardScene,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        referenceBitmap: Bitmap?
    ): VideoStoryboardScene {
        val fullPrompt = "${scene.visualPrompt}. Style: ${style.promptDirective}. Frame ${scene.sceneNumber} cohesive cinematic continuity."
        return try {
            val bitmap = withTimeout(60_000L) {
                val model = buildImageModel(aspectRatio, CreativeQuality.STANDARD_1K)
                val response = if (referenceBitmap != null) {
                    model.generateContent(
                        content {
                            image(referenceBitmap)
                            text("Preserve subject identity from reference frame. Scene: $fullPrompt")
                        }
                    )
                } else {
                    model.generateContent(fullPrompt)
                }
                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }
            if (bitmap != null) {
                val file = saveBitmapToStudio(bitmap, "scene_${scene.sceneNumber}_${System.currentTimeMillis()}.png")
                scene.copy(imagePath = file.absolutePath, errorMessage = "")
            } else {
                scene.copy(errorMessage = "No image returned for scene ${scene.sceneNumber}.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scene ${scene.sceneNumber} keyframe failed", e)
            scene.copy(errorMessage = e.localizedMessage ?: "Scene image generation failed.")
        }
    }

    suspend fun synthesizeNarrationWav(
        scenes: List<VideoStoryboardScene>,
        language: SupportedLanguage
    ): File? = withContext(Dispatchers.Main) {
        val script = scenes.joinToString(". ") { it.narrationLine }.trim()
        if (script.isBlank()) return@withContext null
        val outFile = File(studioDir, "narration_${System.currentTimeMillis()}.wav")

        suspendCancellableCoroutine { cont ->
            var tts: TextToSpeech? = null
            val locale = when (language) {
                SupportedLanguage.ENGLISH -> Locale.US
                SupportedLanguage.BENGALI -> Locale("bn", "BD")
                SupportedLanguage.HINDI -> Locale("hi", "IN")
            }
            tts = TextToSpeech(context) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    tts?.shutdown()
                    if (cont.isActive) cont.resume(null)
                    return@TextToSpeech
                }
                tts?.language = locale
                val uttId = "zorvex_tts_${UUID.randomUUID()}"
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        tts?.shutdown()
                        if (cont.isActive) cont.resume(if (outFile.exists() && outFile.length() > 0) outFile else null)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        tts?.shutdown()
                        if (cont.isActive) cont.resume(null)
                    }
                    override fun onError(utteranceId: String?, errorCode: Int) {
                        tts?.shutdown()
                        if (cont.isActive) cont.resume(null)
                    }
                })
                val params = Bundle()
                tts?.synthesizeToFile(script, params, outFile, uttId)
            }
            cont.invokeOnCancellation { tts?.shutdown() }
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    suspend fun assembleScenesToMp4(
        scenes: List<VideoStoryboardScene>,
        narrationWav: File?,
        mode: VideoStudioMode,
        style: CreativeStyle,
        aspectRatio: CreativeAspectRatio,
        prompt: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.Main) {
        val validScenes = scenes.filter { it.imagePath.isNotBlank() && File(it.imagePath).exists() }
        if (validScenes.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Generate at least one scene keyframe before assembling MP4."))
        }

        val outFile = File(studioDir, "zorvex_video_${System.currentTimeMillis()}.mp4")
        val editedImages = validScenes.map { sc ->
            val imgFile = File(sc.imagePath)
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(imgFile))
                .setMimeType(MimeTypes.IMAGE_PNG)
                .setImageDurationMs(sc.durationSec.coerceAtLeast(1) * 1000L)
                .build()
            EditedMediaItem.Builder(mediaItem)
                .setFrameRate(30)
                .build()
        }

        val sequences = mutableListOf(EditedMediaItemSequence.withVideoFrom(editedImages))
        if (narrationWav != null && narrationWav.exists() && narrationWav.length() > 100) {
            val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(narrationWav))).build()
            sequences.add(EditedMediaItemSequence.withAudioFrom(listOf(audioItem)))
        }
        val composition = Composition.Builder(sequences).build()
        val mainHandler = Handler(Looper.getMainLooper())
        val progressHolder = androidx.media3.transformer.ProgressHolder()

        val result = suspendCancellableCoroutine<Result<File>> { cont ->
            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        mainHandler.removeCallbacksAndMessages(null)
                        onProgress(1f)
                        if (cont.isActive) cont.resume(Result.success(outFile))
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        mainHandler.removeCallbacksAndMessages(null)
                        if (cont.isActive) {
                            cont.resume(Result.failure(IllegalStateException(exportException.localizedMessage ?: "Video assembly failed.")))
                        }
                    }
                })
                .build()

            transformer.start(composition, outFile.absolutePath)

            val pollRunnable = object : Runnable {
                override fun run() {
                    if (!cont.isActive) return
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(progressHolder.progress / 100f)
                    }
                    mainHandler.postDelayed(this, 250L)
                }
            }
            mainHandler.post(pollRunnable)

            cont.invokeOnCancellation {
                mainHandler.removeCallbacksAndMessages(null)
                transformer.cancel()
            }
        }

        if (result.isSuccess) {
            creativeAssetDao.insertAsset(
                CreativeAssetEntity(
                    assetType = if (mode == VideoStudioMode.THUMBNAIL) "THUMBNAIL" else "VIDEO",
                    mode = mode.label,
                    style = style.label,
                    aspectRatio = aspectRatio.label,
                    prompt = prompt.take(500),
                    durationSeconds = validScenes.sumOf { it.durationSec },
                    filePath = outFile.absolutePath,
                    metadataJson = json.encodeToString(validScenes)
                )
            )
        }
        result
    }

    suspend fun deleteHistoryAsset(asset: CreativeAssetEntity) {
        withContext(Dispatchers.IO) {
            if (asset.filePath.isNotBlank()) {
                runCatching { File(asset.filePath).delete() }
            }
            creativeAssetDao.deleteAsset(asset.id)
        }
    }

    suspend fun exportImageToGallery(file: File): Result<String> = withContext(Dispatchers.IO) {
        val bmp = BitmapFactory.decodeFile(file.absolutePath)
            ?: return@withContext Result.failure(IllegalStateException("Unable to read image file."))
        FileShareHelper.saveBitmapToGallery(context, bmp, file.name)
    }

    suspend fun exportVideoToGallery(file: File): Result<String> =
        FileShareHelper.saveVideoToGallery(context, file, file.name)

    fun shareMediaFile(file: File, mimeType: String) =
        FileShareHelper.shareFile(context, file, mimeType, "Share ZORVEX Media")

    suspend fun loadBitmapFromUri(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }

    private suspend fun saveBitmapToStudio(bitmap: Bitmap, filename: String): File = withContext(Dispatchers.IO) {
        val file = File(studioDir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        file
    }
}
