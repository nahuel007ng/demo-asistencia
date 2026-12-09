import XCTest
@testable import MunicipalBleLab

final class IdentidadVisualTests: XCTestCase {

    func testElBotonPierdeRelieveAlPresionarYRespetaElMovimientoReducido() {
        let reposo = relieveBoton(0, reducirMovimiento: false)
        let presionado = relieveBoton(1, reducirMovimiento: false)
        let reducido = relieveBoton(1, reducirMovimiento: true)
        XCTAssertEqual(reposo.escala, 1)
        XCTAssertEqual(reposo.descenso, 0)
        XCTAssertLessThan(presionado.escala, reposo.escala)
        XCTAssertGreaterThan(presionado.descenso, reposo.descenso)
        XCTAssertLessThan(presionado.sombra, reposo.sombra)
        XCTAssertEqual(reducido.escala, reposo.escala)
        XCTAssertEqual(reducido.descenso, reposo.descenso)
        XCTAssertEqual(reducido.sombra, presionado.sombra)
    }

    func testElCalendarioConservaLosColoresDeEventosSimultaneos() {
        let dia = DiaPerfil(fecha: "2026-12-12", numero: 12, futuro: false, finDeSemana: true,
                            estado: .tardanza, feriado: "Feriado", licencias: ["Licencia anual"], entrada: nil, salida: nil)
        let sabado = DiaPerfil(fecha: dia.fecha, numero: dia.numero, futuro: false, finDeSemana: true,
                              estado: nil, feriado: nil, licencias: [], entrada: nil, salida: nil)
        XCTAssertEqual(eventosDelDia(dia), [.tardanza, .feriado, .licencia])
        XCTAssertTrue(eventosDelDia(sabado).isEmpty)
        XCTAssertEqual(EventoCalendario.licencia.color, PaletaOscura.primario)
        XCTAssertEqual(Set(EventoCalendario.allCases.map { $0.color }).count, 5)
        XCTAssertTrue(EventoCalendario.allCases.allSatisfy { contrasteSrgb(PaletaOscura.superficie, $0.color) >= 4.5 })
    }

    func testElMarcoRepresentaElResultadoDelIntento() throws {
        let leyendo = try XCTUnwrap(faseEscaneoDeLaboratorio(nil, faseMarcacion: "listening"))
        XCTAssertEqual(leyendo, .leyendo)
        XCTAssertEqual(leyendo.color, PaletaOscura.acento)
        XCTAssertTrue(leyendo.pulsa(reducirMovimiento: false))
        XCTAssertFalse(leyendo.pulsa(reducirMovimiento: true))
        XCTAssertEqual(faseEscaneoDeLaboratorio(leyendo, faseMarcacion: "accepted")?.color, PaletaOscura.confirmacion)
        XCTAssertEqual(faseEscaneoDeLaboratorio(leyendo, faseMarcacion: "retry")?.color, PaletaOscura.error)
        XCTAssertEqual(faseEscaneoDeLaboratorio(leyendo, faseMarcacion: "bloqueada")?.color, PaletaOscura.error)
        XCTAssertNil(faseEscaneoDeLaboratorio(nil, faseMarcacion: "accepted"))
        XCTAssertNil(faseEscaneoDeLaboratorio(leyendo, faseMarcacion: "idle"))
    }

    func testElArranqueNativoReservaElLogoParaLaPantallaDeCarga() throws {
        let ios = URL(fileURLWithPath: #filePath).deletingLastPathComponent().deletingLastPathComponent()
        for ruta in ["MunicipalBleLab/Info.plist", "XtoolInfo.plist"] {
            let datos = try Data(contentsOf: ios.appendingPathComponent(ruta))
            let plist = try XCTUnwrap(PropertyListSerialization.propertyList(from: datos, format: nil) as? [String: Any])
            let arranque = try XCTUnwrap(plist["UILaunchScreen"] as? [String: Any])
            XCTAssertNil(arranque["UIImageName"])
        }
    }

    func testPaletaInstitucionalConContrasteParaTextoYAcciones() {
        XCTAssertEqual(PaletaOscura.fondo, 0x002454)
        XCTAssertEqual(PaletaOscura.superficie, 0x001A3D)
        let pares = [(PaletaOscura.texto, PaletaOscura.fondo), (PaletaOscura.secundario, PaletaOscura.superficie),
                     (PaletaOscura.superficie, PaletaOscura.primario), (PaletaOscura.superficie, PaletaOscura.acento),
                     (PaletaOscura.texto, PaletaOscura.confirmacion), (PaletaOscura.texto, PaletaOscura.error)]
        XCTAssertTrue(pares.allSatisfy { contrasteSrgb($0.0, $0.1) >= 4.5 })
    }

    func testArranqueEsperaSoloLaLecturaLocal() {
        XCTAssertEqual(rutaDeInicio(lecturaLista: false, destino: .fichada), .carga)
        XCTAssertEqual(rutaDeInicio(lecturaLista: true, destino: .fichada), .fichada)
        XCTAssertEqual(rutaDeInicio(lecturaLista: true, destino: .error), .error)
    }

    func testLaPreferenciaDeMovimientoCambiaLaDuracion() {
        XCTAssertEqual(duracionTransicion(reducirMovimiento: false), 0.2)
        XCTAssertEqual(duracionTransicion(reducirMovimiento: true), 0)
    }

    func testElEstadoPendienteUsaNaranjaYLaRevisionUsaCeleste() {
        XCTAssertEqual(colorResultado(.pendiente), PaletaOscura.acento)
        XCTAssertEqual(colorResultado(.aviso), PaletaOscura.primario)
    }
}
