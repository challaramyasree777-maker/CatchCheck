package com.example.catchcheck.evidence

import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

/**
 * Canonical, deterministic evidence record suitable for cryptographic signing.
 *
 * Every field is included in the canonical JSON serialisation so that ANY change —
 * even reordering or trivial whitespace — produces a different hash and breaks
 * the signature check. No personal data or location is stored here.
 */
data class EvidenceRecord(
    /** Stable unique record identifier. */
    val recordId: String = "EVI-" + UUID.randomUUID().toString().take(8).uppercase(),

    /** UTC epoch-millis device-reported timestamp (NOT independently trusted). */
    val timestamp: Long,

    /** Optional batch identifier grouping observations from one capture session. */
    val batchId: String,

    /** Common name of the species. */
    val species: String,

    /** Measured length in centimetres. */
    val lengthCm: Double,

    /** Measurement convention ID ("straight-total", "fork-length", etc.). */
    val convention: String,

    /** Calibration profile ID used for this measurement. */
    val calibrationProfileId: String,

    /** Ruleset version used for the screening. */
    val rulesetId: String,

    /** Ruleset review status ("SOURCE-REFERENCED, CURRENCY NOT VERIFIED" for the prototype). */
    val rulesetStatus: String,

    /** Application version at the time the record was created. */
    val appVersion: String,

    /** SHA-256 hex digest of the source image, or "" when no image is stored. */
    val imageHash: String,

    /** Identifier of the signing key (from Android Keystore alias). */
    val keyId: String,
) {
    companion object {
        /** Label that MUST appear in any UI that displays a verification result. */
        const val VERIFICATION_LABEL =
            "The signature proves record integrity, not that the physical measurement " +
            "is true. Signer identity requires trusted public-key distribution."

        private const val ALGORITHM = "SHA-256"

        /** Field names in canonical order — MUST be kept sorted. */
        private val FIELD_NAMES = listOf(
            "appVersion",
            "batchId",
            "calibrationProfileId",
            "convention",
            "imageHash",
            "keyId",
            "lengthCm",
            "recordId",
            "rulesetId",
            "rulesetStatus",
            "species",
            "timestamp",
        )

        /** Hash algorithm used for the image digest. */
        const val IMAGE_HASH_ALGORITHM = "SHA-256"

        /**
         * Compute the SHA-256 hex digest of [imageBytes]. An empty array or
         * null returns an empty string.
         */
        fun computeImageHash(imageBytes: ByteArray?): String {
            if (imageBytes == null || imageBytes.isEmpty()) return ""
            val digest = MessageDigest.getInstance(IMAGE_HASH_ALGORITHM)
            val hash = digest.digest(imageBytes)
            return hash.joinToString("") { "%02x".format(it) }
        }
    }

    // ---- Canonical serialisation --------------------------------------------

    /**
     * Deterministic canonical JSON bytes — sorted keys, no pretty-printing,
     * no trailing whitespace, UTF-8 encoded. This is the exact byte-sequence
     * that is hashed and signed.
     */
    fun toCanonicalJson(): ByteArray {
        val obj = JSONObject()
        // Insert in sorted-key order so every build of the JSON is identical.
        FIELD_NAMES.forEach { name ->
            when (name) {
                "appVersion"            -> obj.put(name, appVersion)
                "batchId"               -> obj.put(name, batchId)
                "calibrationProfileId"  -> obj.put(name, calibrationProfileId)
                "convention"            -> obj.put(name, convention)
                "imageHash"             -> obj.put(name, imageHash)
                "keyId"                 -> obj.put(name, keyId)
                "lengthCm"              -> obj.put(name, lengthCm)
                "recordId"              -> obj.put(name, recordId)
                "rulesetId"             -> obj.put(name, rulesetId)
                "rulesetStatus"         -> obj.put(name, rulesetStatus)
                "species"               -> obj.put(name, species)
                "timestamp"             -> obj.put(name, timestamp)
            }
        }
        // JSONObject.toString() produces compact output with sorted keys
        // (ORJSONObject insertion order on API 28+, which matches FIELD_NAMES order).
        return obj.toString().toByteArray(Charsets.UTF_8)
    }

    /** SHA-256 hex digest of [toCanonicalJson] bytes. */
    fun canonicalHash(): String {
        val digest = MessageDigest.getInstance(ALGORITHM)
        val hash = digest.digest(toCanonicalJson())
        return hash.joinToString("") { "%02x".format(it) }
    }

    // ---- Human-readable summary ---------------------------------------------

    /** Single-line summary for UI display. */
    fun summary(): String = "$species ${"%.1f".format(lengthCm)} cm · $convention"
}

