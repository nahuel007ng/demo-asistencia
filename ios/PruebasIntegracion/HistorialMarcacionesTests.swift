import Foundation
import XCTest
@testable import MunicipalBleLab

final class HistorialMarcacionesTests: XCTestCase {
    func testOrdenaSoloLasMarcacionesDeLasUltimas168Horas() throws {
        let ahora = Date(timeIntervalSince1970: 1_800_000_000)
        let limite = ahora.addingTimeInterval(-168 * 3600)
        let registros = [registro("limite", limite), registro("sin fecha", nil),
                         registro("anterior", limite.addingTimeInterval(-1)),
                         registro("futura", ahora.addingTimeInterval(1)), registro("ultima", ahora)]
        XCTAssertEqual(marcacionesRecientes(registros, ahora: ahora).map(\.id), ["ultima", "limite"])
        let zona = try XCTUnwrap(TimeZone(identifier: "America/Argentina/Catamarca"))
        XCTAssertEqual(fechaVisible(ahora, zona: zona), "15/01/2027 · 05:00")
    }

    func testRecuperaLaFechaFirmadaDeUnRegistroAnterior() throws {
        let contenido = Data(#"{"event_id":"anterior","captured_at":"2027-01-15T08:00:00.000Z"}"#.utf8)
        let carga = contenido.base64EncodedString().replacingOccurrences(of: "=", with: "")
            .replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_")
        var anterior = PendingCheckIn(id: "anterior", action: "entrada", jws: "e30.\(carga).AA")
        let guardado = try JSONEncoder().encode(anterior)
        anterior = try JSONDecoder().decode(PendingCheckIn.self, from: guardado)
        XCTAssertNil(anterior.fechaCaptura)
        XCTAssertEqual(anterior.fechaEnJWS, Date(timeIntervalSince1970: 1_800_000_000))
        anterior.jws = nil
        XCTAssertNil(anterior.fechaEnJWS)
    }

    private func registro(_ id: String, _ fecha: Date?) -> PendingCheckIn {
        PendingCheckIn(id: id, action: "entrada", jws: nil, fechaCaptura: fecha)
    }
}
