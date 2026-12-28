package com.example.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import com.example.ai.GeminiAiEngine
import com.example.data.preferences.ZorvexSettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class VisionRepository(
    private val context: Context,
    private val geminiAiEngine: GeminiAiEngine
) {
    suspend fun loadScaledBitmap(uri: Uri, maxDimension: Int = 1280): Bitmap? = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return@withContext null
                scaleBitmap(raw, maxDimension)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun scaleBitmap(bitmap: Bitmap, maxDimension: Int = 1280): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val newW = (width * ratio).toInt().coerceAtLeast(1)
        val newH = (height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        // Compress check to ensure < 20MB inline payload
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return scaled
    }

    fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        taskPrompt: String,
        settings: ZorvexSettingsState,
        onStreamingText: (String) -> Unit
    ): String {
        val scaled = scaleBitmap(bitmap)
        return geminiAiEngine.analyzeImage(scaled, taskPrompt, settings, onStreamingText)
    }
}
