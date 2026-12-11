import Foundation
import XCTest
@testable import MunicipalBleLab

final class SesionAsignadaTests: XCTestCase {
    func testConsultaElMesDelAgenteYReintentaUnaVezConLaSesionRenovada() async throws {
        let entorno = EntornoSesion()
        let sesion = entorno.crearSesion()
        let identidad = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
        let dias = try await sesion.asistenciaDelAgente(identidad, mes: MesPerfil(anio: 2026, numero: 12))
        let licencias = try await sesion.licenciasDelAgente(identidad)
        XCTAssertTrue(dias.isEmpty)
        XCTAssertTrue(licencias.isEmpty)
        let consultas = entorno.peticiones.filter { $0.ruta == "/v1/me/asistencia" }
        XCTAssertEqual(consultas.map { $0.cabeceras["Authorization"] }, ["Bearer acceso-1", "Bearer acceso-2"])
        XCTAssertTrue(consultas.allSatisfy { $0.consulta == ["mes": "2026-12"] && $0.cuerpo == nil })
        let otraIdentidad = IdentidadInstalacion(legajo: "otro", identificadorDispositivo: identidad.identificadorDispositivo,
                                                 identificadorClaveLocal: identidad.identificadorClaveLocal)
        do {
            _ = try await sesion.licenciasDelAgente(otraIdentidad)
            XCTFail("La instalación pertenece a otro agente")
        } catch let error as ErrorAsistencia {
            XCTAssertEqual(error.codigo, "sesion_invalida")
        }
        XCTAssertEqual(entorno.peticiones.filter { $0.ruta == "/v1/me/licencias" }.count, 1)
    }

    func testLeeElNombreSoloDelPerfilDeLaInstalacion() async throws {
        let entorno = EntornoSesion()
        let sesion = entorno.crearSesion()
        _ = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
        entorno.perfil = ["legajo": "0001", "device_id": entorno.dispositivo, "nombre": "  Juan Perez ", "foto_jpeg": "/9j/2Q=="]
        let agente = try await sesion.perfilDelAgente()
        XCTAssertEqual(agente?.nombre, "Juan Perez")
        XCTAssertEqual(agente?.foto, Data([0xff, 0xd8, 0xff, 0xd9]))
        entorno.perfil["nombre"] = "  "
        entorno.perfil["foto_jpeg"] = "AAECAw=="
        let vacio = try await sesion.perfilDelAgente()
        XCTAssertNil(vacio?.nombre)
        XCTAssertNil(vacio?.foto)
        entorno.perfil["nombre"] = 42
        let invalido = try await sesion.perfilDelAgente()
        XCTAssertNil(invalido?.nombre)
        entorno.perfil["legajo"] = "9999"
        do {
            _ = try await sesion.perfilDelAgente()
            XCTFail("El perfil pertenece a otro legajo")
        } catch let error as ErrorAsistencia {
            XCTAssertEqual(error.codigo, "respuesta_invalida")
        }
    }

    func testFirmaElNonceDecodificadoYConservaLaClave() async throws {
        let entorno = EntornoSesion()
        let sesion = entorno.crearSesion()
        let identidad = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
        XCTAssertEqual(identidad.identificadorDispositivo, entorno.dispositivo.lowercased())
        XCTAssertEqual(identidad.identificadorClaveLocal, "clave-local")
        XCTAssertEqual(entorno.datosFirmados, [Data(0..<32)])
        XCTAssertEqual(entorno.peticiones.map(\.ruta), ["/v1/meta", "/v1/enrolamientos/desafios", "/v1/enrolamientos"])
        XCTAssertEqual(entorno.peticiones.last?.cabeceras["X-Device-Signature"], "AQI")
        let token = await entorno.crearSesion().token(forzar: false)
        XCTAssertEqual(token, "acceso-1")
    }

