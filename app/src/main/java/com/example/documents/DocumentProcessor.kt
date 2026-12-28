package com.example.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.ai.GeminiAiEngine
import com.example.data.local.DocumentDao
import com.example.data.local.DocumentRecordEntity
import com.example.data.preferences.ZorvexSettingsState
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONObject

class DocumentProcessor(
    private val context: Context,
    private val documentDao: DocumentDao,
    private val geminiAiEngine: GeminiAiEngine
) {
    val documentsFlow: Flow<List<DocumentRecordEntity>> = documentDao.observeDocuments()

    private fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "Document"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
    }

    suspend fun importAndAnalyzeDocument(
        uri: Uri,
        settings: ZorvexSettingsState,
        onProgress: (String) -> Unit
    ): Result<DocumentRecordEntity> {
        return try {
            val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val title = resolveDisplayName(uri)
            onProgress("Reading $title...")

            when {
                mimeType.contains("pdf") || title.endsWith(".pdf", ignoreCase = true) -> {
                    processPdf(uri, title, mimeType, settings, onProgress)
                }
                mimeType.startsWith("image/") -> {
                    processImageDocument(uri, title, mimeType, settings, onProgress)
                }
                else -> {
                    processTextDocument(uri, title, mimeType, settings, onProgress)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun processPdf(
        uri: Uri,
        title: String,
        mimeType: String,
        settings: ZorvexSettingsState,
        onProgress: (String) -> Unit
    ): Result<DocumentRecordEntity> {
        val pageBitmaps = withContext(Dispatchers.IO) {
            val bitmaps = mutableListOf<Bitmap>()
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("Cannot open selected PDF file.")
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val maxPages = minOf(renderer.pageCount, 4)
                    for (i in 0 until maxPages) {
                        renderer.openPage(i).use { page ->
                            val scale = 1024f / maxOf(page.width, page.height).coerceAtLeast(1)
                            val w = (page.width * scale).toInt().coerceAtLeast(400)
                            val h = (page.height * scale).toInt().coerceAtLeast(400)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            Canvas(bmp).drawColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                    Pair(bitmaps, renderer.pageCount)
                }
            }
        }

        val bitmaps = pageBitmaps.first
        val totalPages = pageBitmaps.second
        if (bitmaps.isEmpty()) {
            return Result.failure(IllegalStateException("PDF contains no readable pages."))
        }

        onProgress("Running Gemini OCR & analysis on ${bitmaps.size} page(s)...")
        val extractedBuilder = StringBuilder()
        for ((index, bmp) in bitmaps.withIndex()) {
            val pageText = geminiAiEngine.analyzeImage(
                bitmap = bmp,
                prompt = "Extract all readable text accurately from PDF page ${index + 1}. Preserve headings and lists.",
                settings = settings,
                onStreamingText = {}
            )
            extractedBuilder.appendLine("--- Page ${index + 1} ---").appendLine(pageText).appendLine()
        }

        val extracted = extractedBuilder.toString().trim()
        onProgress("Generating summary and key points...")
        val analysis = summarizeAndExtractPoints(extracted, settings)
        val record = DocumentRecordEntity(
            title = title,
            mimeType = mimeType,
            uriString = uri.toString(),
            extractedText = extracted,
            summary = analysis.first,
            keyPoints = analysis.second,
            pageCount = totalPages
        )
        val id = documentDao.insertDocument(record)
        return Result.success(record.copy(id = id))
    }

    private suspend fun processImageDocument(
        uri: Uri,
        title: String,
        mimeType: String,
        settings: ZorvexSettingsState,
        onProgress: (String) -> Unit
    ): Result<DocumentRecordEntity> {
        val bitmap = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        } ?: return Result.failure(IllegalStateException("Unable to decode image document."))

        onProgress("Extracting document text via Gemini OCR...")
        val extracted = geminiAiEngine.analyzeImage(
            bitmap = bitmap,
            prompt = "Perform accurate OCR on this document image and transcribe all text clearly.",
            settings = settings,
            onStreamingText = {}
        )
        onProgress("Summarizing extracted content...")
        val analysis = summarizeAndExtractPoints(extracted, settings)
        val record = DocumentRecordEntity(
            title = title,
            mimeType = mimeType,
            uriString = uri.toString(),
            extractedText = extracted,
            summary = analysis.first,
            keyPoints = analysis.second,
            pageCount = 1
        )
        val id = documentDao.insertDocument(record)
        return Result.success(record.copy(id = id))
    }

    private suspend fun processTextDocument(
        uri: Uri,
        title: String,
        mimeType: String,
        settings: ZorvexSettingsState,
        onProgress: (String) -> Unit
    ): Result<DocumentRecordEntity> {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } ?: return Result.failure(IllegalStateException("Unable to read text file."))

        val trimmed = text.take(25_000)
        onProgress("Summarizing document...")
        val analysis = summarizeAndExtractPoints(trimmed, settings)
        val record = DocumentRecordEntity(
            title = title,
            mimeType = mimeType,
            uriString = uri.toString(),
            extractedText = trimmed,
            summary = analysis.first,
            keyPoints = analysis.second,
            pageCount = 1
        )
        val id = documentDao.insertDocument(record)
        return Result.success(record.copy(id = id))
    }

    private suspend fun summarizeAndExtractPoints(
        text: String,
        settings: ZorvexSettingsState
    ): Pair<String, String> {
        val schema = Schema.obj(
            properties = mapOf(
                "summary" to Schema.string("Concise 2-4 sentence summary of the document"),
                "keyPoints" to Schema.array(Schema.string(), "3 to 6 important points")
            )
        )
        return try {
            val jsonStr = geminiAiEngine.generateStructuredJson(
                prompt = "Summarize this document and extract the most important points in ${settings.language.displayName}:\n\n${text.take(12_000)}",
                schema = schema,
                settings = settings
            )
            val json = JSONObject(jsonStr)
            val summary = json.optString("summary", "Summary ready.")
            val arr = json.optJSONArray("keyPoints")
            val points = if (arr != null) {
                (0 until arr.length()).joinToString("\n") { "• ${arr.getString(it)}" }
            } else {
                ""
            }
            Pair(summary, points)
        } catch (e: Exception) {
            Pair("Document imported (${text.length} chars). AI summary error: ${e.localizedMessage}", "")
        }
    }

    suspend fun askQuestionAboutDocument(
        doc: DocumentRecordEntity,
        question: String,
        settings: ZorvexSettingsState,
        onStreamingText: (String) -> Unit
    ): String {
        val prompt = """
            Answer the user's question based strictly on the document "${doc.title}".
            Document content:
            ${doc.extractedText.take(15_000)}
            
            User question / request: $question
        """.trimIndent()
        return geminiAiEngine.chatWithTools(prompt, emptyList(), settings, onStreamingText).text
    }

    suspend fun deleteDocument(id: Long) = documentDao.deleteDocument(id)
}
