package dev.jeffstahlnecker.launcher.data.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dev.jeffstahlnecker.launcher.domain.model.LauncherMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class WallpaperStore(private val context: Context) {

    fun targetFile(mode: LauncherMode): File {
        val name = if (mode == LauncherMode.WORK) "wallpaper_work.jpg" else "wallpaper_home.jpg"
        return File(context.filesDir, name)
    }

    suspend fun importWallpaper(mode: LauncherMode, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 2400) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Could not decode selected image")

            val outFile = targetFile(mode)
            FileOutputStream(outFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bitmap.recycle()
            outFile.absolutePath
        }
    }

    suspend fun loadBitmap(path: String?): ImageBitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        }.getOrNull()
    }

    suspend fun deleteWallpaper(mode: LauncherMode) = withContext(Dispatchers.IO) {
        runCatching { targetFile(mode).delete() }
    }

    suspend fun maybeSyncSystemWallpaper(path: String?) = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext
        val file = File(path)
        if (!file.exists()) return@withContext
        runCatching {
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching
            WallpaperManager.getInstance(context).setBitmap(
                bitmap,
                null,
                true,
                WallpaperManager.FLAG_SYSTEM
            )
            bitmap.recycle()
        }
    }
}
