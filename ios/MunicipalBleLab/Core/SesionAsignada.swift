import Foundation

struct SolicitudAsistencia {
    let ruta: String
    var cabeceras: [String: String] = [:]
    var cuerpo: [String: Any]? = nil
    var consulta: [String: String] = [:]
}

struct RespuestaAsistencia {
    let estado: Int
    let datos: [String: Any]
    let espera: String?

    init(_ estado: Int, _ datos: [String: Any], espera: String? = nil) {
        self.estado = estado
        self.datos = datos
        self.espera = espera
    }

    func exigir(_ esperado: Int) throws -> [String: Any] {
        guard estado == esperado else { throw ErrorAsistencia(datos["code"] as? String ?? "servicio_no_disponible") }
        return datos
    }
}

struct ReciboAsistencia {
    let decision: String
    let marcacion: String?
}

func interpretarRecibo(_ respuesta: RespuestaAsistencia, evento: String, consulta: Bool) -> ReciboAsistencia {
    let codigo = respuesta.datos["code"] as? String
    if respuesta.estado == 401, codigo == "sesion_invalida" { return .init(decision: "sesion_invalida", marcacion: nil) }
    if [400, 403, 409, 415].contains(respuesta.estado), codigo?.isEmpty == false {
        return .init(decision: "rechazada", marcacion: nil)
    }
    let reintentar = ReciboAsistencia(decision: "retry", marcacion: nil)
    guard respuesta.datos["event_id"] as? String == evento, let decision = respuesta.datos["decision"] as? String else {
        return reintentar
    }
    let estadoEnvio: Int
    switch decision {
    case "aceptada", "aceptada_con_observacion": estadoEnvio = 201
    case "en_revision": estadoEnvio = 202
    case "rechazada": estadoEnvio = 422
    default: return reintentar
    }
    let marcacion = respuesta.datos["checkin_id"] as? String
    guard respuesta.estado == (consulta ? 200 : estadoEnvio), (estadoEnvio == 201) == (marcacion != nil) else {
        return reintentar
    }
    if let marcacion, UUID(uuidString: marcacion) == nil { return reintentar }
    return .init(decision: decision, marcacion: marcacion)
}

struct ErrorAsistencia: Error {
    let codigo: String
    let referencia: String?

    init(_ codigo: String, referencia: String? = nil) {
        self.codigo = codigo
        self.referencia = referencia
    }

    var mensaje: String {
        let texto: String
        switch codigo {
        case "CODIGO_ENROLAMIENTO_INVALIDO": texto = "El código no es válido o venció. Revisá el código."
        case "DESAFIO_INVALIDO": texto = "El desafío venció. Volvé a intentar."
        case "FIRMA_INVALIDA": texto = "La API no pudo verificar la clave del teléfono. Contactá al responsable."
        case "REENROLAMIENTO_REQUIERE_APROBACION": texto = "El agente ya tiene un teléfono activo. Contactá al responsable."
        case "alta_sin_confirmacion": texto = "El alta quedó sin confirmar. Pedile al responsable que revise el enrolamiento."
        case "actualizacion_requerida": texto = "Actualizá la app para usar este ambiente."
        case "perfil_incompatible": texto = "La baliza de este ambiente usa otro perfil. Contactá al responsable."
        case "datos_incompletos": texto = "Ingresá el legajo y el código."
        case "legajo_formato": texto = "La API rechazó el formato del legajo. Copiá el legajo de la lista. Conservá los ceros iniciales."
        case "codigo_formato": texto = "La API rechazó el formato del código. Copiá el código de la lista."
        case "REQUEST_INVALIDO": texto = "La API rechazó los datos del alta. Compartí la referencia con el responsable."
        default: texto = "No se pudo comunicar con la API. Revisá la conexión y volvé a intentar."
        }
        return referencia.map { "\(texto) Referencia \($0)." } ?? texto
    }
}

struct IdentidadInstalacion: Codable, Equatable {
    let legajo: String
    let identificadorDispositivo: String
    let identificadorClaveLocal: String
}

struct CredencialesInstalacion: Codable {
    let identidad: IdentidadInstalacion
    let tokenAcceso: String
    let tokenRenovacion: String
    let venceEn: Int64

    init(identidad: IdentidadInstalacion, datos: [String: Any], hora: Int64) throws {
        guard let acceso = datos["access_token"] as? String, !acceso.isEmpty,
              let renovacion = datos["refresh_token"] as? String, !renovacion.isEmpty,
              (datos["token_type"] as? String ?? "Bearer").lowercased() == "bearer" else {
            throw ErrorAsistencia("respuesta_invalida")
        }
        let segundos = datos["expires_in"] as? Int64 ?? 900
        guard (1...86_400).contains(segundos) else { throw ErrorAsistencia("respuesta_invalida") }
        self.identidad = identidad
        tokenAcceso = acceso
        tokenRenovacion = renovacion
        venceEn = hora + segundos * 1_000
    }
}

