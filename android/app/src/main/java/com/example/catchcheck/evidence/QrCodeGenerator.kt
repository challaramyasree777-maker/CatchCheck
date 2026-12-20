package com.example.catchcheck.evidence

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.WriterException
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

/**
 * Generates QR-code bitmaps using ZXing ("Zebra Crossing"), Apache-2.0.
 *
 * The QR encodes the full [SignedQrPayload.pack] string — canonical JSON,
 * signature, and public key — so a verifier does not need network access.
 */
object QrCodeGenerator {

    private const val DEFAULT_SIZE_PX = 512
    private const val QUIET_ZONE_MODULES = 2

    /**
     * Generate a QR-code [Bitmap] for the given [text].
     *
     * @param text      the content to encode.
     * @param sizePx    width and height of the resulting bitmap in pixels.
     * @return a black-on-white bitmap, or null on encoding failure (e.g. text too long).
     */
    fun generate(text: String, sizePx: Int = DEFAULT_SIZE_PX): Bitmap? {
        return try {
            val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java)
            hints[EncodeHintType.ERROR_CORRECTION] = ErrorCorrectionLevel.M
            hints[EncodeHintType.MARGIN] = QUIET_ZONE_MODULES
            hints[EncodeHintType.CHARACTER_SET] = "UTF-8"

            val writer = QRCodeWriter()
            val matrix = writer.encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)

            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    val pixel = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                    bitmap.setPixel(x, y, pixel)
                }
            }
            bitmap
        } catch (e: WriterException) {
            null
        }
    }

    /** Approximate maximum number of alphanumeric characters that fit in a QR code
     *  with the default error-correction level. Useful for sizing the payload. */
    const val MAX_ALPHANUMERIC_CAPACITY = 2000
}
