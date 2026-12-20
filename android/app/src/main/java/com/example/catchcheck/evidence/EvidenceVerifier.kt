package com.example.catchcheck.evidence

import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Pure-JVM offline verification of signed evidence records.
 *
 * No Android dependencies — runs in unit tests on the host JVM.
 * Verification checks:
 * 1. The QR payload unpacks successfully (well-formed JSON, all required fields).
 * 2. The cryptographic signature is valid for the canonical payload bytes.
 * 3. The canonical round-trip is consistent (re-serialisation produces identical bytes).
 * 4. Optional image-hash check (when original image bytes are available).
 */
object EvidenceVerifier {

    private const val EC_ALGORITHM = "EC"
    private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"

    /** Structured result of one verification attempt. */
    data class VerificationResult(
        /** Whether EVERY check passed. */
        val valid: Boolean,
        /** Structured list of checks performed. */
        val checks: List<CheckResult>,
        /** The decoded evidence record (only present when unpacking succeeded). */
        val record: EvidenceRecord?,
    ) {
        data class CheckResult(
            val name: String,
            val passed: Boolean,
            val detail: String = "",
        )
    }

    /**
     * Verify a packed QR text.
     *
     * @param packedQrText  the full QR content (canonical JSON + signature + public key).
     * @param expectedImageBytes  optional original image bytes to check [EvidenceRecord.imageHash].
     * @return [VerificationResult] with structured check results.
     */
    fun verify(packedQrText: String, expectedImageBytes: ByteArray? = null): VerificationResult {
        val checks = mutableListOf<VerificationResult.CheckResult>()

        // 1. Unpack
        val payload = SignedQrPayload.unpack(packedQrText)
        if (payload == null) {
            checks.add(VerificationResult.CheckResult("unpack", false, "QR payload is malformed or missing required sections"))
            return VerificationResult(valid = false, checks = checks, record = null)
        }
        checks.add(VerificationResult.CheckResult("unpack", true, "QR payload structure is valid"))

        // 2. Payload integrity: raw QR text must match canonical re-serialisation.
        //    This catches extra/unknown fields, key reordering, and whitespace changes.
        val payloadIntegrityOk = checkPayloadIntegrity(payload)
        checks.add(
            if (payloadIntegrityOk)
                VerificationResult.CheckResult("payload-integrity", true, "Payload bytes match canonical form — no extra fields or tampering")
            else
                VerificationResult.CheckResult("payload-integrity", false, "Payload contains extra/unknown fields or has been re-formatted")
        )

        // 3. Cryptographic signature
        val sigOk = verifySignature(payload)
        checks.add(
            if (sigOk)
                VerificationResult.CheckResult("signature", true, "ECDSA P-256 signature is valid")
            else
                VerificationResult.CheckResult("signature", false, "Signature is INVALID — payload tampered or wrong key")
        )

        // 4. Optional image hash check
        if (expectedImageBytes != null) {
            val imageHashOk = checkImageHash(payload.record, expectedImageBytes)
            checks.add(
                if (imageHashOk)
                    VerificationResult.CheckResult("image-hash", true, "Image hash matches the stored digest")
                else
                    VerificationResult.CheckResult("image-hash", false, "Image hash does NOT match — image may have been replaced or altered")
            )
        }

        val valid = checks.all { it.passed }
        return VerificationResult(valid = valid, checks = checks, record = payload.record)
    }

    // ---- Individual checks -------------------------------------------------

    /**
     * Check that the raw payload text from the QR matches the canonical
     * re-serialisation. Any extra fields, key reordering, or whitespace
     * changes cause a mismatch.
     */
    fun checkPayloadIntegrity(payload: SignedQrPayload): Boolean {
        return try {
            val rawBytes = payload.rawPayloadJson.toByteArray(Charsets.UTF_8)
            val canonicalBytes = payload.canonicalPayloadBytes()
            rawBytes.contentEquals(canonicalBytes)
        } catch (_: Exception) {
            false
        }
    }

    /** Verify the cryptographic signature on the canonical payload. */
    fun verifySignature(payload: SignedQrPayload): Boolean {
        return try {
            val publicKey = decodePublicKey(payload.publicKeyBase64) ?: return false
            val sigBytes = Base64.getDecoder().decode(payload.signatureBase64)
            val canonicalBytes = payload.record.toCanonicalJson()

            val sig = Signature.getInstance(SIGNATURE_ALGORITHM)
            sig.initVerify(publicKey)
            sig.update(canonicalBytes)
            sig.verify(sigBytes)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Check that the canonical JSON round-trips deterministically:
     * re-serialising the parsed record produces the exact same bytes.
     * This catches field reordering, added fields, or changed whitespace.
     */
    fun checkCanonicalRoundTrip(record: EvidenceRecord): Boolean {
        return try {
            val originalJson = record.toCanonicalJson()
            val reparsed = EvidenceRecord.fromCanonicalJson(originalJson.toString(Charsets.UTF_8))
                ?: return false
            val reSerialised = reparsed.toCanonicalJson()
            originalJson.contentEquals(reSerialised)
        } catch (_: Exception) {
            false
        }
    }

    /** Check that the stored image hash matches the actual image bytes. */
    fun checkImageHash(record: EvidenceRecord, imageBytes: ByteArray): Boolean {
        val computed = EvidenceRecord.computeImageHash(imageBytes)
        return computed.isNotEmpty() && computed == record.imageHash
    }

    /** Decode a base64-encoded X.509 SubjectPublicKeyInfo to a [PublicKey]. */
    fun decodePublicKey(base64Encoded: String): PublicKey? {
        return try {
            val keyBytes = Base64.getDecoder().decode(base64Encoded)
            val keySpec = X509EncodedKeySpec(keyBytes)
            val kf = KeyFactory.getInstance(EC_ALGORITHM)
            kf.generatePublic(keySpec)
        } catch (_: Exception) {
            null
        }
    }
}
