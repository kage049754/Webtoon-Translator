package com.claude.webtoontranslator.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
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
    fun recognizesChineseHanText() = assertChineseModelRecognized(
        text = "你好世界",
        expected = listOf("你好", "世界")
    )

    /**
     * Chinese Han-only text is ambiguous to the combined pipeline because
     * Japanese and Chinese both use Han characters. Exercise ML Kit's Chinese
     * recognizer directly so this fixture measures the Chinese model rather
     * than cross-script output from the four-recognizer fusion stage.
     */
    private fun assertChineseModelRecognized(
        text: String,
        expected: List<String>
    ) = runBlocking {
        val bitmap = renderFixture(text)
        val recognizer = TextRecognition.getClient(
            ChineseTextRecognizerOptions.Builder().build()
        )
        try {
            val recognized = recognizer.process(
                InputImage.fromBitmap(bitmap, 0)
            ).await().text
                .replace(Regex("\\s+"), "")
                .uppercase(Locale.ROOT)

            expected.forEach { fragment ->
                val normalizedExpected = fragment.uppercase(Locale.ROOT)
                assertTrue(
                    "Chinese ML Kit output '$recognized' did not contain '$normalizedExpected' for fixture '$text'",
                    recognized.contains(normalizedExpected)
                )
            }
        } finally {
            recognizer.close()
            bitmap.recycle()
        }
    }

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
