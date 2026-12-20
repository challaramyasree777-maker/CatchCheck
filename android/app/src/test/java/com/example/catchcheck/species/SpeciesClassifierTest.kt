package com.example.catchcheck.species

import org.junit.Assert.*
import org.junit.Test

/**
 * Pure-JVM unit tests for the three-state screening classifier.
 * No Android, no JSON parsing — only classification logic.
 */
class SpeciesClassifierTest {

    // -----------------------------------------------------------------------
    // Three-state classification — Oil sardine (threshold 10 cm, margin 0.5 cm)
    // -----------------------------------------------------------------------

    private val threshold = 10.0
    private val margin = 0.5

    @Test
    fun `BELOW when measurement clearly under threshold minus margin`() {
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(9.0, threshold, margin))
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(9.49, threshold, margin))
    }

    @Test
    fun `REVIEW when measurement is exactly at the lower bound`() {
        // lower = 10.0 - 0.5 = 9.5  → REVIEW
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(9.5, threshold, margin))
    }

    @Test
    fun `REVIEW when measurement is inside the uncertain zone`() {
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(10.0, threshold, margin))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(10.49, threshold, margin))
    }

    @Test
    fun `ABOVE when measurement is exactly at the upper bound`() {
        // upper = 10.0 + 0.5 = 10.5  → ABOVE
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(10.5, threshold, margin))
    }

    @Test
    fun `ABOVE when measurement clearly above threshold plus margin`() {
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(11.0, threshold, margin))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(20.0, threshold, margin))
    }

    // -----------------------------------------------------------------------
    // Boundary — Indian mackerel (threshold 14 cm, margin 0.5 cm)
    // -----------------------------------------------------------------------

    @Test
    fun `Indian mackerel boundary classification`() {
        val t = 14.0; val m = 0.5
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(13.0, t, m))
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(13.49, t, m))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(13.5, t, m))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(14.0, t, m))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(14.49, t, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(14.5, t, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(15.0, t, m))
    }

    // -----------------------------------------------------------------------
    // Yellow threadfin bream (threshold 12 cm, margin 0.5 cm)
    // -----------------------------------------------------------------------

    @Test
    fun `yellow threadfin bream boundary classification`() {
        val t = 12.0; val m = 0.5
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(11.0, t, m))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(11.5, t, m))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(12.0, t, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(12.5, t, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(13.0, t, m))
    }

    // -----------------------------------------------------------------------
    // Red threadfin bream (threshold 10 cm, margin 0.5 cm)
    // -----------------------------------------------------------------------

    @Test
    fun `red threadfin bream boundary classification`() {
        val t = 10.0; val m = 0.5
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(9.2, t, m))
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(9.5, t, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(10.5, t, m))
    }

    // -----------------------------------------------------------------------
    // Multiple species within same test
    // -----------------------------------------------------------------------

    @Test
    fun `different species classify independently`() {
        val m = 0.5
        // A 10.1 cm fish is REVIEW for oil sardine (L=10) but BELOW for Indian mackerel (L=14)
        assertEquals(ScreeningVerdict.REVIEW, ScreeningVerdict.classify(10.1, 10.0, m))
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(10.1, 14.0, m))
    }

    // -----------------------------------------------------------------------
    // Batch counts across verdicts
    // -----------------------------------------------------------------------

    @Test
    fun `batch count snapshot`() {
        val m = 0.5
        val lengths = listOf(8.0, 9.2, 9.5, 10.0, 10.5, 11.2, 12.0)
        val results = lengths.map { ScreeningVerdict.classify(it, 10.0, m) }
        assertEquals(2, results.count { it == ScreeningVerdict.BELOW })   // 8.0, 9.2
        assertEquals(2, results.count { it == ScreeningVerdict.REVIEW })  // 9.5, 10.0
        assertEquals(3, results.count { it == ScreeningVerdict.ABOVE })   // 10.5, 11.2, 12.0
    }

    // -----------------------------------------------------------------------
    // Zero margin
    // -----------------------------------------------------------------------

    @Test
    fun `zero margin means no REVIEW zone`() {
        val m = 0.0
        assertEquals(ScreeningVerdict.BELOW, ScreeningVerdict.classify(9.9, 10.0, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(10.0, 10.0, m))
        assertEquals(ScreeningVerdict.ABOVE, ScreeningVerdict.classify(10.1, 10.0, m))
    }

    // -----------------------------------------------------------------------
    // Labels are exact
    // -----------------------------------------------------------------------

    @Test
    fun `verdict labels are exactly Below Above Review`() {
        assertEquals("Below", ScreeningVerdict.BELOW.label)
        assertEquals("Above", ScreeningVerdict.ABOVE.label)
        assertEquals("Review", ScreeningVerdict.REVIEW.label)
    }

    // -----------------------------------------------------------------------
    // classifyFish helper
    // -----------------------------------------------------------------------

    @Test
    fun `classifyFish uses rule threshold and given margin`() {
        val rule = SpeciesRule(
            speciesId = "test",
            commonName = "Test",
            scientificName = "Testus testus",
            scientificNameStatus = "unverified",
            demoThresholdCm = 14.0,
            measurementConvention = "Total length (TL)",
            sourceStatus = "Kerala G.O. — currency NOT verified",
            rulesetVersion = "kerala-mls-2015-cmfri-2014-v1",
            rulesetStatus = "SOURCE-REFERENCED, CURRENCY NOT VERIFIED",
        )
        assertEquals(ScreeningVerdict.BELOW, classifyFish(13.0, rule, 0.5))
        assertEquals(ScreeningVerdict.ABOVE, classifyFish(14.5, rule, 0.5))
        assertEquals(ScreeningVerdict.REVIEW, classifyFish(14.0, rule, 0.5))
    }

    // -----------------------------------------------------------------------
    // Margin validation
    // -----------------------------------------------------------------------

    @Test(expected = IllegalArgumentException::class)
    fun `negative margin throws`() {
        ScreeningVerdict.classify(10.0, 10.0, -0.1)
    }

    // -----------------------------------------------------------------------
    // DEMO_LABEL
    // -----------------------------------------------------------------------

    @Test
    fun `demo label is exact`() {
        assertEquals(
            "SOURCE-REFERENCED RULESET, CURRENCY NOT VERIFIED. NOT A LEGAL DETERMINATION",
            DemoRuleset.DEMO_LABEL,
        )
    }
}
