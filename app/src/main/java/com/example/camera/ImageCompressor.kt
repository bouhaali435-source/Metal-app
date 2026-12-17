package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageCompressor {
    const val JPEG_QUALITY = 85
    const val DEFAULT_MAX_DIMENSION_PX = 1280

    fun compressBitmapToJpeg85(
        bitmap: Bitmap,
        maxDimensionPx: Int = DEFAULT_MAX_DIMENSION_PX
    ): ByteArray {
        val scaled = scaleDownIfNeeded(bitmap, maxDimensionPx)
        return try {
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
        } finally {
            if (scaled !== bitmap) {
                scaled.recycle()
            }
        }
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val longestSide = max(width, height)
        if (longestSide <= maxDimensionPx || maxDimensionPx <= 0) {
            return bitmap
        }
        val ratio = maxDimensionPx.toFloat() / longestSide.toFloat()
        val newWidth = max(1, (width * ratio).roundToInt())
        val newHeight = max(1, (height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    fun imageProxyToJpeg85(imageProxy: ImageProxy): ByteArray? {
        return try {
            val rawBitmap = imageProxy.toBitmap()
            val rotation = imageProxy.imageInfo.rotationDegrees
            val rotatedBitmap = if (rotation != 0) {
                val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
                Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    matrix,
                    true
                ).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            } else {
                rawBitmap
            }

            try {
                compressBitmapToJpeg85(rotatedBitmap)
            } finally {
                rotatedBitmap.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeJpegDimensions(jpegBytes: ByteArray): Pair<Int, Int>? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, opts)
        return if (opts.outWidth > 0 && opts.outHeight > 0) {
            opts.outWidth to opts.outHeight
        } else {
            null
        }
    }
}
