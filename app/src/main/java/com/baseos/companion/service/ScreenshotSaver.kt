package com.baseos.companion.service

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.baseos.companion.BrandConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Reliably saves the 240x240 handset mirror PNG to `Pictures/Vachika` on Android 8–15.
 * Uses scoped `MediaStore` with `IS_PENDING = 1 -> write -> flush -> IS_PENDING = 0`
 * on Android 10+ and cleans up pending rows on failure.
 */
object ScreenshotSaver {

    suspend fun saveMirrorScreenshot(context: Context, sourceBitmap: Bitmap): Result<String> {
        val safeCopy = try {
            sourceBitmap.copy(Bitmap.Config.ARGB_8888, false)
        } catch (e: Exception) {
            return Result.failure(e)
        } ?: return Result.failure(IllegalStateException("Could not read mirror frame"))

        return withContext(Dispatchers.IO) {
            runCatching {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val filename = "${BrandConfig.APP_NAME}_$stamp.png"
                val subDir = BrandConfig.STORAGE_SUBDIR

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$subDir")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val uri: Uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create gallery entry")

                    try {
                        val stream = resolver.openOutputStream(uri)
                            ?: error("Could not open gallery output stream")
                        stream.use { out ->
                            val ok = safeCopy.compress(Bitmap.CompressFormat.PNG, 100, out)
                            if (!ok) error("PNG encoding failed")
                            out.flush()
                        }
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    } catch (e: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw e
                    }
                    "Saved to Pictures/$subDir/$filename"
                } else {
                    @Suppress("DEPRECATION")
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), subDir)
                    if (!dir.exists() && !dir.mkdirs()) error("Could not create Pictures/$subDir")
                    val file = File(dir, filename)
                    FileOutputStream(file).use { out ->
                        if (!safeCopy.compress(Bitmap.CompressFormat.PNG, 100, out)) error("PNG encoding failed")
                        out.flush()
                    }
                    "Saved to Pictures/$subDir/${file.name}"
                }
            }.also {
                if (!safeCopy.isRecycled) safeCopy.recycle()
            }
        }
    }
}
