package com.uniphora.gradescoop.data.backup

import android.content.Context
import android.net.Uri
import com.uniphora.gradescoop.data.repository.AcademicBundle
import com.uniphora.gradescoop.data.repository.AcademicRepository
import com.uniphora.gradescoop.domain.engine.GpaEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BackupManager(
    private val context: Context,
    private val repository: AcademicRepository
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun suggestedJsonName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "gradescoop_backup_$stamp.json"
    }

    fun suggestedCsvName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "gradescoop_grades_$stamp.csv"
    }

    suspend fun exportJson(uri: Uri, bundle: AcademicBundle) = withContext(Dispatchers.IO) {
        val payload = BackupPayload(
            profile = bundle.profile.toBackup(),
            thresholds = bundle.thresholds.map { it.toBackup() },
            semesters = bundle.semesters.map { it.toBackup() },
            courses = bundle.courses.map { it.toBackup() },
            assessments = bundle.assessments.map { it.toBackup() }
        )
        val bytes = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        // "wt" truncates; CreateDocument leaves a 0B stub if we open/write incorrectly.
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Unable to open export destination")
        if (bytes.isEmpty()) error("Export produced empty JSON")
    }

    suspend fun exportCsv(uri: Uri, bundle: AcademicBundle) = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.appendLine("Semester,Course Code,Course Title,Credits,Category,Target,Projected Letter,Projected %,So Far Avg %,Banked Pts,Letter Points")
        val semMap = bundle.semesters.associateBy { it.id }
        bundle.courses.forEach { course ->
            val snap = GpaEngine.courseSnapshot(
                course,
                bundle.assessmentsByCourse[course.id].orEmpty(),
                bundle.thresholds
            )
            val sem = semMap[course.semesterId]?.name.orEmpty()
            sb.appendLine(
                listOf(
                    sem,
                    course.code,
                    "\"${course.title.replace("\"", "\"\"")}\"",
                    course.credits,
                    course.category.storageKey,
                    course.targetLetterGrade,
                    snap.projectedLetter.orEmpty(),
                    snap.projectedPercent?.let { "%.2f".format(it) }.orEmpty(),
                    snap.currentAveragePercent?.let { "%.2f".format(it) }.orEmpty(),
                    snap.pointsBankedPercent?.let { "%.2f".format(it) }.orEmpty(),
                    snap.projectedPoints?.toString().orEmpty()
                ).joinToString(",")
            )
        }
        val bytes = sb.toString().toByteArray(Charsets.UTF_8)
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Unable to open CSV destination")
    }

    /** Full replace of local academic data from backup. Always overwrites. */
    suspend fun importJson(uri: Uri) = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
        } ?: error("Unable to read backup file")
        val payload = json.decodeFromString<BackupPayload>(text)
        repository.replaceAll(
            semesters = payload.semesters.map { it.toDomain() },
            courses = payload.courses.map { it.toDomain() },
            assessments = payload.assessments.map { it.toDomain() },
            thresholds = payload.thresholds.map { it.toDomain() },
            profile = payload.profile.toDomain()
        )
    }
}
