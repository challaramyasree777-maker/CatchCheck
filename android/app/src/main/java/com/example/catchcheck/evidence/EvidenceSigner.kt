package com.example.catchcheck.evidence

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Android Keystore-backed ECDSA P-256 / SHA-256 signing.
 *
 * Generates (or retrieves) a single key-pair identified by [KEY_ALIAS].
 * StrongBox is requested when the device supports it, falling back to
 * software-backed TEE if not.
 *
 * The signer itself is Android-dependent. Verification tests use
 * [EvidenceVerifier] with in-memory key-pairs and therefore run on the
 * pure JVM.
 */
object EvidenceSigner {

    private const val TAG = "EvidenceSigner"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "catchcheck_ecdsa_p256"
    private const val EC_CURVE = "secp256r1" // P-256
    private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"

    /**
     * Ensure a signing key exists in the Android Keystore. If the key already
     * exists this is a no-op. Call once during app startup or before the first
     * sign operation.
     *
     * @return true if the key was created or already present; false on failure.
     */
    @Synchronized
    fun ensureKeyExists(): Boolean {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
        ks.load(null)
        if (ks.containsAlias(KEY_ALIAS)) {
            Log.d(TAG, "Key '$KEY_ALIAS' already exists in Android Keystore")
            return true
        }
        return tryGenerateKey()
    }

    private fun tryGenerateKey(): Boolean {
        // Attempt 1: with StrongBox (requires API 28+).
        try {
            generateKey(useStrongBox = true)
            Log.i(TAG, "ECDSA P-256 key generated with StrongBox")
            return true
        } catch (e: Exception) {
            Log.w(TAG, "StrongBox key generation failed; falling back to TEE", e)
        }
        // Attempt 2: without StrongBox.
        return try {
            generateKey(useStrongBox = false)
            Log.i(TAG, "ECDSA P-256 key generated (TEE/software)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate ECDSA key in Android Keystore", e)
            false
        }
    }

    private fun generateKey(useStrongBox: Boolean) {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec(EC_CURVE))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(false)
            .setIsStrongBoxBacked(useStrongBox)
            .build()

        val kpg = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            ANDROID_KEYSTORE,
        )
        kpg.initialize(spec)
        kpg.generateKeyPair()
    }

    // ---- Signing ------------------------------------------------------------

    /**
     * Sign [canonicalPayload] bytes with the stored key.
     *
     * @return DER-encoded signature bytes, or null if the key is unavailable.
     */
    fun sign(canonicalPayload: ByteArray): ByteArray? {
        return try {
            val privateKey = getPrivateKey() ?: return null
            val sig = Signature.getInstance(SIGNATURE_ALGORITHM)
            sig.initSign(privateKey)
            sig.update(canonicalPayload)
            sig.sign()
        } catch (e: Exception) {
            Log.e(TAG, "Signing failed", e)
            null
        }
    }

    // ---- Public key export -----------------------------------------------

    /**
     * Export the public key as X.509 SubjectPublicKeyInfo bytes (DER-encoded).
     * Returns null if the key is not available.
     */
    fun getPublicKeyEncoded(): ByteArray? {
        return try {
            getPublicKey()?.encoded
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export public key", e)
            null
        }
    }

    /**
     * The key alias identifier stored in every [EvidenceRecord.keyId].
     */
    fun keyId(): String = KEY_ALIAS

    /**
     * Returns true if the signing key is present in the Android Keystore.
     */
    fun isKeyAvailable(): Boolean {
        return try {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
            ks.load(null)
            ks.containsAlias(KEY_ALIAS)
        } catch (_: Exception) {
            false
        }
    }

    // ---- Internal -------------------------------------------------------

    private fun getPrivateKey(): PrivateKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
        ks.load(null)
        val entry = ks.getEntry(KEY_ALIAS, null) as? KeyStore.PrivateKeyEntry
        return entry?.privateKey
    }

    private fun getPublicKey(): PublicKey? {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE)
        ks.load(null)
        return ks.getCertificate(KEY_ALIAS)?.publicKey
    }
}
