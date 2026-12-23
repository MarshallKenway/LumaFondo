package com.example.engine

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import com.example.data.model.FilterParams
import com.example.data.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

object WallpaperApplier {

    suspend fun decodeBitmapFromUri(
        context: Context,
        uriString: String,
        maxDimension: Int = 1600
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "android.resource") {
                val resId = uri.lastPathSegment?.toIntOrNull() ?: return@withContext null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun applyWallpaper(
        context: Context,
        uriString: String,
        filterParams: FilterParams,
        target: WallpaperTarget,
        autoTimeFilterEnabled: Boolean = true,
        nightDimEnabled: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val displayMetrics = context.resources.displayMetrics
            val maxDim = max(displayMetrics.widthPixels, displayMetrics.heightPixels).coerceIn(1080, 2400)
            val raw = decodeBitmapFromUri(context, uriString, maxDim)
                ?: throw IllegalStateException("No se pudo abrir la imagen")
            val filtered = ImageFilterEngine.applyFilter(
                source = raw,
                params = filterParams,
                autoTimeFilterEnabled = autoTimeFilterEnabled,
                nightDimEnabled = nightDimEnabled
            )
            val manager = WallpaperManager.getInstance(context)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val flags = when (target) {
                        WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                        WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                        WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    }
                    manager.setBitmap(filtered, null, true, flags)
                } else {
                    manager.setBitmap(filtered)
                }
            } finally {
                if (filtered !== raw) filtered.recycle()
                raw.recycle()
            }
            Unit
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sampleSize = 1
        val largest = max(width, height)
        if (largest <= 0) return 1
        while (largest / sampleSize > maxDim * 1.4f) {
            sampleSize *= 2
        }
        return sampleSize
    }
}
