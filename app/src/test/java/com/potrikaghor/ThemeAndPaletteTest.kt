package com.potrikaghor

import android.content.SharedPreferences
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.potrikaghor.data.AppStateRepository
import com.potrikaghor.ui.theme.AccentPalettes
import com.potrikaghor.ui.theme.AmoledBackground
import com.potrikaghor.ui.theme.BrandCoral
import com.potrikaghor.ui.theme.CUSTOM_ACCENT_INDEX
import com.potrikaghor.ui.theme.InkColor
import com.potrikaghor.ui.theme.MONO_ACCENT_INDEX
import com.potrikaghor.ui.theme.SepiaBackground
import com.potrikaghor.ui.theme.SepiaSurface
import com.potrikaghor.ui.theme.SepiaText
import com.potrikaghor.ui.theme.parseHexColorOrNull
import com.potrikaghor.ui.theme.provideLiquidGlassStyle
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentHashMap

class ThemeAndPaletteTest {

    @Test
    fun accentPalettesHaveSixCuratedPresetsPlusMonoAndCustomSlot() {
        assertEquals(7, AccentPalettes.size)
        assertEquals(6, MONO_ACCENT_INDEX)
        assertEquals(7, CUSTOM_ACCENT_INDEX)

        for (idx in 0 until MONO_ACCENT_INDEX) {
            assertFalse("Preset $idx should not be mono", AccentPalettes[idx].isMono)
        }
        assertEquals("স্যামন", AccentPalettes[4].nameBn)
        assertTrue(AccentPalettes[MONO_ACCENT_INDEX].isMono)
        assertEquals("মনো", AccentPalettes[MONO_ACCENT_INDEX].nameBn)
    }

    @Test
    fun parseHexColorOrNullValidatesAndNormalizesSixDigitHex() {
        assertEquals(0xFFFF6E6E.toInt(), parseHexColorOrNull("#FF6E6E"))
        assertEquals(0xFFFF6E6E.toInt(), parseHexColorOrNull("ff6e6e"))
        assertEquals(0xFF141819.toInt(), parseHexColorOrNull("  #141819  "))
        assertEquals(0xFFFFFFFF.toInt(), parseHexColorOrNull("#FFFFFF"))
        assertEquals(0xFF000000.toInt(), parseHexColorOrNull("000000"))

        assertNull(parseHexColorOrNull(""))
        assertNull(parseHexColorOrNull("#FFF"))
        assertNull(parseHexColorOrNull("12345"))
        assertNull(parseHexColorOrNull("#12345G"))
        assertNull(parseHexColorOrNull("#FF112233"))
    }

    @Test
    fun monoLiquidGlassTokensDeliverHighContrastAndZeroCoralAcrossModes() {
        val amoledStyle = provideLiquidGlassStyle(
            colorScheme = darkColorScheme(
                primary = Color(0xFFF3F5F7),
                background = AmoledBackground,
                surface = Color(0xFF0E1013),
                surfaceVariant = Color(0xFF16191D),
                outline = Color(0xFF262B31),
                tertiary = Color(0xFFC5CCD4)
            ),
            themeStyle = "amoled",
            accentColor = Color(0xFFF3F5F7),
            isMono = true
        )
        assertTrue(amoledStyle.isDark)
        assertTrue(amoledStyle.activePillContent.luminance() > 0.9f)
        assertNotEquals(BrandCoral.copy(alpha = amoledStyle.ambientGlowSecondary.alpha), amoledStyle.ambientGlowSecondary)

        val darkStyle = provideLiquidGlassStyle(
            colorScheme = darkColorScheme(
                primary = Color(0xFFEEF1F4),
                background = Color(0xFF0E1013),
                surface = Color(0xFF16191D),
                surfaceVariant = Color(0xFF1E2228),
                outline = Color(0xFF2C3138),
                tertiary = Color(0xFFC2C9D1)
            ),
            themeStyle = "dark",
            accentColor = Color(0xFFEEF1F4),
            isMono = true
        )
        assertTrue(darkStyle.isDark)
        assertTrue(darkStyle.activePillContent.luminance() > 0.9f)

        val normalStyle = provideLiquidGlassStyle(
            colorScheme = lightColorScheme(
                primary = InkColor,
                background = Color(0xFFFBF4E8),
                surface = Color(0xFFFFFCF6),
                surfaceVariant = Color(0xFFF0E6D3),
                outline = Color(0xFFEADFCB),
                tertiary = Color(0xFF525962)
            ),
            themeStyle = "normal",
            accentColor = InkColor,
            isMono = true
        )
        assertFalse(normalStyle.isDark)
        assertEquals(InkColor, normalStyle.activePillContent)
        assertTrue(normalStyle.activePillContainer.alpha > 0.10f)
        assertNotEquals(BrandCoral.copy(alpha = normalStyle.ambientGlowSecondary.alpha), normalStyle.ambientGlowSecondary)

        val sepiaStyle = provideLiquidGlassStyle(
            colorScheme = lightColorScheme(
                primary = SepiaText,
                background = SepiaBackground,
                surface = SepiaSurface,
                surfaceVariant = Color(0xFFE8DAC0),
                outline = Color(0xFFC2B18E),
                tertiary = Color(0xFF6B5B43)
            ),
            themeStyle = "sepia",
            accentColor = SepiaText,
            isMono = true
        )
        assertFalse(sepiaStyle.isDark)
        assertEquals(SepiaText, sepiaStyle.activePillContent)
    }

