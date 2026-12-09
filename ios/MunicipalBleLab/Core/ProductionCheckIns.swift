import CryptoKit
import Foundation
import Security

enum CheckInState: String, Codable {
    case pending, accepted, observed, review, rejected

    var message: String {
        switch self {
        case .pending: return "Pendiente de sincronización"
        case .accepted: return "Marcación registrada"
        case .observed: return "Marcación registrada con observación"
        case .review: return "Marcación en revisión"
        case .rejected: return "Marcación rechazada"
        }
    }
}

struct PendingCheckIn: Codable, Identifiable {
    let id: String
    let action: String
    var jws: String?
    var state: CheckInState = .pending
    var serverID: String?
    var nextAttempt: Date = .distantPast
    var failures = 0
}

public struct ProductionAgent: Sendable {
    let accountID: String
    let keyID: String
    let aliasClaveLocal: String?
    let token: @Sendable (Bool) async throws -> String?

    public init(accountID: String, keyID: String, aliasClaveLocal: String? = nil,
                token: @escaping @Sendable (Bool) async throws -> String?) {
        self.accountID = accountID
        self.keyID = keyID
        self.aliasClaveLocal = aliasClaveLocal
        self.token = token
    }
}

public actor ProductionCheckIns {
    private let audience: String
    private let agent: ProductionAgent
    private let scope: String
    private let root: URL
    private let cliente: ClienteHttpsAsistencia
    private var syncing = false

    public init(url: URL, audience: String, agent: ProductionAgent, usarNgrok: Bool = false) throws {
        guard !audience.isEmpty, !agent.accountID.isEmpty,
              agent.keyID.range(of: #"\A[A-Za-z0-9_-]{1,128}\z"#, options: .regularExpression) != nil else {
            throw ProductionError.invalidConfiguration
        }
        self.audience = audience
        self.agent = agent
        cliente = ClienteHttpsAsistencia(try ConfiguracionAsistencia(origen: url, usarNgrok: usarNgrok))
        scope = ProductionEvidence.encode(Data(SHA256.hash(data: Data((audience + "\0" + agent.accountID).utf8))))
        let support = try FileManager.default.url(for: .applicationSupportDirectory, in: .userDomainMask,
                                                  appropriateFor: nil, create: true)
        root = support.appendingPathComponent("Fichadas", isDirectory: true).appendingPathComponent(scope, isDirectory: true)
    }

    public func enrollmentPublicKey() throws -> Data {
        try InstallationKey.abrir(aliasClave, crear: true).publicKey
    }

    func enqueue(action: String, evidence: CapturedEvidence, capturedAt: Date) throws -> PendingCheckIn {
        guard action == "entrada" || action == "salida" else { throw ProductionError.invalidConfiguration }
        let id = UUID().uuidString.lowercased()
        let header = ["alg": "ES256", "typ": "asistencia.fichada.v1", "kid": agent.keyID]
        let formatter = ISO8601DateFormatter()
        formatter.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        let payload: [String: Any] = [
            "aud": audience, "event_id": id, "action": action, "captured_at": formatter.string(from: capturedAt),
            "evidence": ["qr": evidence.qr, "ble_code": evidence.ble, "qr_elapsed_ms": evidence.qrMillis,
                         "ble_elapsed_ms": evidence.bleMillis]
        ]
        let encoded = try [header, payload].map { try ProductionEvidence.encode(JSONSerialization.data(withJSONObject: $0)) }
        let input = encoded.joined(separator: ".")
        let signature = try InstallationKey.abrir(aliasClave, crear: false).firmarJWS(Data(input.utf8))
        let event = PendingCheckIn(id: id, action: action, jws: input + "." + ProductionEvidence.encode(signature))
        try journal().save(event)
        return event
    }

    func synchronize() async throws -> [PendingCheckIn] {
        let storage = try journal()
        guard !syncing else { return try storage.records() }
        syncing = true
        defer { syncing = false }
        let snapshot = try storage.records()
        guard snapshot.contains(where: needsSync), var token = try await agent.token(false) else { return snapshot }
        var refreshed = false
        for var event in snapshot where needsSync(event) {
            try Task.checkCancellation()
            let reply: RemoteReply
            do {
                let first = try await request(event, token: token)
                if first.decision == "sesion_invalida" {
                    guard !refreshed, let replacement = try await agent.token(true) else { break }
                    refreshed = true
                    token = replacement
                    reply = try await request(event, token: replacement)
                    if reply.decision == "sesion_invalida" { break }
                } else {
                    reply = first
                }
            } catch {
                try Task.checkCancellation()
                try storage.save(backoff(event, retryAfter: 0))
                continue
            }
            switch reply.decision {
            case "aceptada": event.state = .accepted
            case "aceptada_con_observacion": event.state = .observed
            case "en_revision": event.state = .review
            case "rechazada": event.state = .rejected
            default:
                try storage.save(backoff(event, retryAfter: reply.retryAfter))
                if reply.retryAfter > 0 {
                    let next = Date().addingTimeInterval(reply.retryAfter)
                    for var other in try storage.records() where other.id != event.id && other.nextAttempt < next
                    && (other.state == .pending || other.state == .review) {
                        other.nextAttempt = next
                        try storage.save(other)
                    }
                    return try storage.records()
                }
                continue
            }
            event.jws = nil
            event.serverID = reply.checkinID
            event.failures = 0
            event.nextAttempt = event.state == .review ? Date().addingTimeInterval(60) : .distantPast
            try storage.save(event)
        }
        return try storage.records()
    }

    private func needsSync(_ event: PendingCheckIn) -> Bool {
        (event.state == .pending || event.state == .review) && event.nextAttempt <= Date()
    }

    private func backoff(_ event: PendingCheckIn, retryAfter: TimeInterval) -> PendingCheckIn {
        var updated = event
        updated.nextAttempt = Date().addingTimeInterval(max(retryAfter, Double(5 << event.failures)))
        updated.failures = min(event.failures + 1, 8)
        return updated
    }

    private func request(_ event: PendingCheckIn, token: String) async throws -> RemoteReply {
        let ruta = event.jws == nil ? "/v1/fichadas/" + event.id : "/v1/fichadas"
        let respuesta = try await cliente.solicitar(.init(ruta: ruta, cabeceras: ["Authorization": "Bearer " + token],
                                                         cuerpo: event.jws.map { ["jws": $0] }))
        let recibo = interpretarRecibo(respuesta, evento: event.id, consulta: event.jws == nil)
        return RemoteReply(recibo.decision, checkinID: recibo.marcacion, retryAfter: retryAfter(respuesta.espera))
    }

    private func retryAfter(_ value: String?) -> TimeInterval {
        guard let value else { return 0 }
        if let seconds = Int(value) { return Double(min(max(seconds, 0), 604_800)) }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "EEE, dd MMM yyyy HH:mm:ss zzz"
        return min(max(formatter.date(from: value)?.timeIntervalSinceNow ?? 0, 0), 604_800)
    }

    private func journal() throws -> ProductionJournal {
        let account = "queue." + scope
        if let saved = try Keychain.read(account) {
            guard saved.count == 32 else { throw ProductionError.storage }
            return ProductionJournal(root: root, key: SymmetricKey(data: saved))
        }
        let key = SymmetricKey(size: .bits256)
        try Keychain.save(key.withUnsafeBytes { Data($0) }, account: account)
        return ProductionJournal(root: root, key: key)
    }

    private var aliasClave: String { agent.aliasClaveLocal ?? "sign." + scope + "." + agent.keyID }
}