struct EstadoInstalacion: Codable {
    var identificadorClaveLocal: String? = nil
    var altaSinConfirmar = false
    var requiereRecuperacion = false
    var sesion: CredencialesInstalacion? = nil
}

struct PerfilSesion {
    let nombre: String?
    let foto: Data?
}

struct ConfiguracionAsistencia {
    let origen: URL
    let usarNgrok: Bool

    init(origen: URL, usarNgrok: Bool) throws {
        guard origen.scheme == "https", origen.host?.isEmpty == false, origen.user == nil, origen.password == nil,
              origen.query == nil, origen.fragment == nil, origen.path == "" || origen.path == "/" else {
            throw ErrorAsistencia("origen_invalido")
        }
        self.origen = origen
        self.usarNgrok = usarNgrok
    }

    func cabeceras(para solicitud: SolicitudAsistencia) -> [String: String] {
        var cabeceras = solicitud.cabeceras
        cabeceras["Accept"] = "application/json, application/problem+json"
        if solicitud.cuerpo != nil { cabeceras["Content-Type"] = "application/json" }
        if usarNgrok { cabeceras["ngrok-skip-browser-warning"] = "1" }
        return cabeceras
    }
}

actor SesionAsignada {
    private let solicitar: (SolicitudAsistencia) async throws -> RespuestaAsistencia
    private let leer: () throws -> EstadoInstalacion
    private let guardar: (EstadoInstalacion) throws -> Void
    private let crearIdentificador: () -> String
    private let obtenerClavePublica: (String) throws -> Data
    private let firmar: (String, Data) throws -> Data
    private let horaLocal: () -> Int64
    private let version: String
    private let modelo: String
    private var enrolando = false
    private var renovacion: Task<String?, Never>?

    init(solicitar: @escaping (SolicitudAsistencia) async throws -> RespuestaAsistencia,
         leer: @escaping () throws -> EstadoInstalacion, guardar: @escaping (EstadoInstalacion) throws -> Void,
         crearIdentificador: @escaping () -> String, obtenerClavePublica: @escaping (String) throws -> Data,
         firmar: @escaping (String, Data) throws -> Data, horaLocal: @escaping () -> Int64,
         version: String, modelo: String) {
        self.solicitar = solicitar
        self.leer = leer
        self.guardar = guardar
        self.crearIdentificador = crearIdentificador
        self.obtenerClavePublica = obtenerClavePublica
        self.firmar = firmar
        self.horaLocal = horaLocal
        self.version = version
        self.modelo = modelo
    }

    func estado() throws -> EstadoInstalacion { try leer() }

    func prepararReintentoAlta() throws {
        var estado = try leer()
        guard !enrolando, estado.sesion == nil, estado.altaSinConfirmar else { return }
        estado.altaSinConfirmar = false
        try guardar(estado)
    }

    func enrolar(legajo: String, codigo: String) async throws -> IdentidadInstalacion {
        guard !enrolando else { throw ErrorAsistencia("alta_en_curso") }
        enrolando = true
        defer { enrolando = false }
        var estado = try leer()
        if let identidad = estado.sesion?.identidad { return identidad }
        guard !estado.altaSinConfirmar else { throw ErrorAsistencia("alta_sin_confirmacion") }
        let legajo = legajo.trimmingCharacters(in: .whitespacesAndNewlines)
        let codigo = codigo.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !legajo.isEmpty, !codigo.isEmpty, legajo.count <= 128, codigo.count <= 128 else {
            throw ErrorAsistencia("datos_incompletos")
        }
        try await verificarAmbiente()
        let identificador = estado.identificadorClaveLocal ?? crearIdentificador()
        let clave = try obtenerClavePublica(identificador)
        estado.identificadorClaveLocal = identificador
        try guardar(estado)
        let desafio = try await solicitar(.init(ruta: "/v1/enrolamientos/desafios", cabeceras: cabeceras,
                                                 cuerpo: ["plataforma": "ios"])).exigir(201)
        guard let identificadorDesafio = desafio["desafio_id"] as? String, !identificadorDesafio.isEmpty,
              let nonce = desafio["nonce"] as? String, let bytes = decodificarNonce(nonce) else {
            throw ErrorAsistencia("respuesta_invalida")
        }
        let firma = codificarBase64(try firmar(identificador, bytes))
        var cabecerasAlta = cabeceras
        cabecerasAlta["X-Device-Signature"] = firma
        estado.altaSinConfirmar = true
        try guardar(estado)
        let respuesta: RespuestaAsistencia
        do {
            respuesta = try await solicitar(.init(ruta: "/v1/enrolamientos", cabeceras: cabecerasAlta,
                cuerpo: ["desafio_id": identificadorDesafio, "codigo": codigo, "legajo": legajo,
                         "public_key": codificarBase64(clave), "plataforma": "ios", "modelo": modelo,
                         "app_version": version, "attestation": ["tipo": "ninguna"]]))
        } catch { throw ErrorAsistencia("alta_sin_confirmacion") }
        if respuesta.estado != 201 {
            if let rechazo = errorDeAlta(respuesta) {
                estado.altaSinConfirmar = false
                try guardar(estado)
                throw rechazo
            }
            throw ErrorAsistencia("alta_sin_confirmacion")
        }
        guard let dispositivo = respuesta.datos["device_id"] as? String,
              let uuid = UUID(uuidString: dispositivo), respuesta.datos["legajo"] as? String == legajo else {
            throw ErrorAsistencia("alta_sin_confirmacion")
        }
        let identidad = IdentidadInstalacion(legajo: legajo, identificadorDispositivo: uuid.uuidString.lowercased(),
                                             identificadorClaveLocal: identificador)
        do {
            estado.sesion = try CredencialesInstalacion(identidad: identidad, datos: respuesta.datos, hora: horaLocal())
            estado.altaSinConfirmar = false
            try guardar(estado)
        } catch { throw ErrorAsistencia("alta_sin_confirmacion") }
        return identidad
    }

    func token(forzar: Bool) async -> String? {
        if let renovacion { return await renovacion.value }
        guard let estado = try? leer(), !estado.requiereRecuperacion, let sesion = estado.sesion else { return nil }
        if !forzar, sesion.venceEn - horaLocal() > 15_000 { return sesion.tokenAcceso }
        let tarea = Task { await renovar(estado, sesion: sesion) }
        renovacion = tarea
        let acceso = await tarea.value
        renovacion = nil
        return acceso
    }

    func perfilDelAgente() async throws -> PerfilSesion? {
        guard let sesion = try leer().sesion, let acceso = await token(forzar: false) else { return nil }
        var cabecerasPerfil = cabeceras
        cabecerasPerfil["Authorization"] = "Bearer " + acceso
        let datos = try await solicitar(.init(ruta: "/v1/me", cabeceras: cabecerasPerfil)).exigir(200)
        guard let legajo = datos["legajo"] as? String, let dispositivo = datos["device_id"] as? String,
              legajo == sesion.identidad.legajo, dispositivo.lowercased() == sesion.identidad.identificadorDispositivo else {
            throw ErrorAsistencia("respuesta_invalida")
        }
        let nombre = (datos["nombre"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        var foto: Data?
        if let texto = datos["foto_jpeg"] as? String, texto.utf8.count <= 13_656,
           let imagen = Data(base64Encoded: texto), (4...10_240).contains(imagen.count),
           imagen.starts(with: [0xff, 0xd8, 0xff]) {
            foto = imagen
        }
        return PerfilSesion(nombre: nombre?.isEmpty == false ? nombre : nil, foto: foto)
    }

    func asistenciaDelAgente(_ identidad: IdentidadInstalacion, mes: MesPerfil) async throws -> [AsistenciaDiaria] {
        try await leerAsistenciaPerfil(consultarPerfil(identidad, ruta: "/v1/me/asistencia", consulta: ["mes": mes.clave]), mes: mes)
    }

    func licenciasDelAgente(_ identidad: IdentidadInstalacion) async throws -> [SolicitudLicencia] {
        try await leerLicenciasPerfil(consultarPerfil(identidad, ruta: "/v1/me/licencias"))
    }

    private func consultarPerfil(_ identidad: IdentidadInstalacion, ruta: String, consulta: [String: String] = [:]) async throws -> [String: Any] {
        func consultar(_ acceso: String) async throws -> RespuestaAsistencia {
            var cabecerasPerfil = cabeceras
            cabecerasPerfil["Authorization"] = "Bearer " + acceso
            return try await solicitar(.init(ruta: ruta, cabeceras: cabecerasPerfil, consulta: consulta))
        }
        let acceso = try await accesoDePerfil(identidad)
        var respuesta = try await consultar(acceso)
        if respuesta.estado == 401, respuesta.datos["code"] as? String == "sesion_invalida" {
            respuesta = try await consultar(accesoDePerfil(identidad, rechazado: acceso))
        }
        guard try leer().sesion?.identidad == identidad else { throw ErrorAsistencia("sesion_invalida") }
        return try respuesta.exigir(200)
    }

    private func accesoDePerfil(_ identidad: IdentidadInstalacion, rechazado: String? = nil) async throws -> String {
        guard let sesion = try leer().sesion, sesion.identidad == identidad,
              let acceso = await token(forzar: rechazado == sesion.tokenAcceso),
              try leer().sesion?.identidad == identidad else { throw ErrorAsistencia("sesion_invalida") }
        return acceso
    }

    private func renovar(_ anterior: EstadoInstalacion, sesion: CredencialesInstalacion) async -> String? {
        var estado = anterior
        do {
            let datos = try await solicitar(.init(ruta: "/v1/time")).exigir(200)
            guard let hora = datos["server_time_ms"] as? Int64, hora > 0 else { return nil }
            let texto = "ASIS-refresh-v1\n\(sesion.tokenRenovacion)\n\(hora)"
            let firma = try firmar(sesion.identidad.identificadorClaveLocal, Data(texto.utf8))
            estado.requiereRecuperacion = true
            try guardar(estado)
            let respuesta = try await solicitar(.init(ruta: "/v1/auth/token", cabeceras: cabeceras,
                cuerpo: ["refresh_token": sesion.tokenRenovacion, "timestamp_ms": hora, "firma": codificarBase64(firma)]))
            let nueva = try CredencialesInstalacion(identidad: sesion.identidad, datos: respuesta.exigir(200), hora: horaLocal())
            guard nueva.tokenRenovacion != sesion.tokenRenovacion else { return nil }
            estado.sesion = nueva
            estado.requiereRecuperacion = false
            try guardar(estado)
            return nueva.tokenAcceso
        } catch { return nil }
    }

    private var cabeceras: [String: String] { ["X-App-Version": version, "X-App-Platform": "ios"] }

    private func errorDeAlta(_ respuesta: RespuestaAsistencia) -> ErrorAsistencia? {
        guard let codigo = respuesta.datos["code"] as? String else { return nil }
        let referencia = (respuesta.datos["request_id"] as? String).flatMap { UUID(uuidString: $0)?.uuidString.lowercased() }
        if respuesta.estado == 422, codigo == "REQUEST_INVALIDO" {
            let campos = (respuesta.datos["errors"] as? [[String: Any]])?.compactMap { $0["pointer"] as? String } ?? []
            if campos.contains("/legajo") { return ErrorAsistencia("legajo_formato", referencia: referencia) }
            if campos.contains("/codigo") { return ErrorAsistencia("codigo_formato", referencia: referencia) }
            return ErrorAsistencia(codigo, referencia: referencia)
        }
        guard [400, 401, 409].contains(respuesta.estado), Self.rechazosAlta.contains(codigo) else { return nil }
        return ErrorAsistencia(codigo, referencia: referencia)
    }

    private func verificarAmbiente() async throws {
        let datos = try await solicitar(.init(ruta: "/v1/meta")).exigir(200)
        guard let versiones = datos["min_app_version"] as? [String: String], let minima = versiones["ios"],
              let instalada = componentesVersion(version), let requerida = componentesVersion(minima) else {
            throw ErrorAsistencia("respuesta_invalida")
        }
        guard !instalada.lexicographicallyPrecedes(requerida) else { throw ErrorAsistencia("actualizacion_requerida") }
        guard let baliza = datos["baliza"] as? [String: Any],
              (baliza["uuid"] as? String)?.uppercased() == "A60C6017-68BD-491A-AD3D-0B0294B6A2CC" else {
            throw ErrorAsistencia("perfil_incompatible")
        }
    }

    private static let rechazosAlta: Set<String> = ["CODIGO_ENROLAMIENTO_INVALIDO", "DESAFIO_INVALIDO",
        "FIRMA_INVALIDA", "REENROLAMIENTO_REQUIERE_APROBACION"]
}

private func componentesVersion(_ version: String) -> [Int]? {
    let partes = version.split(separator: ".", omittingEmptySubsequences: false)
    let numeros = partes.compactMap { Int($0) }.filter { $0 >= 0 }
    return partes.count == 3 && numeros.count == 3 ? numeros : nil
}

private func codificarBase64(_ datos: Data) -> String {
    datos.base64EncodedString().replacingOccurrences(of: "+", with: "-")
        .replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
}

private func decodificarNonce(_ nonce: String) -> Data? {
    guard nonce.utf8.count == 43 else { return nil }
    let texto = nonce.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/") + "="
    guard let datos = Data(base64Encoded: texto), datos.count == 32, codificarBase64(datos) == nonce else { return nil }
    return datos
}
