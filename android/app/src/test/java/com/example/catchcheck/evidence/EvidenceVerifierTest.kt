package com.example.catchcheck.evidence

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

/**
 * Pure-JVM unit tests for [EvidenceVerifier].
 *
 * All four failure cases from the spec are tested:
 * 1. Edited measurement → verification fails
 * 2. Edited species → verification fails
 * 3. Invalid signature → verification fails
 * 4. Altered payload → verification fails
 *
 * Tests also cover: valid round-trip, canonical determinism, malformed input,
 * image hash mismatch, and unpacking edge cases.
 *
 * No Android dependency — keys are generated in-memory on the host JVM.
 */
class EvidenceVerifierTest {

    private lateinit var keyPair: KeyPair
    private lateinit var baseRecord: EvidenceRecord

    @Before
    fun setUp() {
        // Generate an in-memory EC P-256 key-pair for signing test payloads.
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        keyPair = kpg.generateKeyPair()

        baseRecord = EvidenceRecord(
            recordId = "EVI-TEST01",
            timestamp = 1700000000000L,
            batchId = "BATCH-TEST",
            species = "Sardine",
            lengthCm = 15.2,
            convention = "straight-total",
            calibrationProfileId = "CAL-TEST99",
            rulesetId = "kerala-mls-2015-cmfri-2014-v1",
            rulesetStatus = "SOURCE-REFERENCED, CURRENCY NOT VERIFIED",
            appVersion = "1.0",
            imageHash = "",
            keyId = "test-key-alias",
        )
    }

    // ---- Helper: sign a record with the in-memory key and return a packed QR string ----

