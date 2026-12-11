package dev.municipal.blelab

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ColorCompose
import androidx.compose.ui.platform.ComposeView
import dev.municipal.blelab.core.LabPermissions
import dev.municipal.blelab.core.ProductionCapture
import dev.municipal.blelab.core.ProductionEvidence
import dev.municipal.blelab.production.AsistenciaDiaria
import dev.municipal.blelab.production.EstadoAsistencia
import dev.municipal.blelab.production.EstadoLicencia
import dev.municipal.blelab.production.MesPerfil
import dev.municipal.blelab.production.ProductionAgent
import dev.municipal.blelab.production.ProductionAttendanceScreen
import dev.municipal.blelab.production.ProductionCheckIns
import dev.municipal.blelab.production.SolicitudLicencia
import dev.municipal.blelab.production.almacenClavesAndroid
import dev.municipal.blelab.production.fechaEnJws
import dev.municipal.blelab.production.fechaLegible
import dev.municipal.blelab.production.fechaMunicipal
import dev.municipal.blelab.production.fechaVisible
import dev.municipal.blelab.ui.FaseEscaneo
import dev.municipal.blelab.ui.LocalReduceMotion
import dev.municipal.blelab.ui.MunicipalAction
import dev.municipal.blelab.ui.MunicipalTheme
import dev.municipal.blelab.ui.NavegacionAgente
import dev.municipal.blelab.ui.FondoCristal
import dev.municipal.blelab.ui.PantallaCargaMunicipal
import dev.municipal.blelab.ui.PantallaPerfil
import dev.municipal.blelab.ui.VentanaEscaneo
import kotlinx.coroutines.runBlocking
import java.io.File
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import java.util.UUID

