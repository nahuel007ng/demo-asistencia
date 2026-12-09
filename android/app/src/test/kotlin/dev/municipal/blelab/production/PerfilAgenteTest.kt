package dev.municipal.blelab.production

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfilAgenteTest {
    @Test fun elMesNavegaDentroDelAnioMunicipal() {
        assertNull(MesPerfil(2026, 1).desplazar(-1))
        assertNull(MesPerfil(2026, 12).desplazar(1))
        assertEquals(MesPerfil(2026, 11), MesPerfil(2026, 12).desplazar(-1))
        assertEquals("2026-12-31", fechaMunicipal(1_798_760_400_000L))
        assertEquals("2027-01-01", fechaMunicipal(1_798_772_400_000L))
    }

    @Test fun elCalendarioCombinaIndicadoresYRespetaFechasFuturas() {
        val mes = MesPerfil(2028, 1)
        val aportes = listOf(
            AsistenciaDiaria("2028-01-01", EstadoAsistencia.CORRECTA, "Año Nuevo", "07:58", "14:00"),
            AsistenciaDiaria("2028-01-02", EstadoAsistencia.AUSENCIA, "Feriado de prueba"),
        )
        val licencias = listOf(
            SolicitudLicencia("1", "Anual", "2027-12-31", "2028-01-02", EstadoLicencia.APROBADA),
            SolicitudLicencia("2", "Estudio", "2028-01-01", "2028-01-03", EstadoLicencia.PENDIENTE),
            SolicitudLicencia("3", "Personal", "2028-01-03", "2028-01-03", EstadoLicencia.RECHAZADA),
        )
        val semanas = calendarioDeMes(mes, "2028-01-01", aportes, licencias)
        assertEquals(6, semanas.size)
        assertNull(semanas.first().first())
        val dias = semanas.flatten().filterNotNull()
        assertEquals(31, dias.size)
        assertTrue(dias[0].finDeSemana)
        assertEquals("Año Nuevo", dias[0].feriado)
        assertEquals(EstadoAsistencia.CORRECTA, dias[0].estado)
        assertEquals("07:58", dias[0].entrada)
        assertEquals(listOf("Anual"), dias[0].licencias)
        assertTrue(dias[1].futuro)
        assertNull(dias[1].estado)
        assertEquals(listOf("Anual"), dias[1].licencias)
        assertEquals("Feriado de prueba", dias[1].feriado)
        assertFalse(dias[2].finDeSemana)
        assertEquals(emptyList<String>(), dias[2].licencias)
        assertEquals(29, calendarioDeMes(MesPerfil(2028, 2), "2028-02-28", emptyList(), emptyList()).flatten().count { it != null })
    }

    @Test fun elDecodificadorConservaLaFechaOficialYRechazaOtroMes() {
        val valido = mapOf("fecha" to "2026-03-08", "estado" to "tardanza", "entrada" to "08:13", "salida" to "25:00")
        val dias = leerAsistenciaPerfil(mapOf("dias" to listOf(valido)), MesPerfil(2026, 3))
        assertEquals(listOf(AsistenciaDiaria("2026-03-08", EstadoAsistencia.TARDANZA, entrada = "08:13")), dias)
        assertTrue(runCatching { leerAsistenciaPerfil(mapOf("dias" to listOf(valido)), MesPerfil(2026, 4)) }.isFailure)
        assertTrue(runCatching { leerAsistenciaPerfil(mapOf("dias" to listOf(valido, valido)), MesPerfil(2026, 3)) }.isFailure)
    }
}