    private fun signAndPack(record: EvidenceRecord): String {
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(keyPair.getPrivate())
        sig.update(record.toCanonicalJson())
        val sigBytes = sig.sign()
        val sigB64 = Base64.getEncoder().encodeToString(sigBytes)
        val pubB64 = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded())
        return SignedQrPayload.pack(record, sigB64, pubB64)
    }

    // ========================================================================
    // Positive: valid record verifies
    // ========================================================================

    @Test
    fun `valid signed record verifies successfully`() {
        val packed = signAndPack(baseRecord)
        val result = EvidenceVerifier.verify(packed)
        assertTrue("Valid record must verify", result.valid)
        assertEquals(3, result.checks.size) // unpack, round-trip, signature
        result.checks.forEach { assertTrue("check '${it.name}' must pass", it.passed) }
        assertNotNull(result.record)
        assertEquals("Sardine", result.record!!.species)
        assertEquals(15.2, result.record!!.lengthCm, 1e-9)
    }

    @Test
    fun `round trip preserves canonical bytes`() {
        val original = baseRecord.toCanonicalJson()
        val reparsed = EvidenceRecord.fromCanonicalJson(original.toString(Charsets.UTF_8))!!
        val reserialised = reparsed.toCanonicalJson()
        assertArrayEquals("Canonical round-trip must be byte-identical", original, reserialised)
    }

    // ========================================================================
    // Failure 1: Edited measurement → verification fails
    // ========================================================================

    @Test
    fun `edited measurement — length changed — fails verification`() {
        val packed = signAndPack(baseRecord)

        // Tamper: change the length
        val tampered = baseRecord.copy(lengthCm = 99.9)
        val tamperedPacked = signAndPack(tampered) // signs honestly with tampered data

        // Verify the original packed QR against the tampered record's expectation:
        // The original payload won't verify with the tampered record's signature
        val unpacked = SignedQrPayload.unpack(packed)!!
        val tamperedUnpacked = SignedQrPayload.unpack(tamperedPacked)!!

        // Cross-verify: use original signature on tampered payload → must fail
        val crossedPayload = SignedQrPayload(tamperedUnpacked.record, unpacked.signatureBase64, unpacked.publicKeyBase64)
        assertFalse(
            "Signature from original payload must not verify tampered payload",
            EvidenceVerifier.verifySignature(crossedPayload)
        )
    }

    @Test
    fun `edited measurement — changed length — full verify fails`() {
        val packed = signAndPack(baseRecord)
        // Replace the length in the packed text by string manipulation.
        val tampered = packed.replace("\"lengthCm\":15.2", "\"lengthCm\":99.9")
        val result = EvidenceVerifier.verify(tampered)
        assertFalse("Tampered payload must fail verification", result.valid)
        val sigCheck = result.checks.find { it.name == "signature" }
        assertNotNull(sigCheck)
        assertFalse("Signature check must fail", sigCheck!!.passed)
    }

    // ========================================================================
    // Failure 2: Edited species → verification fails
    // ========================================================================

    @Test
    fun `edited species — changed common name — fails verification`() {
        val packed = signAndPack(baseRecord)
        val tampered = packed.replace("\"Sardine\"", "\"Tuna\"")
        val result = EvidenceVerifier.verify(tampered)
        assertFalse("Species-altered payload must fail verification", result.valid)
        val sigCheck = result.checks.find { it.name == "signature" }
        assertNotNull(sigCheck)
        assertFalse("Signature check must fail", sigCheck!!.passed)
    }

    @Test
    fun `edited species field changed in record fails cross-verification`() {
        val packed = signAndPack(baseRecord)
        val unpacked = SignedQrPayload.unpack(packed)!!

        // Build a payload with different species but the original signature
        val differentSpecies = baseRecord.copy(species = "Mackerel")
        val crossed = SignedQrPayload(differentSpecies, unpacked.signatureBase64, unpacked.publicKeyBase64)
        assertFalse(
            "Signature must not verify when species is changed",
            EvidenceVerifier.verifySignature(crossed)
        )
    }

    // ========================================================================
    // Failure 3: Invalid signature → verification fails
    // ========================================================================

    @Test
    fun `invalid signature — random bytes — fails verification`() {
        val packed = signAndPack(baseRecord)
        val unpacked = SignedQrPayload.unpack(packed)!!

        // Replace signature with 64 random bytes (valid DER would be longer, but should still fail)
        val badSig = Base64.getEncoder().encodeToString(ByteArray(64) { (it * 7).toByte() })
        val badPayload = SignedQrPayload(unpacked.record, badSig, unpacked.publicKeyBase64)
        assertFalse(
            "Random signature must not verify",
            EvidenceVerifier.verifySignature(badPayload)
        )
    }

    @Test
    fun `invalid signature — empty — fails verification`() {
        val packed = signAndPack(baseRecord)
        val unpacked = SignedQrPayload.unpack(packed)!!
        val badPayload = SignedQrPayload(unpacked.record, "", unpacked.publicKeyBase64)
        assertFalse(
            "Empty signature must not verify",
            EvidenceVerifier.verifySignature(badPayload)
        )
    }

    @Test
    fun `invalid signature — wrong key — fails verification`() {
        val packed = signAndPack(baseRecord)

        // Generate a second key-pair
        val kpg2 = KeyPairGenerator.getInstance("EC")
        kpg2.initialize(ECGenParameterSpec("secp256r1"))
        val kp2 = kpg2.generateKeyPair()

        // Sign with key-pair 2 but present the public key from key-pair 1
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(kp2.getPrivate())
        sig.update(baseRecord.toCanonicalJson())
        val wrongSigB64 = Base64.getEncoder().encodeToString(sig.sign())
        val pubB64FromKp1 = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded())

        val crossed = SignedQrPayload(baseRecord, wrongSigB64, pubB64FromKp1)
        assertFalse(
            "Signature made with wrong key must not verify against the other key",
            EvidenceVerifier.verifySignature(crossed)
        )
    }

    // ========================================================================
    // Failure 4: Altered payload → verification fails
    // ========================================================================

    @Test
    fun `altered payload — garbled JSON — fails unpacking`() {
        val packed = signAndPack(baseRecord)
        // Insert garbage in the middle of the JSON section
        val garbled = packed.replace("\"batchId\"", "\"XYZ_GARBAGE_INSERTED_HERE\"")
        val result = EvidenceVerifier.verify(garbled)
        assertFalse("Garbled payload must fail", result.valid)
        val unpackCheck = result.checks.find { it.name == "unpack" }
        assertNotNull(unpackCheck)
        // Garbled JSON may still unpack (if the section structure is intact)
        // but the canonical round-trip or signature will break
    }

    @Test
    fun `altered payload — extra field — fails canonical round-trip`() {
        val packed = signAndPack(baseRecord)
        // Insert an extra field into the canonical JSON
        val tamperedJson = packed.replace(
            "\"appVersion\":\"1.0\"",
            "\"appVersion\":\"1.0\",\"extraField\":\"injected\""
        )
        val result = EvidenceVerifier.verify(tamperedJson)
        // This should fail because the canonical round trip will strip the extra field,
        // causing signature mismatch, OR the JSON will have the extra field and
        // deserialization will succeed, but re-serialization will drop it → round-trip fails.
        assertFalse("Payload with extra field must fail verification", result.valid)
    }

    @Test
    fun `altered payload — removed field — fails verification`() {
        val packed = signAndPack(baseRecord)
        // Remove the calibrationProfileId field
        val tampered = packed.replace("\"calibrationProfileId\":\"CAL-TEST99\",", "")
        val result = EvidenceVerifier.verify(tampered)
        // Removing a field means the JSON won't have the required key → may fail unpack or round-trip
        assertFalse("Payload with missing field must fail verification", result.valid)
    }

    @Test
    fun `altered payload — changed calibration ID — fails signature`() {
        val packed = signAndPack(baseRecord)
        val tampered = packed.replace("\"CAL-TEST99\"", "\"CAL-HACKED\"")
        val result = EvidenceVerifier.verify(tampered)
        assertFalse("Calibration-altered payload must fail", result.valid)
        val sigCheck = result.checks.find { it.name == "signature" }
        assertNotNull(sigCheck)
        assertFalse("Signature check must fail", sigCheck!!.passed)
    }

    // ========================================================================
    // Malformed input
    // ========================================================================

    @Test
    fun `empty string fails verification`() {
        val result = EvidenceVerifier.verify("")
        assertFalse("Empty string must fail", result.valid)
        val unpack = result.checks.find { it.name == "unpack" }
        assertNotNull(unpack)
        assertFalse("Unpack must fail for empty string", unpack!!.passed)
        assertNull(result.record)
    }

    @Test
    fun `random text fails verification`() {
        val result = EvidenceVerifier.verify("not a valid QR payload at all")
        assertFalse("Random text must fail", result.valid)
        assertNull(result.record)
    }

    @Test
    fun `only JSON without signature sections fails`() {
        val json = baseRecord.toCanonicalJson().toString(Charsets.UTF_8)
        val result = EvidenceVerifier.verify(json) // missing delimiters
        assertFalse("JSON-only must fail unpacking", result.valid)
    }

    @Test
    fun `malformed base64 signature fails`() {
        val unpacked = SignedQrPayload.unpack(signAndPack(baseRecord))!!
        val badSig = SignedQrPayload(unpacked.record, "!!!not-valid-base64!!!", unpacked.publicKeyBase64)
        assertFalse("Malformed base64 must fail",
            EvidenceVerifier.verifySignature(badSig))
    }

    @Test
    fun `malformed base64 public key fails`() {
        val json = baseRecord.toCanonicalJson().toString(Charsets.UTF_8)
        val packed = "${json}\n----\nAAAA\n----\n!!!badkey!!!"
        val result = EvidenceVerifier.verify(packed)
        assertFalse("Bad public key must fail", result.valid)
    }

    // ========================================================================
    // Image hash
    // ========================================================================

    @Test
    fun `image hash mismatch fails check`() {
        val recordWithHash = baseRecord.copy(
            imageHash = EvidenceRecord.computeImageHash("fish-photo".toByteArray())
        )
        val differentImage = "different-photo".toByteArray()
        assertFalse(
            "Image hash must not match different image",
            EvidenceVerifier.checkImageHash(recordWithHash, differentImage)
        )
    }

    @Test
    fun `image hash matches identical bytes`() {
        val image = "fish-photo-12345".toByteArray()
        val hash = EvidenceRecord.computeImageHash(image)
        val record = baseRecord.copy(imageHash = hash)
        assertTrue(
            "Image hash must match identical bytes",
            EvidenceVerifier.checkImageHash(record, image)
        )
    }

    @Test
    fun `empty image hash with no bytes passes silently`() {
        val packed = signAndPack(baseRecord) // imageHash is ""
        val result = EvidenceVerifier.verify(packed, expectedImageBytes = null)
        assertTrue("Empty image hash with no bytes must pass", result.valid)
        // No image-hash check should be present
        val imgCheck = result.checks.find { it.name == "image-hash" }
        assertNull("No image-hash check when expectedImageBytes is null", imgCheck)
    }

    // ========================================================================
    // Deterministic canonical JSON
    // ========================================================================

    @Test
    fun `same record produces identical canonical bytes`() {
        val a = baseRecord.toCanonicalJson()
        val b = baseRecord.toCanonicalJson()
        assertArrayEquals("Canonical output must be deterministic", a, b)
    }

    @Test
    fun `canonical hash is deterministic`() {
        val a = baseRecord.canonicalHash()
        val b = baseRecord.canonicalHash()
        assertEquals("Hash must be deterministic", a, b)
    }

    @Test
    fun `different records produce different canonical bytes`() {
        val a = baseRecord.toCanonicalJson()
        val b = baseRecord.copy(species = "Different").toCanonicalJson()
        assertFalse("Different records must produce different JSON", a.contentEquals(b))
    }

    // ========================================================================
    // Unpack edge cases
    // ========================================================================

    @Test
    fun `unpack handles missing delimiter`() {
        val packed = "${baseRecord.toCanonicalJson().toString(Charsets.UTF_8)}"
        assertNull(SignedQrPayload.unpack(packed))
    }

    @Test
    fun `unpack handles too many delimiters`() {
        val tooMany = "a\n----\nb\n----\nc\n----\nd"
        assertNull(SignedQrPayload.unpack(tooMany))
    }

    // ========================================================================
    // computeImageHash
    // ========================================================================

    @Test
    fun `computeImageHash returns empty for empty array`() {
        assertEquals("", EvidenceRecord.computeImageHash(ByteArray(0)))
    }

    @Test
    fun `computeImageHash returns empty for null`() {
        assertEquals("", EvidenceRecord.computeImageHash(null))
    }

    @Test
    fun `computeImageHash produces 64 hex chars for SHA-256`() {
        val hash = EvidenceRecord.computeImageHash("test".toByteArray())
        assertEquals(64, hash.length)
        assertTrue(hash.all { it in "0123456789abcdef" })
    }
}
