package ru.uust.vr11.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.model.glass.GlassLevel
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassProfile
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings

/**
 * Модель оформления: значения по умолчанию, ограничения диапазонов,
 * переключение темы и работа с профилями.
 */
class ThemeSettingsTest {

    @Test
    fun `default theme is material 3 so update does not change the app`() {
        val theme = ThemeSettings.Default

        assertEquals(AppThemeMode.MATERIAL3, theme.mode)
        assertFalse(theme.isGlass)
        assertEquals(GlassMaterial.CRYSTAL, theme.glass.material)
    }

    @Test
    fun `all four materials are available as built-in profiles`() {
        val builtIn = GlassPresets.builtIn

        assertEquals(4, builtIn.size)
        assertEquals(
            listOf("crystal", "frosted", "lite", "prism"),
            builtIn.map { it.id },
        )
        assertTrue(builtIn.all { it.builtIn })
        assertEquals(
            GlassMaterial.entries.toList(),
            builtIn.map { it.settings.material },
        )
    }

    @Test
    fun `presets differ in the parameters that define their character`() {
        // Frosted размывает сильнее Crystal, Lite прозрачнее обоих.
        assertTrue(GlassPresets.Frosted.blur > GlassPresets.Crystal.blur)
        assertTrue(GlassPresets.Lite.transparency > GlassPresets.Crystal.transparency)
        // Prism — единственный с максимальным переливом.
        assertTrue(GlassPresets.Prism.shimmer > GlassPresets.Frosted.shimmer)
        // Lite отключает преломление полностью.
        assertFalse(GlassPresets.Lite.refractionEnabled)
    }

    @Test
    fun `percent parameters are clamped to the allowed range`() {
        val broken = GlassSettings(
            transparency = 500,
            cardTransparency = -20,
            blur = 1000,
            cardCorner = 999,
            borderWidth = -5,
            tintStrength = 300,
        ).clamped()

        assertEquals(100, broken.transparency)
        assertEquals(0, broken.cardTransparency)
        assertEquals(100, broken.blur)
        assertEquals(GlassSettings.CORNER_MAX, broken.cardCorner)
        assertEquals(GlassSettings.BORDER_MIN, broken.borderWidth)
        assertEquals(100, broken.tintStrength)
    }

    @Test
    fun `normalized restores built-in profiles and clamps custom ones`() {
        val custom = GlassProfile(
            id = "custom-1",
            name = "Мой",
            builtIn = false,
            settings = GlassSettings(transparency = 900),
        )
        val broken = ThemeSettings(
            profiles = listOf(custom),
            activeProfileId = "custom-1",
        ).normalized()

        // Встроенные профили возвращаются, даже если их не было в записи.
        assertEquals(5, broken.profiles.size)
        assertEquals(4, broken.builtInProfiles.size)
        assertEquals(1, broken.customProfiles.size)
        // Параметры пользовательского профиля приведены в диапазон.
        assertEquals(100, broken.customProfiles.first().settings.transparency)
        // Активный профиль сохранён.
        assertEquals("custom-1", broken.activeProfileId)
    }

    @Test
    fun `missing active profile falls back to crystal`() {
        val theme = ThemeSettings(
            profiles = GlassPresets.builtIn,
            activeProfileId = "does-not-exist",
        ).normalized()

        assertEquals(GlassPresets.defaultProfile.id, theme.activeProfileId)
    }

    @Test
    fun `duplicate profile ids are dropped`() {
        val twice = GlassProfile(
            id = "custom-dup",
            name = "Дубль",
            builtIn = false,
            settings = GlassPresets.Crystal,
        )
        val theme = ThemeSettings(profiles = listOf(twice, twice)).normalized()

        assertEquals(1, theme.customProfiles.count { it.id == "custom-dup" })
    }

    @Test
    fun `applying a profile copies its settings and marks it active`() {
        val theme = ThemeSettings.Default.applyingProfile("prism")

        assertEquals("prism", theme.activeProfileId)
        assertEquals(GlassPresets.Prism.shimmer, theme.glass.shimmer)
        assertEquals(GlassMaterial.PRISM, theme.glass.material)
        assertFalse(theme.activeProfileModified)
    }

    @Test
    fun `changing a slider marks the active profile as modified`() {
        val theme = ThemeSettings.Default.applyingProfile("crystal")
            .withGlass(GlassSettings(transparency = 10))

        assertTrue(theme.activeProfileModified)
        assertEquals("crystal", theme.activeProfileId)
    }

