package com.example.catchcheck.species

/**
 * Three-state screening outcome for a single fish measured against a
 * species-specific MLS threshold with a configurable margin.
 *
 * The three states are:
 * - **Below:** measurement is clearly below the legal minimum
 *   (length < threshold - margin) — Red.
 * - **Above:** measurement is clearly at or above the legal minimum
 *   (length >= threshold + margin) — Green.
 * - **Review:** measurement falls inside the uncertain zone
 *   (threshold - margin <= length < threshold + margin) — Amber.
 */
enum class ScreeningVerdict(
    val label: String,
    val iconLabel: String,
) {
    BELOW("Below", "⬇"),
    ABOVE("Above", "⬆"),
    REVIEW("Review", "⚠");

    companion object {
        /**
         * Classify a measurement [lengthCm] against [thresholdCm] with the
         * given [marginCm].
         *
         * The margin creates an uncertain zone around the threshold:
         *   Below  ←────────┐
         *                   ├─ margin
         *          threshold ├─ margin
         *                   ├─ margin
         *   Review ←────────┘
         *   Above  ←────────  (length >= threshold + margin)
         */
        fun classify(lengthCm: Double, thresholdCm: Double, marginCm: Double): ScreeningVerdict {
            require(marginCm >= 0.0) { "margin must be non-negative" }
            val lower = thresholdCm - marginCm
            val upper = thresholdCm + marginCm
            return when {
                lengthCm < lower -> BELOW
                lengthCm >= upper -> ABOVE
                else -> REVIEW
            }
        }
    }
}

/**
 * Classify a measurement against a species rule using the ruleset's default margin.
 *
 * Never computes a "violation percentage" or claims a legal determination.
 */
fun classifyFish(
    lengthCm: Double,
    rule: SpeciesRule,
    marginCm: Double,
): ScreeningVerdict = ScreeningVerdict.classify(lengthCm, rule.demoThresholdCm, marginCm)
