package com.example.catchcheck.species

import com.example.catchcheck.measurement.FishMeasurement
import com.example.catchcheck.measurement.MeasurementConvention
import org.junit.Assert.*
import org.junit.Test

class SpeciesSuggesterTest {

    private val convention = MeasurementConvention.DEFAULT

    private fun makeMeasurement(lengthCm: Double = 10.0): FishMeasurement = FishMeasurement(
        calibrationId = "cal-001",
        matSizeLabel = "A4",
        convention = convention,
        nosePxX = 0.0, nosePxY = 100.0,
        tailPxX = 30.0, tailPxY = 100.0,
        lengthMm = lengthCm * 10.0,
        lengthCm = lengthCm,
        scaleX = 1.0, scaleY = 1.0,
        calibrationResidualMm = 0.0,
    )

    private val sampleSpecies = listOf(
        SpeciesRule(
            speciesId = "sp-oil-sardine-001",
            commonName = "Oil sardine",
            scientificName = "Sardinella longiceps",
            scientificNameStatus = "unverified",
            demoThresholdCm = 10.0,
            measurementConvention = "Total length (TL)",
            sourceStatus = "SOURCE-REFERENCED",
            rulesetVersion = "v1",
            rulesetStatus = "SOURCE-REFERENCED",
        ),
        SpeciesRule(
            speciesId = "sp-indian-mackerel-001",
            commonName = "Indian mackerel",
            scientificName = "Rastrelliger kanagurta",
            scientificNameStatus = "unverified",
            demoThresholdCm = 14.0,
            measurementConvention = "Total length (TL)",
            sourceStatus = "SOURCE-REFERENCED",
            rulesetVersion = "v1",
            rulesetStatus = "SOURCE-REFERENCED",
        ),
    )

    // ------------------------------------------------------------------
    // NoOpSpeciesSuggester — always returns empty
    // ------------------------------------------------------------------

    @Test
    fun `NoOpSpeciesSuggester returns empty list`() {
        val measurement = makeMeasurement()
        val suggestions = NoOpSpeciesSuggester.INSTANCE.suggest(measurement, sampleSpecies)
        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun `NoOpSpeciesSuggester returns empty with empty available list`() {
        val suggestions = NoOpSpeciesSuggester.INSTANCE.suggest(makeMeasurement(), emptyList())
        assertTrue(suggestions.isEmpty())
    }

    @Test
    fun `NoOpSpeciesSuggester never exceeds MAX_SUGGESTIONS`() {
        val suggestions = NoOpSpeciesSuggester.INSTANCE.suggest(makeMeasurement(), sampleSpecies)
        assertTrue(suggestions.size <= SpeciesSuggester.MAX_SUGGESTIONS)
    }

    @Test
    fun `NoOpSpeciesSuggester is stateless and idempotent`() {
        val m = makeMeasurement()
        assertEquals(
            NoOpSpeciesSuggester.INSTANCE.suggest(m, sampleSpecies),
            NoOpSpeciesSuggester.INSTANCE.suggest(m, sampleSpecies),
        )
    }

    @Test
    fun `MAX_SUGGESTIONS constant is 3`() {
        assertEquals(3, SpeciesSuggester.MAX_SUGGESTIONS)
    }

    @Test
    fun `no op instance is same reference`() {
        assertSame(NoOpSpeciesSuggester.INSTANCE, NoOpSpeciesSuggester.INSTANCE)
    }

    // ------------------------------------------------------------------
    // Interface contract tests
    // ------------------------------------------------------------------

    @Test
    fun `interface can be implemented with any suggester`() {
        val suggester: SpeciesSuggester = NoOpSpeciesSuggester()
        val result = suggester.suggest(makeMeasurement(), sampleSpecies)
        assertNotNull(result)
        assertTrue(result.isEmpty())
    }

    @Test
    fun `custom suggester that returns a list does not exceed MAX_SUGGESTIONS`() {
        // Test that even if an implementation returns too many, we document the contract.
        val customSuggester: SpeciesSuggester = object : SpeciesSuggester {
            override fun suggest(
                measurement: FishMeasurement,
                availableSpecies: List<SpeciesRule>,
            ): List<SpeciesSuggestion> {
                // This is a contract test — implementations SHOULD cap at MAX_SUGGESTIONS
                val suggestions = availableSpecies.map {
                    SpeciesSuggestion(species = it, confidence = 0f, rationale = "test")
                }
                return suggestions.take(SpeciesSuggester.MAX_SUGGESTIONS)
            }
        }
        val result = customSuggester.suggest(makeMeasurement(), sampleSpecies)
        assertTrue(result.size <= SpeciesSuggester.MAX_SUGGESTIONS)
    }

    // ------------------------------------------------------------------
    // SpeciesSuggestion data class
    // ------------------------------------------------------------------

    @Test
    fun `SpeciesSuggestion confidence is clamped conceptually`() {
        val s = SpeciesSuggestion(
            species = sampleSpecies[0],
            confidence = 0.75f,
            rationale = "Based on length histogram match",
        )
        assertEquals(0.75f, s.confidence)
        assertEquals("Based on length histogram match", s.rationale)
        assertEquals("Oil sardine", s.species.commonName)
    }

    @Test
    fun `SpeciesSuggestion confidence can be zero`() {
        val s = SpeciesSuggestion(sampleSpecies[0], 0f, "no model available")
        assertEquals(0f, s.confidence)
    }
}