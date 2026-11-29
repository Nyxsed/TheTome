package ru.nyxsed.thetome.core.domain.usecase

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import javax.inject.Inject

class GenerateQrUseCase @Inject constructor() {
    operator fun invoke(link: String, size: Int = 512): Bitmap? {
        return try {
            // Same result as journeyapps BarcodeEncoder.encodeBitmap for QR_CODE:
            // black modules on white, default zxing quiet zone and error correction.
            val matrix = QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, size, size)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
                }
            }
            Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
