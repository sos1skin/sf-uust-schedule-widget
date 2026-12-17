package ru.uust.vr11.schedule

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.uust.vr11.schedule.data.theme.ThemeJson
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassProfile
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings

/**
 * Сериализация оформления: полный круг, терпимость к старым и битым записям,
 * миграция версий.
 */
class ThemeJsonTest {

    @Test
    fun `full round trip keeps every parameter`() {
        val original = ThemeSettings(
            mode = AppThemeMode.LIQUID_GLASS,
            glass = GlassSettings(
                material = GlassMaterial.PRISM,
                transparency = 71,
                cardTransparency = 33,
                panelTransparency = 12,
                buttonTransparency = 99,
                elementTransparency = 5,
                blurEnabled = false,
                blur = 44,
                cardBlur = 21,
                panelBlur = 88,
                dialogBlur = 61,
                refractionEnabled = false,
                refraction = 17,
                edgeThickness = 82,
                distortion = 9,
                shimmer = 100,
                lightingEnabled = false,
                highlight = 12,
                rimLight = 34,
                lightDirection = LightDirection.BOTTOM_RIGHT,
                lightColor = 0xFFEEDDCC,
                reflection = 56,
                highlightSoftness = 78,
                tint = 0xFF123456,
                cardTint = 0xFF234567,
                panelTint = 0xFF345678,
                tintSaturation = 90,
                tintStrength = 15,
                cardCorner = 40,
                buttonCorner = 0,
                panelCorner = 27,
                borderWidth = 6,
                borderOpacity = 100,
                outerGlow = 0,
                animations = false,
            ),
            activeProfileId = "custom-abc",
            profiles = GlassPresets.builtIn + GlassProfile(
                id = "custom-abc",
                name = "Мой профиль",
                builtIn = false,
                settings = GlassPresets.Prism,
            ),
        )

        val restored = ThemeJson.parse(ThemeJson.encode(original))

        assertNotNull(restored)
        assertEquals(original.mode, restored!!.mode)
        assertEquals(original.glass, restored.glass)
        assertEquals(original.activeProfileId, restored.activeProfileId)
        assertEquals(5, restored.profiles.size)
        assertEquals("Мой профиль", restored.profileById("custom-abc")?.name)
    }

    @Test
    fun `encoded value carries the format version`() {
        val json = JSONObject(ThemeJson.encode(ThemeSettings.Default))

        assertEquals(ThemeJson.VERSION, json.getInt("v"))
        assertEquals("LIQUID_GLASS", json.getString("mode"))
    }

    @Test
    fun `null and blank input produce no settings`() {
        assertNull(ThemeJson.parse(null))
        assertNull(ThemeJson.parse(""))
        assertNull(ThemeJson.parse("   "))
    }

    @Test
    fun `corrupted json does not throw`() {
        assertNull(ThemeJson.parse("{not json"))
        assertNull(ThemeJson.parse("[]"))
    }

    @Test
    fun `unknown fields are ignored`() {
        val raw = JSONObject()
            .put("v", 99)
            .put("mode", "LIQUID_GLASS")
            .put("futureParameter", "something")
            .put("glass", JSONObject().put("material", "LITE").put("unknown", 5))
            .toString()

        val parsed = ThemeJson.parse(raw)

        assertNotNull(parsed)
        assertEquals(AppThemeMode.LIQUID_GLASS, parsed!!.mode)
        assertEquals(GlassMaterial.LITE, parsed.glass.material)
    }

    @Test
    fun `missing fields fall back to defaults per field`() {
        val raw = JSONObject()
            .put("mode", "LIQUID_GLASS")
            .put("glass", JSONObject().put("transparency", 5))
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        // Заданное поле прочитано, остальные — из Crystal.
        assertEquals(5, parsed.glass.transparency)
        assertEquals(GlassPresets.Crystal.cardTransparency, parsed.glass.cardTransparency)
        assertEquals(GlassPresets.Crystal.tint, parsed.glass.tint)
        assertEquals(GlassPresets.Crystal.blur, parsed.glass.blur)
    }

