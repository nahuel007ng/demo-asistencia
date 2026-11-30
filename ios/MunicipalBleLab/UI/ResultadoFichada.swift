import Foundation

enum TonoResultado: Equatable {
    case confirmacion, observacion, aviso, error
}

struct ResultadoFichada: Equatable {
    let titulo: String
    let tono: TonoResultado
    var detalle: String?

    static func laboratorio(fase: String, motivo: String) -> Self? {
        switch fase {
        case "accepted":
            return Self(titulo: "Fichada de prueba correcta", tono: .confirmacion, detalle: "El QR y la baliza coinciden.")
        case "retry":
            return Self(titulo: "No se pudo fichar", tono: .error, detalle: "No se detectó un par válido de QR y Bluetooth.")
        case "assisted":
            return Self(titulo: "No se pudo fichar", tono: .error,
                        detalle: "No se detectó un par válido. Pedile al encargado una fichada asistida o volvé a intentar.")
        case "bloqueada":
            return Self(titulo: "No se pudo fichar", tono: .error, detalle: motivo)
        default:
            return nil
        }
    }

    static func productivo(accion: String, identificador: String?, registros: [PendingCheckIn], fallo: String? = nil) -> Self? {
        let movimiento = accion == "salida" ? "Salida" : "Entrada"
        let tituloFallo = "No se pudo registrar la \(movimiento.lowercased())"
        if let fallo { return Self(titulo: tituloFallo, tono: .error, detalle: fallo) }
        guard let registro = registros.first(where: { $0.id == identificador }) else { return nil }
        switch registro.state {
        case .pending:
            return pendiente
        case .accepted, .observed:
            guard let marcacion = registro.serverID, !marcacion.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
                return pendiente
            }
            if registro.state == .observed {
                return Self(titulo: "\(movimiento) registrada con observación", tono: .observacion)
            }
            return Self(titulo: "\(movimiento) registrada", tono: .confirmacion)
        case .review:
            return Self(titulo: "Fichada en revisión", tono: .aviso)
        case .rejected:
            return Self(titulo: tituloFallo, tono: .error, detalle: "El sistema municipal rechazó la fichada.")
        }
    }

    private static var pendiente: Self {
        Self(titulo: "Pendiente de sincronización", tono: .aviso, detalle: "La app guardó la fichada para enviarla.")
    }
}
