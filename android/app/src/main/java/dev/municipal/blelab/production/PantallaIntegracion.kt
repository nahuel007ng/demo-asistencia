package dev.municipal.blelab.production

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.municipal.blelab.BuildConfig
import dev.municipal.blelab.ui.InterruptorTema
import dev.municipal.blelab.ui.MunicipalAction
import dev.municipal.blelab.ui.AvisoDeInterfaz
import dev.municipal.blelab.ui.ColumnaMunicipal
import dev.municipal.blelab.ui.MunicipalGlass
import dev.municipal.blelab.ui.PantallaCargaMunicipal
import dev.municipal.blelab.ui.NavegacionAgente
import dev.municipal.blelab.ui.PantallaPerfil
import dev.municipal.blelab.ui.RutaInicial
import dev.municipal.blelab.ui.TemaMunicipal
import dev.municipal.blelab.ui.TransicionDePantalla
import dev.municipal.blelab.ui.rutaDeInicio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PantallaIntegracion(integracion: IntegracionAndroid, modificador: Modifier) {
    var rol by rememberSaveable(integracion) { mutableStateOf<RolDePruebas?>(null) }
    var lecturaLista by rememberSaveable(integracion) { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }
    val corrutinas = rememberCoroutineScope()
    LaunchedEffect(integracion) {
        if (!lecturaLista) {
            try {
                rol = withContext(Dispatchers.IO) { integracion.rol() }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                aviso = "No se pudo leer el rol de la instalación."
            }
            withFrameNanos { }
            withFrameNanos { }
            lecturaLista = true
        }
    }
    val destino = when (rol) {
        RolDePruebas.AGENTE -> RutaInicial.ENROLAMIENTO
        RolDePruebas.KIOSCO -> RutaInicial.KIOSCO
        null -> RutaInicial.ROLES
    }
    val ruta = rutaDeInicio(lecturaLista, destino)
    when (ruta) {
        RutaInicial.CARGA -> PantallaCargaMunicipal(modificador)
        RutaInicial.ENROLAMIENTO -> PantallaAgenteIntegrado(integracion, modificador)
        RutaInicial.KIOSCO -> PantallaKioscoIntegrado(integracion, modificador)
        else -> TransicionDePantalla(ruta) {
            FormularioIntegracion("Asistencia · Pruebas", modificador, aviso) {
                Text("Elegí el rol de este equipo.", color = TemaMunicipal.colores.secundario, style = MaterialTheme.typography.bodyLarge)
                for ((opcion, etiqueta) in listOf(RolDePruebas.AGENTE to "Agente", RolDePruebas.KIOSCO to "Kiosco")) {
                    MunicipalAction(etiqueta, enabled = !guardando, modifier = Modifier.fillMaxWidth(), onClick = {
                        guardando = true
                        corrutinas.launch {
                            try {
                                withContext(Dispatchers.IO) { integracion.elegirRol(opcion) }
                                rol = opcion
                            } catch (cancelacion: CancellationException) {
                                throw cancelacion
                            } catch (_: Exception) {
                                aviso = "No se pudo guardar el rol. Volvé a intentar."
                            } finally { guardando = false }
                        }
                    })
                }
            }
        }
    }
}

