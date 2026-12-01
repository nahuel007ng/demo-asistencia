package dev.municipal.blelab.production

internal class RelojKiosco {
    private var horaServidor: Long? = null
    private var puntoMedio = 0L
    private var fin = 0L

    @Synchronized fun actualizar(horaServidor: Long, inicio: Long, fin: Long): Boolean {
        val demora = fin - inicio
        if (horaServidor <= 0 || demora !in 0..2_000) return false
        this.horaServidor = horaServidor
        puntoMedio = inicio + demora / 2
        this.fin = fin
        return true
    }

    @Synchronized fun hora(actual: Long): Long? = horaServidor?.takeIf { actual - fin in 0 until 300_000 }
        ?.plus(actual - puntoMedio)
}

internal class ProvisionKiosco(val kiosco: String, val clave: String, val desde: Long, val secretoHex: String) {
    init {
        require(identificador.matches(kiosco) && identificador.matches(clave))
        require(desde in 1..16_893_486_718 && hexadecimal.matches(secretoHex))
    }

    fun claveProductiva(): ProvisionedKioskKey = ProvisionedKioskKey(clave, ByteArray(32) { posicion ->
        secretoHex.substring(posicion * 2, posicion * 2 + 2).toInt(16).toByte()
    })

    private companion object {
        val identificador = Regex("[a-z0-9][a-z0-9_-]{0,31}")
        val hexadecimal = Regex("[a-fA-F0-9]{64}")
    }
}

internal class ClavesKiosco(provisiones: List<ProvisionKiosco>) {
    private val claves = provisiones.sortedByDescending { it.desde }.map { it.desde to it.claveProductiva() }

    init {
        require(provisiones.map { it.kiosco }.distinct().size <= 1)
        require(provisiones.map { it.desde }.distinct().size == provisiones.size)
        require(provisiones.map { it.clave }.distinct().size == provisiones.size)
    }

    fun paraVentana(ventana: Long): ProvisionedKioskKey? = claves.firstOrNull { it.first <= ventana }?.second
}
