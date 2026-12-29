package com.claude.webtoontranslator.util

import org.junit.Assert.assertEquals
import org.junit.Test

class HtmlEntityDecoderTest {
    @Test fun decodesNamedAndNumericEntities() {
        assertEquals("A & B \"hi\" 🙂", HtmlEntityDecoder.decode("A &amp; B &quot;hi&quot; &#x1F642;"))
        assertEquals("it's <fine>", HtmlEntityDecoder.decode("it&#39;s &lt;fine&gt;"))
    }

    @Test fun preservesUnknownInvalidAndNestedEntities() {
        assertEquals("&unknown; &#xD800; &lt;", HtmlEntityDecoder.decode("&unknown; &#xD800; &amp;lt;"))
    }
}
