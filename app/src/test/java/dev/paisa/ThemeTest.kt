package dev.paisa

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeTest {
    @Test fun accentChangesActionsAndCardsInLightAndAmoled() {
        for (dark in listOf(false,true)) {
            val palettes=staticAccents.map { paisaColors(dark,it) }
            assertEquals(staticAccents.size,palettes.map { it.primary }.distinct().size)
            assertEquals(staticAccents.size,palettes.map { it.primaryContainer }.distinct().size)
            for (colors in palettes) {
                if (dark) assertEquals(Color.Black,colors.background)
                for ((background,text) in listOf(colors.primary to colors.onPrimary,
                    colors.primaryContainer to colors.onPrimaryContainer)) {
                    val a=background.luminance()+0.05f
                    val b=text.luminance()+0.05f
                    assertTrue(maxOf(a,b)/minOf(a,b)>=4.5f)
                }
            }
            val wallpaper=darkColorScheme(primary=Color.Cyan,primaryContainer=Color.Blue)
            val dynamic=paisaColors(dark,"Dynamic",wallpaper)
            assertEquals(wallpaper.primary,dynamic.primary)
            assertEquals(wallpaper.primaryContainer,dynamic.primaryContainer)
            assertEquals(paisaColors(dark,"Pastel").primary,paisaColors(dark,"Dynamic").primary)
        }
    }

    @Test fun pastelCardsHaveReadableTextInBothThemes() {
        fun contrast(light: Color, dark: Color) = (light.luminance()+0.05f)/(dark.luminance()+0.05f)
        for (tone in Tone.entries) {
            assertTrue("Light $tone", contrast(tone.paper,tone.ink) >= 4.5f)
            assertTrue("Dark $tone", contrast(tone.glow,tone.night) >= 4.5f)
        }
    }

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
