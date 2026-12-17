package ru.uust.vr11.schedule

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.uust.vr11.schedule.data.SettingsStore
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings

/**
 * Хранение оформления в DataStore.
 *
 * Проверяется главное требование: настройки переживают перезапуск, лежат в том
 * же хранилище, что группа и виджет, и не мешают уже сохранённым данным.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ThemeStoreTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `fresh install gets Liquid Glass without any saved record`() = runBlocking {
        val store = SettingsStore(context)

        val theme = store.themeSettingsOnce()

        assertEquals(AppThemeMode.LIQUID_GLASS, theme.mode)
        assertEquals(GlassPresets.Crystal, theme.glass)
    }

    @Test
    fun `theme survives a new store instance`() = runBlocking {
        val custom = ThemeSettings(
            mode = AppThemeMode.LIQUID_GLASS,
            glass = GlassPresets.Prism.copy(transparency = 37, cardCorner = 31),
        )

        SettingsStore(context).saveThemeSettings(custom)
        // Новый экземпляр — как после перезапуска приложения.
        val restored = SettingsStore(context).themeSettingsOnce()

        assertEquals(AppThemeMode.LIQUID_GLASS, restored.mode)
        assertEquals(37, restored.glass.transparency)
        assertEquals(31, restored.glass.cardCorner)
        assertEquals(GlassMaterial.PRISM, restored.glass.material)
    }

    @Test
    fun `custom profile survives a restart`() = runBlocking {
        val store = SettingsStore(context)
        val withProfile = store.themeSettingsOnce()
            .withNewProfile("custom-restart", "Мой профиль")
            .applyingProfile("custom-restart")

        store.saveThemeSettings(withProfile)
        val restored = SettingsStore(context).themeSettingsOnce()

        val profile = restored.profileById("custom-restart")
        assertEquals("Мой профиль", profile?.name)
        assertFalse(profile!!.builtIn)
        assertEquals("custom-restart", restored.activeProfileId)
    }

    @Test
    fun `partial update keeps the rest of the theme`() = runBlocking {
        val store = SettingsStore(context)
        store.saveThemeSettings(
            ThemeSettings(
                mode = AppThemeMode.LIQUID_GLASS,
                glass = GlassSettings(material = GlassMaterial.FROSTED, transparency = 12),
            ),
        )

        store.setThemeMode(AppThemeMode.MATERIAL3)
        val restored = SettingsStore(context).themeSettingsOnce()

        assertEquals(AppThemeMode.MATERIAL3, restored.mode)
        // Параметры стекла не потеряны: вернув стекло, пользователь увидит их.
        assertEquals(12, restored.glass.transparency)
        assertEquals(GlassMaterial.FROSTED, restored.glass.material)
    }

    @Test
    fun `widget settings are not affected by the theme record`() = runBlocking {
        val store = SettingsStore(context)
        val before = store.widgetSettingsOnce()

        store.saveThemeSettings(ThemeSettings(mode = AppThemeMode.LIQUID_GLASS))

        // Оформление виджета живёт отдельным ключом и не перезаписывается.
        assertEquals(before, SettingsStore(context).widgetSettingsOnce())
    }

    @Test
    fun `saving the default retains Liquid Glass`() = runBlocking {
        val store = SettingsStore(context)
        store.saveThemeSettings(ThemeSettings.Default)

        val restored = store.themeSettingsOnce()

        // Запись всегда валидна после сохранения: разбор идёт через ThemeJson.
        assertTrue(restored.profiles.size >= 4)
        assertEquals(AppThemeMode.LIQUID_GLASS, restored.mode)
    }

    @Test
    fun customProfileRestoreAndRemovalSurviveRoundTrip() = runBlocking {
        val store = SettingsStore(context)
        val saved = GlassPresets.Crystal.copy(panelTransparency = 41)
        val working = saved.copy(panelTransparency = 17)
        val profileId = "custom-appearance-round-trip"
        val theme = ThemeSettings.Default.withGlass(saved)
            .withNewProfile(profileId, "Мой вариант")
            .applyingProfile(profileId)
            .renamingProfile(profileId, "Мой журнал")
            .withGlass(working)
        store.saveThemeSettings(theme)

        val draft = store.themeSettingsOnce()
        assertEquals("Мой журнал", draft.activeProfile?.name)
        assertEquals(17, draft.glass.panelTransparency)
        assertEquals(41, draft.activeProfile?.settings?.panelTransparency)

        store.updateThemeSettings { it.restoringProfile(profileId) }
        val restored = store.themeSettingsOnce()
        assertEquals(41, restored.glass.panelTransparency)

        store.updateThemeSettings { it.removingProfile(profileId) }
        val removed = store.themeSettingsOnce()
        assertTrue(removed.customProfiles.none { it.id == profileId })
        assertEquals(41, removed.glass.panelTransparency)
        assertEquals(GlassPresets.defaultProfile.id, removed.activeProfileId)
    }

    @Test
    fun quickPresetPersistsMaterialAndActiveProfileTogether() = runBlocking {
        val store = SettingsStore(context)
        store.saveThemeSettings(ThemeSettings.Default.applyingProfile("prism"))
        val frosted = GlassPresets.quick.first { it.id == "frosted" }
        store.updateThemeSettings { it.applyingQuickPreset(frosted) }
        val restored = SettingsStore(context).themeSettingsOnce()
        assertEquals("frosted", restored.activeProfileId)
        assertEquals(GlassPresets.Frosted, restored.glass)
        assertTrue(!restored.activeProfileModified)

        val darkGloss = GlassPresets.quick.first { it.id == "dark-gloss" }
        store.updateThemeSettings { it.applyingQuickPreset(darkGloss) }
        val gloss = SettingsStore(context).themeSettingsOnce()
        assertEquals("crystal", gloss.activeProfileId)
        assertEquals(GlassPresets.DarkGloss, gloss.glass)
        assertTrue(gloss.activeProfileModified)
    }
}