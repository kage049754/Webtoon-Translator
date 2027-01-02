package com.claude.webtoontranslator.ui.theme

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.claude.webtoontranslator.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class IrisoraNativeThemeColorInstrumentationTest {
    @Test
    fun nativeFrameworkControlColorsUseNeutralGrayscale() {
        // Read the actual Activity theme. InstrumentationRegistry.targetContext is
        // the application context and can expose the platform's dynamic accent
        // rather than the Activity's Theme.Irisora override.
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                listOf(
                    "colorAccent" to android.R.attr.colorAccent,
                    "colorError" to android.R.attr.colorError,
                    "colorControlActivated" to android.R.attr.colorControlActivated,
                    "colorControlNormal" to android.R.attr.colorControlNormal,
                    "colorControlHighlight" to android.R.attr.colorControlHighlight
                ).forEach { (name, attribute) ->
                    val attributes = activity.obtainStyledAttributes(intArrayOf(attribute))
                    try {
                        val colors = attributes.getColorStateList(0)
                        assertNotNull("Theme must resolve native $name", colors)
                        val color = colors!!.defaultColor
                        val red = android.graphics.Color.red(color)
                        val green = android.graphics.Color.green(color)
                        val blue = android.graphics.Color.blue(color)
                        assertEquals("$name red/green channels", red, green)
                        assertEquals("$name green/blue channels", green, blue)
                    } finally {
                        attributes.recycle()
                    }
                }
            }
        }
    }
}
