package com.claude.webtoontranslator.ui.theme

import android.content.res.ColorStateList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IrisoraNativeThemeColorInstrumentationTest {
    @Test
    fun nativeFrameworkControlColorsUseNeutralGrayscale() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            android.R.attr.colorAccent,
            android.R.attr.colorError,
            android.R.attr.colorControlActivated,
            android.R.attr.colorControlNormal,
            android.R.attr.colorControlHighlight
        ).forEach { attribute ->
            val attributes = context.obtainStyledAttributes(intArrayOf(attribute))
            try {
                val colors: ColorStateList? = attributes.getColorStateList(0)
                assertNotNull("Theme must resolve native color attribute $attribute", colors)
                val color = colors!!.defaultColor
                val red = android.graphics.Color.red(color)
                val green = android.graphics.Color.green(color)
                val blue = android.graphics.Color.blue(color)
                assertEquals("Attribute $attribute red/green channels", red, green)
                assertEquals("Attribute $attribute green/blue channels", green, blue)
            } finally {
                attributes.recycle()
            }
        }
    }
}
