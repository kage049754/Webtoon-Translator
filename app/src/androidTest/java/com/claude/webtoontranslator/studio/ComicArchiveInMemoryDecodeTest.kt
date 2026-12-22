package com.claude.webtoontranslator.studio

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ComicArchiveInMemoryDecodeTest {
    @Test
    fun orientationAllocationOutOfMemoryRecyclesTheSourceBitmap() {
        val source = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            createBitmapWithSourceCleanupOnOutOfMemory(source) {
                throw OutOfMemoryError("simulated orientation allocation failure")
            }
            throw AssertionError("Expected simulated allocation failure")
        } catch (_: OutOfMemoryError) {
            assertEquals(true, source.isRecycled)
        }
    }
    @Test
    fun decodesArchivePageBytesToABoundedBitmapInMemory() {
        val source = Bitmap.createBitmap(96, 48, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.MAGENTA)
        }
        val encoded = ByteArrayOutputStream().use { output ->
            source.compress(Bitmap.CompressFormat.PNG, 100, output)
            output.toByteArray()
        }
        source.recycle()

        val decoded = ImageSessionImporter.decodeEncodedBytes(encoded)
        try {
            assertFalse(decoded.isRecycled)
            assertEquals(96, decoded.width)
            assertEquals(48, decoded.height)
            assertEquals(Color.MAGENTA, decoded.getPixel(10, 10))
        } finally {
            decoded.recycle()
            encoded.fill(0)
        }
    }
}
