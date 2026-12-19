package com.example.catchcheck.measurement

/**
 * Measurement conventions define how the length is computed from endpoints.
 * Each species rule references one convention. The default is straight-line
 * total length (Euclidean distance from nose tip to tail tip).
 */
enum class MeasurementConvention(
    val id: String,
    val displayName: String,
    val description: String,
) {
    /** Straight-line Euclidean distance from nose tip to tail tip. */
    STRAIGHT_LINE_TOTAL(
        id = "straight-total",
        displayName = "Total Length (straight line)",
        description = "Euclidean distance from nose tip to tail tip along the straight line connecting the two endpoints.",
    ),

    /** Fork length: nose tip to fork of caudal fin. */
    FORK_LENGTH(
        id = "fork-length",
        displayName = "Fork Length",
        description = "Nose tip to the fork of the caudal fin.",
    ),

    /** Standard length: nose tip to end of hypural plate (caudal peduncle). */
    STANDARD_LENGTH(
        id = "standard-length",
        displayName = "Standard Length",
        description = "Nose tip to the posterior end of the hypural plate (caudal peduncle).",
    );

    companion object {
        val DEFAULT = STRAIGHT_LINE_TOTAL

        fun fromId(id: String): MeasurementConvention =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
