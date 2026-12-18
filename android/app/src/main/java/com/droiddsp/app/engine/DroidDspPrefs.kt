package com.droiddsp.app.engine

import android.content.Context
import android.content.SharedPreferences

data class DroidDspConfig(
    val presetId: String,
    val presetName: String,
    val limiterThresholdDb: Float,
    val limiterReleaseMs: Float,
    val postGainDb: Float,
    val graphicEqEnabled: Boolean,
    val graphicEq: String,
    val liveprogEnabled: Boolean,
    val liveprogPath: String?,
) {
    fun matchesPreset(preset: DroidDspPreset): Boolean =
        presetId == preset.id &&
            kotlin.math.abs(limiterThresholdDb - preset.limiterThresholdDb) < 0.001f &&
            kotlin.math.abs(limiterReleaseMs - preset.limiterReleaseMs) < 0.001f &&
            kotlin.math.abs(postGainDb - preset.postGainDb) < 0.001f &&
            graphicEqEnabled &&
            graphicEq == preset.graphicEq &&
            (liveprogEnabled == (preset.liveprog != null)) &&
            liveprogPath == preset.liveprog
}

fun DroidDspPreset.toConfig(): DroidDspConfig = DroidDspConfig(
    presetId = id,
    presetName = name,
    limiterThresholdDb = limiterThresholdDb,
    limiterReleaseMs = limiterReleaseMs,
    postGainDb = postGainDb,
    graphicEqEnabled = graphicEq.isNotBlank(),
    graphicEq = graphicEq,
    liveprogEnabled = liveprog != null,
    liveprogPath = liveprog,
)

class DroidDspPrefs(context: Context) {
    private val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences("droiddsp", Context.MODE_PRIVATE)

    /** État voulu par l'utilisateur : l'effet doit être actif (et le rester au boot). */
    var enabled: Boolean
        get() = sp.getBoolean(KEY_ENABLED, false)
        set(value) = sp.edit().putBoolean(KEY_ENABLED, value).apply()

    fun loadConfig(context: Context): DroidDspConfig {
        if (!sp.contains(KEY_PRESET_ID)) {
            val preset = runCatching { PresetRepository.load(context) }.getOrNull()
                ?: return FALLBACK_CONFIG
            return preset.toConfig().also { saveConfig(it) }
        }
        return DroidDspConfig(
            presetId = sp.getString(KEY_PRESET_ID, "thor_speakers_fix") ?: "thor_speakers_fix",
            presetName = sp.getString(KEY_PRESET_NAME, "Thor Speakers Fix") ?: "Thor Speakers Fix",
            limiterThresholdDb = sp.getFloat(KEY_LIM_THRESHOLD, -0.1f),
            limiterReleaseMs = sp.getFloat(KEY_LIM_RELEASE, 500f),
            postGainDb = sp.getFloat(KEY_POSTGAIN, 15f),
            graphicEqEnabled = sp.getBoolean(KEY_EQ_ENABLED, true),
            graphicEq = sp.getString(KEY_EQ_TEXT, "") ?: "",
            liveprogEnabled = sp.getBoolean(KEY_LIVEPROG_ENABLED, true),
            liveprogPath = sp.getString(KEY_LIVEPROG_PATH, null),
        )
    }

    fun saveConfig(config: DroidDspConfig) {
        sp.edit()
            .putString(KEY_PRESET_ID, config.presetId)
            .putString(KEY_PRESET_NAME, config.presetName)
            .putFloat(KEY_LIM_THRESHOLD, config.limiterThresholdDb)
            .putFloat(KEY_LIM_RELEASE, config.limiterReleaseMs)
            .putFloat(KEY_POSTGAIN, config.postGainDb)
            .putBoolean(KEY_EQ_ENABLED, config.graphicEqEnabled)
            .putString(KEY_EQ_TEXT, config.graphicEq)
            .putBoolean(KEY_LIVEPROG_ENABLED, config.liveprogEnabled)
            .putString(KEY_LIVEPROG_PATH, config.liveprogPath)
            .apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_PRESET_ID = "preset_id"
        const val KEY_PRESET_NAME = "preset_name"
        const val KEY_LIM_THRESHOLD = "limiter_threshold_db"
        const val KEY_LIM_RELEASE = "limiter_release_ms"
        const val KEY_POSTGAIN = "post_gain_db"
        const val KEY_EQ_ENABLED = "graphic_eq_enabled"
        const val KEY_EQ_TEXT = "graphic_eq"
        const val KEY_LIVEPROG_ENABLED = "liveprog_enabled"
        const val KEY_LIVEPROG_PATH = "liveprog_path"

        val FALLBACK_CONFIG = DroidDspConfig(
            presetId = "thor_speakers_fix",
            presetName = "Thor Speakers Fix",
            limiterThresholdDb = -0.1f,
            limiterReleaseMs = 500f,
            postGainDb = 15f,
            graphicEqEnabled = false,
            graphicEq = "",
            liveprogEnabled = false,
            liveprogPath = null,
        )
    }
}
