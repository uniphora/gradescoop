package com.uniphora.gradescoop.ui.settings

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uniphora.gradescoop.data.backup.BackupManager
import com.uniphora.gradescoop.data.ocr.ModelDownloadState
import com.uniphora.gradescoop.data.ocr.OcrCourseHit
import com.uniphora.gradescoop.data.ocr.TesseractTranscriptScanner
import com.uniphora.gradescoop.data.repository.AcademicBundle
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.model.Course
import com.uniphora.gradescoop.domain.model.CourseCategory
import com.uniphora.gradescoop.domain.model.UserProfile
import com.uniphora.gradescoop.domain.model.YearOfStudy
import com.uniphora.gradescoop.widget.WidgetUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val repository: AcademicRepository,
    private val backupManager: BackupManager,
    private val tesseractScanner: TesseractTranscriptScanner,
    private val widgetUpdater: WidgetUpdater
) : ViewModel() {

    val profile: StateFlow<UserProfile> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserProfile())

    val bundle: StateFlow<AcademicBundle?> = repository.academicBundleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val downloadState: StateFlow<ModelDownloadState> = tesseractScanner.downloadState

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    private val _ocrHits = MutableStateFlow<List<OcrCourseHit>>(emptyList())
    val ocrHits = _ocrHits.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun suggestedJsonName() = backupManager.suggestedJsonName()
    fun suggestedCsvName() = backupManager.suggestedCsvName()

    fun saveProfile(profile: UserProfile, announce: Boolean = true) {
        viewModelScope.launch {
            repository.saveProfile(profile.copy(currentYearOfStudy = YearOfStudy.normalize(profile.currentYearOfStudy)))
            widgetUpdater.refreshAll()
            if (announce) _message.value = "Profile saved"
        }
    }

    /** Persist appearance / theme changes without a snackbar. */
    fun applyProfile(profile: UserProfile) = saveProfile(profile, announce = false)

    fun advanceSemester() {
        viewModelScope.launch {
            _busy.value = true
            runCatching {
                val next = repository.advanceToNextSemester()
                widgetUpdater.refreshAll()
                _message.value = "Moved to ${next.name}"
            }.onFailure {
                _message.value = it.message ?: "Could not advance semester"
            }
            _busy.value = false
        }
    }

    fun addSummerSemester() {
        viewModelScope.launch {
            _busy.value = true
            runCatching {
                val next = repository.addSummerSemester()
                widgetUpdater.refreshAll()
                _message.value = "Opened ${next.name}"
            }.onFailure {
                _message.value = it.message ?: "Could not add Summer"
            }
            _busy.value = false
        }
    }

    fun setScale(scaleId: String) {
        viewModelScope.launch {
            repository.setGradingScale(scaleId)
            repository.updateProfile { it.copy(gradingScaleId = scaleId) }
            widgetUpdater.refreshAll()
        }
    }

    fun exportJson(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            runCatching {
                // Always load a fresh bundle — CreateDocument already made a 0B file;
                // never return early without writing.
                val data = repository.academicBundleFlow.first()
                backupManager.exportJson(uri, data)
            }
                .onSuccess { _message.value = "JSON backup exported" }
                .onFailure { _message.value = it.message ?: "JSON export failed" }
            _busy.value = false
        }
    }

    fun exportCsv(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            runCatching {
                val data = repository.academicBundleFlow.first()
                backupManager.exportCsv(uri, data)
            }
                .onSuccess { _message.value = "CSV exported" }
                .onFailure { _message.value = it.message ?: "CSV export failed" }
            _busy.value = false
        }
    }

    fun importJson(uri: Uri) {
        viewModelScope.launch {
            _busy.value = true
            runCatching { backupManager.importJson(uri) }
                .onSuccess {
                    widgetUpdater.refreshAll()
                    _message.value = "Backup imported"
                }
                .onFailure { _message.value = it.message }
            _busy.value = false
        }
    }

    fun resetApp(onDone: () -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            repository.resetApp()
            widgetUpdater.refreshAll()
            _busy.value = false
            onDone()
        }
    }

    fun isOcrReady() = tesseractScanner.isModelReady()

    fun downloadOcrModel(onReady: () -> Unit) {
        viewModelScope.launch {
            if (tesseractScanner.ensureModel()) onReady()
        }
    }

    fun scanBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            _busy.value = true
            runCatching { tesseractScanner.scan(bitmap) }
                .onSuccess { _ocrHits.value = it }
                .onFailure { _message.value = it.message }
            bitmap.recycle()
            _busy.value = false
        }
    }

    fun clearOcrHits() {
        _ocrHits.value = emptyList()
    }

    fun saveOcrHits(hits: List<OcrCourseHit>) {
        viewModelScope.launch {
            val data = bundle.value ?: return@launch
            val semesterId = data.semesters.firstOrNull { it.isCurrent }?.id
                ?: data.semesters.firstOrNull()?.id
                ?: return@launch
            hits.forEach { hit ->
                repository.upsertCourse(
                    Course(
                        semesterId = semesterId,
                        code = hit.code,
                        title = hit.code,
                        credits = hit.credits ?: data.profile.defaultCourseCredits,
                        category = CourseCategory.CORE,
                        targetLetterGrade = hit.letterGrade ?: "A-",
                        finalOverrideLetterGrade = hit.letterGrade
                    )
                )
            }
            clearOcrHits()
            widgetUpdater.refreshAll()
            _message.value = "Imported ${hits.size} courses from OCR"
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
