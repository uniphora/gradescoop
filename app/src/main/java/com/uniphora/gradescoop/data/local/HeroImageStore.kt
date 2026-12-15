package com.uniphora.gradescoop.data.local

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Copies gallery images into app-private storage. */
class HeroImageStore(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.filesDir, "hero_backgrounds").apply { mkdirs() }
    private val resolver = appContext.contentResolver

    fun importFromUri(uri: Uri): String? {
        return try {
            val name = "hero_${UUID.randomUUID()}.jpg"
            val out = File(dir, name)
            resolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            out.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun saveBitmap(bitmap: Bitmap, quality: Int = 90): String? {
        return try {
            val name = "hero_${UUID.randomUUID()}.jpg"
            val out = File(dir, name)
            FileOutputStream(out).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            }
            out.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun deleteIfOwned(path: String?) {
        if (path.isNullOrBlank()) return
        val file = File(path)
        if (file.absolutePath.startsWith(dir.absolutePath) && file.exists()) {
            file.delete()
        }
    }
}