/**
 * The compact bundle that goes into a QR code: canonical payload,
 * ECDSA signature bytes (DER-encoded), and the signer's public key
 * (X.509 SubjectPublicKeyInfo, base64).
 */
data class SignedQrPayload(
    val record: EvidenceRecord,
    /** DER-encoded ECDSA P-256 signature bytes, base64-encoded. */
    val signatureBase64: String,
    /** X.509 SubjectPublicKeyInfo bytes, base64-encoded. */
    val publicKeyBase64: String,
    /**
     * The raw payload JSON as it appeared in the QR code, before canonical
     * re-serialisation. Used to detect extra/missing fields, whitespace
     * changes, and key reordering.
     */
    val rawPayloadJson: String = record.toCanonicalJson().toString(Charsets.UTF_8),
) {
    companion object {
        private const val DELIMITER = "\n----\n"

        /**
         * Pack into a single string suitable for a QR code.
         *
         * Format (three sections separated by "----"):
         *   canonical-json
         *   ----
         *   base64-signature
         *   ----
         *   base64-public-key
         */
        fun pack(record: EvidenceRecord, signatureBase64: String, publicKeyBase64: String): String {
            return "${record.toCanonicalJson().toString(Charsets.UTF_8)}$DELIMITER$signatureBase64$DELIMITER$publicKeyBase64"
        }

        /**
         * Unpack a packed QR string. Returns null if the format is unrecognised.
         *
         * The [SignedQrPayload.rawPayloadJson] is set to the original payload
         * text so that the verifier can detect extra/unknown fields.
         */
        fun unpack(packed: String): SignedQrPayload? {
            try {
                val parts = packed.split(DELIMITER)
                if (parts.size != 3) return null

                val payloadJson = parts[0].trim()
                val signatureB64 = parts[1].trim()
                val publicKeyB64 = parts[2].trim()

                if (payloadJson.isEmpty() || signatureB64.isEmpty() || publicKeyB64.isEmpty()) {
                    return null
                }

                val record = EvidenceRecord.fromCanonicalJson(payloadJson) ?: return null
                return SignedQrPayload(record, signatureB64, publicKeyB64, rawPayloadJson = payloadJson)
            } catch (_: Exception) {
                return null
            }
        }
    }

    /**
     * The canonical JSON bytes that the signature was computed over.
     * This is always the re-serialised canonical form, never the raw payload.
     */
    fun canonicalPayloadBytes(): ByteArray = record.toCanonicalJson()

    /** Serialise to a QR-ready string. */
    fun pack(): String = pack(record, signatureBase64, publicKeyBase64)
}

// ---- Deserialisation helpers (top-level so both the record and tests can use them) ----

/** Deserialise a canonical JSON string back to an [EvidenceRecord]. Returns null on any error. */
fun EvidenceRecord.Companion.fromCanonicalJson(json: String): EvidenceRecord? {
    return try {
        val obj = JSONObject(json)
        EvidenceRecord(
            recordId              = obj.getString("recordId"),
            timestamp             = obj.getLong("timestamp"),
            batchId               = obj.getString("batchId"),
            species               = obj.getString("species"),
            lengthCm              = obj.getDouble("lengthCm"),
            convention            = obj.getString("convention"),
            calibrationProfileId  = obj.getString("calibrationProfileId"),
            rulesetId             = obj.getString("rulesetId"),
            rulesetStatus         = obj.getString("rulesetStatus"),
            appVersion            = obj.getString("appVersion"),
            imageHash             = obj.getString("imageHash"),
            keyId                 = obj.getString("keyId"),
        )
    } catch (_: Exception) {
        null
    }
}

/**
 * Reconstruct an [EvidenceRecord] from a QR payload string. Returns null if the
 * payload is not valid JSON or is missing required fields.
 */
fun parseEvidencePayload(packedQrText: String): EvidenceRecord? {
    val unpacked = SignedQrPayload.unpack(packedQrText) ?: return null
    return unpacked.record
}