private enum InstallationKey {
    case hardware(SecureEnclave.P256.Signing.PrivateKey)
    case software(P256.Signing.PrivateKey)

    static func abrir(_ account: String, crear: Bool) throws -> InstallationKey {
        if let key = try Keychain.read(account), let prefix = key.first {
            let material = Data(key.dropFirst())
            switch prefix {
            case 1: return .hardware(try SecureEnclave.P256.Signing.PrivateKey(dataRepresentation: material))
            case 2: return .software(try P256.Signing.PrivateKey(rawRepresentation: material))
            default: throw ProductionError.storage
            }
        }
        guard crear else { throw ProductionError.missingEnrollment }
        if SecureEnclave.isAvailable, let key = try? SecureEnclave.P256.Signing.PrivateKey() {
            try Keychain.save(Data([1]) + key.dataRepresentation, account: account)
            return .hardware(key)
        }
        let key = P256.Signing.PrivateKey()
        try Keychain.save(Data([2]) + key.rawRepresentation, account: account)
        return .software(key)
    }

    var publicKey: Data {
        switch self {
        case .hardware(let key): return key.publicKey.x963Representation
        case .software(let key): return key.publicKey.x963Representation
        }
    }

    func firmarJWS(_ datos: Data) throws -> Data { try firmar(datos).rawRepresentation }

