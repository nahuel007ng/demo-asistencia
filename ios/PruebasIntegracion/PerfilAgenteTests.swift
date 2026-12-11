import Foundation
import XCTest
@testable import MunicipalBleLab

final class PerfilAgenteTests: XCTestCase {
    func testElMesNavegaDentroDelAnioMunicipal() {
        XCTAssertNil(MesPerfil(anio: 2026, numero: 1).desplazar(-1))
        XCTAssertNil(MesPerfil(anio: 2026, numero: 12).desplazar(1))
        XCTAssertEqual(MesPerfil(anio: 2026, numero: 12).desplazar(-1), MesPerfil(anio: 2026, numero: 11))
        XCTAssertEqual(fechaMunicipal(Date(timeIntervalSince1970: 1_798_760_400)), "2026-12-31")
        XCTAssertEqual(fechaMunicipal(Date(timeIntervalSince1970: 1_798_772_400)), "2027-01-01")
    }

    func testElCalendarioCombinaIndicadoresYRespetaFechasFuturas() {
        let mes = MesPerfil(anio: 2028, numero: 1)
        let aportes = [AsistenciaDiaria(fecha: "2028-01-01", estado: .correcta, feriado: "Año Nuevo", entrada: "07:58", salida: "14:00"),
                       AsistenciaDiaria(fecha: "2028-01-02", estado: .ausencia, feriado: "Feriado de prueba")]
        let licencias = [SolicitudLicencia(id: "1", tipo: "Anual", desde: "2027-12-31", hasta: "2028-01-02", estado: .aprobada),
                         SolicitudLicencia(id: "2", tipo: "Estudio", desde: "2028-01-01", hasta: "2028-01-03", estado: .pendiente),
                         SolicitudLicencia(id: "3", tipo: "Personal", desde: "2028-01-03", hasta: "2028-01-03", estado: .rechazada)]
        let semanas = calendarioDeMes(mes, hoy: "2028-01-01", registros: aportes, licencias: licencias)
        XCTAssertEqual(semanas.count, 6)
        XCTAssertNil(semanas[0][0])
        let dias = semanas.flatMap { $0.compactMap { $0 } }
        XCTAssertEqual(dias.count, 31)
        XCTAssertTrue(dias[0].finDeSemana)
        XCTAssertEqual(dias[0].feriado, "Año Nuevo")
        XCTAssertEqual(dias[0].estado, .correcta)
        XCTAssertEqual(dias[0].entrada, "07:58")
        XCTAssertEqual(dias[0].licencias, ["Anual"])
        XCTAssertTrue(dias[1].futuro)
        XCTAssertNil(dias[1].estado)
        XCTAssertEqual(dias[1].licencias, ["Anual"])
        XCTAssertEqual(dias[1].feriado, "Feriado de prueba")
        XCTAssertFalse(dias[2].finDeSemana)
        XCTAssertTrue(dias[2].licencias.isEmpty)
        XCTAssertEqual(calendarioDeMes(MesPerfil(anio: 2028, numero: 2), hoy: "2028-02-28", registros: [], licencias: [])
            .flatMap { $0.compactMap { $0 } }.count, 29)
    }

    func testElDecodificadorConservaLaFechaOficialYRechazaOtroMes() throws {
        let dia = ["fecha": "2026-03-08", "estado": "tardanza", "entrada": "08:13", "salida": "25:00"]
        let mes = MesPerfil(anio: 2026, numero: 3)
        let dias = try leerAsistenciaPerfil(["dias": [dia]], mes: mes)
        XCTAssertEqual(dias, [AsistenciaDiaria(fecha: "2026-03-08", estado: .tardanza, entrada: "08:13")])
        XCTAssertThrowsError(try leerAsistenciaPerfil(["dias": [dia]], mes: MesPerfil(anio: 2026, numero: 4)))
        XCTAssertThrowsError(try leerAsistenciaPerfil(["dias": [dia, dia]], mes: mes))
    }

    func testMesesParaPrecargarIncluyeVecinosValidos() {
        XCTAssertEqual(mesesParaPrecargar(MesPerfil(anio: 2026, numero: 1)), [MesPerfil(anio: 2026, numero: 2)])
        XCTAssertEqual(mesesParaPrecargar(MesPerfil(anio: 2026, numero: 12)), [MesPerfil(anio: 2026, numero: 11)])
        XCTAssertEqual(
            mesesParaPrecargar(MesPerfil(anio: 2026, numero: 6)),
            [MesPerfil(anio: 2026, numero: 5), MesPerfil(anio: 2026, numero: 7)]
        )
    }
}
