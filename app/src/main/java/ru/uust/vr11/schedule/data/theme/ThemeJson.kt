package ru.uust.vr11.schedule.data.theme

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import ru.uust.vr11.schedule.model.glass.GlassMaterial
import ru.uust.vr11.schedule.model.glass.GlassPresets
import ru.uust.vr11.schedule.model.glass.GlassProfile
import ru.uust.vr11.schedule.model.glass.GlassSettings
import ru.uust.vr11.schedule.model.glass.LightDirection
import ru.uust.vr11.schedule.model.theme.AppThemeMode
import ru.uust.vr11.schedule.model.theme.ThemeSettings

/**
 * Сериализация [ThemeSettings] в JSON и обратно.
 *
 * Хранится одним строковым ключом в существующем DataStore настроек — второго
 * хранилища не создаётся. Формат намеренно расширяемый:
 *
 * - каждая версия пишет поле `v`, по нему в будущем можно мигрировать;
 * - **отсутствующее поле** берётся из значений по умолчанию текущей модели;
 * - **неизвестное поле** при чтении игнорируется, поэтому новые параметры не
 *   ломают старые записи, а старый код не падает на новых;
 * - испорченное значение отдельного поля не рушит весь профиль — подставляется
 *   значение по умолчанию для этого поля.
 *
 * Работает на `org.json`, который уже используется в проекте (`ScheduleCache`,
 * `GitHubReleaseParser`), поэтому новых зависимостей не появляется.
 */
object ThemeJson {

    /** Текущая версия формата. */
    const val VERSION = 2

    // ---- Чтение ----

    /**
     * Разбирает сохранённую строку.
     *
     * @return настройки или `null`, если строка пустая/битая — вызывающая сторона
     *   подставит [ThemeSettings.Default]
     */
    fun parse(raw: String?): ThemeSettings? {
        if (raw.isNullOrBlank()) return null
        val root = try {
            JSONObject(raw)
        } catch (error: JSONException) {
            return null
        }

        val defaults = ThemeSettings.Default

        val mode = AppThemeMode.parse(root.optStringOrNull("mode"))

        val glass = root.optJSONObject("glass")
            ?.let { parseGlass(it, defaults.glass) }
            ?: defaults.glass

        val profiles = root.optJSONArray("profiles")
            ?.let { parseProfiles(it) }
            ?: defaults.profiles

        val activeId = root.optStringOrNull("activeProfileId")
            ?: defaults.activeProfileId

        return ThemeSettings(
            mode = mode,
            glass = if (root.optInt("v", 1) < 2 && defaults.builtInProfiles.any { it.id == activeId } &&
                profiles.none { it.id == activeId && !it.builtIn }
            ) GlassPresets.migrateLegacyTint(glass) else glass,
            activeProfileId = activeId,
            profiles = profiles,
        ).normalized()
    }

    /**
     * Разбирает один профиль — используется и для списка профилей, и в тестах.
     */
    fun parseProfile(raw: String?, fallbackId: String = ""): GlassProfile? {
        if (raw.isNullOrBlank()) return null
        val json = try {
            JSONObject(raw)
        } catch (error: JSONException) {
            return null
        }
        return parseProfile(json, fallbackId)
    }

    private fun parseProfile(json: JSONObject, fallbackId: String): GlassProfile? {
        val settings = parseGlass(
            json.optJSONObject("settings") ?: JSONObject(),
            GlassPresets.defaultsFor(
                materialOf(json.optStringOrNull("settingsMaterial") ?: ""),
            ),
        )
        val id = json.optStringOrNull("id")?.takeIf { it.isNotBlank() } ?: fallbackId
        if (id.isBlank()) return null

        val name = json.optStringOrNull("name")?.takeIf { it.isNotBlank() } ?: id
        return GlassProfile(
            id = id,
            name = name,
            builtIn = json.optBoolean("builtIn", false),
            settings = settings,
        )
    }

