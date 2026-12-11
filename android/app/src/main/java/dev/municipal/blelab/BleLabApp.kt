package dev.municipal.blelab

import android.app.Application
import dev.municipal.blelab.production.ProductionCheckIns
import dev.municipal.blelab.production.ProductionKiosk
import dev.municipal.blelab.production.IntegracionAndroid
import java.net.URI

open class BleLabApp : Application() {
    open val productionMode = false
    open val productionAgent: ProductionCheckIns? = null
    open val productionKiosk: ProductionKiosk? = null
    internal val integracion by lazy {
        BuildConfig.ORIGEN_ASISTENCIA.takeIf(String::isNotBlank)?.let { origen ->
            IntegracionAndroid(this, URI(origen).toURL())
        }
    }
}
