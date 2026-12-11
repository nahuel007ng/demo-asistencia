package dev.municipal.blelab.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import com.google.zxing.common.BitMatrix

class QrMatrixTest {
    @Test
    fun theFixtureTextSurvivesAQrRoundTrip() {
        val qr = textoDelVector("simulation.json")
        assertEquals(qr, QrMatrix.decode(QrMatrix.encode(qr)))
    }

    @Test
    fun losCodigosDelKioscoConservanLosBytesYElMargen() {
        for (vector in listOf("simulation.json", "production-v3.json")) {
            val texto = textoDelVector(vector)
            val modulos = QrMatrix.codificarParaKiosco(texto)
            val limites = modulos.enclosingRectangle
            assertEquals(4, limites[0])
            assertEquals(4, limites[1])
            assertEquals(4, modulos.width - limites[0] - limites[2])
            assertEquals(4, modulos.height - limites[1] - limites[3])
            val ampliada = BitMatrix(modulos.width * 4)
            for (fila in 0 until modulos.height) {
                for (columna in 0 until modulos.width) {
                    if (modulos[columna, fila]) ampliada.setRegion(columna * 4, fila * 4, 4, 4)
                }
            }
            assertEquals(texto, QrMatrix.decode(ampliada))
        }
    }

    private fun textoDelVector(nombre: String): String {
        val candidates = listOf(
            File("../../protocol/fixtures/$nombre"),
            File("protocol/fixtures/$nombre"),
        )
        val file = candidates.firstOrNull { it.isFile } ?: error("No está $nombre")
        return Regex(""""qr"\s*:\s*"([^"]+)"""").find(file.readText())?.groupValues?.get(1)
            ?: error("El vector no trae qr")
    }
}
