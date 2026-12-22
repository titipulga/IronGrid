package com.irongrid.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max

/** Machine photos in app-internal storage, downscaled so that backups stay small. */
class PhotoStore(private val context: Context) {
    private val directory = File(context.filesDir, "photos")
    private val cameraDirectory = File(context.cacheDir, "camera")

    fun file(name: String): File = File(directory, File(name).name)

    /** Temporary target for the camera app. */
    fun createCameraUri(): Uri {
        cameraDirectory.mkdirs()
        val file = File(cameraDirectory, "capture.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Copies, rotates and downscales the picture. Returns the file name, or null if it is unreadable. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) throw IOException("Not an image")
            var sample = 1
            while (longest / (sample * 2) >= MAX_EDGE) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: throw IOException("Not an image")
            val rotation = resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
            val scale = (MAX_EDGE.toFloat() / max(decoded.width, decoded.height)).coerceAtMost(1f)
            val matrix = Matrix().apply {
                postScale(scale, scale)
                postRotate(rotation.toFloat())
            }
            val bitmap = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            directory.mkdirs()
            val name = "${UUID.randomUUID()}.jpg"
            file(name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            name
        }.getOrNull()
    }

    fun delete(name: String) {
        file(name).delete()
    }

    fun readAll(names: Collection<String>): Map<String, ByteArray> =
        names.map(::file).filter { it.isFile }.associate { it.name to it.readBytes() }

    fun write(name: String, bytes: ByteArray) {
        directory.mkdirs()
        file(name).writeBytes(bytes)
    }

    /** Removes files that no exercise refers to any more. */
    fun retainOnly(names: Set<String>) {
        directory.listFiles().orEmpty().filter { it.name !in names }.forEach { it.delete() }
    }

    private companion object {
        const val MAX_EDGE = 1280
    }
}