@Composable
private fun PantallaAgenteIntegrado(integracion: IntegracionAndroid, modificador: Modifier) {
    var estado by remember(integracion) { mutableStateOf<EstadoInstalacion?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var legajo by rememberSaveable { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    var consultando by remember { mutableStateOf(true) }
    var confirmarReintento by remember { mutableStateOf(false) }
    val corrutinas = rememberCoroutineScope()
    val identidad = estado?.sesion?.identidad
    var perfil by remember(identidad) { mutableStateOf<PerfilSesion?>(null) }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    suspend fun leerEstado() {
        try {
            estado = withContext(Dispatchers.IO) { integracion.sesion.estado() }
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (_: Exception) {
            aviso = "No se pudo abrir el registro de la instalación. Contactá al responsable."
        }
    }
    LaunchedEffect(integracion) {
        leerEstado()
        consultando = false
    }
    LaunchedEffect(identidad, ciclo) {
        if (identidad != null) ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                perfil = withContext(Dispatchers.IO) { integracion.sesion.perfilDelAgente() }
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                perfil = null
            }
            while (true) {
                leerEstado()
                delay(5_000)
            }
        }
    }
    if (identidad != null) {
        val servicio = remember(integracion, identidad) { integracion.fichadas(identidad) }
        val avisoSesion = if (estado?.requiereRecuperacion == true) {
            "La sesión requiere recuperación. Contactá al responsable. Las marcaciones pendientes siguen guardadas."
        } else aviso
        TransicionDePantalla(RutaInicial.FICHADA) {
            key(identidad) {
                val cargarMes = remember(integracion, identidad) {
                    val operacion: suspend (MesPerfil) -> List<AsistenciaDiaria> = { mes ->
                        withContext(Dispatchers.IO) { integracion.sesion.asistenciaDelAgente(identidad, mes) }
                    }
                    operacion
                }
                val cargarLicencias = remember(integracion, identidad) {
                    val operacion: suspend (Int) -> List<SolicitudLicencia> = {
                        withContext(Dispatchers.IO) { integracion.sesion.licenciasDelAgente(identidad) }
                    }
                    operacion
                }
                NavegacionAgente(modificador, inicio = {
                    ProductionAttendanceScreen(servicio, it, perfil?.nombre, avisoSesion)
                }, perfil = {
                    PantallaPerfil(
                        perfil?.nombre,
                        identidad.legajo,
                        demostracion = false,
                        modificador = it,
                        foto = perfil?.foto,
                        cargarMes = cargarMes,
                        cargarLicencias = cargarLicencias,
                    )
                })
            }
        }
        return
    }
    if (estado == null && consultando) {
        PantallaCargaMunicipal(modificador)
        return
    }
    val altaSinConfirmar = estado?.altaSinConfirmar == true
    if (altaSinConfirmar && confirmarReintento) {
        AlertDialog(
            onDismissRequest = { confirmarReintento = false },
            title = { Text("Confirmá la revisión del alta") },
            text = { Text("Si el responsable confirmó que podés volver a enrolar el teléfono, tocá Continuar.") },
            dismissButton = { TextButton(onClick = { confirmarReintento = false }) { Text("Cancelar", color = TemaMunicipal.colores.primario) } },
            confirmButton = {
                TextButton(onClick = {
                    confirmarReintento = false
                    consultando = true
                    corrutinas.launch {
                        try {
                            withContext(Dispatchers.IO) { integracion.sesion.prepararReintentoAlta() }
                            aviso = null
                        } catch (cancelacion: CancellationException) {
                            throw cancelacion
                        } catch (_: Exception) {
                            aviso = "No se pudo preparar el reintento. Contactá al responsable."
                        } finally {
                            leerEstado()
                            consultando = false
                        }
                    }
                }) { Text("Continuar", color = TemaMunicipal.colores.primario) }
            },
        )
    }
    TransicionDePantalla(RutaInicial.ENROLAMIENTO) {
        FormularioIntegracion("Enrolar teléfono", modificador,
            aviso ?: if (altaSinConfirmar) ErrorAsistencia("alta_sin_confirmacion").mensaje else null) {
            if (estado == null) {
                if (consultando) Text("Abriendo la instalación…")
            } else if (altaSinConfirmar) {
                MunicipalAction("Preparar reintento", enabled = !consultando, modifier = Modifier.fillMaxWidth(),
                    onClick = { confirmarReintento = true })
            } else {
                CampoIntegracion("Legajo", legajo, { legajo = it }, teclado = KeyboardType.Number)
                CampoIntegracion("Código de enrolamiento", codigo, { codigo = it }, confidencial = true)
                MunicipalAction(if (consultando) "Enrolando…" else "Enrolar teléfono", modifier = Modifier.fillMaxWidth(),
                    enabled = !consultando && legajo.isNotBlank() && codigo.isNotBlank(), onClick = {
                    consultando = true
                    aviso = null
                    val codigoIngresado = codigo
                    codigo = ""
                    corrutinas.launch {
                        try {
                            withContext(Dispatchers.IO) { integracion.sesion.enrolar(legajo, codigoIngresado) }
                        } catch (cancelacion: CancellationException) {
                            throw cancelacion
                        } catch (fallo: Exception) {
                            aviso = (fallo as? ErrorAsistencia ?: ErrorAsistencia("servicio_no_disponible")).mensaje
                        } finally {
                            leerEstado()
                            consultando = false
                        }
                    }
                })
            }
        }
    }
}

@Composable
private fun PantallaKioscoIntegrado(integracion: IntegracionAndroid, modificador: Modifier) {
    var provisiones by remember(integracion) { mutableStateOf<List<ProvisionKiosco>?>(null) }
    var editando by rememberSaveable { mutableStateOf(false) }
    var averia by remember { mutableStateOf<String?>(null) }
    val corrutinas = rememberCoroutineScope()
    LaunchedEffect(integracion) {
        try {
            provisiones = withContext(Dispatchers.IO) { integracion.leerKiosco() }
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (_: Exception) {
            averia = "No se pudo abrir la configuración del kiosco. Contactá al responsable."
        }
    }
    val cargadas = provisiones
    if (cargadas == null) {
        if (averia == null) PantallaCargaMunicipal(modificador)
        else FormularioIntegracion("Kiosco de pruebas", modificador, averia) { }
        return
    }
    if (cargadas.isEmpty() || editando) {
        TransicionDePantalla(RutaInicial.CONFIGURACION_KIOSCO) {
            FormularioClaves(cargadas.firstOrNull()?.kiosco, modificador, { editando = false }) { provision, alTerminar ->
                corrutinas.launch {
                    val nuevas = cargadas + provision
                    try {
                        withContext(Dispatchers.IO) { integracion.guardarKiosco(nuevas) }
                        provisiones = nuevas
                        editando = false
                        alTerminar(null)
                    } catch (cancelacion: CancellationException) {
                        throw cancelacion
                    } catch (_: IllegalArgumentException) {
                        alTerminar("Ya existe una clave con ese ID o esa ventana.")
                    } catch (_: Exception) {
                        alTerminar("No se pudo guardar la clave. Volvé a intentar.")
                    }
                }
            }
        }
        return
    }
    val ciclo = LocalLifecycleOwner.current.lifecycle
    val reloj = remember(cargadas) { RelojKiosco() }
    var compatible by remember(cargadas) { mutableStateOf(false) }
    LaunchedEffect(cargadas, ciclo) {
        ciclo.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                try {
                    withContext(Dispatchers.IO) {
                        verificarAmbiente(integracion.cliente::solicitar, BuildConfig.VERSION_NAME)
                        val inicio = SystemClock.elapsedRealtime()
                        val hora = integracion.cliente.solicitar(SolicitudAsistencia("/v1/time"))
                            .exigir(200)["server_time_ms"] as? Number
                        if (hora != null) reloj.actualizar(hora.toLong(), inicio, SystemClock.elapsedRealtime())
                    }
                    compatible = true
                    averia = null
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (fallo: ErrorAsistencia) {
                    if (fallo.codigo in setOf("actualizacion_requerida", "perfil_incompatible")) compatible = false
                    averia = fallo.mensaje
                } catch (_: Exception) {
                    averia = "No se pudo verificar la hora de la API. Revisá la conexión."
                }
                delay(if (reloj.hora(SystemClock.elapsedRealtime()) == null) 5_000 else 60_000)
            }
        }
    }
    val claves = remember(cargadas) { ClavesKiosco(cargadas) }
    val kiosco = remember(cargadas, compatible) {
        ProductionKiosk(cargadas.first().kiosco, { if (compatible) reloj.hora(SystemClock.elapsedRealtime()) else null },
            claves::paraVentana)
    }
    TransicionDePantalla(RutaInicial.KIOSCO) {
        ProductionKioskScreen(kiosco, modificador, gestionarClaves = { editando = true }, avisoConexion = averia)
    }
}

@Composable
private fun FormularioClaves(kioscoGuardado: String?, modificador: Modifier, cancelar: () -> Unit,
    guardar: (ProvisionKiosco, (String?) -> Unit) -> Unit,
) {
    var kiosco by rememberSaveable { mutableStateOf(kioscoGuardado.orEmpty()) }
    var clave by rememberSaveable { mutableStateOf("") }
    var desde by rememberSaveable { mutableStateOf("") }
    var secreto by remember { mutableStateOf("") }
    var aviso by remember { mutableStateOf<String?>(null) }
    var guardando by remember { mutableStateOf(false) }
    FormularioIntegracion("Cargar clave del kiosco", modificador, aviso) {
        if (kioscoGuardado == null) CampoIntegracion("ID de kiosco", kiosco, { kiosco = it }) else Text(kioscoGuardado)
        CampoIntegracion("ID de clave", clave, { clave = it })
        CampoIntegracion("Ventana inicial", desde, { desde = it }, teclado = KeyboardType.Number)
        CampoIntegracion("Secreto hexadecimal", secreto, { secreto = it }, confidencial = true)
        MunicipalAction("Guardar clave", enabled = !guardando, modifier = Modifier.fillMaxWidth(), onClick = guardarClave@{
            val provision = try {
                ProvisionKiosco(kiosco.trim(), clave.trim(), desde.trim().toLong(), secreto.trim())
            } catch (_: IllegalArgumentException) {
                aviso = "Revisá los identificadores, la ventana y los 64 caracteres hexadecimales."
                return@guardarClave
            }
            guardando = true
            aviso = null
            guardar(provision) { fallo ->
                if (fallo == null) secreto = ""
                aviso = fallo
                guardando = false
            }
        })
        if (kioscoGuardado != null) TextButton(enabled = !guardando, onClick = cancelar,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Volver al kiosco", color = TemaMunicipal.colores.primario) }
    }
}

@Composable
private fun FormularioIntegracion(titulo: String, modificador: Modifier, aviso: String?, contenido: @Composable () -> Unit) {
    ColumnaMunicipal(modificador, ancho = 460) {
        Row(Modifier.fillMaxWidth()) { InterruptorTema() }
        Text(titulo, style = MaterialTheme.typography.headlineMedium, color = TemaMunicipal.colores.texto, modifier = Modifier.semantics { heading() })
        if (aviso != null) AvisoDeInterfaz(aviso, Modifier.fillMaxWidth())
        MunicipalGlass(Modifier.fillMaxWidth(), refractarFondo = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { contenido() }
        }
    }
}

@Composable
private fun CampoIntegracion(etiqueta: String, valor: String, cambiar: (String) -> Unit,
    confidencial: Boolean = false, teclado: KeyboardType = KeyboardType.Text,
) {
    val colores = TemaMunicipal.colores
    OutlinedTextField(value = valor, onValueChange = { cambiar(it.take(128)) }, label = { Text(etiqueta, color = colores.secundario) },
        modifier = Modifier.fillMaxWidth(), singleLine = true, textStyle = MaterialTheme.typography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = colores.texto, unfocusedTextColor = colores.texto,
            focusedBorderColor = colores.primario, unfocusedBorderColor = colores.secundario,
            cursorColor = colores.primario,
        ),
        keyboardOptions = KeyboardOptions(keyboardType = if (confidencial) KeyboardType.Password else teclado),
        visualTransformation = if (confidencial) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
    )
}