    func firmarDER(_ datos: Data) throws -> Data { try firmar(datos).derRepresentation }

    private func firmar(_ datos: Data) throws -> P256.Signing.ECDSASignature {
        switch self {
        case .hardware(let clave): return try clave.signature(for: datos)
        case .software(let clave): return try clave.signature(for: datos)
        }
    }
}

struct ProductionJournal {
    let root: URL
    let key: SymmetricKey

    func records() throws -> [PendingCheckIn] {
        guard FileManager.default.fileExists(atPath: root.path) else { return [] }
        let files = try FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: [.contentModificationDateKey])
        return try files.filter { $0.pathExtension == "evt" }.map { url in
            let encoded = try Data(contentsOf: url)
            let opened = try AES.GCM.open(AES.GCM.SealedBox(combined: encoded), using: key,
                                          authenticating: Data(url.lastPathComponent.utf8))
            let event = try JSONDecoder().decode(PendingCheckIn.self, from: opened)
            return (event, try url.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate ?? .distantPast)
        }.sorted { $0.1 > $1.1 }.map { $0.0 }
    }

    func save(_ event: PendingCheckIn) throws {
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        var directory = root
        var settings = URLResourceValues()
        settings.isExcludedFromBackup = true
        try directory.setResourceValues(settings)
        let url = root.appendingPathComponent(event.id + ".evt")
        let encoded = try JSONEncoder().encode(event)
        let sealed = try AES.GCM.seal(encoded, using: key, authenticating: Data(url.lastPathComponent.utf8))
        guard let combined = sealed.combined else { throw ProductionError.storage }
        try combined.write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }
}

private enum ProductionError: Error { case invalidConfiguration, missingEnrollment, storage, invalidResponse }

private struct RemoteReply {
    let decision: String
    let checkinID: String?
    let retryAfter: TimeInterval

    init(_ decision: String, checkinID: String? = nil, retryAfter: TimeInterval = 0) {
        self.decision = decision
        self.checkinID = checkinID
        self.retryAfter = retryAfter
    }
}

private enum Keychain {
    static func read(_ account: String) throws -> Data? {
        var query = parameters(account)
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var output: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &output)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = output as? Data else { throw ProductionError.storage }
        return data
    }

    static func save(_ data: Data, account: String) throws {
        var query = parameters(account)
        query[kSecValueData as String] = data
        query[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        guard SecItemAdd(query as CFDictionary, nil) == errSecSuccess else { throw ProductionError.storage }
    }

    static func actualizar(_ datos: Data, cuenta: String) throws {
        let estado = SecItemUpdate(parameters(cuenta) as CFDictionary, [kSecValueData as String: datos] as CFDictionary)
        if estado == errSecItemNotFound { try save(datos, account: cuenta) }
        else if estado != errSecSuccess { throw ProductionError.storage }
    }

    private static func parameters(_ account: String) -> [String: Any] {
        [kSecClass as String: kSecClassGenericPassword, kSecAttrAccount as String: account,
         kSecAttrService as String: "dev.municipal.asistencia.production"]
    }
}

private final class ClienteHttpsAsistencia {
    private let configuracion: ConfiguracionAsistencia
    private let sesion: URLSession

