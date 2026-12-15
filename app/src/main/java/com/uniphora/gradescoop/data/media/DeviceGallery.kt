package com.uniphora.gradescoop.data.media

import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DeviceImage(
    val id: Long,
    val uri: Uri,
    /** MediaStore DATE_ADDED (epoch seconds) — primary key for newest-first paging. */
    val dateAddedSec: Long,
    /** Best-effort capture time (ms) for scoring. */
    val sortKeyMs: Long,
    val width: Int,
    val height: Int,
    val displayName: String
)

object GalleryPermission {
    private const val PREFS = "gallery_permission"
    private const val KEY_ASKED = "asked_media_images"

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(android.Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun requiredPermission(): String = requiredPermissions().first()

    fun isGranted(context: Context): Boolean =
        requiredPermissions().all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }

    fun markAsked(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ASKED, true)
            .apply()
    }

    fun hasAsked(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ASKED, false)

    /**
     * Never treat "Ask every time" as permanent deny.
     * System picker only via explicit Cancel / More — never auto-fallback.
     */
    @Suppress("UNUSED_PARAMETER")
    fun isPermanentlyDenied(activity: Activity): Boolean = false

    fun shouldOfferPromo(context: Context): Boolean = !isGranted(context)
}

class DeviceGalleryRepository(private val context: Context) {

    companion object {
        const val PAGE_SIZE = 48
    }

    suspend fun loadRecent(limit: Int = PAGE_SIZE): List<DeviceImage> =
        loadPage(beforeDateAddedSec = null, beforeId = null, limit = limit)

    /**
     * Newest-first page by DATE_ADDED DESC, _ID DESC.
     *
     * Uses the classic query + sortOrder string — MediaStore Bundle LIMIT/SORT is unreliable
     * on many OEMs (returns oldest rows first), which made Recent look reversed and broke paging.
     */
    suspend fun loadPage(
        beforeDateAddedSec: Long?,
        beforeId: Long?,
        limit: Int = PAGE_SIZE
    ): List<DeviceImage> = withContext(Dispatchers.IO) {
        if (!GalleryPermission.isGranted(context)) return@withContext emptyList()
        if (limit <= 0) return@withContext emptyList()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.DISPLAY_NAME
        )

        val selection: String?
        val selectionArgs: Array<String>?
        if (beforeDateAddedSec != null && beforeId != null) {
            // Next older page after the oldest row we already have.
            selection =
                "(${MediaStore.Images.Media.DATE_ADDED} < ?) OR " +
                    "(${MediaStore.Images.Media.DATE_ADDED} = ? AND ${MediaStore.Images.Media._ID} < ?)"
            selectionArgs = arrayOf(
                beforeDateAddedSec.toString(),
                beforeDateAddedSec.toString(),
                beforeId.toString()
            )
        } else {
            selection = null
            selectionArgs = null
        }

        val sortOrder =
            "${MediaStore.Images.Media.DATE_ADDED} DESC, ${MediaStore.Images.Media._ID} DESC"

        // Classic query — do NOT use Bundle QUERY_ARG_LIMIT/SORT for Images (OEM bugs).
        val images = mutableListOf<DeviceImage>()
        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val addCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            val modCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            val takenCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val wCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val hCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)

            while (c.moveToNext() && images.size < limit) {
                val id = c.getLong(idCol)
                val dateAddedSec = c.getLong(addCol)
                val dateModifiedSec = c.getLong(modCol)
                val dateTakenMs = c.getLong(takenCol)
                images += DeviceImage(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    dateAddedSec = dateAddedSec,
                    sortKeyMs = bestSortKeyMs(dateTakenMs, dateAddedSec, dateModifiedSec),
                    width = c.getInt(wCol).coerceAtLeast(0),
                    height = c.getInt(hCol).coerceAtLeast(0),
                    displayName = c.getString(nameCol).orEmpty()
                )
            }
        }

        // Belt-and-suspenders: enforce newest-first even if a provider ignores sortOrder.
        images
            .sortedWith(
                compareByDescending<DeviceImage> { it.dateAddedSec }
                    .thenByDescending { it.id }
            )
    }

    suspend fun loadBefore(
        beforeDateAdded: Long?,
        beforeId: Long?,
        limit: Int = PAGE_SIZE
    ): List<DeviceImage> = loadPage(beforeDateAdded, beforeId, limit)

    private fun bestSortKeyMs(dateTakenMs: Long, dateAddedSec: Long, dateModifiedSec: Long): Long {
        val taken = if (dateTakenMs > 0L) dateTakenMs else 0L
        val added = if (dateAddedSec > 0L) dateAddedSec * 1000L else 0L
        val modified = if (dateModifiedSec > 0L) dateModifiedSec * 1000L else 0L
        return maxOf(taken, added, modified)
    }
}