    @Test
    fun `saving into a built-in profile creates a custom copy`() {
        val theme = ThemeSettings.Default
            .withGlass(GlassSettings(transparency = 12))
            .savingIntoProfile("crystal", "custom-1")

        // Встроенный профиль не перезаписан.
        assertEquals(
            GlassPresets.Crystal.transparency,
            theme.profiles.first { it.id == "crystal" }.settings.transparency,
        )
        val copy = theme.profiles.first { it.id == "custom-1" }
        assertFalse(copy.builtIn)
        assertEquals(12, copy.settings.transparency)
    }

    @Test
    fun `renaming keeps settings untouched`() {
        val theme = ThemeSettings.Default.renamingProfile("crystal", "  Мой кристалл  ")
        val renamed = theme.profiles.first { it.id == "crystal" }

        assertEquals("Мой кристалл", renamed.name)
        assertEquals(GlassPresets.Crystal, renamed.settings)
    }

    @Test
    fun `blank rename is ignored`() {
        val theme = ThemeSettings.Default.renamingProfile("crystal", "   ")

        assertEquals("Crystal", theme.profiles.first { it.id == "crystal" }.name)
    }

    @Test
    fun `built-in profiles cannot be deleted`() {
        val theme = ThemeSettings.Default.removingProfile("crystal")

        assertEquals(4, theme.profiles.size)
        assertFalse(theme.canRemoveProfile("crystal"))
    }

    @Test
    fun `custom profile can be deleted and active falls back to crystal`() {
        val withCustom = ThemeSettings.Default
            .withNewProfile("custom-1", "Мой")
            .applyingProfile("custom-1")

        assertTrue(withCustom.canRemoveProfile("custom-1"))

        val removed = withCustom.removingProfile("custom-1")
        assertNull(removed.profileById("custom-1"))
        assertEquals(GlassPresets.defaultProfile.id, removed.activeProfileId)
    }

    @Test
    fun `duplicating a built-in profile gives an editable copy`() {
        val theme = ThemeSettings.Default.duplicatingProfile("frosted", "custom-2")
        val copy = theme.profileById("custom-2")

        assertNotNull(copy)
        assertFalse(copy!!.builtIn)
        assertEquals(GlassPresets.Frosted, copy.settings)
        assertTrue(copy.name.contains("Frosted"))
    }

    @Test
    fun `restoring a built-in profile brings back factory values`() {
        val modified = ThemeSettings.Default
            .applyingProfile("prism")
            .withGlass(GlassSettings(transparency = 3))

        val restored = modified.restoringProfile("prism")

        assertEquals(GlassPresets.Prism.transparency, restored.glass.transparency)
        assertEquals(GlassPresets.Prism, restored.glass)
    }

    @Test
    fun `new profile ids never collide`() {
        val theme = ThemeSettings.Default
            .withNewProfile("custom-x", "Первый")
            .withNewProfile("custom-x-2", "Второй")

        assertEquals("custom-x-3", theme.uniqueProfileId("custom-x"))
        assertEquals("custom-y", theme.uniqueProfileId("custom-y"))
    }

    @Test
    fun `derived geometry follows the element role`() {
        val settings = GlassSettings(
            cardCorner = 20,
            buttonCorner = 12,
            panelCorner = 28,
        )

        assertEquals(20, settings.cornerFor(GlassLevel.CARD))
        assertEquals(12, settings.cornerFor(GlassLevel.BUTTON))
        assertEquals(28, settings.cornerFor(GlassLevel.PANEL))
        assertEquals(28, settings.cornerFor(GlassLevel.DIALOG))
    }

    @Test
    fun `blur radius is zero when blur is disabled`() {
        val settings = GlassSettings(blurEnabled = false, cardBlur = 100, panelBlur = 100)

        assertEquals(0, settings.blurRadiusFor(GlassLevel.CARD))
        assertEquals(0, settings.blurRadiusFor(GlassLevel.PANEL))
    }

    @Test
    fun `blur radius is capped per element role`() {
        val settings = GlassSettings(blurEnabled = true, cardBlur = 100, dialogBlur = 100)

        assertEquals(GlassSettings.CARD_BLUR_MAX_DP, settings.blurRadiusFor(GlassLevel.CARD))
        assertEquals(GlassSettings.DIALOG_BLUR_MAX_DP, settings.blurRadiusFor(GlassLevel.DIALOG))
    }

