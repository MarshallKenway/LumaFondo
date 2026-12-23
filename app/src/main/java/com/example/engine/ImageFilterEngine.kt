package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import com.example.data.model.FilterParams
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WallpaperFilterPreset
import java.util.Calendar
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageFilterEngine {

    /**
     * Resolves an effective ColorMatrix-compatible parameter set by blending
     * the chosen preset (or Auto Smart time-of-day adaptation) with manual tweaks.
     */
    fun resolveEffectiveParams(
        source: Bitmap?,
        params: FilterParams,
        autoTimeFilterEnabled: Boolean = true,
        nightDimEnabled: Boolean = true,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): ResolvedFilter {
        val intensity = params.intensity.coerceIn(0f, 1f)
        val preset = params.preset

        var pBrightness = preset.brightness
        var pContrast = preset.contrast
        var pSaturation = preset.saturation
        var pWarmth = preset.warmth
        var pBlur = preset.blur
        var pVignette = preset.vignette
        var pTintR = preset.tintR
        var pTintG = preset.tintG
        var pTintB = preset.tintB
        var pFadeBlack = preset.fadeBlack

        if (preset == WallpaperFilterPreset.AUTO_SMART) {
            val avgLuma = if (source != null) estimateAverageLuminance(source) else 0.5f
            val phase = TimeOfDayPhase.fromHour(hourOfDay)

            // Balance bright images gently so launcher icons stay readable
            val lumaCorrection = when {
                avgLuma > 0.72f -> -0.14f
                avgLuma > 0.58f -> -0.06f
                avgLuma < 0.25f -> 0.08f
                else -> 0.0f
            }

            if (autoTimeFilterEnabled) {
                when (phase) {
                    TimeOfDayPhase.DAWN -> {
                        pBrightness = lumaCorrection - 0.14f
                        pContrast = 1.12f
                        pSaturation = 0.86f
                        pWarmth = -0.14f
                        pVignette = 0.40f
                        pTintR = 0.90f; pTintG = 0.94f; pTintB = 1.07f
                    }
                    TimeOfDayPhase.MORNING -> {
                        pBrightness = lumaCorrection + 0.04f
                        pContrast = 1.10f
                        pSaturation = 1.12f
                        pWarmth = 0.08f
                        pVignette = 0.14f
                        pTintR = 1.02f; pTintG = 1.01f; pTintB = 0.98f
                    }
                    TimeOfDayPhase.AFTERNOON -> {
                        pBrightness = lumaCorrection + 0.01f
                        pContrast = 1.15f
                        pSaturation = 1.20f
                        pWarmth = 0.05f
                        pVignette = 0.16f
                    }
                    TimeOfDayPhase.SUNSET -> {
                        pBrightness = lumaCorrection - 0.03f
                        pContrast = 1.16f
                        pSaturation = 1.18f
                        pWarmth = 0.30f
                        pVignette = 0.26f
                        pTintR = 1.06f; pTintG = 0.99f; pTintB = 0.90f
                    }
                    TimeOfDayPhase.NIGHT -> {
                        pBrightness = lumaCorrection - (if (nightDimEnabled) 0.18f else 0.08f)
                        pContrast = 1.20f
                        pSaturation = 0.88f
                        pWarmth = -0.12f
                        pVignette = 0.44f
                        pTintR = 0.91f; pTintG = 0.94f; pTintB = 1.06f
                    }
                }
            } else {
                pBrightness = lumaCorrection
                pContrast = 1.12f
                pSaturation = 1.10f
                pVignette = 0.16f
            }
        } else if (nightDimEnabled && autoTimeFilterEnabled) {
            val phase = TimeOfDayPhase.fromHour(hourOfDay)
            if (phase == TimeOfDayPhase.NIGHT || phase == TimeOfDayPhase.DAWN) {
                pBrightness -= 0.08f
                pVignette = max(pVignette, 0.28f)
            }
        }

        val brightness = lerp(0f, pBrightness, intensity) + params.brightness
        val contrast = (lerp(1f, pContrast, intensity) + params.contrast).coerceIn(0.4f, 1.8f)
        val saturation = (lerp(1f, pSaturation, intensity) + params.saturation).coerceIn(0f, 2.2f)
        val warmth = (lerp(0f, pWarmth, intensity) + params.warmth).coerceIn(-0.6f, 0.6f)
        val blur = (lerp(0f, pBlur, intensity) + params.blur).coerceIn(0f, 1f)
        val vignette = (lerp(0f, pVignette, intensity) + params.vignette).coerceIn(0f, 1f)
        val tintR = lerp(1f, pTintR, intensity)
        val tintG = lerp(1f, pTintG, intensity)
        val tintB = lerp(1f, pTintB, intensity)
        val fadeBlack = lerp(0f, pFadeBlack, intensity)

        return ResolvedFilter(
            brightness = brightness.coerceIn(-0.6f, 0.6f),
            contrast = contrast,
            saturation = saturation,
            warmth = warmth,
            blur = blur,
            vignette = vignette,
            tintR = tintR,
            tintG = tintG,
            tintB = tintB,
            fadeBlack = fadeBlack
        )
    }

    fun buildColorMatrix(resolved: ResolvedFilter): ColorMatrix {
        val satMatrix = ColorMatrix().apply { setSaturation(resolved.saturation) }

        val c = resolved.contrast
        val t = (1f - c) * 127.5f + resolved.brightness * 255f + resolved.fadeBlack
        val rWarm = 1f + resolved.warmth * 0.20f
        val gWarm = 1f + resolved.warmth * 0.04f
        val bWarm = 1f - resolved.warmth * 0.22f

        val rScale = c * resolved.tintR * rWarm
        val gScale = c * resolved.tintG * gWarm
        val bScale = c * resolved.tintB * bWarm

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                rScale, 0f, 0f, 0f, t,
                0f, gScale, 0f, 0f, t,
                0f, 0f, bScale, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )

        toneMatrix.preConcat(satMatrix)
        return toneMatrix
    }

    fun isIdentity(resolved: ResolvedFilter): Boolean {
        return abs(resolved.brightness) < 0.01f &&
            abs(resolved.contrast - 1f) < 0.01f &&
            abs(resolved.saturation - 1f) < 0.01f &&
            abs(resolved.warmth) < 0.01f &&
            resolved.blur <= 0.02f &&
            resolved.vignette <= 0.02f &&
            abs(resolved.tintR - 1f) < 0.01f &&
            abs(resolved.tintG - 1f) < 0.01f &&
            abs(resolved.tintB - 1f) < 0.01f &&
            abs(resolved.fadeBlack) < 0.5f
    }

    /**
     * Draws [source] directly into [dstRect] on [canvas] with color filter, optional downscaled
     * blur, and vignette applied in a single pass — avoiding a full-resolution intermediate bitmap.
     */
    fun drawFilteredBitmapToCanvas(
        canvas: Canvas,
        source: Bitmap,
        dstRect: RectF,
        params: FilterParams,
        autoTimeFilterEnabled: Boolean = true,
        nightDimEnabled: Boolean = true,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ) {
        val resolved = resolveEffectiveParams(
            source = source,
            params = params,
            autoTimeFilterEnabled = autoTimeFilterEnabled,
            nightDimEnabled = nightDimEnabled,
            hourOfDay = hourOfDay
        )

        val base = if (resolved.blur > 0.02f) {
            fastBlur(
                source = source,
                radius = (resolved.blur * 12f).roundToInt().coerceIn(1, 10),
                upscaleToSource = false
            )
        } else {
            source
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (!isIdentity(resolved)) {
            paint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(resolved))
        }
        val srcRect = Rect(0, 0, base.width, base.height)
        canvas.drawBitmap(base, srcRect, dstRect, paint)

        if (resolved.vignette > 0.02f) {
            val canvasW = canvas.width.toFloat()
            val canvasH = canvas.height.toFloat()
            val radius = max(canvasW, canvasH) * 0.72f
            val alpha = (resolved.vignette * 190f).roundToInt().coerceIn(0, 210)
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    canvasW * 0.5f,
                    canvasH * 0.48f,
                    radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((alpha * 0.25f).roundToInt(), 0, 0, 0),
                        Color.argb(alpha, 0, 0, 0)
                    ),
                    floatArrayOf(0.32f, 0.70f, 1.0f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, canvasW, canvasH, vigPaint)
        }

        if (base !== source) {
            base.recycle()
        }
    }

    fun applyFilter(
        source: Bitmap,
        params: FilterParams,
        autoTimeFilterEnabled: Boolean = true,
        nightDimEnabled: Boolean = true,
        hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    ): Bitmap {
        val resolved = resolveEffectiveParams(
            source = source,
            params = params,
            autoTimeFilterEnabled = autoTimeFilterEnabled,
            nightDimEnabled = nightDimEnabled,
            hourOfDay = hourOfDay
        )

        val base = if (resolved.blur > 0.02f) {
            fastBlur(
                source = source,
                radius = (resolved.blur * 12f).roundToInt().coerceIn(1, 10),
                upscaleToSource = false
            )
        } else {
            source
        }

        val width = source.width
        val height = source.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (!isIdentity(resolved)) {
            paint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(resolved))
        }
        canvas.drawBitmap(
            base,
            Rect(0, 0, base.width, base.height),
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            paint
        )

        if (resolved.vignette > 0.02f) {
            val radius = max(width, height) * 0.72f
            val alpha = (resolved.vignette * 190f).roundToInt().coerceIn(0, 210)
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    width * 0.5f,
                    height * 0.48f,
                    radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((alpha * 0.25f).roundToInt(), 0, 0, 0),
                        Color.argb(alpha, 0, 0, 0)
                    ),
                    floatArrayOf(0.32f, 0.70f, 1.0f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vigPaint)
        }

        if (base !== source) {
            base.recycle()
        }
        return output
    }

    fun estimateAverageLuminance(bitmap: Bitmap): Float {
        val stepX = max(1, bitmap.width / 16)
        val stepY = max(1, bitmap.height / 16)
        var sum = 0.0
        var count = 0
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = Color.red(pixel) / 255.0
                val g = Color.green(pixel) / 255.0
                val b = Color.blue(pixel) / 255.0
                sum += 0.299 * r + 0.587 * g + 0.114 * b
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 0.5f else (sum / count).toFloat().coerceIn(0f, 1f)
    }

    /**
     * RenderScript-free smooth box blur performed on a capped <=240px copy for low CPU/heat.
     */
    private fun fastBlur(
        source: Bitmap,
        radius: Int,
        upscaleToSource: Boolean = true
    ): Bitmap {
        val largest = max(source.width, source.height).coerceAtLeast(1)
        val scale = min(1f, 240f / largest.toFloat())
        val smallW = max(2, (source.width * scale).roundToInt())
        val smallH = max(2, (source.height * scale).roundToInt())
        val scaled = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val small = if (scaled.config == Bitmap.Config.ARGB_8888 && scaled.isMutable) {
            scaled
        } else {
            val copy = scaled.copy(Bitmap.Config.ARGB_8888, true)
            if (scaled !== source) scaled.recycle()
            copy
        }

        val w = small.width
        val h = small.height
        val pix = IntArray(w * h)
        small.getPixels(pix, 0, w, 0, 0, w, h)
        val r = radius.coerceIn(1, 10)

        val temp = IntArray(w * h)
        val out = IntArray(w * h)
        val passes = if (max(w, h) <= 180) 2 else 1

        repeat(passes) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOffset = y * w
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val count = r * 2 + 1
                for (kx in -r..r) {
                    val cx = min(w - 1, max(0, kx))
                    val c = pix[rowOffset + cx]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (x in 0 until w) {
                    temp[rowOffset + x] = (0xFF shl 24) or
                        ((rSum / count) shl 16) or
                        ((gSum / count) shl 8) or
                        (bSum / count)
                    val prevX = max(0, x - r)
                    val nextX = min(w - 1, x + r + 1)
                    val pPrev = pix[rowOffset + prevX]
                    val pNext = pix[rowOffset + nextX]
                    rSum += ((pNext shr 16) and 0xFF) - ((pPrev shr 16) and 0xFF)
                    gSum += ((pNext shr 8) and 0xFF) - ((pPrev shr 8) and 0xFF)
                    bSum += (pNext and 0xFF) - (pPrev and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var rSum = 0
                var gSum = 0
                var bSum = 0
                val count = r * 2 + 1
                for (ky in -r..r) {
                    val cy = min(h - 1, max(0, ky))
                    val c = temp[cy * w + x]
                    rSum += (c shr 16) and 0xFF
                    gSum += (c shr 8) and 0xFF
                    bSum += c and 0xFF
                }
                for (y in 0 until h) {
                    out[y * w + x] = (0xFF shl 24) or
                        ((rSum / count) shl 16) or
                        ((gSum / count) shl 8) or
                        (bSum / count)
                    val prevY = max(0, y - r)
                    val nextY = min(h - 1, y + r + 1)
                    val pPrev = temp[prevY * w + x]
                    val pNext = temp[nextY * w + x]
                    rSum += ((pNext shr 16) and 0xFF) - ((pPrev shr 16) and 0xFF)
                    gSum += ((pNext shr 8) and 0xFF) - ((pPrev shr 8) and 0xFF)
                    bSum += (pNext and 0xFF) - (pPrev and 0xFF)
                }
            }
            System.arraycopy(out, 0, pix, 0, pix.size)
        }

        small.setPixels(pix, 0, w, 0, 0, w, h)
        if (!upscaleToSource) return small
        val upscaled = Bitmap.createScaledBitmap(small, source.width, source.height, true)
        if (upscaled !== small) {
            small.recycle()
        }
        return upscaled
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

data class ResolvedFilter(
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val blur: Float,
    val vignette: Float,
    val tintR: Float,
    val tintG: Float,
    val tintB: Float,
    val fadeBlack: Float
)