    func testRenovacionesConcurrentesCompartenElNuevoToken() async throws {
        let entorno = EntornoSesion()
        let sesion = entorno.crearSesion()
        _ = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
        entorno.hora += 900_000
        async let primero = sesion.token(forzar: false)
        async let segundo = sesion.token(forzar: false)
        let tokens = await [primero, segundo]
        XCTAssertEqual(tokens, ["acceso-2", "acceso-2"])
        XCTAssertEqual(entorno.peticiones.filter { $0.ruta == "/v1/auth/token" }.count, 1)
        XCTAssertEqual(entorno.datosFirmados.last, Data("ASIS-refresh-v1\nrenovacion-1\n\(entorno.hora)".utf8))
        XCTAssertEqual(entorno.persistido.sesion?.tokenAcceso, "acceso-2")
    }

    func testRenovacionAmbiguaNoReutilizaElTokenTrasReiniciar() async throws {
        let entorno = EntornoSesion()
        let sesion = entorno.crearSesion()
        let identidad = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
        entorno.perderRenovacion = true
        let token = await sesion.token(forzar: true)
        let tokenTrasReinicio = await entorno.crearSesion().token(forzar: false)
        XCTAssertNil(token)
        XCTAssertNil(tokenTrasReinicio)
        XCTAssertEqual(entorno.peticiones.filter { $0.ruta == "/v1/auth/token" }.count, 1)
        XCTAssertEqual(entorno.persistido.sesion?.identidad, identidad)
        XCTAssertTrue(entorno.persistido.requiereRecuperacion)
    }

    func testErrorDelCodigoPermiteCorregirloYAltaAmbiguaImpideReenviar() async throws {
        let entorno = EntornoSesion()
        let sesion = entorno.crearSesion()
        entorno.codigoInvalido = true
        await comprobarError("CODIGO_ENROLAMIENTO_INVALIDO", sesion: sesion)
        entorno.codigoInvalido = false
        entorno.perderAlta = true
        await comprobarError("alta_sin_confirmacion", sesion: sesion)
        await comprobarError("alta_sin_confirmacion", sesion: entorno.crearSesion())
        XCTAssertEqual(entorno.peticiones.filter { $0.ruta == "/v1/enrolamientos" }.count, 2)
    }

    func testUnReciboNecesitaElEventoElEstadoHttpYLaMarcacionEsperados() {
        let evento = UUID().uuidString.lowercased()
        let marcacion = UUID().uuidString.lowercased()
        let datos = ["event_id": evento, "decision": "aceptada", "checkin_id": marcacion]
        XCTAssertEqual(interpretarRecibo(.init(422, datos), evento: evento, consulta: false).decision, "retry")
        XCTAssertEqual(interpretarRecibo(.init(201, datos.filter { $0.key != "checkin_id" }), evento: evento, consulta: false).decision, "retry")
        XCTAssertEqual(interpretarRecibo(.init(201, datos), evento: "otro", consulta: false).decision, "retry")
        XCTAssertEqual(interpretarRecibo(.init(201, datos), evento: evento, consulta: false).marcacion, marcacion)
        XCTAssertEqual(interpretarRecibo(.init(200, datos), evento: evento, consulta: true).marcacion, marcacion)
    }

    func testRechazoDeFormatoPermiteCorregirYMuestraLaReferencia() async {
        let entorno = EntornoSesion()
        entorno.legajoInvalido = true
        do {
            _ = try await entorno.crearSesion().enrolar(legajo: "legajo incorrecto", codigo: "codigo-prueba")
            XCTFail("Se esperaba un rechazo de formato")
        } catch let error as ErrorAsistencia {
            XCTAssertTrue(error.mensaje.contains("legajo"))
            XCTAssertTrue(error.mensaje.contains(entorno.referencia))
        } catch { XCTFail("Se esperaba un error de asistencia") }
        XCTAssertFalse(entorno.persistido.altaSinConfirmar)
        XCTAssertEqual(entorno.persistido.identificadorClaveLocal, "clave-local")
    }

