package com.example.catchcheck.evidence

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.example.catchcheck.batch.BatchRecord
import com.example.catchcheck.measurement.FishMeasurement
import com.example.catchcheck.species.ScreeningVerdict
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exports a batch as a ZIP evidence pack.
 *
 * Pack contents:
 *  - images/{recordId}_original.png    — original photo, GPS/EXIF stripped
 *  - images/{recordId}_rectified.png   — rectified mat image
 *  - records.csv                       — one row per fish
 *  - records.json                      — one JSON object per fish
 *  - evidence/{recordId}_signed.json   — canonical signed record JSON
 *  - evidence/{recordId}_signature.bin — DER signature bytes
 *  - evidence/{recordId}_public.pem    — X.509 public key (base64, one line)
 *  - evidence/{recordId}_qr.png        — QR code PNG of the packed payload
 *  - manifest.json                     — SHA-256 hash of every file in the pack
 *  - README.txt                        — explanation of what the pack is
 */
object EvidenceExporter {

    private const val TAG = "EvidenceExporter"
    private const val HASH_ALGORITHM = "SHA-256"

    /** Result of an export attempt. */
    data class ExportResult(
        val zipFile: File,
        val fileCount: Int,
        val recordCount: Int,
    )

    /** Summary record for CSV / JSON rows. */
    data class EvidencePackRecord(
        val recordId: String,
        val timestamp: Long,
        val species: String,
        val lengthCm: Double,
        val convention: String,
        val verdict: String,
        val marginCm: Double,
        val calibrationProfileId: String,
        val rulesetId: String,
        val rulesetStatus: String,
        val appVersion: String,
        val imageHash: String,
    )

