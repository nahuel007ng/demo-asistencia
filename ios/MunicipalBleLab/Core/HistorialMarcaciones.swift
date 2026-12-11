import Foundation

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
    var fechaCaptura: Date?

    var fechaEnJWS: Date? {
        guard let partes = jws?.split(separator: ".", omittingEmptySubsequences: false), partes.count == 3 else { return nil }
        let carga = partes[1].replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        let relleno = String(repeating: "=", count: (4 - carga.utf8.count % 4) % 4)
        guard let datos = Data(base64Encoded: carga + relleno),
              let contenido = (try? JSONSerialization.jsonObject(with: datos)) as? [String: Any],
              contenido["event_id"] as? String == id,
              let fecha = contenido["captured_at"] as? String else { return nil }
        return formatoFechaFirmada().date(from: fecha)
    }
}

func formatoFechaFirmada() -> ISO8601DateFormatter {
    let formato = ISO8601DateFormatter()
    formato.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
    formato.timeZone = TimeZone(secondsFromGMT: 0)
    return formato
}

func marcacionesRecientes(_ registros: [PendingCheckIn], ahora: Date) -> [PendingCheckIn] {
    let periodo = ahora.addingTimeInterval(-168 * 3600)...ahora
    return registros.compactMap { registro -> (PendingCheckIn, Date)? in
        guard let fecha = registro.fechaCaptura, periodo.contains(fecha) else { return nil }
        return (registro, fecha)
    }.sorted { $0.1 == $1.1 ? $0.0.id < $1.0.id : $0.1 > $1.1 }.map { $0.0 }
}

func fechaVisible(_ fecha: Date, zona: TimeZone = .current) -> String {
    let formato = DateFormatter()
    formato.locale = Locale(identifier: "es_AR")
    formato.timeZone = zona
    formato.dateFormat = "dd/MM/yyyy · HH:mm"
    return formato.string(from: fecha)
}