    private fun parseProfiles(array: JSONArray): List<GlassProfile> = buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            parseProfile(item, fallbackId = "")?.let { add(it) }
        }
    }

    /**
     * Разбор параметров стекла. Каждое поле читается независимо: если его нет
     * или оно испорчено, берётся значение из [defaults] — остальные поля при
     * этом остаются корректными.
     */
    fun parseGlass(json: JSONObject, defaults: GlassSettings): GlassSettings {
        val base = defaults

        return GlassSettings(
            material = materialOf(json.optStringOrNull("material") ?: base.material.name),

            transparency = json.optPct("transparency", base.transparency),
            cardTransparency = json.optPct("cardTransparency", base.cardTransparency),
            panelTransparency = json.optPct("panelTransparency", base.panelTransparency),
            buttonTransparency = json.optPct("buttonTransparency", base.buttonTransparency),
            elementTransparency = json.optPct("elementTransparency", base.elementTransparency),

            blurEnabled = json.optBool("blurEnabled", base.blurEnabled),
            blur = json.optPct("blur", base.blur),
            cardBlur = json.optPct("cardBlur", base.cardBlur),
            panelBlur = json.optPct("panelBlur", base.panelBlur),
            dialogBlur = json.optPct("dialogBlur", base.dialogBlur),

            refractionEnabled = json.optBool("refractionEnabled", base.refractionEnabled),
            refraction = json.optPct("refraction", base.refraction),
            edgeThickness = json.optPct("edgeThickness", base.edgeThickness),
            distortion = json.optPct("distortion", base.distortion),
            shimmer = json.optPct("shimmer", base.shimmer),

            lightingEnabled = json.optBool("lightingEnabled", base.lightingEnabled),
            highlight = json.optPct("highlight", base.highlight),
            rimLight = json.optPct("rimLight", base.rimLight),
            lightDirection = directionOf(
                json.optStringOrNull("lightDirection") ?: base.lightDirection.name,
            ),
            lightColor = json.optColor("lightColor", base.lightColor),
            reflection = json.optPct("reflection", base.reflection),
            highlightSoftness = json.optPct("highlightSoftness", base.highlightSoftness),

            tint = json.optColor("tint", base.tint),
            cardTint = json.optColor("cardTint", base.cardTint),
            panelTint = json.optColor("panelTint", base.panelTint),
            tintSaturation = json.optPct("tintSaturation", base.tintSaturation),
            tintStrength = json.optPct("tintStrength", base.tintStrength),

            cardCorner = json.optCorner("cardCorner", base.cardCorner),
            buttonCorner = json.optCorner("buttonCorner", base.buttonCorner),
            panelCorner = json.optCorner("panelCorner", base.panelCorner),
            borderWidth = json.optBorder("borderWidth", base.borderWidth),
            borderOpacity = json.optPct("borderOpacity", base.borderOpacity),
            outerGlow = json.optPct("outerGlow", base.outerGlow),

            animations = json.optBool("animations", base.animations),
        ).clamped()
    }

    // ---- Запись ----

    fun encode(settings: ThemeSettings): String {
        val normalized = settings.normalized()
        return JSONObject().apply {
            put("v", VERSION)
            put("mode", normalized.mode.name)
            put("glass", encodeGlass(normalized.glass))
            put("activeProfileId", normalized.activeProfileId)
            put("profiles", JSONArray().apply {
                normalized.profiles.forEach { put(encodeProfile(it)) }
            })
        }.toString()
    }

    fun encodeProfile(profile: GlassProfile): JSONObject = JSONObject().apply {
        put("id", profile.id)
        put("name", profile.name)
        put("builtIn", profile.builtIn)
        put("settingsMaterial", profile.settings.material.name)
        put("settings", encodeGlass(profile.settings))
    }

    fun encodeGlass(settings: GlassSettings): JSONObject = JSONObject().apply {
        put("material", settings.material.name)

        put("transparency", settings.transparency)
        put("cardTransparency", settings.cardTransparency)
        put("panelTransparency", settings.panelTransparency)
        put("buttonTransparency", settings.buttonTransparency)
        put("elementTransparency", settings.elementTransparency)

        put("blurEnabled", settings.blurEnabled)
        put("blur", settings.blur)
        put("cardBlur", settings.cardBlur)
        put("panelBlur", settings.panelBlur)
        put("dialogBlur", settings.dialogBlur)

        put("refractionEnabled", settings.refractionEnabled)
        put("refraction", settings.refraction)
        put("edgeThickness", settings.edgeThickness)
        put("distortion", settings.distortion)
        put("shimmer", settings.shimmer)

        put("lightingEnabled", settings.lightingEnabled)
        put("highlight", settings.highlight)
        put("rimLight", settings.rimLight)
        put("lightDirection", settings.lightDirection.name)
        put("lightColor", settings.lightColor)
        put("reflection", settings.reflection)
        put("highlightSoftness", settings.highlightSoftness)

        put("tint", settings.tint)
        put("cardTint", settings.cardTint)
        put("panelTint", settings.panelTint)
        put("tintSaturation", settings.tintSaturation)
        put("tintStrength", settings.tintStrength)

        put("cardCorner", settings.cardCorner)
        put("buttonCorner", settings.buttonCorner)
        put("panelCorner", settings.panelCorner)
        put("borderWidth", settings.borderWidth)
        put("borderOpacity", settings.borderOpacity)
        put("outerGlow", settings.outerGlow)

        put("animations", settings.animations)
    }

    // ---- Вспомогательные чтения ----

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() }
    }

    private fun JSONObject.optBool(key: String, fallback: Boolean): Boolean =
        if (has(key) && !isNull(key)) optBoolean(key, fallback) else fallback

    /** Процент: принимает и число, и строку с числом. */
    private fun JSONObject.optPct(key: String, fallback: Int): Int =
        optIntLoose(key)?.coerceIn(GlassSettings.PCT_MIN, GlassSettings.PCT_MAX) ?: fallback

    private fun JSONObject.optCorner(key: String, fallback: Int): Int =
        optIntLoose(key)?.coerceIn(GlassSettings.CORNER_MIN, GlassSettings.CORNER_MAX) ?: fallback

    private fun JSONObject.optBorder(key: String, fallback: Int): Int =
        optIntLoose(key)?.coerceIn(GlassSettings.BORDER_MIN, GlassSettings.BORDER_MAX) ?: fallback

    private fun JSONObject.optIntLoose(key: String): Int? {
        if (!has(key) || isNull(key)) return null
        return when (val value = opt(key)) {
            is Int -> value
            is Number -> value.toInt()
            is String -> value.trim().toIntOrNull()
            else -> null
        }
    }

    /**
     * Цвет в формате 0xAARRGGBB. Принимает и `Long`, и десятичную строку,
     * и `#RRGGBB` — так записанное вручную значение тоже прочитается.
     */
    private fun JSONObject.optColor(key: String, fallback: Long): Long {
        if (!has(key) || isNull(key)) return fallback
        val value = when (val raw = opt(key)) {
            is Number -> raw.toLong()
            is String -> raw.trim().let { text ->
                when {
                    // «#RRGGBB» и «0xRRGGBB» — шестнадцатеричные записи.
                    text.startsWith("#") -> text.removePrefix("#").toLongOrNull(16)
                    text.startsWith("0x", ignoreCase = true) ->
                        text.substring(2).toLongOrNull(16)
                    // Иначе — либо десятичное число, либо hex без префикса.
                    else -> text.toLongOrNull() ?: text.toLongOrNull(16)
                }
            }
            else -> null
        } ?: return fallback

        // Значение без альфы (0xRRGGBB) — считаем непрозрачным.
        return if (value <= 0xFFFFFFL) value or 0xFF000000L else value
    }

    private fun materialOf(raw: String): GlassMaterial =
        GlassMaterial.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: GlassMaterial.CRYSTAL

    private fun directionOf(raw: String): LightDirection =
        LightDirection.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
            ?: LightDirection.TOP_LEFT
}