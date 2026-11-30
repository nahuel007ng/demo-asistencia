package dev.municipal.blelab.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R

internal fun kioscoUsaColumnaLateral(ancho: Int, alto: Int, anchoMinimo: Int): Boolean =
    ancho >= anchoMinimo && ancho.toLong() * 4 >= alto.toLong() * 5

internal fun ladoDisponibleDelQr(ancho: Int, alto: Int): Int = minOf(ancho, alto).coerceAtLeast(0)

@Composable
internal fun KioscoAdaptable(
    titulo: String,
    codigoQr: String?,
    activo: Boolean,
    balizaActiva: Boolean,
    segundosRestantes: Int?,
    modificador: Modifier = Modifier,
    informacionAdicional: @Composable () -> Unit = {},
    accion: @Composable () -> Unit,
) {
    val densidad = LocalDensity.current
    BoxWithConstraints(modificador.fillMaxSize()) {
        val margen = if (maxWidth < 360.dp) 12.dp else 24.dp
        val lateral = kioscoUsaColumnaLateral(constraints.maxWidth, constraints.maxHeight, with(densidad) { 600.dp.roundToPx() })
        val contenido = Modifier.fillMaxSize().padding(horizontal = margen, vertical = 8.dp)
        if (lateral) {
            val anchoInformacion = (maxWidth * 0.32f).coerceAtMost(280.dp)
            Row(contenido, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                EspacioDelQr(codigoQr, activo, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(anchoInformacion).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                    ) {
                        EncabezadoKiosco(titulo)
                        EstadoKiosco(activo, balizaActiva, segundosRestantes)
                        informacionAdicional()
                    }
                    accion()
                }
            }
        } else {
            val altura = maxHeight
            Column(contenido, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.heightIn(max = altura * 0.20f).verticalScroll(rememberScrollState())) {
                    EncabezadoKiosco(titulo)
                }
                EspacioDelQr(codigoQr, activo, Modifier.weight(1f).fillMaxWidth())
                Column(
                    Modifier.fillMaxWidth().heightIn(max = altura * 0.26f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EstadoKiosco(activo, balizaActiva, segundosRestantes)
                    informacionAdicional()
                }
                accion()
            }
        }
    }
}

@Composable
private fun EncabezadoKiosco(titulo: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painterResource(R.drawable.isologotipo_catamarca),
            contentDescription = "Catamarca Capital",
            modifier = Modifier.width(84.dp).height(42.dp),
            contentScale = ContentScale.Fit,
        )
        Text(
            titulo,
            style = MaterialTheme.typography.titleLarge,
            color = MunicipalColors.navy,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
    }
}

@Composable
private fun EstadoKiosco(activo: Boolean, balizaActiva: Boolean, segundosRestantes: Int?) {
    val tono = if (balizaActiva) MunicipalColors.teal else MunicipalColors.navy
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(painterResource(R.drawable.ic_beacon), contentDescription = null, tint = tono, modifier = Modifier.size(22.dp))
        val estado = when {
            balizaActiva -> "Baliza en el aire"
            activo -> "Preparando baliza"
            else -> "Baliza detenida"
        }
        Text(estado, style = MaterialTheme.typography.titleMedium, color = tono, modifier = Modifier.weight(1f))
        if (segundosRestantes != null && balizaActiva) {
            Text(
                "Cambia en $segundosRestantes s",
                style = MaterialTheme.typography.bodyMedium,
                color = MunicipalColors.navy,
                modifier = Modifier.weight(1f, fill = false),
                textAlign = TextAlign.End,
            )
        }
    }
}

@Composable
private fun EspacioDelQr(texto: String?, activo: Boolean, modificador: Modifier) {
    val densidad = LocalDensity.current
    BoxWithConstraints(modificador, contentAlignment = Alignment.Center) {
        val lado = ladoDisponibleDelQr(constraints.maxWidth, constraints.maxHeight)
        if (texto != null && lado > 0) {
            CodigoQrDeKiosco(texto, Modifier.size(with(densidad) { lado.toDp() }))
        } else {
            Text(
                if (activo) "Preparando el código QR" else "Iniciá el kiosco para mostrar el QR.",
                style = MaterialTheme.typography.bodyLarge,
                color = MunicipalColors.navy,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun CodigoQrDeKiosco(texto: String, modificador: Modifier) {
    val matriz = remember(texto) { QrMatrix.codificarParaKiosco(texto) }
    Box(modificador.semantics { contentDescription = "Código QR del kiosco" }.drawWithCache {
        val lado = size.minDimension.toInt()
        val pixelesPorModulo = lado / matriz.width
        val margen = (lado - pixelesPorModulo * matriz.width) / 2
        val negros = Path()
        if (pixelesPorModulo > 0) {
            for (fila in 0 until matriz.height) {
                var columna = 0
                while (columna < matriz.width) {
                    if (!matriz[columna, fila]) {
                        columna++
                        continue
                    }
                    val inicio = columna
                    do { columna++ } while (columna < matriz.width && matriz[columna, fila])
                    negros.addRect(Rect(
                        (margen + inicio * pixelesPorModulo).toFloat(),
                        (margen + fila * pixelesPorModulo).toFloat(),
                        (margen + columna * pixelesPorModulo).toFloat(),
                        (margen + (fila + 1) * pixelesPorModulo).toFloat(),
                    ))
                }
            }
        }
        onDrawBehind {
            drawRect(Color.White)
            drawPath(negros, Color.Black)
        }
    })
}
