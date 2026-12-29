package com.example.tools

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.ai.GeminiAiEngine
import com.example.core.FileShareHelper
import com.example.data.local.ToolHistoryDao
import com.example.data.local.ToolHistoryEntity
import com.example.data.preferences.ZorvexSettingsState
import com.google.firebase.ai.type.Schema
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private const val TAG = "ToolsHubEngine"

enum class HubToolType(val id: String, val title: String, val subtitle: String) {
    CODE("CODE", "AI Code Studio", "Generate, debug, explain & multi-file projects"),
    PDF("PDF", "PDF Studio", "View, merge, split, compress, OCR & summarize"),
    QR("QR", "QR Generator & Scanner", "Create QR PNGs, live camera & photo scanning"),
    TRANSLATOR("TRANSLATOR", "AI Translator", "EN/BN/HI + multilingual voice, photo & doc"),
    MATH("MATH", "AI Math Solver", "Step-by-step algebra, calculus & photo math"),
    STUDY("STUDY", "AI Study Assistant", "Notes, flashcards, interactive quiz & planner")
}

@Serializable
data class GeneratedCodeFile(
    val path: String,
    val content: String
)

@Serializable
data class CodeProjectPayload(
    val summary: String = "",
    val files: List<GeneratedCodeFile> = emptyList()
)

@Serializable
data class StudyFlashcard(
    val front: String,
    val back: String
)