    func testReintentoConfirmadoConservaLaClave() async throws {
        let entorno = EntornoSesion()
        entorno.perderAlta = true
        let sesion = entorno.crearSesion()
        await comprobarError("alta_sin_confirmacion", sesion: sesion)
        XCTAssertTrue(entorno.persistido.altaSinConfirmar)
        try await sesion.prepararReintentoAlta()
        XCTAssertFalse(entorno.persistido.altaSinConfirmar)
        XCTAssertEqual(entorno.persistido.identificadorClaveLocal, "clave-local")
        XCTAssertEqual(entorno.peticiones.filter { $0.ruta == "/v1/enrolamientos" }.count, 1)
        entorno.perderAlta = false
        let identidad = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
        try await sesion.prepararReintentoAlta()
        XCTAssertEqual(entorno.persistido.sesion?.identidad, identidad)
    }

    private func comprobarError(_ codigo: String, sesion: SesionAsignada) async {
        do {
            _ = try await sesion.enrolar(legajo: "0001", codigo: "codigo-prueba")
            XCTFail("Se esperaba un error de enrolamiento")
        } catch let error as ErrorAsistencia {
            XCTAssertEqual(error.codigo, codigo)
        } catch {
            XCTFail("Se esperaba un error de asistencia")
        }
    }
}

private final class EntornoSesion {
    let dispositivo = "F9514C33-628D-4DFE-AFEC-C6778665D55B"
    let referencia = "7f513890-396a-46a6-9826-50d930ceb322"
    var hora: Int64 = 1_800_000_000_000
    var persistido = EstadoInstalacion()
    var peticiones: [SolicitudAsistencia] = []
    var datosFirmados: [Data] = []
    var perderRenovacion = false
    var perderAlta = false
    var codigoInvalido = false
    var legajoInvalido = false
    var perfil: [String: Any] = [:]
    var consultasDeAsistencia = 0

    func crearSesion() -> SesionAsignada {
        SesionAsignada(solicitar: solicitar, leer: { self.persistido }, guardar: { self.persistido = $0 },
                       crearIdentificador: { "clave-local" }, obtenerClavePublica: { _ in Data([3, 4]) },
                       firmar: { _, datos in self.datosFirmados.append(datos); return Data([1, 2]) },
                       horaLocal: { self.hora }, version: "0.1.0", modelo: "Equipo de prueba")
    }

    func solicitar(_ solicitud: SolicitudAsistencia) async throws -> RespuestaAsistencia {
        peticiones.append(solicitud)
        switch solicitud.ruta {
        case "/v1/meta": return RespuestaAsistencia(200, ["min_app_version": ["ios": "0.1.0"],
                                                         "baliza": ["uuid": "A60C6017-68BD-491A-AD3D-0B0294B6A2CC"]])
        case "/v1/time": return RespuestaAsistencia(200, ["server_time_ms": hora])
        case "/v1/me": return RespuestaAsistencia(200, perfil)
        case "/v1/me/asistencia":
            consultasDeAsistencia += 1
            if consultasDeAsistencia == 1 { return RespuestaAsistencia(401, ["code": "sesion_invalida"]) }
            return RespuestaAsistencia(200, ["dias": []])
        case "/v1/me/licencias": return RespuestaAsistencia(200, ["licencias": []])
        case "/v1/enrolamientos/desafios":
            return RespuestaAsistencia(201, ["desafio_id": UUID().uuidString,
                                             "nonce": "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"])
        case "/v1/enrolamientos":
            if perderAlta { throw URLError(.timedOut) }
            if codigoInvalido { return RespuestaAsistencia(400, ["code": "CODIGO_ENROLAMIENTO_INVALIDO"]) }
            if legajoInvalido { return RespuestaAsistencia(422, ["code": "REQUEST_INVALIDO", "request_id": referencia,
                                                               "errors": [["pointer": "/legajo"]]]) }
            return RespuestaAsistencia(201, tokens(1).merging(["legajo": "0001", "device_id": dispositivo,
                                                               "server_time_ms": hora]) { _, nuevo in nuevo })
        case "/v1/auth/token":
            if perderRenovacion { throw URLError(.timedOut) }
            return RespuestaAsistencia(200, tokens(2))
        default: throw URLError(.unsupportedURL)
        }
    }

    private func tokens(_ indice: Int) -> [String: Any] {
        ["access_token": "acceso-\(indice)", "refresh_token": "renovacion-\(indice)", "expires_in": 900, "token_type": "Bearer"]
    }
}
