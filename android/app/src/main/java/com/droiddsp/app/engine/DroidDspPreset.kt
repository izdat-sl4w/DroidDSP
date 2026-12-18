package com.droiddsp.app.engine

import android.content.Context
import org.json.JSONObject

data class DroidDspPreset(
    val id: String,
    val name: String,
    val description: String,
    val credit: String,
    val limiterThresholdDb: Float,
    val limiterReleaseMs: Float,
    val postGainDb: Float,
    val graphicEq: String,
    val liveprog: String?,
)

object PresetRepository {
    const val ASSET_THOR = "thor_speakers_fix.json"

    fun load(context: Context, assetName: String = ASSET_THOR): DroidDspPreset {
        val json = context.assets.open(assetName).bufferedReader().use { it.readText() }
        val o = JSONObject(json)
        return DroidDspPreset(
            id = o.getString("id"),
            name = o.getString("name"),
            description = o.optString("description"),
            credit = o.optString("credit"),
            limiterThresholdDb = o.getDouble("limiterThresholdDb").toFloat(),
            limiterReleaseMs = o.getDouble("limiterReleaseMs").toFloat(),
            postGainDb = o.getDouble("postGainDb").toFloat(),
            graphicEq = o.getString("graphicEq"),
            liveprog = o.optString("liveprog").takeIf { it.isNotBlank() },
        )
    }

    fun loadLiveProg(context: Context, path: String): String =
        context.assets.open(path).bufferedReader().use { it.readText() }
}
