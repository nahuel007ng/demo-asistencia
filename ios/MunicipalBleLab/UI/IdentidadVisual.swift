import Foundation

enum PaletaOscura {
    static let fondo = 0x002454
    static let superficie = 0x001A3D
    static let texto = 0xFFFFFF
    static let secundario = 0xD1D5DB
    static let institucional = 0x0F4C94
    static let primario = 0x45B5DB
    static let acento = 0xF0901B
    static let confirmacion = 0x45803B
    static let error = 0xDC2626
}

enum EventoCalendario: CaseIterable {
    case correcta, tardanza, ausencia, feriado, licencia

    var titulo: String {
        switch self {
        case .correcta: return EstadoAsistencia.correcta.titulo
        case .tardanza: return EstadoAsistencia.tardanza.titulo
        case .ausencia: return EstadoAsistencia.ausencia.titulo
        case .feriado: return "Feriado"
        case .licencia: return "Licencia aprobada"
        }
    }

    var color: Int {
        switch self {
        case .correcta: return 0x6EA762
        case .tardanza: return 0xF6C445
        case .ausencia: return 0xF46B69
        case .feriado: return 0xE77ABE
        case .licencia: return PaletaOscura.primario
        }
    }
}

func eventosDelDia(_ dia: DiaPerfil) -> [EventoCalendario] {
    var eventos: [EventoCalendario] = []
    switch dia.estado {
    case .correcta: eventos.append(.correcta)
    case .tardanza: eventos.append(.tardanza)
    case .ausencia: eventos.append(.ausencia)
    case nil: break
    }
    if dia.feriado != nil { eventos.append(.feriado) }
    if !dia.licencias.isEmpty { eventos.append(.licencia) }
    return eventos
}

enum RutaInicial: Equatable { case carga, enrolamiento, fichada, laboratorio, error }

enum TonoResultado: Equatable { case confirmacion, observacion, pendiente, aviso, error }

func rutaDeInicio(lecturaLista: Bool, destino: RutaInicial) -> RutaInicial {
    lecturaLista ? destino : .carga
}

func duracionTransicion(reducirMovimiento: Bool) -> Double { reducirMovimiento ? 0 : 0.2 }

enum FaseEscaneo: Equatable {
    case leyendo, correcto, error

    var color: Int {
        switch self {
        case .leyendo: return PaletaOscura.acento
        case .correcto: return PaletaOscura.confirmacion
        case .error: return PaletaOscura.error
        }
    }

    var mensaje: String {
        switch self {
        case .leyendo: return "Leyendo QR y Bluetooth"
        case .correcto: return "QR y Bluetooth leídos"
        case .error: return "No se pudo completar la lectura"
        }
    }

    func pulsa(reducirMovimiento: Bool) -> Bool { self == .leyendo && !reducirMovimiento }
}

let duracionResultadoEscaneoNs: UInt64 = 700_000_000

func faseEscaneoDeLaboratorio(_ actual: FaseEscaneo?, faseMarcacion: String) -> FaseEscaneo? {
    if faseMarcacion == "listening" { return .leyendo }
    guard actual == .leyendo else { return nil }
    switch faseMarcacion {
    case "accepted": return .correcto
    case "retry", "assisted", "bloqueada": return .error
    default: return nil
    }
}

func colorResultado(_ tono: TonoResultado) -> Int {
    switch tono {
    case .confirmacion: return PaletaOscura.confirmacion
    case .error: return PaletaOscura.error
    case .observacion, .pendiente: return PaletaOscura.acento
    case .aviso: return PaletaOscura.primario
    }
}

func contrasteSrgb(_ primero: Int, _ segundo: Int) -> Double {
    func luminancia(_ color: Int) -> Double {
        func canal(_ desplazamiento: Int) -> Double {
            let valor = Double((color >> desplazamiento) & 255) / 255
            return valor <= 0.04045 ? valor / 12.92 : pow((valor + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * canal(16) + 0.7152 * canal(8) + 0.0722 * canal(0)
    }
    let primera = luminancia(primero)
    let segunda = luminancia(segundo)
    return (max(primera, segunda) + 0.05) / (min(primera, segunda) + 0.05)
}

struct RelieveBoton {
    let escala: CGFloat
    let descenso: CGFloat
    let sombra: CGFloat
}

func relieveBoton(_ presion: CGFloat, reducirMovimiento: Bool) -> RelieveBoton {
    let movimiento = reducirMovimiento ? 0 : presion
    return RelieveBoton(escala: 1 - 0.032 * movimiento, descenso: 2 * movimiento, sombra: 8 - 6 * presion)
}
