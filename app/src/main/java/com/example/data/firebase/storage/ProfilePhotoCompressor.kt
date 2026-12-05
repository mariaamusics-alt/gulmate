package com.example.data.firebase.storage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Safe client-side image processing utility.
 * Optimizes profile photos for network transfer while preserving:
 * - Natural facial features and proportions (no stretching)
 * - Exact aspect ratio
 * - Correct upright orientation via EXIF metadata
 * - Sharp visual quality (JPEG 85% quality)
 * - Memory leak prevention through deterministic recycling
 */
object ProfilePhotoCompressor {

    const val MAX_DIMENSION_PX = 1920
    const val COMPRESSION_QUALITY = 85

    /**
     * Compresses and resizes image bytes safely without OutOfMemory errors.
     * Automatically corrects EXIF orientation so portrait camera shots stay upright.
     * Returns JPEG compressed bytes.
     */
    fun compressImage(imageBytes: ByteArray, maxDimension: Int = MAX_DIMENSION_PX): ByteArray {
        if (imageBytes.isEmpty()) return imageBytes

        var decodedBitmap: Bitmap? = null
        var orientedBitmap: Bitmap? = null
        var finalBitmap: Bitmap? = null

        return try {
            // 1. Read dimensions without allocating pixel memory
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, boundsOptions)

            val origWidth = boundsOptions.outWidth
            val origHeight = boundsOptions.outHeight

            if (origWidth <= 0 || origHeight <= 0) {
                return imageBytes
            }

            // 2. Read EXIF orientation to keep portrait photos upright
            val orientation = readExifOrientation(imageBytes)

            // If already within dimensions, orientation normal, and under 400 KB JPEG, skip re-compression to prevent degradation
            val maxOriginal = max(origWidth, origHeight)
            if (maxOriginal <= maxDimension && orientation == ExifInterface.ORIENTATION_NORMAL && imageBytes.size <= 400 * 1024) {
                val isJpeg = imageBytes.size >= 3 &&
                    imageBytes[0] == 0xFF.toByte() &&
                    imageBytes[1] == 0xD8.toByte() &&
                    imageBytes[2] == 0xFF.toByte()
                if (isJpeg) {
                    return imageBytes
                }
            }

            // 3. Compute safe inSampleSize (power of 2)
            var inSampleSize = 1
            if (maxOriginal > maxDimension) {
                while ((maxOriginal / (inSampleSize * 2)) >= maxDimension) {
                    inSampleSize *= 2
                }
            }

            // 4. Decode scaled bitmap
            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            decodedBitmap = try {
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOptions)
            } catch (_: OutOfMemoryError) {
                decodeOptions.inSampleSize = inSampleSize * 2
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOptions)
            } ?: return imageBytes

            // 5. Apply EXIF transformation (rotation/flipping)
            orientedBitmap = applyExifOrientation(decodedBitmap, orientation)
            if (orientedBitmap != decodedBitmap) {
                decodedBitmap.recycle()
                decodedBitmap = null
            }

            // 6. Scale precisely to max dimension if still larger, maintaining exact aspect ratio
            val currentMax = max(orientedBitmap.width, orientedBitmap.height)
            finalBitmap = if (currentMax > maxDimension) {
                val ratio = maxDimension.toFloat() / currentMax.toFloat()
                val targetWidth = max(1, (orientedBitmap.width * ratio).toInt())
                val targetHeight = max(1, (orientedBitmap.height * ratio).toInt())
                val scaled = Bitmap.createScaledBitmap(orientedBitmap, targetWidth, targetHeight, true)
                if (scaled != orientedBitmap) {
                    orientedBitmap.recycle()
                    orientedBitmap = null
                }
                scaled
            } else {
                orientedBitmap
            }

            // 7. Compress to clean JPEG
            val outputStream = ByteArrayOutputStream()
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESSION_QUALITY, outputStream)
            outputStream.toByteArray()
        } catch (_: Throwable) {
            imageBytes
        } finally {
            try {
                decodedBitmap?.let { if (!it.isRecycled) it.recycle() }
                orientedBitmap?.let { if (!it.isRecycled && it != finalBitmap) it.recycle() }
                finalBitmap?.let { if (!it.isRecycled) it.recycle() }
            } catch (_: Throwable) {}
        }
    }

    /**
     * Reads EXIF orientation from image byte array safely.
     */
    fun readExifOrientation(bytes: ByteArray): Int {
        return try {
            val exif = ExifInterface(ByteArrayInputStream(bytes))
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: Throwable) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    /**
     * Applies orientation matrix transformations based on EXIF tag.
     */
    fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) {
            return bitmap
        }

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }

        return try {
            val transformed = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            transformed
        } catch (_: Throwable) {
            bitmap
        }
    }

    /**
     * Copies and compresses a picked photo URI (e.g., temporary `content://` from Photo Picker)
     * into app-private persistent storage (`filesDir/profile_photos/`) so it never expires
     * when the app goes into the background or restarts prior to or alongside Firebase upload.
     */
    fun persistPickedPhotoUri(
        context: android.content.Context,
        uri: android.net.Uri,
        slotHint: Int = 0
    ): String {
        val rawStr = uri.toString().trim()
        if (rawStr.isBlank() || rawStr.startsWith("http://") || rawStr.startsWith("https://")) {
            return rawStr
        }
        try {
            if (uri.scheme == "content") {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
            val rawBytes = when (uri.scheme) {
                "file" -> {
                    val path = uri.path
                    if (path != null && java.io.File(path).exists()) java.io.File(path).readBytes() else null
                }
                else -> context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
            if (rawBytes != null && rawBytes.isNotEmpty()) {
                val compressed = compressImage(rawBytes)
                val dir = java.io.File(context.filesDir, "profile_photos")
                if (!dir.exists()) {
                    dir.mkdirs()
                }
                val file = java.io.File(dir, "slot_${slotHint}_${System.currentTimeMillis()}_${ kotlin.math.abs(rawStr.hashCode()) }.jpg")
                file.writeBytes(compressed)
                return android.net.Uri.fromFile(file).toString()
            }
        } catch (_: Throwable) {
            // Fall back to original URI string (e.g., in unit tests with synthetic URIs)
        }
        return rawStr
    }
}