    @Test
    fun `out of range values are clamped on read`() {
        val raw = JSONObject()
            .put(
                "glass",
                JSONObject()
                    .put("transparency", 5000)
                    .put("cardCorner", -80)
                    .put("borderWidth", 99),
            )
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        assertEquals(100, parsed.glass.transparency)
        assertEquals(0, parsed.glass.cardCorner)
        assertEquals(GlassSettings.BORDER_MAX, parsed.glass.borderWidth)
    }

    @Test
    fun `numbers stored as strings are accepted`() {
        val raw = JSONObject()
            .put(
                "glass",
                JSONObject()
                    .put("transparency", "42")
                    .put("cardBlur", "17"),
            )
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        assertEquals(42, parsed.glass.transparency)
        assertEquals(17, parsed.glass.cardBlur)
    }

    @Test
    fun `broken field does not ruin the rest`() {
        val raw = JSONObject()
            .put(
                "glass",
                JSONObject()
                    .put("transparency", "не число")
                    .put("cardBlur", 33)
                    .put("lightDirection", "SIDEWAYS"),
            )
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        assertEquals(GlassPresets.Crystal.transparency, parsed.glass.transparency)
        assertEquals(33, parsed.glass.cardBlur)
        assertEquals(LightDirection.TOP_LEFT, parsed.glass.lightDirection)
    }

    @Test
    fun `colors accept hex strings and decimal longs`() {
        val raw = JSONObject()
            .put(
                "glass",
                JSONObject()
                    .put("tint", "#336699")
                    .put("cardTint", 0xFF445566L)
                    .put("panelTint", "0x778899"),
            )
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        assertEquals(0xFF336699L, parsed.glass.tint)
        assertEquals(0xFF445566L, parsed.glass.cardTint)
        assertEquals(0xFF778899L, parsed.glass.panelTint)
    }

    @Test
    fun `built-in profiles are restored even if the record has none`() {
        val raw = JSONObject()
            .put("mode", "LIQUID_GLASS")
            .put("activeProfileId", "crystal")
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        assertEquals(4, parsed.builtInProfiles.size)
        assertEquals(GlassPresets.builtIn.map { it.id }, parsed.builtInProfiles.map { it.id })
    }

    @Test
    fun `built-in profile parameters come from code not from storage`() {
        // Старая запись могла сохранить другие значения Crystal — обновление
        // пресета должно доехать до пользователя.
        val stored = JSONObject()
            .put(
                "profiles",
                org.json.JSONArray().put(
                    ThemeJson.encodeProfile(
                        GlassProfile(
                            id = "crystal",
                            name = "Crystal",
                            builtIn = true,
                            settings = GlassSettings(transparency = 1),
                        ),
                    ),
                ),
            )
            .toString()

        val parsed = ThemeJson.parse(stored)!!

        assertEquals(
            GlassPresets.Crystal.transparency,
            parsed.profileById("crystal")?.settings?.transparency,
        )
    }

    @Test
    fun `custom profiles survive the round trip`() {
        val custom = GlassProfile(
            id = "custom-keep",
            name = "Мой",
            builtIn = false,
            settings = GlassSettings(material = GlassMaterial.LITE, transparency = 63),
        )
        val encoded = ThemeJson.encode(ThemeSettings.Default.copy(profiles = GlassPresets.builtIn + custom))

        val parsed = ThemeJson.parse(encoded)!!
        val restored = parsed.profileById("custom-keep")

        assertNotNull(restored)
        assertEquals("Мой", restored!!.name)
        assertFalse(restored.builtIn)
        assertEquals(63, restored.settings.transparency)
        assertEquals(GlassMaterial.LITE, restored.settings.material)
    }

