package com.example.catchcheck.species

import android.content.Context
import org.json.JSONObject

/**
 * Loads the demo ruleset from `assets/rules_demo.json`.
 *
 * Parsing is done on the calling thread — call from a background dispatcher
 * if loading from the UI.
 */
object RulesetLoader {

    private const val ASSET_PATH = "rules_demo.json"

    /** Singleton cache — loaded once per process. */
    @Volatile
    private var cached: DemoRuleset? = null

    /**
     * Load (and cache) the demo ruleset from the app's assets.
     *
     * @throws IllegalStateException if the asset is missing or malformed.
     */
    fun load(context: Context): DemoRuleset {
        cached?.let { return it }

        val json = context.assets.open(ASSET_PATH).use { stream ->
            stream.bufferedReader().readText()
        }
        val parsed = parse(json)
        cached = parsed
        return parsed
    }

    /** Force-reload from assets (useful in tests). */
    fun reload(context: Context): DemoRuleset {
        cached = null
        return load(context)
    }

    // ---- Parsing ----

    private fun parse(jsonText: String): DemoRuleset {
        val root = JSONObject(jsonText)
        val version = root.getString("rulesetVersion")
        val status = root.getString("rulesetStatus")
        val marginCm = root.getDouble("defaultMarginCm")
        val marginLabel = root.getString("marginLabel")
        val arr = root.getJSONArray("species")
        val species = (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            SpeciesRule(
                speciesId = obj.getString("speciesId"),
                commonName = obj.getString("commonName"),
                commonNameMl = obj.optString("commonNameMl", ""),
                commonNameHi = obj.optString("commonNameHi", ""),
                scientificName = obj.getString("scientificName"),
                scientificNameStatus = obj.getString("scientificNameStatus"),
                demoThresholdCm = obj.getDouble("demoThresholdCm"),
                measurementConvention = obj.getString("measurementConvention"),
                sourceStatus = obj.optString("sourceStatus", "NOT VERIFIED"),
                rulesetVersion = version,
                rulesetStatus = status,
            )
        }
        return DemoRuleset(
            version = version,
            status = status,
            defaultMarginCm = marginCm,
            marginLabel = marginLabel,
            species = species,
        )
    }
}