    @Test
    fun lightModePaleAccentGuardsPillContrast() {
        val style = provideLiquidGlassStyle(
            colorScheme = lightColorScheme(
                primary = Color(0xFFE0E030),
                background = Color(0xFFFBF4E8),
                surface = Color(0xFFFFFCF6),
                surfaceVariant = Color(0xFFF0E6D3),
                outline = Color(0xFFEADFCB),
                tertiary = BrandCoral
            ),
            themeStyle = "normal",
            accentColor = Color(0xFFFFF59D)
        )
        assertTrue(
            "Pale accent activePillContent must be darkened for light-surface contrast",
            style.activePillContent.luminance() < 0.25f
        )
    }

    @Test
    fun appStateRepositoryDynamicColorPersistenceAndResetOnManualAccent() {
        val prefs = InMemorySharedPreferences()
        val repo = AppStateRepository(prefs, Dispatchers.Unconfined)

        assertFalse(repo.state.value.dynamicColor)
        assertEquals(4, repo.state.value.accent)

        repo.setDynamicColor(true)
        assertTrue(repo.state.value.dynamicColor)

        val reloaded = AppStateRepository(prefs, Dispatchers.Unconfined)
        assertTrue(reloaded.state.value.dynamicColor)

        reloaded.setAccent(MONO_ACCENT_INDEX)
        assertEquals(MONO_ACCENT_INDEX, reloaded.state.value.accent)
        assertFalse(reloaded.state.value.dynamicColor)

        reloaded.setDynamicColor(true)
        assertTrue(reloaded.state.value.dynamicColor)

        reloaded.setCustomAccent(0xFF1E88E5.toInt())
        assertEquals(CUSTOM_ACCENT_INDEX, reloaded.state.value.accent)
        assertEquals(0xFF1E88E5.toInt(), reloaded.state.value.customAccentArgb)
        assertFalse(reloaded.state.value.dynamicColor)

        reloaded.setDynamicColor(true)
        val backup = reloaded.exportBackupJson()
        val restoredRepo = AppStateRepository(InMemorySharedPreferences(), Dispatchers.Unconfined)
        val err = restoredRepo.importBackupJson(backup)
        assertNull(err)
        assertTrue(restoredRepo.state.value.dynamicColor)
        assertEquals(CUSTOM_ACCENT_INDEX, restoredRepo.state.value.accent)
        assertEquals(0xFF1E88E5.toInt(), restoredRepo.state.value.customAccentArgb)
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = ConcurrentHashMap<String, Any>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            if (key != null) (data[key] as? String) ?: defValue else defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            if (key != null) (data[key] as? MutableSet<String>) ?: defValues else defValues

        override fun getInt(key: String?, defValue: Int): Int =
            if (key != null) (data[key] as? Int) ?: defValue else defValue

        override fun getLong(key: String?, defValue: Long): Long =
            if (key != null) (data[key] as? Long) ?: defValue else defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            if (key != null) (data[key] as? Float) ?: defValue else defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            if (key != null) (data[key] as? Boolean) ?: defValue else defValue

        override fun contains(key: String?): Boolean = key != null && data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private val staged = HashMap<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = values?.toMutableSet()
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = value
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) staged[key] = null
            }

            override fun clear(): SharedPreferences.Editor = apply {
                clearAll = true
            }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in staged) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }
}
