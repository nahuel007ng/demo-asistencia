package dev.municipal.blelab.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.municipal.blelab.R

@Composable
internal fun PantallaCargaMunicipal(modificador: Modifier = Modifier) {
    Box(modificador.fillMaxSize().background(MunicipalColors.background), contentAlignment = Alignment.Center) {
        Column(
            Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Image(painterResource(R.drawable.isologotipo_catamarca), contentDescription = "Catamarca Capital",
                modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(640f / 220f))
            Text("Cargando asistencia…", color = MunicipalColors.muted, style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
internal fun InicioLocalMunicipal(destino: RutaInicial, contenido: @Composable () -> Unit) {
    var lecturaLista by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!lecturaLista) {
            withFrameNanos { }
            withFrameNanos { }
            lecturaLista = true
        }
    }
    val ruta = rutaDeInicio(lecturaLista, destino)
    if (ruta == RutaInicial.CARGA) PantallaCargaMunicipal()
    else TransicionDePantalla(ruta, contenido = contenido)
}

@Composable
internal fun ColumnaMunicipal(
    modificador: Modifier, ancho: Int = 560, desplazamiento: ScrollState = rememberScrollState(),
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Box(modificador, contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = ancho.dp).fillMaxSize().verticalScroll(desplazamiento)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = contenido,
        )
    }
}

@Composable
internal fun TransicionDePantalla(destino: Any, modificador: Modifier = Modifier, contenido: @Composable () -> Unit) {
    val duracion = duracionTransicion(LocalReduceMotion.current)
    val progreso = remember(destino, duracion) { Animatable(if (duracion == 0) 1f else 0f) }
    val desplazamiento = with(LocalDensity.current) { 8.dp.toPx() }
    LaunchedEffect(progreso) {
        if (duracion > 0) progreso.animateTo(1f, tween(duracion))
    }
    Box(modificador.graphicsLayer {
        alpha = 0.62f + 0.38f * progreso.value
        translationY = desplazamiento * (1f - progreso.value)
    }) { contenido() }
}
