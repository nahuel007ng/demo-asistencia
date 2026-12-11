package dev.municipal.blelab.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R

@Composable
internal fun AccionAjustesDeLaApp() {
    val contexto = LocalContext.current
    TextButton(onClick = {
        contexto.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", contexto.packageName, null)))
    }) {
        Text("Abrir ajustes de la app")
    }
}

@Composable
internal fun PanelResultadoFichada(resultado: ResultadoFichada, modificador: Modifier = Modifier) {
    val fondo = colorSrgb(colorResultado(resultado.tono))
    val tinta = if (resultado.tono == TonoResultado.CONFIRMACION || resultado.tono == TonoResultado.ERROR) {
        colorSrgb(PaletaOscura.texto)
    } else {
        colorSrgb(PaletaOscura.superficie)
    }
    Column(
        modificador.fillMaxWidth()
            .background(fondo, RoundedCornerShape(24.dp))
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(52.dp).background(tinta.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            val medida = Modifier.size(28.dp)
            when (resultado.tono) {
                TonoResultado.PENDIENTE -> Icon(Icons.Outlined.Schedule, null, medida, tinta)
                TonoResultado.AVISO -> Icon(Icons.Outlined.Info, null, medida, tinta)
                TonoResultado.CONFIRMACION -> Icon(painterResource(R.drawable.ic_check_mark), null, medida, tinta)
                TonoResultado.OBSERVACION, TonoResultado.ERROR -> Icon(painterResource(R.drawable.ic_alert), null, medida, tinta)
            }
        }
        Text(resultado.titulo, style = MaterialTheme.typography.headlineLarge, color = tinta, modifier = Modifier.semantics { heading() })
        resultado.detalle?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = tinta) }
    }
}

@Composable
internal fun AvisoDeInterfaz(texto: String, modificador: Modifier = Modifier) {
    val colores = TemaMunicipal.colores
    Row(
        modificador.background(colores.superficie, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_alert), contentDescription = null, tint = colores.error, modifier = Modifier.size(20.dp))
        Text(texto, color = colores.texto, style = MaterialTheme.typography.bodyMedium)
    }
}
