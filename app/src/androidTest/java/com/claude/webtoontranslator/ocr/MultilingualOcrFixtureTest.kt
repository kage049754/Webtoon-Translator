package com.claude.webtoontranslator.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.util.Log
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun identifiesSpanishFromIndependentDialogueRegions() = assertLanguageIdentified(
        listOf("Hola.", "¿Qué haces?", "Tenemos que salir ahora.", "No hay tiempo."),
        expected = "es"
    )

    @Test
    fun identifiesFilipinoFromIndependentDialogueRegions() = assertLanguageIdentified(
        listOf("Kumusta.", "Nasaan ka?", "Kailangan nating umalis ngayon.", "Wala nang oras."),
        expected = "tl"
    )

    @Test
    fun identifiesIndonesianFromIndependentDialogueRegions() = assertLanguageIdentified(
        listOf("Halo.", "Apa yang kamu lakukan?", "Kita harus pergi sekarang.", "Tidak ada waktu lagi."),
        expected = "id"
    )

    @Test
    fun identifiesFrenchFromIndependentDialogueRegions() = assertLanguageIdentified(
        listOf("Bonjour.", "Où vas-tu?", "Nous devons partir maintenant.", "Il ne reste plus de temps."),
        expected = "fr"
    )

    @Test
    fun refusesPageHintWhenSeparateLatinRegionsContainDifferentLanguages() = assertNoPageLanguageHint(
        listOf(
            "Hola, ¿cómo estás?",
            "Tenemos que salir ahora.",
            "Bonjour, comment ça va?",
            "Nous devons partir maintenant."
        )
    )

    @Test
    fun refusesPageHintWhenJapaneseAndSpanishRegionsAreMixed() = assertNoPageLanguageHint(
        listOf(
            "こんにちは",
            "ありがとう",
            "Hola, ¿cómo estás?",
            "Tenemos que salir ahora."
        )
    )

    @Test
    fun keepsHanOnlyPageLanguageAmbiguous() = assertNoPageLanguageHint(
        listOf("这是一个测试", "今天天气很好", "漢字文章")
    )

    @Test
    fun identifiesJapaneseFromIndependentKanaRegions() = assertLanguageIdentified(
        listOf("こんにちは", "ありがとう", "今日はいい天気ですね。"),
        expected = "ja"
    )

    @Test
    fun recognizesHindiDevanagariText() = assertRecognized(
        text = "नमस्ते दुनिया",
        expected = listOf("नमस्ते", "दुनिया")
    )

    @Test
    fun identifiesHindiFromIndependentDialogueRegions() = assertLanguageIdentified(
        listOf("नमस्ते।", "आप कैसे हैं?", "मुझे हिंदी में बात करनी है।"),
        expected = "hi"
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

    @Test
    fun recognizesTextNearBothEndsOfTallWebtoonPage() = runBlocking {
        val bitmap = Bitmap.createBitmap(1080, 4_000, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 88f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        canvas.drawText("TOP PANEL DIALOGUE", 72f, 650f, paint)
        canvas.drawText("BOTTOM PANEL DIALOGUE", 72f, 3_450f, paint)

        val manager = TextRecognitionManager()
        try {
            val blocks = manager.recognize(bitmap, performanceMode = "fast")
            val normalized = blocks.map { it.text.uppercase(Locale.ROOT) }
            assertTrue("Top panel text missing: $normalized", normalized.any { "TOP" in it && "PANEL" in it })
            assertTrue("Bottom panel text missing: $normalized", normalized.any { "BOTTOM" in it && "PANEL" in it })
            val bottom = blocks.first { "BOTTOM" in it.text.uppercase(Locale.ROOT) }
            assertTrue("Bottom panel coordinates were not restored: ${bottom.boundingBox}", bottom.boundingBox.top > 3_000)
        } finally {
            manager.close()
            bitmap.recycle()
        }
    }

    /**
     * Records comparable Fast/Full OCR latency using synthetic in-memory fixtures.
     * Logs contain only fixture labels, dimensions, and timings—never recognized text.
     * No latency threshold is asserted because emulator speed varies by runner.
     */
    @Test
    fun recordsPrivacySafeLatencyForFastAndFullOcrAcrossSyntheticScripts() = runBlocking {
        val fixtures = listOf(
            "latin" to "HELLO WORLD",
            "korean" to "안녕하세요",
            "japanese" to "こんにちは",
            "chinese" to "你好世界",
            "devanagari" to "नमस्ते दुनिया"
        )

        fixtures.forEach { (fixtureName, text) ->
            val bitmap = renderFixture(text)
            val manager = TextRecognitionManager()
            try {
                fun scan(mode: String): Long {
                    val startedAt = SystemClock.elapsedRealtime()
                    val blocks = runBlocking { manager.recognize(bitmap, performanceMode = mode) }
                    val elapsedMs = SystemClock.elapsedRealtime() - startedAt
                    assertTrue("OCR returned no regions for fixture=" + fixtureName + " mode=" + mode, blocks.isNotEmpty())
                    return elapsedMs
                }

                val fastInitialMs = scan("fast")
                val fastWarmMs = scan("fast")
                val fullMs = scan("full")
                Log.i(
                    "IrisoraOcrBenchmark",
                    "fixture=" + fixtureName + " width=" + bitmap.width + " height=" + bitmap.height +
                        " fast_initial_ms=" + fastInitialMs + " fast_warm_ms=" + fastWarmMs + " full_ms=" + fullMs
                )
            } finally {
                manager.close()
                bitmap.recycle()
            }
        }
    }
    /** Uses independent OCR regions and both managers to validate page-level language consensus. */
    private fun assertLanguageIdentified(texts: List<String>, expected: String) = runBlocking {
        val offline = TranslationManager()
        val online = OnlineTranslationManager()
        try {
            val offlineLanguage = offline.detectSourceLanguage(texts)
            val onlineLanguage = online.detectSourceLanguage(texts)
            val diagnostics = if (offlineLanguage != expected || onlineLanguage != expected) {
                " Per-region language-ID diagnostics (letter counts and top candidates only; no text): " +
                    describeRegionCandidates(texts)
            } else {
                ""
            }
            assertEquals("Unexpected offline page language for $texts.$diagnostics", expected, offlineLanguage)
            assertEquals("Unexpected online page language for $texts.$diagnostics", expected, onlineLanguage)
        } finally {
            offline.close()
            online.close()
        }
    }

    /** Returns confidence metadata only; never includes OCR/sample text in test output. */
    private suspend fun describeRegionCandidates(texts: List<String>): String {
        val identifier = LanguageIdentification.getClient()
        return try {
            val diagnostics = mutableListOf<String>()
            for (region in texts) {
                val identified = identifier.identifyPossibleLanguages(region).await()
                val candidates = identified
                    .sortedByDescending { it.confidence }
                    .take(4)
                    .joinToString(separator = ",") { candidate ->
                        "${candidate.languageTag}=${"%.2f".format(Locale.ROOT, candidate.confidence)}"
                    }
                diagnostics += "letters=${region.count(Char::isLetter)}[$candidates]"
            }
            diagnostics.joinToString(separator = "; ")
        } finally {
            identifier.close()
        }
    }

    private fun assertNoPageLanguageHint(texts: List<String>) = runBlocking {
        val offline = TranslationManager()
        val online = OnlineTranslationManager()
        try {
            assertNull("Offline manager returned a mixed-page hint for $texts", offline.detectSourceLanguage(texts))
            assertNull("Online manager returned a mixed-page hint for $texts", online.detectSourceLanguage(texts))
        } finally {
            offline.close()
            online.close()
        }
    }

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
                .joinToString(separator = "")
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
            // Larger regular-weight glyphs preserve thin CJK strokes.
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
