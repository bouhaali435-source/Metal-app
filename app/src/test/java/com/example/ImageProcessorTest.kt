package com.example

import android.graphics.Bitmap
import com.example.camera.ImageCompressor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ImageProcessorTest {

    @Test
    fun `compressBitmapToJpeg85 downscales large images and emits valid JPEG`() {
        val largeBitmap = Bitmap.createBitmap(2560, 1920, Bitmap.Config.ARGB_8888)
        val jpegBytes = ImageCompressor.compressBitmapToJpeg85(largeBitmap, maxDimensionPx = 1280)

        assertTrue("Expected non-empty JPEG bytes", jpegBytes.isNotEmpty())
        assertEquals(0xFF, jpegBytes[0].toInt() and 0xFF)
        assertEquals(0xD8, jpegBytes[1].toInt() and 0xFF)

        val dimensions = ImageCompressor.decodeJpegDimensions(jpegBytes)
        assertNotNull(dimensions)
        assertEquals(1280, dimensions!!.first)
        assertEquals(960, dimensions.second)
        largeBitmap.recycle()
    }

    @Test
    fun `compressBitmapToJpeg85 preserves dimensions when already within limit`() {
        val smallBitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
        val jpegBytes = ImageCompressor.compressBitmapToJpeg85(smallBitmap, maxDimensionPx = 1280)
        val dimensions = ImageCompressor.decodeJpegDimensions(jpegBytes)

        assertNotNull(dimensions)
        assertEquals(640, dimensions!!.first)
        assertEquals(480, dimensions.second)
        smallBitmap.recycle()
    }
}
