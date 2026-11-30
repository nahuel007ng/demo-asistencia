package dev.municipal.blelab.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
    val fondo = when (resultado.tono) {
        TonoResultado.CONFIRMACION -> MunicipalColors.teal
        TonoResultado.ERROR -> MunicipalColors.error
        TonoResultado.OBSERVACION -> MunicipalColors.action.copy(alpha = 0.18f).compositeOver(Color.White)
        TonoResultado.AVISO -> MunicipalColors.sky.copy(alpha = 0.16f).compositeOver(Color.White)
    }
    val tinta = if (resultado.tono == TonoResultado.CONFIRMACION || resultado.tono == TonoResultado.ERROR) {
        Color.White
    } else {
        MunicipalColors.navy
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
            if (resultado.tono == TonoResultado.AVISO) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = tinta, modifier = Modifier.size(28.dp))
            } else {
                val icono = if (resultado.tono == TonoResultado.CONFIRMACION) R.drawable.ic_check_mark else R.drawable.ic_alert
                Icon(painterResource(icono), contentDescription = null, tint = tinta, modifier = Modifier.size(28.dp))
            }
        }
        Text(resultado.titulo, style = MaterialTheme.typography.headlineLarge, color = tinta, modifier = Modifier.semantics { heading() })
        resultado.detalle?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = tinta) }
    }
}
