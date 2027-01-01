package com.glasslauncher.app.data

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Renders GlassLauncher's theme backdrops or custom picked photos to a full-screen Bitmap
 * and applies them directly to Android's system WallpaperManager so Recents, swipe-home,
 * and app-switch animations match the active theme seamlessly with zero jarring wallpaper flash.
 */
object SystemWallpaperSync {

    suspend fun syncThemeWallpaper(
        context: Context,
        preset: GlassThemePreset,
        includeLockScreen: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (preset == GlassThemePreset.WALLPAPER_GLASS) {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val (width, height) = targetDimensions(context)
            val bitmap = renderThemeBitmap(preset, width, height)
            try {
                applyBitmapToWallpaperManager(context, bitmap, includeLockScreen)
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun syncCustomPhotoWallpaper(
        context: Context,
        photoPath: String,
        dimAlpha: Float,
        includeLockScreen: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(photoPath)
            require(file.exists()) { "Custom wallpaper file not found" }

            val (targetW, targetH) = targetDimensions(context)

            // Decode with safe downsampling to avoid OOM on high-MP camera photos
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            val sampleSize = computeInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, targetW, targetH)

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
                ?: error("Unable to decode selected image")

            val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(output)
                drawCenterCropped(canvas, decoded, targetW, targetH)

                val clampedDim = dimAlpha.coerceIn(0f, 0.80f)
                if (clampedDim > 0.01f) {
                    val dimPaint = Paint().apply {
                        color = Color.argb((clampedDim * 255).toInt(), 0, 0, 0)
                    }
                    canvas.drawRect(0f, 0f, targetW.toFloat(), targetH.toFloat(), dimPaint)
                }

                applyBitmapToWallpaperManager(context, output, includeLockScreen)
            } finally {
                decoded.recycle()
                output.recycle()
            }
        }
    }

    private fun applyBitmapToWallpaperManager(
        context: Context,
        bitmap: Bitmap,
        includeLockScreen: Boolean
    ) {
        val wm = WallpaperManager.getInstance(context)
        val flags = if (includeLockScreen) {
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
        } else {
            WallpaperManager.FLAG_SYSTEM
        }
        wm.setBitmap(bitmap, null, true, flags)
    }

    private fun targetDimensions(context: Context): Pair<Int, Int> {
        val dm = context.resources.displayMetrics
        val w = dm.widthPixels.coerceIn(720, 1440)
        val h = dm.heightPixels.coerceIn(1280, 3200)
        return w to h
    }

