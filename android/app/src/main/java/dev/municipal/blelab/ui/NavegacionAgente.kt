package dev.municipal.blelab.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun NavegacionAgente(
    modificador: Modifier, inicio: @Composable (Modifier) -> Unit, perfil: @Composable (Modifier) -> Unit,
    alAbrirPerfil: () -> Unit = {},
) {
    var muestraPerfil by rememberSaveable { mutableStateOf(false) }
    val estadoPantallas = rememberSaveableStateHolder()
    Column(modificador) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            estadoPantallas.SaveableStateProvider(muestraPerfil) {
                if (muestraPerfil) perfil(Modifier.fillMaxSize()) else inicio(Modifier.fillMaxSize())
            }
        }
        BarraAgente(muestraPerfil, marcar = { muestraPerfil = false }, abrirPerfil = {
            if (!muestraPerfil) alAbrirPerfil()
            muestraPerfil = true
        })
    }
}

@Composable
private fun BarraAgente(muestraPerfil: Boolean, marcar: () -> Unit, abrirPerfil: () -> Unit) {
    val fondo = LocalFondoOptico.current
    val iconos = if (fondo != null) recordarFondoOptico() else null
    val derecha = muestraPerfil.xor(LocalLayoutDirection.current == LayoutDirection.Rtl)
    val centro by animateFloatAsState(
        if (derecha) 0.75f else 0.25f,
        animationSpec = tween(if (LocalReduceMotion.current) 0 else 300),
        label = "Posición de la lente",
    )
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
        val anchoLente = 70.dp.coerceAtMost(maxWidth / 2)
        val anchoPx = with(LocalDensity.current) { maxWidth.toPx() }
        val lente: @Composable () -> Unit = {
            LenteCristal(
                Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(anchoLente, 36.dp),
                fondo, ampliacion = 0.31f, reflejo = 0.09f, iconos = iconos,
                desplazamiento = { Offset(anchoPx * (centro - 0.5f), 0f) },
            )
        }
        if (fondo == null) lente()
        Row(Modifier.fillMaxWidth().registrarFondoOptico(iconos).selectableGroup()) {
            PestanaAgente("Marcar", Icons.Outlined.QrCodeScanner, !muestraPerfil, marcar, Modifier.weight(1f))
            PestanaAgente("Perfil", Icons.Outlined.Person, muestraPerfil, abrirPerfil, Modifier.weight(1f))
        }
        if (fondo != null) lente()
    }
}

@Composable
private fun PestanaAgente(
    nombre: String, icono: ImageVector, seleccionada: Boolean, seleccionar: () -> Unit, modificador: Modifier,
) {
    Column(
        modificador.heightIn(min = 70.dp).selectable(selected = seleccionada, role = Role.Tab, onClick = seleccionar)
            .padding(top = 6.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(icono, contentDescription = null, tint = MunicipalColors.ink, modifier = Modifier.size(23.dp))
        }
        Text(nombre, color = if (seleccionada) MunicipalColors.ink else MunicipalColors.muted,
            style = MaterialTheme.typography.labelMedium)
    }
}