    @Test
    fun `profile parsing handles missing id and name`() {
        assertNull(ThemeJson.parseProfile(null))
        assertNull(ThemeJson.parseProfile(""))

        val withoutId = JSONObject()
            .put("settings", JSONObject().put("material", "FROSTED"))
            .toString()
        assertNull(ThemeJson.parseProfile(withoutId))

        val withFallback = ThemeJson.parseProfile(withoutId, fallbackId = "custom-fallback")
        assertEquals("custom-fallback", withFallback?.id)
        assertEquals("custom-fallback", withFallback?.name)
    }

    @Test
    fun `default theme encodes and decodes without changes`() {
        val restored = ThemeJson.parse(ThemeJson.encode(ThemeSettings.Default))!!

        assertEquals(ThemeSettings.Default.mode, restored.mode)
        assertEquals(ThemeSettings.Default.glass, restored.glass)
        assertEquals(ThemeSettings.Default.activeProfileId, restored.activeProfileId)
        assertEquals(ThemeSettings.Default.profiles.size, restored.profiles.size)
    }

    @Test
    fun `encoding normalizes broken settings before saving`() {
        val broken = ThemeSettings(glass = GlassSettings(transparency = 900))
        val json = JSONObject(ThemeJson.encode(broken))

        assertEquals(100, json.getJSONObject("glass").getInt("transparency"))
    }

    @Test
    fun `booleans stored as strings keep their meaning`() {
        val raw = JSONObject()
            .put("glass", JSONObject().put("blurEnabled", false).put("animations", true))
            .toString()

        val parsed = ThemeJson.parse(raw)!!

        assertFalse(parsed.glass.blurEnabled)
        assertTrue(parsed.glass.animations)
    }

    @Test
    fun legacyCrystalTintMigratesWithoutChangingModeOrGeometry() {
        val old = GlassPresets.Crystal.copy(
            tint = 0xFFCFE3FF, cardTint = 0xFFDBE9FF, panelTint = 0xFFC4DCFF,
            tintSaturation = 18, tintStrength = 14, cardCorner = 7, panelTransparency = 21,
        )
        val theme = ThemeSettings(mode = AppThemeMode.MATERIAL3, glass = old)
        val parsed = ThemeJson.parse(JSONObject(ThemeJson.encode(theme)).put("v", 1).toString())!!
        assertEquals(AppThemeMode.MATERIAL3, parsed.mode)
        assertEquals(7, parsed.glass.cardCorner)
        assertEquals(21, parsed.glass.panelTransparency)
        assertEquals(GlassPresets.Crystal.tint, parsed.glass.tint)
        assertEquals(GlassPresets.Crystal.cardTint, parsed.glass.cardTint)
        assertEquals(GlassPresets.Crystal.panelTint, parsed.glass.panelTint)
        assertEquals(GlassPresets.Crystal.tintSaturation, parsed.glass.tintSaturation)
    }

    @Test
    fun legacyMigrationLeavesEditedAndCustomTintsAlone() {
        val old = GlassPresets.Prism.copy(
            tint = 0xFFC6B6FF, cardTint = 0xFFB9D2FF, panelTint = 0xFFD2B6FF,
            tintSaturation = 30, tintStrength = 26,
        )
        val custom = GlassProfile("custom-tint", "Свой", false, old)
        val theme = ThemeSettings(glass = old, activeProfileId = custom.id, profiles = GlassPresets.builtIn + custom)
        fun legacy(value: ThemeSettings) =
            ThemeJson.parse(JSONObject(ThemeJson.encode(value)).put("v", 1).toString())!!
        assertEquals(old, legacy(theme).glass)
        assertEquals(old, legacy(theme).activeProfile?.settings)
        val edited = old.copy(tintStrength = 25)
        assertEquals(edited, legacy(theme.copy(glass = edited, activeProfileId = "prism")).glass)
        val explicitCurrent = theme.copy(activeProfileId = "prism")
        assertEquals(old, ThemeJson.parse(ThemeJson.encode(explicitCurrent))?.glass)
    }
}