    private fun computeInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var sample = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / sample) >= reqH && (halfW / sample) >= reqW) {
                sample *= 2
            }
        }
        return sample.coerceAtLeast(1)
    }

    private fun drawCenterCropped(canvas: Canvas, src: Bitmap, dstW: Int, dstH: Int) {
        val scale = max(dstW.toFloat() / src.width.toFloat(), dstH.toFloat() / src.height.toFloat())
        val scaledW = src.width * scale
        val scaledH = src.height * scale
        val left = ((dstW - scaledW) / 2f).toInt()
        val top = ((dstH - scaledH) / 2f).toInt()
        val dstRect = Rect(left, top, (left + scaledW).toInt(), (top + scaledH).toInt())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, null, dstRect, paint)
    }

    private fun renderThemeBitmap(preset: GlassThemePreset, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = width.toFloat()
        val h = height.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (preset) {
            GlassThemePreset.OBSIDIAN_MONO -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#232323"),
                        Color.parseColor("#171717"),
                        Color.parseColor("#0E0E0E"),
                        Color.parseColor("#070707")
                    ),
                    floatArrayOf(0f, 0.35f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }

            GlassThemePreset.SAKURA_INK -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#FAF1EE"),
                        Color.parseColor("#F6DDD6"),
                        Color.parseColor("#F2CFC6")
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)

                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    color = Color.parseColor("#361A15")
                }

                // Tall right botanical stem
                strokePaint.strokeWidth = w * 0.018f
                val stem1 = Path().apply {
                    moveTo(w * 0.72f, h)
                    cubicTo(w * 0.68f, h * 0.72f, w * 0.76f, h * 0.45f, w * 0.80f, h * 0.28f)
                }
                canvas.drawPath(stem1, strokePaint)

                // Second slender stem
                strokePaint.strokeWidth = w * 0.012f
                val stem2 = Path().apply {
                    moveTo(w * 0.61f, h)
                    cubicTo(w * 0.66f, h * 0.78f, w * 0.59f, h * 0.52f, w * 0.65f, h * 0.37f)
                }
                canvas.drawPath(stem2, strokePaint)

                // Upper bloom petals
                strokePaint.alpha = 217
                strokePaint.strokeWidth = (w * 0.003f).coerceAtLeast(3.2f)
                val b1x = w * 0.79f
                val b1y = h * 0.26f
                for (i in -3..3) {
                    val petal = Path().apply {
                        moveTo(b1x, b1y + h * 0.025f)
                        quadTo(b1x + i * w * 0.055f, b1y - h * 0.075f, b1x + i * w * 0.032f, b1y - h * 0.015f)
                    }
                    canvas.drawPath(petal, strokePaint)
                }

                // Lower bloom petals
                strokePaint.alpha = 209
                strokePaint.strokeWidth = (w * 0.0026f).coerceAtLeast(2.8f)
                val b2x = w * 0.64f
                val b2y = h * 0.36f
                for (i in -2..2) {
                    val petal = Path().apply {
                        moveTo(b2x, b2y + h * 0.02f)
                        quadTo(b2x + i * w * 0.048f, b2y - h * 0.055f, b2x + i * w * 0.026f, b2y - h * 0.01f)
                    }
                    canvas.drawPath(petal, strokePaint)
                }
            }

            GlassThemePreset.SUNSET_STREET -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#1F4E6C"),
                        Color.parseColor("#47859B"),
                        Color.parseColor("#D99573"),
                        Color.parseColor("#3A2D36"),
                        Color.parseColor("#12151C")
                    ),
                    floatArrayOf(0f, 0.36f, 0.62f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)

                // Sun glow
                val sunPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.64f, h * 0.68f, w * 0.55f,
                        intArrayOf(
                            Color.argb(166, 246, 194, 139),
                            Color.argb(64, 224, 122, 95),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(w * 0.64f, h * 0.68f, w * 0.55f, sunPaint)

                // Silhouetted skyline
                val silPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(219, 20, 24, 33)
                    style = Paint.Style.FILL
                }
                val leftBldg = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.42f)
                    lineTo(w * 0.24f, h * 0.48f)
                    lineTo(w * 0.24f, h * 0.62f)
                    lineTo(w * 0.42f, h * 0.66f)
                    lineTo(w * 0.42f, h * 0.78f)
                    lineTo(w * 0.52f, h * 0.80f)
                    lineTo(w * 0.52f, h)
                    close()
                }
                canvas.drawPath(leftBldg, silPaint)

                val rightBldg = Path().apply {
                    moveTo(w, h)
                    lineTo(w, h * 0.56f)
                    lineTo(w * 0.76f, h * 0.62f)
                    lineTo(w * 0.76f, h * 0.76f)
                    lineTo(w * 0.68f, h * 0.78f)
                    lineTo(w * 0.68f, h)
                    close()
                }
                canvas.drawPath(rightBldg, silPaint)

                val scrimPaint = Paint().apply {
                    shader = LinearGradient(
                        0f, 0f, w, 0f,
                        intArrayOf(
                            Color.argb(136, 11, 15, 23),
                            Color.argb(51, 11, 15, 23),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, scrimPaint)
            }

            GlassThemePreset.COBALT_WAVE -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#060B28"),
                        Color.parseColor("#0E1B5E"),
                        Color.parseColor("#070C2B")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)

                val wave1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.88f, h * 0.36f, w * 0.75f,
                        intArrayOf(
                            Color.argb(173, 79, 123, 255),
                            Color.argb(64, 40, 70, 196),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(w * 0.88f, h * 0.36f, w * 0.75f, wave1)

                val wave2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.15f, h * 0.78f, w * 0.65f,
                        intArrayOf(
                            Color.argb(115, 123, 157, 255),
                            Color.TRANSPARENT
                        ),
                        floatArrayOf(0f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(w * 0.15f, h * 0.78f, w * 0.65f, wave2)
            }

            GlassThemePreset.PAPER_MINIMAL -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(
                        Color.parseColor("#FAF9F7"),
                        Color.parseColor("#F0EFEC"),
                        Color.parseColor("#EAE9E6")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }

            GlassThemePreset.WALLPAPER_GLASS -> Unit
        }

        return bmp
    }
}