    @Test
    fun `transparency maps to opacity factor`() {
        val settings = GlassSettings(cardTransparency = 0, panelTransparency = 100)

        assertEquals(0f, settings.transparencyFor(GlassLevel.CARD), 0.001f)
        assertEquals(1f, settings.transparencyFor(GlassLevel.PANEL), 0.001f)
    }

    @Test
    fun `tint follows the element role`() {
        val settings = GlassSettings(
            tint = 0xFF111111,
            cardTint = 0xFF222222,
            panelTint = 0xFF333333,
        )

        assertEquals(0xFF111111, settings.tintFor(GlassLevel.BUTTON))
        assertEquals(0xFF222222, settings.tintFor(GlassLevel.CARD))
        assertEquals(0xFF333333, settings.tintFor(GlassLevel.PANEL))
        assertEquals(0xFF333333, settings.tintFor(GlassLevel.DIALOG))
    }

    @Test
    fun `light direction is symmetric between opposite corners`() {
        assertEquals(-1f, LightDirection.TOP_LEFT.x, 0f)
        assertEquals(-1f, LightDirection.TOP_LEFT.y, 0f)
        assertEquals(1f, LightDirection.BOTTOM_RIGHT.x, 0f)
        assertEquals(1f, LightDirection.BOTTOM_RIGHT.y, 0f)
        assertEquals(0f, LightDirection.TOP.x, 0f)
    }

    @Test
    fun `switching to glass keeps glass parameters and back keeps them too`() {
        val theme = ThemeSettings.Default
            .copy(mode = AppThemeMode.LIQUID_GLASS)
            .withGlass(GlassSettings(material = GlassMaterial.PRISM, transparency = 44))

        assertTrue(theme.isGlass)
        assertEquals(44, theme.glass.transparency)

        val back = theme.copy(mode = AppThemeMode.MATERIAL3)
        assertFalse(back.isGlass)
        // Параметры стекла не потеряны: пользователь вернётся к тому же виду.
        assertEquals(44, back.glass.transparency)
    }

    @Test
    fun `theme mode parses saved values and defaults to material 3`() {
        assertEquals(AppThemeMode.MATERIAL3, AppThemeMode.parse(null))
        assertEquals(AppThemeMode.MATERIAL3, AppThemeMode.parse("UNKNOWN"))
        assertEquals(AppThemeMode.LIQUID_GLASS, AppThemeMode.parse("LIQUID_GLASS"))
    }

    @Test
    fun `different materials produce different settings`() {
        val crystal = GlassPresets.defaultsFor(GlassMaterial.CRYSTAL)
        val frosted = GlassPresets.defaultsFor(GlassMaterial.FROSTED)

        assertNotEquals(crystal, frosted)
        assertNotEquals(crystal.material, frosted.material)
    }

    @Test
    fun `title and description exist for every material`() {
        GlassMaterial.entries.forEach { material ->
            assertTrue(GlassPresets.titleFor(material).isNotBlank())
            assertTrue(GlassPresets.descriptionFor(material).isNotBlank())
            assertTrue(GlassPresets.idFor(material).isNotBlank())
        }
    }

    @Test
    fun `master transparency writes into every level`() {
        val settings = GlassPresets.Crystal.withMasterTransparency(20)

        assertEquals(20, settings.transparency)
        assertEquals(20, settings.cardTransparency)
        assertEquals(20, settings.panelTransparency)
        assertEquals(20, settings.buttonTransparency)
        assertEquals(20, settings.elementTransparency)
        // Уровни действительно стали одинаковыми.
        assertEquals(
            settings.transparencyFor(GlassLevel.CARD),
            settings.transparencyFor(GlassLevel.PANEL),
            0.001f,
        )
    }

    @Test
    fun `master blur writes into every level`() {
        val settings = GlassPresets.Frosted.withMasterBlur(0)

        assertEquals(0, settings.blur)
        assertEquals(0, settings.cardBlur)
        assertEquals(0, settings.panelBlur)
        assertEquals(0, settings.dialogBlur)
        assertEquals(0, settings.blurRadiusFor(GlassLevel.DIALOG))
    }

    @Test
    fun `master values are clamped like every other parameter`() {
        val settings = GlassSettings().withMasterTransparency(500).withMasterBlur(-40)

        assertEquals(100, settings.cardTransparency)
        assertEquals(0, settings.dialogBlur)
    }
}
