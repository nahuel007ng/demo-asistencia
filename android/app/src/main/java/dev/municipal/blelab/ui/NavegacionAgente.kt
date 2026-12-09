package dev.municipal.blelab.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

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
        NavigationBar {
            NavigationBarItem(selected = !muestraPerfil, onClick = { muestraPerfil = false },
                icon = { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null) }, label = { Text("Marcar") })
            NavigationBarItem(selected = muestraPerfil, onClick = {
                if (!muestraPerfil) alAbrirPerfil()
                muestraPerfil = true
            },
                icon = { Icon(Icons.Outlined.Person, contentDescription = null) }, label = { Text("Perfil") })
        }
    }
}