@Serializable
data class StudyQuizQuestion(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

@Serializable
data class StudyPackPayload(
    val notesMarkdown: String = "",
    val flashcards: List<StudyFlashcard> = emptyList(),
    val quiz: List<StudyQuizQuestion> = emptyList(),
    val studyPlan: String = ""
)

class ToolsHubEngine(
    private val context: Context,
    private val toolHistoryDao: ToolHistoryDao,
    private val geminiAiEngine: GeminiAiEngine
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private val toolsDir: File
        get() = File(context.filesDir, "zorvex_tools").apply { mkdirs() }

    fun observeHistory(type: HubToolType): Flow<List<ToolHistoryEntity>> =
        toolHistoryDao.observeByTool(type.id)

    suspend fun deleteHistory(item: ToolHistoryEntity) {
        toolHistoryDao.deleteHistory(item.id)
    }

    // =========================================================================
    // 1. AI CODE STUDIO
    // =========================================================================

    suspend fun runCodeAssistant(
        language: String,
        action: String,
        promptOrCode: String,
        settings: ZorvexSettingsState
    ): Result<String> {
        val fullPrompt = "Act as a senior $language software engineer. Perform task: $action.\nReturn clean, production-grade code and concise explanation.\n\nInput:\n$promptOrCode"
        return try {
            val out = geminiAiEngine.chatWithTools(fullPrompt, emptyList(), settings) {}
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.CODE.id,
                    title = "$language • $action",
                    inputSummary = promptOrCode.take(120),
                    outputContent = out.text
                )
            )
            Result.success(out.text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun generateCodeProject(
        language: String,
        projectGoal: String,
        settings: ZorvexSettingsState
    ): Result<CodeProjectPayload> {
        val schema = Schema.obj(
            mapOf(
                "summary" to Schema.string("Short architecture summary"),
                "files" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "path" to Schema.string("Relative file path e.g. src/main.kt"),
                            "content" to Schema.string("Full file source code")
                        )
                    )
                )
            )
        )
        val prompt = "Build a complete starter $language multi-file software project for: $projectGoal. Include clean modular source files and a README.md."
        return try {
            val raw = geminiAiEngine.generateStructuredJson(prompt, schema, settings)
            val parsed = json.decodeFromString<CodeProjectPayload>(raw)
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.CODE.id,
                    title = "Project ($language): ${projectGoal.take(32)}",
                    inputSummary = projectGoal.take(120),
                    outputContent = parsed.summary,
                    extraJson = raw
                )
            )
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportCodeProjectZip(files: List<GeneratedCodeFile>): Result<File> = withContext(Dispatchers.IO) {
        if (files.isEmpty()) return@withContext Result.failure(IllegalStateException("No code files to export."))
        val zipFile = File(toolsDir, "zorvex_code_project_${System.currentTimeMillis()}.zip")
        try {
            ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
                files.forEach { gf ->
                    val entryName = gf.path.trimStart('/')
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(gf.content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            Result.success(zipFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // 2. PDF STUDIO (PdfRenderer + PdfDocument Merge/Split/Compress + OCR/AI)
    // =========================================================================

    suspend fun renderPdfPage(uri: Uri, pageIndex: Int): Result<Pair<Bitmap, Int>> = withContext(Dispatchers.IO) {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Unable to open PDF descriptor."))
            renderer = PdfRenderer(pfd)
            val total = renderer.pageCount
            if (total <= 0) return@withContext Result.failure(IllegalStateException("PDF has zero pages."))
            val safeIdx = pageIndex.coerceIn(0, total - 1)
            val page = renderer.openPage(safeIdx)
            val w = (page.width * 2).coerceIn(480, 1440)
            val h = (page.height * 2).coerceIn(640, 2048)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            Result.success(bmp to total)
        } catch (e: Exception) {
            Log.e(TAG, "renderPdfPage error", e)
            Result.failure(e)
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    suspend fun mergePdfs(uris: List<Uri>): Result<File> = withContext(Dispatchers.IO) {
        if (uris.size < 2) return@withContext Result.failure(IllegalArgumentException("Select at least 2 PDFs to merge."))
        val outPdf = PdfDocument()
        val outFile = File(toolsDir, "zorvex_merged_${System.currentTimeMillis()}.pdf")
        try {
            var outPageNum = 1
            for (uri in uris) {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: continue
                val renderer = PdfRenderer(pfd)
                for (i in 0 until renderer.pageCount) {
                    val page = renderer.openPage(i)
                    val w = page.width.coerceAtLeast(300)
                    val h = page.height.coerceAtLeast(400)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    page.close()
                    val pageInfo = PdfDocument.PageInfo.Builder(w, h, outPageNum++).create()
                    val outPage = outPdf.startPage(pageInfo)
                    outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                    outPdf.finishPage(outPage)
                    bmp.recycle()
                }
                renderer.close()
                pfd.close()
            }
            FileOutputStream(outFile).use { outPdf.writeTo(it) }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { outPdf.close() }
        }
    }

    suspend fun splitPdf(uri: Uri, startPage1Based: Int, endPage1Based: Int): Result<File> = withContext(Dispatchers.IO) {
        val outPdf = PdfDocument()
        val outFile = File(toolsDir, "zorvex_split_${System.currentTimeMillis()}.pdf")
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PDF."))
            renderer = PdfRenderer(pfd)
            val total = renderer.pageCount
            val from = (startPage1Based - 1).coerceIn(0, total - 1)
            val to = (endPage1Based - 1).coerceIn(from, total - 1)
            var outPageNum = 1
            for (i in from..to) {
                val page = renderer.openPage(i)
                val w = page.width.coerceAtLeast(300)
                val h = page.height.coerceAtLeast(400)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                page.close()
                val outPage = outPdf.startPage(PdfDocument.PageInfo.Builder(w, h, outPageNum++).create())
                outPage.canvas.drawBitmap(bmp, 0f, 0f, null)
                outPdf.finishPage(outPage)
                bmp.recycle()
            }
            FileOutputStream(outFile).use { outPdf.writeTo(it) }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { outPdf.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    suspend fun compressPdf(uri: Uri, jpegQuality: Int = 55): Result<File> = withContext(Dispatchers.IO) {
        val outPdf = PdfDocument()
        val outFile = File(toolsDir, "zorvex_compressed_${System.currentTimeMillis()}.pdf")
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Cannot open PDF."))
            renderer = PdfRenderer(pfd)
            var outPageNum = 1
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                val w = (page.width * 0.78f).toInt().coerceAtLeast(360)
                val h = (page.height * 0.78f).toInt().coerceAtLeast(480)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()

                val jpgStream = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(25, 90), jpgStream)
                bmp.recycle()
                val compressedBmp = BitmapFactory.decodeByteArray(jpgStream.toByteArray(), 0, jpgStream.size())

                val outPage = outPdf.startPage(PdfDocument.PageInfo.Builder(w, h, outPageNum++).create())
                outPage.canvas.drawBitmap(compressedBmp, 0f, 0f, null)
                outPdf.finishPage(outPage)
                compressedBmp.recycle()
            }
            FileOutputStream(outFile).use { outPdf.writeTo(it) }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { outPdf.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    suspend fun extractOrSummarizePdfPage(
        pageBitmap: Bitmap,
        task: String,
        settings: ZorvexSettingsState
    ): Result<String> {
        return try {
            val reply = geminiAiEngine.analyzeImage(
                bitmap = pageBitmap,
                prompt = "PDF Page Task: $task. Extract all legible text and answer accurately.",
                settings = settings
            ) {}
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.PDF.id,
                    title = "PDF $task",
                    inputSummary = "Rendered PDF Page",
                    outputContent = reply
                )
            )
            Result.success(reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // 3. QR CODE GENERATOR & SCANNER (ZXing Core)
    // =========================================================================

    fun generateQrBitmap(payload: String, sizePx: Int = 720): Result<Pair<Bitmap, File>> {
        if (payload.isBlank()) return Result.failure(IllegalArgumentException("Enter QR content first."))
        return try {
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            val file = File(toolsDir, "zorvex_qr_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Result.success(bmp to file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveQrHistory(label: String, payload: String) {
        toolHistoryDao.insertHistory(
            ToolHistoryEntity(
                toolType = HubToolType.QR.id,
                title = label,
                inputSummary = payload.take(120),
                outputContent = payload
            )
        )
    }

    fun decodeQrFromBitmap(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            MultiFormatReader().decode(binaryBitmap).text
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeQrFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return@withContext Result.failure(IllegalStateException("Unable to load selected image."))
        val text = decodeQrFromBitmap(bmp)
            ?: return@withContext Result.failure(IllegalStateException("No readable QR code found in image."))
        saveQrHistory("Scanned QR", text)
        Result.success(text)
    }

    // =========================================================================
    // 4. AI TRANSLATOR
    // =========================================================================

    suspend fun translateText(
        sourceText: String,
        fromLang: String,
        toLang: String,
        settings: ZorvexSettingsState
    ): Result<String> {
        val prompt = "Translate accurately from $fromLang to $toLang. Preserve tone, formatting, and nuance. Only output the translation and brief pronunciation note if non-Latin.\n\nText:\n$sourceText"
        return try {
            val res = geminiAiEngine.chatWithTools(prompt, emptyList(), settings) {}
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.TRANSLATOR.id,
                    title = "$fromLang -> $toLang",
                    inputSummary = sourceText.take(120),
                    outputContent = res.text
                )
            )
            Result.success(res.text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun translateImageUri(
        uri: Uri,
        toLang: String,
        settings: ZorvexSettingsState
    ): Result<String> = withContext(Dispatchers.IO) {
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return@withContext Result.failure(IllegalStateException("Unable to read selected image."))
        try {
            val res = geminiAiEngine.analyzeImage(
                bitmap = bmp,
                prompt = "Extract all visible text from this image and translate it cleanly into $toLang.",
                settings = settings
            ) {}
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.TRANSLATOR.id,
                    title = "Photo OCR -> $toLang",
                    inputSummary = "Image Translation",
                    outputContent = res
                )
            )
            Result.success(res)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // 5. AI MATH SOLVER
    // =========================================================================

    suspend fun solveMathText(
        category: String,
        problem: String,
        settings: ZorvexSettingsState
    ): Result<String> {
        val prompt = "Solve this $category problem step-by-step. Show every formula used, verify arithmetic, and end with 'Final Answer: ...'.\n\nProblem:\n$problem"
        return try {
            val res = geminiAiEngine.chatWithTools(prompt, emptyList(), settings) {}
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.MATH.id,
                    title = "$category Solver",
                    inputSummary = problem.take(120),
                    outputContent = res.text
                )
            )
            Result.success(res.text)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun solveMathImage(uri: Uri, category: String, settings: ZorvexSettingsState): Result<String> = withContext(Dispatchers.IO) {
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return@withContext Result.failure(IllegalStateException("Unable to load math image."))
        try {
            val res = geminiAiEngine.analyzeImage(
                bitmap = bmp,
                prompt = "Read the $category math problem in this photo and solve it completely step-by-step with formulas and final answer.",
                settings = settings
            ) {}
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.MATH.id,
                    title = "Photo Math ($category)",
                    inputSummary = "Image equation",
                    outputContent = res
                )
            )
            Result.success(res)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // 6. AI STUDY ASSISTANT
    // =========================================================================

    suspend fun generateStudyPack(
        topic: String,
        mode: String,
        studyLanguage: String,
        settings: ZorvexSettingsState
    ): Result<StudyPackPayload> {
        val schema = Schema.obj(
            mapOf(
                "notesMarkdown" to Schema.string("Clear chapter summary & structured revision notes in $studyLanguage"),
                "studyPlan" to Schema.string("Practical daily/hourly study schedule in $studyLanguage"),
                "flashcards" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "front" to Schema.string("Concept / Question"),
                            "back" to Schema.string("Concise answer / key fact")
                        )
                    )
                ),
                "quiz" to Schema.array(
                    Schema.obj(
                        mapOf(
                            "question" to Schema.string("MCQ question"),
                            "options" to Schema.array(Schema.string("Option")),
                            "correctIndex" to Schema.integer("0-based correct option index"),
                            "explanation" to Schema.string("Short explanation")
                        )
                    )
                )
            )
        )
        val prompt = "Create a complete AI Study Pack for topic '$topic' focused on mode '$mode' in $studyLanguage. Include 4 flashcards, 3 multiple-choice quiz questions with 4 options each, clear revision notes, and a study schedule."
        return try {
            val raw = geminiAiEngine.generateStructuredJson(prompt, schema, settings)
            val parsed = json.decodeFromString<StudyPackPayload>(raw)
            toolHistoryDao.insertHistory(
                ToolHistoryEntity(
                    toolType = HubToolType.STUDY.id,
                    title = "Study: ${topic.take(36)}",
                    inputSummary = "$mode ($studyLanguage)",
                    outputContent = parsed.notesMarkdown,
                    extraJson = raw
                )
            )
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareFile(file: File, mimeType: String) =
        FileShareHelper.shareFile(context, file, mimeType, "Share ZORVEX Tool File")

    suspend fun saveImageToGallery(file: File): Result<String> = withContext(Dispatchers.IO) {
        val bmp = BitmapFactory.decodeFile(file.absolutePath)
            ?: return@withContext Result.failure(IllegalStateException("Unable to read image file."))
        FileShareHelper.saveBitmapToGallery(context, bmp, file.name)
    }

    fun shareText(text: String, title: String = "ZORVEX Tool Output") = FileShareHelper.shareText(context, text, title)
}