    init(_ configuracion: ConfiguracionAsistencia) {
        self.configuracion = configuracion
        let opciones = URLSessionConfiguration.ephemeral
        opciones.timeoutIntervalForRequest = 8
        opciones.timeoutIntervalForResource = 16
        opciones.httpShouldSetCookies = false
        opciones.urlCredentialStorage = nil
        opciones.requestCachePolicy = .reloadIgnoringLocalCacheData
        sesion = URLSession(configuration: opciones, delegate: NoRedirect(), delegateQueue: nil)
    }

    func solicitar(_ solicitud: SolicitudAsistencia) async throws -> RespuestaAsistencia {
        guard solicitud.ruta.range(of: #"\A/v1/[A-Za-z0-9/_-]+\z"#, options: .regularExpression) != nil,
              let url = URL(string: solicitud.ruta, relativeTo: configuracion.origen)?.absoluteURL else {
            throw ProductionError.invalidConfiguration
        }
        var pedido = URLRequest(url: url)
        for (campo, valor) in configuracion.cabeceras(para: solicitud) { pedido.setValue(valor, forHTTPHeaderField: campo) }
        if let cuerpo = solicitud.cuerpo {
            pedido.httpMethod = "POST"
            pedido.httpBody = try JSONSerialization.data(withJSONObject: cuerpo)
        }
        let (bytes, respuesta) = try await sesion.bytes(for: pedido)
        guard let http = respuesta as? HTTPURLResponse else { throw ProductionError.invalidResponse }
        let espera = http.value(forHTTPHeaderField: "Retry-After")
        guard let tipo = http.mimeType, ["application/json", "application/problem+json"].contains(tipo) else {
            return RespuestaAsistencia(http.statusCode, [:], espera: espera)
        }
        var datos = Data()
        for try await byte in bytes {
            guard datos.count < 16_384 else { throw ProductionError.invalidResponse }
            datos.append(byte)
        }
        return RespuestaAsistencia(http.statusCode, (try? JSONSerialization.jsonObject(with: datos)) as? [String: Any] ?? [:], espera: espera)
    }
}

struct IntegracionIOS {
    let sesion: SesionAsignada
    private let origen: URL
    private let ambiente: String

    init(origen: URL, version: String, modelo: String) throws {
        let configuracion = try ConfiguracionAsistencia(origen: origen, usarNgrok: true)
        let cliente = ClienteHttpsAsistencia(configuracion)
        let ambiente = ProductionEvidence.encode(Data(SHA256.hash(data: Data(origen.absoluteString.utf8))))
        self.origen = origen
        self.ambiente = ambiente
        let cuenta = "integracion." + ambiente
        sesion = SesionAsignada(solicitar: cliente.solicitar, leer: {
            guard let guardado = try Keychain.read(cuenta) else { return EstadoInstalacion() }
            return try JSONDecoder().decode(EstadoInstalacion.self, from: guardado)
        }, guardar: { estado in
            try Keychain.actualizar(JSONEncoder().encode(estado), cuenta: cuenta)
        }, crearIdentificador: { UUID().uuidString.lowercased() }, obtenerClavePublica: { identificador in
            try InstallationKey.abrir(Self.alias(ambiente, identificador), crear: true).publicKey
        }, firmar: { identificador, datos in
            try InstallationKey.abrir(Self.alias(ambiente, identificador), crear: false).firmarDER(datos)
        }, horaLocal: { Int64(Date().timeIntervalSince1970 * 1_000) }, version: version, modelo: modelo)
    }

    func fichadas(_ identidad: IdentidadInstalacion) throws -> ProductionCheckIns {
        let sesion = sesion
        let agente = ProductionAgent(accountID: "\(ambiente).\(identidad.legajo).\(identidad.identificadorDispositivo)",
            keyID: identidad.identificadorDispositivo, aliasClaveLocal: Self.alias(ambiente, identidad.identificadorClaveLocal)) { forzar in
            await sesion.token(forzar: forzar)
        }
        return try ProductionCheckIns(url: origen, audience: "asistencia-pruebas", agent: agente, usarNgrok: true)
    }

    private static func alias(_ ambiente: String, _ identificador: String) -> String { "asistencia.firma.\(ambiente).\(identificador)" }
}

private final class NoRedirect: NSObject, URLSessionTaskDelegate {
    func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                    newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
        completionHandler(nil)
    }
}
