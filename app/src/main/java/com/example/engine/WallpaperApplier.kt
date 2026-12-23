package com.example.engine

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.data.model.FilterParams
import com.example.data.model.WallpaperScaleMode
import com.example.data.model.WallpaperSizeMode
import com.example.data.model.WallpaperTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

object WallpaperApplier {

    /**
     * Reads the physical screen pixel dimensions accurately across API 24–37+.
     */
    fun getRealScreenResolution(context: Context): Pair<Int, Int> {
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = wm.maximumWindowMetrics.bounds
                val w = min(bounds.width(), bounds.height())
                val h = max(bounds.width(), bounds.height())
                w to h
            } else {
                val metrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealMetrics(metrics)
                val w = min(metrics.widthPixels, metrics.heightPixels)
                val h = max(metrics.widthPixels, metrics.heightPixels)
                w to h
            }
        } catch (_: Exception) {
            val dm = context.resources.displayMetrics
            min(dm.widthPixels, dm.heightPixels) to max(dm.widthPixels, dm.heightPixels)
        }
    }

    suspend fun decodeBitmapFromUri(
        context: Context,
        uriString: String,
        maxDimension: Int = 1800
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

    /**
     * Renders the source bitmap onto a canvas sized to [targetWidth] x [targetHeight]
     * using the selected [scaleMode]: Rellenar (crop), Ajustar (fit with dark framing), or Estirar (stretch).
     */
    fun composeBitmapForCanvas(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        scaleMode: WallpaperScaleMode
    ): Bitmap {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val srcW = source.width.toFloat()
        val srcH = source.height.toFloat()
        val dstW = safeW.toFloat()
        val dstH = safeH.toFloat()

        when (scaleMode) {
            WallpaperScaleMode.FILL -> {
                val scale = max(dstW / srcW, dstH / srcH)
                val drawW = srcW * scale
                val drawH = srcH * scale
                val left = (dstW - drawW) / 2f
                val top = (dstH - drawH) / 2f
                val dstRect = RectF(left, top, left + drawW, top + drawH)
                canvas.drawBitmap(source, Rect(0, 0, source.width, source.height), dstRect, paint)
            }
            WallpaperScaleMode.FIT -> {
                // Dark gallery background so fitted photos blend seamlessly without harsh white bars
                canvas.drawColor(Color.parseColor("#0C0F16"))
                val scale = min(dstW / srcW, dstH / srcH)
                val drawW = srcW * scale
                val drawH = srcH * scale
                val left = (dstW - drawW) / 2f
                val top = (dstH - drawH) / 2f
                val dstRect = RectF(left, top, left + drawW, top + drawH)
                canvas.drawBitmap(source, Rect(0, 0, source.width, source.height), dstRect, paint)
            }
            WallpaperScaleMode.STRETCH -> {
                val dstRect = RectF(0f, 0f, dstW, dstH)
                canvas.drawBitmap(source, Rect(0, 0, source.width, source.height), dstRect, paint)
            }
        }
        return output
    }

    suspend fun applyWallpaper(
        context: Context,
        uriString: String,
        filterParams: FilterParams,
        target: WallpaperTarget,
        scaleMode: WallpaperScaleMode = WallpaperScaleMode.FILL,
        sizeMode: WallpaperSizeMode = WallpaperSizeMode.HOME_SCROLLABLE,
        autoTimeFilterEnabled: Boolean = true,
        nightDimEnabled: Boolean = true
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val (screenW, screenH) = getRealScreenResolution(context)
            val dims = sizeMode.computeDimensions(screenW, screenH)
            // Keep safe memory ceiling on very high-res devices while preserving exact aspect ratio
            val maxDim = max(dims.width, dims.height).coerceIn(1080, 2800)
            val raw = decodeBitmapFromUri(context, uriString, maxDim)
                ?: throw IllegalStateException("No se pudo abrir la imagen")
            var filtered: Bitmap? = null
            var composed: Bitmap? = null
            val manager = WallpaperManager.getInstance(context)
            try {
                filtered = ImageFilterEngine.applyFilter(
                    source = raw,
                    params = filterParams,
                    autoTimeFilterEnabled = autoTimeFilterEnabled,
                    nightDimEnabled = nightDimEnabled
                )
                composed = composeBitmapForCanvas(
                    source = filtered,
                    targetWidth = dims.width,
                    targetHeight = dims.height,
                    scaleMode = scaleMode
                )

                // Suggest desired dimensions to launcher when scrollable or exact full screen
                try {
                    manager.suggestDesiredDimensions(dims.width, dims.height)
                } catch (_: Exception) {
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    val flags = when (target) {
                        WallpaperTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                        WallpaperTarget.LOCK -> WallpaperManager.FLAG_LOCK
                        WallpaperTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                    }
                    manager.setBitmap(composed, null, true, flags)
                } else {
                    manager.setBitmap(composed)
                }
            } finally {
                if (composed != null && composed !== filtered && composed !== raw) composed.recycle()
                if (filtered != null && filtered !== raw) filtered.recycle()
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
