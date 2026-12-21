package com.claude.webtoontranslator.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import androidx.test.ext.junit.runners.AndroidJUnit4

/**
 * End-to-end OCR fixtures rendered into in-memory bitmaps. These tests exercise
 * the real ML Kit recognizers without storing comic pages or OCR output on disk.
 */
@RunWith(AndroidJUnit4::class)
class MultilingualOcrFixtureTest {
    @Test
    fun recognizesSpanishLatinText() = assertRecognized(
        text = "¡HOLA, MUNDO! ¿CÓMO ESTÁS?",
        expected = listOf("HOLA", "MUNDO", "CÓMO", "ESTÁS")
    )

    @Test
    fun recognizesKoreanHangulText() = assertRecognized(
        text = "안녕하세요",
        expected = listOf("안녕하세요")
    )

    @Test
    fun recognizesJapaneseKanaText() = assertRecognized(
        text = "こんにちは",
        expected = listOf("こんにちは")
    )

    @Test
    fun recognizesChineseHanText() = assertRecognized(
        text = "你好世界",
        expected = listOf("你好", "世界")
    )

    private fun assertRecognized(text: String, expected: List<String>) = runBlocking {
        val bitmap = renderFixture(text)
        val manager = TextRecognitionManager()
        try {
            val recognized = manager.recognize(bitmap, performanceMode = "full")
                .joinToString(separator = "") { it.text }
                .replace(Regex("\\s+"), "")
                .uppercase(Locale.ROOT)

            expected.forEach { fragment ->
                val normalizedExpected = fragment.uppercase(Locale.ROOT)
                assertTrue(
                    "Expected OCR output '$recognized' to contain '$normalizedExpected' for fixture '$text'",
                    recognized.contains(normalizedExpected)
                )
            }
        } finally {
            manager.close()
            bitmap.recycle()
        }
    }

    private fun renderFixture(text: String): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            // A larger regular-weight glyph preserves thin CJK strokes and
            // reduces visual merging in the emulator's generated test page.
            textSize = 144f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val width = (paint.measureText(text) + 160f).toInt().coerceAtLeast(720)
        val bitmap = Bitmap.createBitmap(width, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.drawText(text, 80f, 280f, paint)
        return bitmap
    }
}
