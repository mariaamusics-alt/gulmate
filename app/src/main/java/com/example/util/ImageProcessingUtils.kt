package com.example.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class ProcessedSelfieResult(
    val jpegBytes: ByteArray,
    val bitmap: Bitmap
)

/**
 * Background-dispatched utility that converts a CameraX [ImageProxy] to compressed
 * JPEG bytes and a display [Bitmap] strictly on [Dispatchers.IO].
 *
 * Guarantees:
 * - Prevents Choreographer frame drops and UI freezes.
 * - Extracts ByteBuffer plane bytes safely before closing [ImageProxy].
 * - Corrects sensor rotation and mirrors front-facing camera frames for natural viewing.
 * - Compresses directly into JPEG byte array ready for Gemini 2.5 Flash and Firebase Storage.
 */
suspend fun imageProxyToJpegBytes(
    image: ImageProxy,
    mirrorFrontFacing: Boolean = true,
    quality: Int = 85
): ProcessedSelfieResult = withContext(Dispatchers.IO) {
    try {
        val rotation = image.imageInfo.rotationDegrees
        val plane = image.planes[0]
        val buffer = plane.buffer
        val rawBytes = ByteArray(buffer.remaining())
        buffer.get(rawBytes)
        // Close ImageProxy immediately to release camera buffer
        image.close()

        val originalBmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: throw IllegalStateException("Could not decode camera frame into Bitmap")

        val matrix = Matrix().apply {
            if (rotation != 0) {
                postRotate(rotation.toFloat())
            }
            if (mirrorFrontFacing) {
                postScale(-1f, 1f)
            }
        }

        val transformedBmp = if (!matrix.isIdentity) {
            Bitmap.createBitmap(
                originalBmp,
                0,
                0,
                originalBmp.width,
                originalBmp.height,
                matrix,
                true
            ).also {
                if (it != originalBmp) {
                    originalBmp.recycle()
                }
            }
        } else {
            originalBmp
        }

        val outputStream = ByteArrayOutputStream()
        transformedBmp.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        val jpegBytes = outputStream.toByteArray()

        ProcessedSelfieResult(
            jpegBytes = jpegBytes,
            bitmap = transformedBmp
        )
    } catch (e: Exception) {
        try {
            image.close()
        } catch (_: Exception) {}
        throw e
    }
}