    /**
     * Export a batch to a ZIP file in the app cache directory.
     *
     * @param context    application or activity context.
     * @param records    the batch records to export.
     * @return [ExportResult] on success, or throws on failure.
     * @throws IllegalStateException if the batch is empty.
     */
    fun export(context: Context, records: List<BatchRecord>): ExportResult {
        if (records.isEmpty()) {
            throw IllegalStateException("Cannot export empty batch.")
        }

        val appVersion = try {
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pkgInfo.versionName ?: "1.0"
        } catch (_: PackageManager.NameNotFoundException) {
            "1.0"
        }

        val exportDir = File(context.cacheDir, "evidence_exports")
        if (!exportDir.exists()) exportDir.mkdirs()

        val batchId = "BATCH-${System.currentTimeMillis()}"
        val packDir = File(exportDir, batchId)
        if (!packDir.exists()) packDir.mkdirs()

        val imagesDir = File(packDir, "images")
        imagesDir.mkdirs()
        val evidenceDir = File(packDir, "evidence")
        evidenceDir.mkdirs()

        // Build per-fish records and collect files for manifest.
        val packRecords = mutableListOf<EvidencePackRecord>()
        val manifestEntries = mutableListOf<Pair<String, String>>() // (relativePath, sha256)

        // Ensure signing key exists
        if (!EvidenceSigner.isKeyAvailable() && !EvidenceSigner.ensureKeyExists()) {
            throw IllegalStateException("Cannot create or access signing key.")
        }

        for (record in records) {
            val m = record.measurement
            // Copy and strip image files
            val originalHash = copyImageStripExif(
                context, m, "original", imagesDir, m.measurementId,
            )
            val rectifiedHash = copyImageStripExif(
                context, m, "rectified", imagesDir, m.measurementId,
            )
            if (rectifiedHash.isEmpty()) {
                Log.w(TAG, "Rectified image not found for ${m.measurementId} — export pack will not include the rectified view.")
            }

            // Build pack record
            val verdictLabel = when (record.verdict) {
                ScreeningVerdict.ABOVE -> "Above"
                ScreeningVerdict.BELOW -> "Below"
                ScreeningVerdict.REVIEW -> "Review"
            }
            val packRecord = EvidencePackRecord(
                recordId = m.measurementId,
                timestamp = m.timestamp,
                species = record.commonName,
                lengthCm = m.lengthCm,
                convention = m.convention.id,
                verdict = verdictLabel,
                marginCm = record.marginCm,
                calibrationProfileId = m.calibrationId,
                rulesetId = record.rulesetVersion,
                rulesetStatus = record.species.rulesetStatus,
                appVersion = appVersion,
                imageHash = originalHash,
            )
            packRecords.add(packRecord)

            // Generate signed evidence
            val evRecord = EvidenceRecord(
                recordId = "EVI-" + m.measurementId.takeLast(8).uppercase(),
                timestamp = m.timestamp,
                batchId = batchId,
                species = record.commonName,
                lengthCm = m.lengthCm,
                convention = m.convention.id,
                calibrationProfileId = m.calibrationId,
                rulesetId = record.rulesetVersion,
                rulesetStatus = record.species.rulesetStatus,
                appVersion = appVersion,
                imageHash = originalHash,
                keyId = EvidenceSigner.keyId(),
            )
            val canonicalBytes = evRecord.toCanonicalJson()

            // Sign
            val sigBytes = EvidenceSigner.sign(canonicalBytes)
                ?: throw IllegalStateException("Signing failed for ${m.measurementId}")
            val pubKeyBytes = EvidenceSigner.getPublicKeyEncoded()
                ?: throw IllegalStateException("Could not export public key.")
            val signatureB64 = java.util.Base64.getEncoder().encodeToString(sigBytes)
            val publicKeyB64 = java.util.Base64.getEncoder().encodeToString(pubKeyBytes)

            // Write signed evidence files
            val signedJson = File(evidenceDir, "${m.measurementId}_signed.json")
            signedJson.writeBytes(canonicalBytes)
            val sigFile = File(evidenceDir, "${m.measurementId}_signature.bin")
            sigFile.writeBytes(sigBytes)
            val pubFile = File(evidenceDir, "${m.measurementId}_public.pem")
            pubFile.writeText(publicKeyB64)

            // Generate QR PNG
            val packed = SignedQrPayload.pack(evRecord, signatureB64, publicKeyB64)
            val qrBitmap = QrCodeGenerator.generate(packed, 512)
                ?: throw IllegalStateException("QR generation failed for ${m.measurementId}.")
            val qrFile = File(evidenceDir, "${m.measurementId}_qr.png")
            FileOutputStream(qrFile).use { out ->
                qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            qrBitmap.recycle()
        }

        // Write records.csv
        val csvFile = File(packDir, "records.csv")
        BufferedWriter(OutputStreamWriter(FileOutputStream(csvFile), Charsets.UTF_8)).use { w ->
            w.write("recordId,timestamp,iso8601,species,lengthCm,convention,verdict,marginCm," +
                "calibrationProfileId,rulesetId,rulesetStatus,appVersion,imageHash")
            w.newLine()
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            for (pr in packRecords) {
                w.write("${pr.recordId},${pr.timestamp},${sdf.format(Date(pr.timestamp))}," +
                    "${escapeCsv(pr.species)},${pr.lengthCm},${pr.convention}," +
                    "${pr.verdict},${pr.marginCm},${pr.calibrationProfileId}," +
                    "${pr.rulesetId},${escapeCsv(pr.rulesetStatus)},${pr.appVersion},${pr.imageHash}")
                w.newLine()
            }
        }

        // Write records.json
        val jsonFile = File(packDir, "records.json")
        val jsonArray = JSONArray()
        for (pr in packRecords) {
            val obj = JSONObject()
            obj.put("recordId", pr.recordId)
            obj.put("timestamp", pr.timestamp)
            obj.put("species", pr.species)
            obj.put("lengthCm", pr.lengthCm)
            obj.put("convention", pr.convention)
            obj.put("verdict", pr.verdict)
            obj.put("marginCm", pr.marginCm)
            obj.put("calibrationProfileId", pr.calibrationProfileId)
            obj.put("rulesetId", pr.rulesetId)
            obj.put("rulesetStatus", pr.rulesetStatus)
            obj.put("appVersion", pr.appVersion)
            obj.put("imageHash", pr.imageHash)
            jsonArray.put(obj)
        }
        jsonFile.writeText(jsonArray.toString(2), Charsets.UTF_8)

        // Write README.txt
        val readmeFile = File(packDir, "README.txt")
        readmeFile.writeText(buildReadme(), Charsets.UTF_8)

        // Build manifest — hash every file in the pack directory tree.
        val fileList = packDir.walkTopDown().filter { it.isFile }.toList().sortedBy { it.relativeTo(packDir).path }
        val manifestObj = JSONObject()
        val filesArray = JSONArray()
        var fileCount = 0
        for (f in fileList) {
            val relPath = f.relativeTo(packDir).path.replace('\\', '/')
            val hash = sha256Hex(f.readBytes())
            val entry = JSONObject()
            entry.put("path", relPath)
            entry.put("sha256", hash)
            filesArray.put(entry)
            fileCount++
        }
        manifestObj.put("batchId", batchId)
        manifestObj.put("exportedAt", System.currentTimeMillis())
        manifestObj.put("recordCount", packRecords.size)
        manifestObj.put("fileCount", fileCount)
        manifestObj.put("appVersion", appVersion)
        manifestObj.put("files", filesArray)
        val manifestFile = File(packDir, "manifest.json")
        manifestFile.writeText(manifestObj.toString(2), Charsets.UTF_8)

        // Zip
        val zipFile = File(exportDir, "${batchId}.zip")
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            for (f in fileList) {
                val relPath = f.relativeTo(packDir).path.replace('\\', '/')
                zos.putNextEntry(ZipEntry(relPath))
                zos.write(f.readBytes())
                zos.closeEntry()
            }
            // Include manifest
            zos.putNextEntry(ZipEntry("manifest.json"))
            zos.write(manifestFile.readBytes())
            zos.closeEntry()
        }

        // Clean up temp pack directory
        packDir.deleteRecursively()

        Log.i(TAG, "Exported ${packRecords.size} records to ${zipFile.absolutePath} (${zipFile.length()} bytes)")
        return ExportResult(zipFile, fileCount + 1, packRecords.size)
    }

