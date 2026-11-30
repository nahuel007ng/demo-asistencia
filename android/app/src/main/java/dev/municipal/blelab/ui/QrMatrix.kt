package dev.municipal.blelab.ui

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

object QrMatrix {
    fun encode(text: String, size: Int = 256) = codificar(text, size, margen = 1)

    fun codificarParaKiosco(texto: String) = codificar(texto, lado = 0, margen = 4)

    private fun codificar(texto: String, lado: Int, margen: Int): com.google.zxing.common.BitMatrix {
        val hints = mapOf(
            EncodeHintType.MARGIN to margen,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        )
        return QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, lado, lado, hints)
    }

    fun decode(matrix: com.google.zxing.common.BitMatrix): String {
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] = if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
            }
        }
        val source = RGBLuminanceSource(width, height, pixels)
        return QRCodeReader().decode(BinaryBitmap(HybridBinarizer(source))).text
    }
}
