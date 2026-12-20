package com.example.catchcheck.species

import com.example.catchcheck.measurement.FishMeasurement

/**
 * A species-suggestion candidate returned by a [SpeciesSuggester].
 *
 * @property species      the suggested species rule
 * @property confidence   a score from 0.0 (no confidence) to 1.0 (absolute certainty)
 * @property rationale    human-readable explanation of why this species was suggested
 */
data class SpeciesSuggestion(
    val species: SpeciesRule,
    val confidence: Float,
    val rationale: String,
)

/**
 * Suggests up to three species that might match a given measurement.
 *
 * Every implementation must be honest: it MUST NOT return suggestions based
 * on guessing, hardcoded lookups, or random selection.  A suggestion is only
 * meaningful when backed by a reproducible method (e.g. an ML classifier
 * trained on verified data).
 *
 * The default [NoOpSpeciesSuggester] returns an empty list — this is the
 * only correct behaviour when no trained model is available.
 */
interface SpeciesSuggester {

    /** Maximum number of suggestions any implementation may return. */
    companion object {
        const val MAX_SUGGESTIONS = 3
    }

    /**
     * Suggest up to [MAX_SUGGESTIONS] species for the given measurement,
     * drawn from [availableSpecies].
     *
     * @param measurement      the measurement to suggest species for
     * @param availableSpecies the set of species rules to pick from
     * @return a list of 0–3 suggestions, sorted by descending confidence
     */
    fun suggest(
        measurement: FishMeasurement,
        availableSpecies: List<SpeciesRule>,
    ): List<SpeciesSuggestion>
}

/**
 * Honest no-op suggester: always returns an empty list.
 *
 * The CatchCheck prototype does NOT include a species-classification model,
 * and the app MUST NOT guess what species a fish belongs to.  This
 * implementation is the safe default — it never fabricates a suggestion.
 */
class NoOpSpeciesSuggester : SpeciesSuggester {

    override fun suggest(
        measurement: FishMeasurement,
        availableSpecies: List<SpeciesRule>,
    ): List<SpeciesSuggestion> = emptyList()

    companion object {
        /** Shared instance — stateless. */
        val INSTANCE: SpeciesSuggester = NoOpSpeciesSuggester()
    }
}
