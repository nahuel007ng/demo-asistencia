package dev.municipal.blelab

import android.app.Application
import dev.municipal.blelab.production.ProductionCheckIns
import dev.municipal.blelab.production.ProductionKiosk

open class BleLabApp : Application() {
    /** A municipal deployment supplies one role after session or kiosk provisioning. */
    open val productionMode = false
    open val productionAgent: ProductionCheckIns? = null
    open val productionKiosk: ProductionKiosk? = null
}
