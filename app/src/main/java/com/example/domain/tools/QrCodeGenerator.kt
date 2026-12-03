package com.example.domain.tools

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/**
 * Offline QR Code bitmap generator powered by ZXing Core.
 */
class QrCodeGenerator {

    companion object {
        const val MAX_QR_CHARACTERS = 2000
    }

    fun generate(
        content: String,
        sizePx: Int = 512,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
    ): Result<Bitmap> = runCatching {
        val trimmed = content.trim()
        require(trimmed.isNotEmpty()) { "Enter text or a URL to generate a QR code." }
        require(trimmed.length <= MAX_QR_CHARACTERS) {
            "QR content must be $MAX_QR_CHARACTERS characters or fewer."
        }
        val clampedSize = sizePx.coerceIn(128, 1024)
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
        )
        val matrix = QRCodeWriter().encode(
            trimmed,
            BarcodeFormat.QR_CODE,
            clampedSize,
            clampedSize,
            hints,
        )
        val pixels = IntArray(clampedSize * clampedSize)
        for (y in 0 until clampedSize) {
            val rowOffset = y * clampedSize
            for (x in 0 until clampedSize) {
                pixels[rowOffset + x] = if (matrix.get(x, y)) foregroundColor else backgroundColor
            }
        }
        Bitmap.createBitmap(clampedSize, clampedSize, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, clampedSize, 0, 0, clampedSize, clampedSize)
        }
    }
}