class VerificacionMarcaciones : Instrumentation() {
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        start()
    }

    override fun onStart() {
        ejecutar("inicioHistorialYEscaneo", 1, ::verificar)
        ejecutar("perfilDelAgenteYDemostracion", 2, ::verificarPerfil)
        ejecutar("refraccionDelBoton", 3, ::verificarRefraccion)
        finish(Activity.RESULT_OK, Bundle())
    }

    private fun ejecutar(nombre: String, numero: Int, verificar: () -> Unit) {
        val prueba = Bundle().apply {
            putString("id", "VerificacionMarcaciones")
            putString("class", VerificacionMarcaciones::class.java.name)
            putString("test", nombre)
            putInt("numtests", 3)
            putInt("current", numero)
        }
        sendStatus(1, prueba)
        try {
            verificar()
            sendStatus(0, prueba)
        } catch (fallo: Throwable) {
            runCatching { guardarCaptura("diagnostico-$numero") }
            prueba.putString("stack", fallo.stackTraceToString())
            sendStatus(-2, prueba)
        }
    }

    private fun verificarRefraccion() {
        val actividad = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        montar(actividad, reducirMovimiento = false) {
            var activaciones by remember { mutableStateOf(0) }
            FondoCristal(Modifier.fillMaxSize().safeDrawingPadding(), fondo = { capa ->
                Canvas(capa) {
                    drawRect(if (activaciones == 0) ColorCompose(0xFF294D69) else ColorCompose(0xFF297D3C))
                    drawRect(ColorCompose(0xFFBE532E), Offset(size.width * 0.60f, 0f), Size(size.width * 0.40f, size.height))
                }
            }) {
                MunicipalAction("Activaciones $activaciones", { activaciones++ }, Modifier.align(Alignment.Center).fillMaxWidth(0.8f))
            }
        }

        val control = generateSequence(esperar("Activaciones 0")) { it.parent }.first { it.isClickable }
        val area = Rect().also(control::getBoundsInScreen)
        val x = area.centerX() + (area.width() * 0.14f).toInt()
        val y = area.centerY() + area.height() / 3
        fun comprobarFondo(mensaje: String, nombre: String? = null, coincide: (Int, Int) -> Boolean) {
            val limite = SystemClock.elapsedRealtime() + 2_000
            do {
                val captura = checkNotNull(uiAutomation.takeScreenshot())
                try {
                    if (coincide(captura.getPixel(x, y), captura.getPixel(x, area.top - 12))) {
                        if (nombre != null) guardarCaptura(nombre, captura)
                        return
                    }
                } finally {
                    captura.recycle()
                }
                SystemClock.sleep(40)
            } while (SystemClock.elapsedRealtime() < limite)
            error(mensaje)
        }

        fun tocarBoton(inicio: Long, accion: Int) {
            val evento = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), accion, area.exactCenterX(), area.exactCenterY(), 0)
            evento.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                check(uiAutomation.injectInputEvent(evento, true))
            } finally {
                evento.recycle()
            }
        }

        if (Build.VERSION.SDK_INT >= 33) {
            comprobarFondo("El fondo no se refractó dentro del botón", "refraccion-del-fondo") { dentro, fuera ->
                Color.red(dentro) < 105 && Color.red(fuera) > 155
            }
        }
        val inicio = SystemClock.uptimeMillis()
        tocarBoton(inicio, MotionEvent.ACTION_DOWN)
        tocarBoton(inicio, MotionEvent.ACTION_CANCEL)
        esperar("Activaciones 0")
        val pulsacion = SystemClock.uptimeMillis()
        tocarBoton(pulsacion, MotionEvent.ACTION_DOWN)
        tocarBoton(pulsacion, MotionEvent.ACTION_UP)
        esperar("Activaciones 1")
        if (Build.VERSION.SDK_INT >= 33) {
            comprobarFondo("El vidrio no tomó el nuevo color del fondo", "refraccion-fondo-actualizado") { dentro, fuera ->
                Color.green(dentro) > Color.green(fuera) + 22 && Color.red(dentro) < 105
            }
        }
        runOnMainSync { actividad.finish() }
    }

    private fun verificarBarraFlotanteSinFondoPresionado(oscuro: Boolean = true) {
        val pestana = comprobarPestanaMarcar(checkNotNull(uiAutomation.rootInActiveWindow))
        val cajaPestana = generateSequence(pestana) { it.parent }.firstOrNull { it.isClickable } ?: pestana.parent ?: pestana
        val areaCaja = Rect().also(cajaPestana::getBoundsInScreen)
        val areaTexto = Rect().also(pestana::getBoundsInScreen)
        val densidad = targetContext.resources.displayMetrics.density
        check(kotlin.math.abs(areaTexto.centerY() - areaCaja.centerY()) <= (4 * densidad).toInt()) {
            "La etiqueta Marcar no quedó centrada verticalmente dentro de su pestaña"
        }
        val xPastilla = areaCaja.right - (12 * densidad).toInt()
        val yPastilla = areaCaja.centerY()
        val xFondo = (4 * densidad).toInt()
        val yFondo = areaCaja.top - (18 * densidad).toInt()
        val captura = checkNotNull(uiAutomation.takeScreenshot())
        val pixelBarraAntes: Int
        try {
            pixelBarraAntes = captura.getPixel(xPastilla, yPastilla)
            val pixelFondo = captura.getPixel(xFondo, yFondo)
            if (oscuro) {
                check(Color.blue(pixelBarraAntes) > Color.red(pixelBarraAntes) + 35 && Color.red(pixelBarraAntes) < 45) {
                    "La pastilla oscura no usa tono azul elevado: rgb=(${Color.red(pixelBarraAntes)}, ${Color.green(pixelBarraAntes)}, ${Color.blue(pixelBarraAntes)})"
                }
                check(Color.blue(pixelFondo) > Color.red(pixelFondo) + 35 && Color.red(pixelFondo) < 40) {
                    "No se distingue el fondo azul municipal fuera de la barra"
                }
            } else {
                check(Color.red(pixelBarraAntes) >= 235 && Color.green(pixelBarraAntes) >= 235 && Color.blue(pixelBarraAntes) >= 235) {
                    "La pastilla clara no es blanca: rgb=(${Color.red(pixelBarraAntes)}, ${Color.green(pixelBarraAntes)}, ${Color.blue(pixelBarraAntes)})"
                }
                check(Color.red(pixelFondo) >= 235 && Color.green(pixelFondo) >= 235 && Color.blue(pixelFondo) >= 235) {
                    "No se distingue el fondo blanco en modo claro"
                }
            }
        } finally {
            captura.recycle()
        }
        val inicio = SystemClock.uptimeMillis()
        fun enviarToque(accion: Int) {
            val evento = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), accion, areaCaja.exactCenterX(), areaCaja.exactCenterY(), 0)
            evento.source = InputDevice.SOURCE_TOUCHSCREEN
            try {
                check(uiAutomation.injectInputEvent(evento, true))
            } finally {
                evento.recycle()
            }
        }
        enviarToque(MotionEvent.ACTION_DOWN)
        try {
            SystemClock.sleep(120)
            val capturaPresion = checkNotNull(uiAutomation.takeScreenshot())
            try {
                val pixelBarraPresion = capturaPresion.getPixel(xPastilla, yPastilla)
                val diferencia = maxOf(
                    kotlin.math.abs(Color.red(pixelBarraAntes) - Color.red(pixelBarraPresion)),
                    kotlin.math.abs(Color.green(pixelBarraAntes) - Color.green(pixelBarraPresion)),
                    kotlin.math.abs(Color.blue(pixelBarraAntes) - Color.blue(pixelBarraPresion)),
                )
                check(diferencia <= 64) {
                    "La pastilla cambió de color de forma brusca al presionar (diferencia: $diferencia)"
                }
            } finally {
                capturaPresion.recycle()
            }
        } finally {
            enviarToque(MotionEvent.ACTION_CANCEL)
        }
    }

    private fun comprobarPestanaMarcar(raiz: AccessibilityNodeInfo): AccessibilityNodeInfo {
        fun recorrer(nodo: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (nodo.text?.toString() == "Marcar") {
                val area = Rect().also(nodo::getBoundsInScreen)
                if (area.top > targetContext.resources.displayMetrics.heightPixels * 3 / 4) return nodo
            }
            return (0 until nodo.childCount).firstNotNullOfOrNull { indice -> nodo.getChild(indice)?.let(::recorrer) }
        }
        return checkNotNull(recorrer(raiz)) { "No apareció la pestaña Marcar" }
    }

    private fun esperarFondo(oscuro: Boolean) {
        val pantalla = targetContext.resources.displayMetrics
        val x = (4 * pantalla.density).toInt()
        val y = pantalla.heightPixels / 2
        val limite = SystemClock.elapsedRealtime() + 2_000
        do {
            val captura = checkNotNull(uiAutomation.takeScreenshot())
            try {
                val pixel = captura.getPixel(x, y)
                val coincide = if (oscuro) {
                    Color.blue(pixel) > Color.red(pixel) + 35 && Color.red(pixel) < 40
                } else {
                    Color.red(pixel) >= 235 && Color.green(pixel) >= 235 && Color.blue(pixel) >= 235
                }
                if (coincide) return
            } finally {
                captura.recycle()
            }
            SystemClock.sleep(40)
        } while (SystemClock.elapsedRealtime() < limite)
        error(if (oscuro) "El fondo no cambió a modo oscuro" else "El fondo no cambió a modo claro")
    }

    private fun verificarPerfil() {
        targetContext.getSharedPreferences("preferencias_tema", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        val actividad = startActivitySync(Intent(targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        if (!BuildConfig.INTEGRACION_ASISTENCIA) {
            esperar("Marcar asistencia")
            val pantalla = targetContext.resources.displayMetrics
            val marca = limites("Municipalidad de San Fernando del Valle de Catamarca")
            for (herramienta in listOf("Kiosco", "Laboratorio")) {
                val acceso = limites(herramienta)
                check(acceso.centerX() > pantalla.widthPixels / 2 && acceso.centerY() < pantalla.heightPixels / 3)
                check(marca.top - acceso.bottom >= (12 * pantalla.density).toInt()) { "El isologotipo quedó demasiado cerca de $herramienta" }
            }
            check(kotlin.math.abs(marca.centerX() - pantalla.widthPixels / 2) <= (2 * pantalla.density).toInt()) {
                "El isologotipo no quedó centrado"
            }
            check(marca.centerY() < pantalla.heightPixels / 3) { "El isologotipo no quedó en la parte superior" }
            val tituloMarcar = limites("Marcar asistencia")
            check(tituloMarcar.top - marca.bottom >= (36 * pantalla.density).toInt()) {
                "El bloque de marcación quedó pegado al isologotipo"
            }
            verificarBarraFlotanteSinFondoPresionado(oscuro = true)
            guardarCaptura("marcar-colores")
            tocar("Modo claro")
            esperarFondo(oscuro = false)
            verificarBarraFlotanteSinFondoPresionado(oscuro = false)
            guardarCaptura("marcar-claro")
            tocar("Perfil")
            esperar("Datos de demostración")
            check(buscar("Marcar asistencia") == null) { "La pestaña Marcar sigue visible en accesibilidad al abrir Perfil" }
            guardarCaptura("perfil-claro")
            tocar("Marcar")
            esperar("Marcar asistencia")
            tocar("Modo oscuro")
            esperarFondo(oscuro = true)
            tocar("Kiosco")
            esperar("Kiosco de asistencia")
            tocar("Volver a Marcar")
            tocar("Laboratorio")
            esperar("Volver a Marcar")
            tocar("Volver a Marcar")
            tocar("Perfil")
            esperar("Datos de demostración")
            check(buscar("Marcar asistencia") == null) { "La pestaña Marcar sigue visible en accesibilidad al abrir Perfil" }
            esperar("Juan Perez")
            esperar("Foto de Juan Perez")
            check(buscar("Asistencia") == null) { "El calendario todavía muestra un título" }
            val lunes = limites("Lun")
            val domingo = limites("Dom")
            check(lunes.width() > 0 && domingo.width() > 0 && lunes.top < domingo.bottom && domingo.top < lunes.bottom && lunes.right < domingo.left) {
                "Los días de la semana quedaron en posiciones inesperadas: $lunes y $domingo"
            }
            esperar("Feriado")
            esperar("Licencia aprobada")
            check(buscar("Sáb y dom · Fin de semana") == null)
            verificarBarraFlotanteSinFondoPresionado(oscuro = true)
            guardarCaptura("calendario-colores")
            tocar("Marcar")
            esperar("Marcar asistencia")
            check(buscar("Datos de demostración") == null) { "La pestaña Perfil sigue visible en accesibilidad al volver a Marcar" }
        }

        val hoy = fechaMunicipal()
        val mes = MesPerfil(hoy.take(4).toInt(), hoy.substring(5, 7).toInt())
        val fecha = mes.fecha(1)
        val licencia = SolicitudLicencia("1", "Licencia anual", fecha, fecha, EstadoLicencia.APROBADA)
        var consultas = 0
        montar(actividad) {
            NavegacionAgente(Modifier.fillMaxSize().safeDrawingPadding(), inicio = { Text("Pantalla de marcación", it) }, perfil = {
                PantallaPerfil("Juan Perez", "0260", demostracion = false, modificador = it, cargarMes = { seleccionado ->
                    if (++consultas == 1) throw IOException()
                    if (seleccionado == mes) listOf(AsistenciaDiaria(fecha, EstadoAsistencia.TARDANZA, "Feriado de prueba", "08:13"))
                    else emptyList()
                }, cargarLicencias = { listOf(licencia) })
            })
        }
        tocar("Perfil")
        esperar("Legajo 0260")
        esperar("No se pudo consultar asistencia.")
        desplazarPerfil()
        esperar("Licencia anual")
        esperar("Aprobada")
        desplazarPerfil(haciaAbajo = false)
        tocar("Reintentar asistencia")
        esperar(fechaLegible(fecha) + ". Tardanza")
        esperar(mes.titulo)
        val vecino = mes.desplazar(-1) ?: checkNotNull(mes.desplazar(1))
        tocar(if (vecino.numero < mes.numero) "Mes anterior" else "Mes siguiente")
        esperar(vecino.titulo)
        esperar(fechaLegible(vecino.fecha(1)))
        tocar(if (vecino.numero < mes.numero) "Mes siguiente" else "Mes anterior")
        esperar(mes.titulo)
        esperar(fechaLegible(fecha) + ". Tardanza")
        guardarCaptura("dia-con-tres-eventos")
        tocar(fechaLegible(fecha))
        esperar("Tardanza")
        esperar("Feriado: Feriado de prueba")
        esperar("Licencia aprobada: Licencia anual")
        esperar("Entrada 08:13")
        guardarCaptura("perfil-detalle")
        tocar("Cerrar")
        tocar("Marcar")
        esperar("Pantalla de marcación")
        runOnMainSync { actividad.finish() }
    }

    private fun limites(texto: String): Rect = Rect().also { esperar(texto).getBoundsInScreen(it) }

    private fun desplazarPerfil(haciaAbajo: Boolean = true) {
        val pantalla = targetContext.resources.displayMetrics
        val arriba = pantalla.heightPixels * 2 / 7
        val abajo = pantalla.heightPixels * 5 / 7
        val origen = if (haciaAbajo) abajo else arriba
        val destino = if (haciaAbajo) arriba else abajo
        val centro = pantalla.widthPixels / 2
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand("input swipe $centro $origen $centro $destino 330"))
            .use { it.readBytes() }
    }

    private fun verificar() {
        val paquete = targetContext.packageName
        for (permiso in LabPermissions.forCheckIn(Build.VERSION.SDK_INT)) {
            uiAutomation.grantRuntimePermission(paquete, permiso)
        }
        val actividad = startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        val clave = ByteArray(32) { 42 }
        val trama = ProductionEvidence.frame("kiosco-pruebas", "clave-pruebas", 100, clave, clave, clave)
        val captura = ProductionCapture()
        check(captura.onQr("QR ajeno al kiosco", 50) == null)
        check(captura.onQr(trama.text, 100) == null)
        val par = checkNotNull(captura.onBle(trama.ble, 200))

        montar(actividad) { PantallaCargaMunicipal() }
        esperar("Cargando asistencia…")
        guardarCaptura("carga")

        val agente = UUID.randomUUID().toString()
        val alias = "verificacion.$agente"
        val ambito = ProductionEvidence.encode(MessageDigest.getInstance("SHA-256").digest("verificacion\u0000$agente".toByteArray()))
        val servicio = ProductionCheckIns(targetContext, URL("https://example.invalid"), "verificacion",
            ProductionAgent(agente, "verificacion", { null }, alias))
        val ahora = System.currentTimeMillis() / 60_000 * 60_000
        try {
            runBlocking {
                servicio.enrollmentPublicKey()
                val reciente = servicio.enqueue("entrada", par, ahora)
                val anterior = servicio.enqueue("salida", par, ahora - 8 * 86_400_000L)
                check(fechaEnJws(reciente.jws, reciente.id) == ahora)
                check(servicio.synchronize().associate { it.id to it.fechaCaptura } ==
                    mapOf(reciente.id to ahora, anterior.id to ahora - 8 * 86_400_000L))
            }
            montar(actividad) { ProductionAttendanceScreen(servicio, Modifier.fillMaxSize().safeDrawingPadding(), nombre = "Juan Perez") }
            esperar("Te damos la bienvenida, Juan Perez")
            esperar("Marcaciones recientes")
            esperar(fechaVisible(ahora))
            check(buscar(fechaVisible(ahora - 8 * 86_400_000L)) == null)
            guardarCaptura("historial")
            tocar("Entrada")
            esperar(FaseEscaneo.LEYENDO.mensaje)
            check(buscar("Marcaciones recientes") == null)
            guardarCaptura("escaneo")
            tocar("Cancelar")
            esperar("Marcaciones recientes")
            tocar("Salida")
            esperar(FaseEscaneo.ERROR.mensaje, 17_000)
            guardarCaptura("error")
            esperar("No se detectó un par válido de QR y Bluetooth. Intentá de nuevo.")

            montar(actividad) {
                var fase by remember { mutableStateOf<FaseEscaneo?>(FaseEscaneo.LEYENDO) }
                fase?.let { actual ->
                    VentanaEscaneo(actual, cancelar = { fase = null }, cerrar = { fase = null }, camara = { modificador ->
                        Box(modificador, contentAlignment = Alignment.BottomCenter) {
                            Button(onClick = {
                                val intento = ProductionCapture()
                                intento.onQr(trama.text, 100)
                                if (intento.onBle(trama.ble, 200) != null) fase = FaseEscaneo.CORRECTO
                            }) { Text("Leer datos de prueba") }
                        }
                    })
                }
            }
            tocar("Leer datos de prueba")
            esperar(FaseEscaneo.CORRECTO.mensaje)
            guardarCaptura("correcto")
        } finally {
            montar(actividad) {}
            waitForIdleSync()
            File(targetContext.noBackupFilesDir, "fichadas/$ambito").deleteRecursively()
            almacenClavesAndroid().apply {
                deleteEntry(alias)
                deleteEntry("fichadas.queue.$ambito")
            }
        }
    }

    private fun montar(actividad: MainActivity, reducirMovimiento: Boolean = true, contenido: @Composable () -> Unit) {
        runOnMainSync {
            actividad.setContentView(ComposeView(actividad).apply {
                setContent {
                    MunicipalTheme { CompositionLocalProvider(LocalReduceMotion provides reducirMovimiento, content = contenido) }
                }
            })
        }
    }

    private fun buscar(texto: String, nodo: AccessibilityNodeInfo? = uiAutomation.rootInActiveWindow): AccessibilityNodeInfo? {
        if (nodo == null) return null
        if (listOf(nodo.text, nodo.contentDescription).any { it?.toString()?.let { dato -> dato == texto || dato.startsWith("$texto. ") } == true }) return nodo
        return (0 until nodo.childCount).firstNotNullOfOrNull { buscar(texto, nodo.getChild(it)) }
    }

    private fun esperar(texto: String, plazo: Long = 5_000): AccessibilityNodeInfo {
        val limite = SystemClock.elapsedRealtime() + plazo
        do {
            buscar(texto)?.let { return it }
            SystemClock.sleep(40)
        } while (SystemClock.elapsedRealtime() < limite)
        error("No apareció «$texto»")
    }

    private fun tocar(texto: String) {
        val control = esperar(texto)
        val pulsable = generateSequence(control) { it.parent }.firstOrNull { it.isClickable && it.isEnabled }
        if (pulsable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) return
        val area = Rect().also(control::getBoundsInScreen)
        check(control.isVisibleToUser && !area.isEmpty) { "No se pudo tocar «$texto»" }
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand("input tap ${area.centerX()} ${area.centerY()}"))
            .use { it.readBytes() }
    }

    private fun guardarCaptura(nombre: String) {
        val imagen = uiAutomation.takeScreenshot() ?: error("No se pudo capturar $nombre")
        try {
            guardarCaptura(nombre, imagen)
        } finally {
            imagen.recycle()
        }
    }

    private fun guardarCaptura(nombre: String, imagen: Bitmap) {
        File(targetContext.cacheDir, "verificacion-$nombre.png").outputStream().use { imagen.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
