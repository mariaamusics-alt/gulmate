package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import coil.size.Size
import coil.transform.Transformation
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Software bitmap blur transformation for Coil 2.x that renders visibly blurred
 * restricted/locked photos consistently across all Android API levels (API 24+).
 */
class BlurBitmapTransformation(
    private val radius: Int = 22,
    private val sampling: Float = 0.2f
) : Transformation {

    override val cacheKey: String = "bandhan_blur_${radius}_$sampling"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val safeRadius = radius.coerceIn(1, 50)
        val safeSampling = sampling.coerceIn(0.08f, 1.0f)

        val sourceBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            input.config == Bitmap.Config.HARDWARE
        ) {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: input
        } else {
            input
        }

        val scaledWidth = max(1, (sourceBitmap.width * safeSampling).roundToInt())
        val scaledHeight = max(1, (sourceBitmap.height * safeSampling).roundToInt())

        val working = Bitmap.createBitmap(scaledWidth, scaledHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(working)
        canvas.scale(scaledWidth / sourceBitmap.width.toFloat(), scaledHeight / sourceBitmap.height.toFloat())
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(sourceBitmap, 0f, 0f, paint)

        val blurredSmall = fastBoxBlur(working, max(2, (safeRadius * safeSampling).roundToInt().coerceAtLeast(3)))
        if (sourceBitmap !== input && !sourceBitmap.isRecycled) {
            sourceBitmap.recycle()
        }
        return blurredSmall
    }

    private fun fastBoxBlur(bitmap: Bitmap, radius: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 1 || h <= 1 || radius < 1) return bitmap

        val pixels = IntArray(w * h)
        val temp = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        repeat(2) {
            boxBlurHorizontal(pixels, temp, w, h, radius)
            boxBlurVertical(temp, pixels, w, h, radius)
        }

        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        return bitmap
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (y in 0 until h) {
            val rowOffset = y * w
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0

            for (i in -radius..radius) {
                val px = src[rowOffset + i.coerceIn(0, w - 1)]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }

            for (x in 0 until w) {
                val a = (aSum / window).coerceIn(0, 255)
                val r = (rSum / window).coerceIn(0, 255)
                val g = (gSum / window).coerceIn(0, 255)
                val b = (bSum / window).coerceIn(0, 255)
                dst[rowOffset + x] = (a shl 24) or (r shl 16) or (g shl 8) or b

                val removeIdx = max(0, x - radius)
                val addIdx = min(w - 1, x + radius + 1)
                val pxRemove = src[rowOffset + removeIdx]
                val pxAdd = src[rowOffset + addIdx]

                aSum += ((pxAdd ushr 24) and 0xFF) - ((pxRemove ushr 24) and 0xFF)
                rSum += ((pxAdd ushr 16) and 0xFF) - ((pxRemove ushr 16) and 0xFF)
                gSum += ((pxAdd ushr 8) and 0xFF) - ((pxRemove ushr 8) and 0xFF)
                bSum += (pxAdd and 0xFF) - (pxRemove and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, radius: Int) {
        val window = radius * 2 + 1
        for (x in 0 until w) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0

            for (i in -radius..radius) {
                val px = src[i.coerceIn(0, h - 1) * w + x]
                aSum += (px ushr 24) and 0xFF
                rSum += (px ushr 16) and 0xFF
                gSum += (px ushr 8) and 0xFF
                bSum += px and 0xFF
            }

            for (y in 0 until h) {
                val a = (aSum / window).coerceIn(0, 255)
                val r = (rSum / window).coerceIn(0, 255)
                val g = (gSum / window).coerceIn(0, 255)
                val b = (bSum / window).coerceIn(0, 255)
                dst[y * w + x] = (a shl 24) or (r shl 16) or (g shl 8) or b

                val removeIdx = max(0, y - radius) * w + x
                val addIdx = min(h - 1, y + radius + 1) * w + x
                val pxRemove = src[removeIdx]
                val pxAdd = src[addIdx]

                aSum += ((pxAdd ushr 24) and 0xFF) - ((pxRemove ushr 24) and 0xFF)
                rSum += ((pxAdd ushr 16) and 0xFF) - ((pxRemove ushr 16) and 0xFF)
                gSum += ((pxAdd ushr 8) and 0xFF) - ((pxRemove ushr 8) and 0xFF)
                bSum += (pxAdd and 0xFF) - (pxRemove and 0xFF)
            }
        }
    }
}