    /**
     * Build the content for README.txt in the evidence pack.
     */
    private fun buildReadme(): String {
        return """
CatchCheck Evidence Pack
========================

This ZIP contains a screening record exported from the CatchCheck prototype
application (Android). It is intended for review and offline verification,
NOT as a legal determination of fish size or compliance.

Contents:
  images/          — original and rectified mat photos per fish (GPS/location stripped)
  records.csv      — one row per fish in the batch
  records.json     — machine-readable version of records.csv
  evidence/        — per-fish signed evidence: canonical JSON, ECDSA P-256 signature,
                     X.509 public key, and QR code
  manifest.json    — SHA-256 hashes of every file in this pack
  README.txt       — this file

Thresholds: The Minimum Legal Size (MLS) thresholds are SOURCE-REFERENCED from
Kerala G.O.(P) No.40/15/F&PD (2015) and CMFRI MLS guidance (2014). CURRENCY
HAS NOT BEEN VERIFIED — the current legal order may differ. This is a screening
aid, not a legal determination.

Measurement accuracy: Measurements in this prototype have NOT been validated
against tape measurements or certified standards. They are provisional estimates.

How to verify:
  - Open the Verify screen in the CatchCheck app
  - Scan the QR code from evidence/{recordId}_qr.png
  - The verifier checks: payload integrity, ECDSA P-256 signature, schema
    completeness, and image hash (when the image is present)
  - Verification requires the same public key; pre-distribution of trusted
    keys is not yet implemented in this version

No personal data, no phone number, and no GPS location are included.
No network access is required to verify — only the ZIP files and the app.

App version: CatchCheck prototype v1.0
""".trimIndent()
    }

    // ---- Internal helpers --------------------------------------------------------

    /**
     * Copy an image file from app-private storage to the images directory,
     * stripping all EXIF/GPS metadata. Returns the SHA-256 hex digest of
     * the stripped image, or "" if the source file does not exist.
     */
    private fun copyImageStripExif(
        context: Context,
        measurement: FishMeasurement,
        suffix: String,
        destDir: File,
        outputBase: String,
    ): String {
        val srcFile = File(context.filesDir, "measurements/${measurement.measurementId}_$suffix.png")
        val destFile = File(destDir, "${outputBase}_$suffix.png")

        if (!srcFile.exists()) return ""

        // Decode and re-encode to strip EXIF.
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = BitmapFactory.decodeFile(srcFile.absolutePath, opts)
            ?: return ""

        val bos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, bos)
        bitmap.recycle()

        val strippedBytes = bos.toByteArray()
        destFile.writeBytes(strippedBytes)
        return sha256Hex(strippedBytes)
    }

    /** SHA-256 hex digest. */
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance(HASH_ALGORITHM)
        val hash = digest.digest(bytes)
        return hash.joinToString("") { "%02x".format(it) }
    }

    /** Escape a field for CSV — wrap in quotes if it contains comma or quote. */
    private fun escapeCsv(s: String): String {
        return if (s.contains(",") || s.contains("\"")) {
            "\"${s.replace("\"", "\"\"")}\""
        } else s
    }
}
