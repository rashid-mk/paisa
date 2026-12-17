package dev.paisa

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeTest {
    @Test fun blackCanvasRetainsAccentAndDistinctControls() {
        val base = darkColorScheme(primary = Color.Cyan, background = Color.DarkGray)
        val colors = base.amoled()
        assertEquals(Color.Black, colors.background)
        assertEquals(Color.Black, colors.surfaceDim)
        assertEquals(base.primary, colors.primary)
        assertEquals(base.onSurface, colors.onSurface)
        assertNotEquals(colors.background, colors.surface)
        assertNotEquals(colors.surface, colors.surfaceVariant)
    }
}
