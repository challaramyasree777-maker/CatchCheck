package com.example.catchcheck.batch

import com.example.catchcheck.measurement.FishMeasurement
import com.example.catchcheck.measurement.MeasurementConvention
import com.example.catchcheck.species.ScreeningVerdict
import com.example.catchcheck.species.SpeciesRule

/**
 * A single fish record in an inspection batch.
 *
 * Links a measurement to a species rule and its screening verdict.
 * Every record references the exact ruleset version used, so the
 * screening is reproducible.
 */
data class BatchRecord(
    /** The raw measurement (endpoints, length, calibration reference). */
    val measurement: FishMeasurement,

    /** The species this fish was identified as. */
    val species: SpeciesRule,

    /** Resolved measurement convention from [species.measurementConvention]. */
    val convention: MeasurementConvention,

    /** Three-state screening verdict. */
    val verdict: ScreeningVerdict,

    /** Ruleset version at the time of classification. */
    val rulesetVersion: String,

    /** Margin (cm) used for classification. */
    val marginCm: Double,

    /** UTC epoch-millis when this record was created. */
    val classifiedAt: Long = System.currentTimeMillis(),
) {
    val lengthCm: Double get() = measurement.lengthCm
    val speciesId: String get() = species.speciesId
    val commonName: String get() = species.commonName
    val scientificName: String get() = species.scientificName
    val measurementId: String get() = measurement.measurementId
    val calibrationId: String get() = measurement.calibrationId
}
