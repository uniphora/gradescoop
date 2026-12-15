package com.uniphora.gradescoop.data.ocr

import android.content.Context
import android.graphics.Bitmap
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class OcrCourseHit(
    val code: String,
    val credits: Double?,
    val letterGrade: String?,
    val rawLine: String
)

sealed class ModelDownloadState {
    data object Idle : ModelDownloadState()
    data object Checking : ModelDownloadState()
    data class Downloading(val progress: Float) : ModelDownloadState()
    data object Ready : ModelDownloadState()
    data class Error(val message: String) : ModelDownloadState()
}

class TesseractTranscriptScanner(private val context: Context) {

    companion object {
        private const val MODEL_URL =
            "https://github.com/tesseract-ocr/tessdata_fast/raw/main/eng.traineddata"
        private const val LANG = "eng"

        fun parseStatic(text: String): List<OcrCourseHit> {
            val codeRegex = Regex("""\b([A-Z]{3,4})\s?(\d{4})\b""")
            // Longer variants first; avoid trailing \b (fails after +/- which are non-word chars)
            val gradeRegex = Regex(
                """(?<![A-Za-z])(A\+|A-|B\+|B-|C\+|C-|D\+|A|B|C|D|F|P|EX|AU|IP)(?![A-Za-z0-9])"""
            )
            val creditRegex = Regex("""\b(\d(?:\.\d)?)\s*(?:cr|credits?)?\b""", RegexOption.IGNORE_CASE)
            return text.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { line ->
                    val codeMatch = codeRegex.find(line) ?: return@mapNotNull null
                    val code = codeMatch.groupValues[1] + codeMatch.groupValues[2]
                    val grade = gradeRegex.find(line)?.value
                    val credits = creditRegex.findAll(line)
                        .mapNotNull { it.groupValues[1].toDoubleOrNull() }
                        .firstOrNull { it in 0.5..12.0 }
                    OcrCourseHit(code = code, credits = credits, letterGrade = grade, rawLine = line)
                }
                .distinctBy { it.code }
        }
    }

    private val tessRoot: File = File(context.filesDir, "tesseract")
    private val tessDataDir: File = File(tessRoot, "tessdata")
    private val modelFile: File = File(tessDataDir, "$LANG.traineddata")

    private val _downloadState = MutableStateFlow<ModelDownloadState>(ModelDownloadState.Idle)
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    fun isModelReady(): Boolean = modelFile.exists() && modelFile.length() > 100_000L

    suspend fun ensureModel(): Boolean = withContext(Dispatchers.IO) {
        if (isModelReady()) {
            _downloadState.value = ModelDownloadState.Ready
            return@withContext true
        }
        downloadModel()
    }

    suspend fun downloadModel(): Boolean = withContext(Dispatchers.IO) {
        try {
            _downloadState.value = ModelDownloadState.Downloading(0f)
            tessDataDir.mkdirs()
            val tmp = File(tessDataDir, "$LANG.traineddata.partial")
            val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 30_000
                readTimeout = 60_000
                instanceFollowRedirects = true
                requestMethod = "GET"
            }
            connection.connect()
            if (connection.responseCode !in 200..299) {
                _downloadState.value = ModelDownloadState.Error("Download failed (${connection.responseCode})")
                return@withContext false
            }
            val total = connection.contentLengthLong.coerceAtLeast(1L)
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(tmp).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    var read: Int
                    var written = 0L
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        written += read
                        _downloadState.value = ModelDownloadState.Downloading(written.toFloat() / total.toFloat())
                    }
                }
            }
            if (modelFile.exists()) modelFile.delete()
            if (!tmp.renameTo(modelFile)) {
                tmp.copyTo(modelFile, overwrite = true)
                tmp.delete()
            }
            _downloadState.value = ModelDownloadState.Ready
            true
        } catch (e: Exception) {
            _downloadState.value = ModelDownloadState.Error(e.message ?: "Download failed")
            false
        }
    }

    suspend fun scan(bitmap: Bitmap): List<OcrCourseHit> = withContext(Dispatchers.IO) {
        if (!isModelReady()) error("OCR model not ready")
        val api = TessBaseAPI()
        try {
            if (!api.init(tessRoot.absolutePath, LANG)) {
                error("Failed to initialize Tesseract")
            }
            api.setImage(bitmap)
            val text = api.utF8Text.orEmpty()
            parseTranscript(text)
        } finally {
            api.recycle()
        }
    }

    fun parseTranscript(text: String): List<OcrCourseHit> = parseStatic(text)
}
