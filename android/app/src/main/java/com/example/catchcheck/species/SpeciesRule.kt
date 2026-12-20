package com.example.catchcheck.species

/**
 * A single species entry in a demo ruleset.
 *
 * Every entry is provisional — [sourceStatus] must carry a DEMO-ONLY indicator
 * and [scientificNameStatus] must be "unverified" when the scientific name has
 * not been independently confirmed.
 */
data class SpeciesRule(
    /** Stable opaque identifier for this species entry. */
    val speciesId: String,

    /** Common English name. */
    val commonName: String,

    /** Local (Malayalam) common name — from CMFRI only, "" when unknown. */
    val commonNameMl: String = "",

    /** Local (Hindi) common name — from CMFRI only, "" when unknown. */
    val commonNameHi: String = "",

    /** Scientific (binomial) name. */
    val scientificName: String,

    /** Verification status of the scientific name. "unverified" when uncertain. */
    val scientificNameStatus: String,

    /** Demo minimum-legal-size threshold in centimetres. */
    val demoThresholdCm: Double,

    /** Measurement convention ID (matches [MeasurementConvention.id]). */
    val measurementConvention: String,

    /** Source and review status — must carry a DEMO-ONLY label. */
    val sourceStatus: String,

    /** Version of the ruleset this rule belongs to. */
    val rulesetVersion: String,

    /** Status of the ruleset ("SOURCE-REFERENCED, CURRENCY NOT VERIFIED"). */
    val rulesetStatus: String,
) {
    /** Return the local common name for [languageCode], falling back to English. */
    fun localName(languageCode: String = "en"): String = when (languageCode) {
        "ml" -> commonNameMl.ifEmpty { commonName }
        "hi" -> commonNameHi.ifEmpty { commonName }
        else -> commonName
    }
}

/**
 * A loaded ruleset containing species rules and configuration.
 */
data class DemoRuleset(
    val version: String,
    val status: String,
    val defaultMarginCm: Double,
    val marginLabel: String,
    val species: List<SpeciesRule>,
) {
    companion object {
        /** Global label shown wherever ruleset status is displayed. */
        const val DEMO_LABEL = "SOURCE-REFERENCED RULESET, CURRENCY NOT VERIFIED. NOT A LEGAL DETERMINATION"
    }

    /** Look up a [SpeciesRule] by its [speciesId]. */
    fun findById(id: String): SpeciesRule? = species.firstOrNull { it.speciesId == id }
}
