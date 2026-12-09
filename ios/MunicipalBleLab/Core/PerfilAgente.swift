import Foundation

private let zonaUtcPerfil = TimeZone(secondsFromGMT: 0)!
private let zonaMunicipal = TimeZone(identifier: "America/Argentina/Catamarca") ?? zonaUtcPerfil
private let mesesPerfil = ["Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"]

struct MesPerfil: Hashable {
    let anio: Int
    let numero: Int

    var clave: String { String(format: "%04d-%02d", anio, numero) }
    var titulo: String { "\(mesesPerfil[numero - 1]) de \(anio)" }

    func desplazar(_ meses: Int) -> MesPerfil? {
        let mes = numero + meses
        return (1...12).contains(mes) ? MesPerfil(anio: anio, numero: mes) : nil
    }

    func fecha(_ dia: Int) -> String { clave + String(format: "-%02d", dia) }
}

enum EstadoAsistencia: String, CaseIterable {
    case correcta = "asistencia_correcta", tardanza, ausencia

    var titulo: String {
        switch self {
        case .correcta: return "Asistencia correcta"
        case .tardanza: return "Tardanza"
        case .ausencia: return "Ausencia"
        }
    }

    var simbolo: String {
        switch self {
        case .correcta: return "✓"
        case .tardanza: return "!"
        case .ausencia: return "×"
        }
    }
}

enum EstadoLicencia: String {
    case pendiente, aprobada, rechazada, cancelada, desconocida

    var titulo: String {
        switch self {
        case .pendiente: return "Pendiente"
        case .aprobada: return "Aprobada"
        case .rechazada: return "Rechazada"
        case .cancelada: return "Cancelada"
        case .desconocida: return "Estado no disponible"
        }
    }
}

struct AsistenciaDiaria: Equatable {
    let fecha: String
    var estado: EstadoAsistencia?
    var feriado: String?
    var entrada: String?
    var salida: String?
}

struct SolicitudLicencia: Equatable, Identifiable {
    let id: String
    let tipo: String
    let desde: String
    let hasta: String
    let estado: EstadoLicencia
}

struct DiaPerfil: Identifiable {
    var id: String { fecha }
    let fecha: String
    let numero: Int
    let futuro: Bool
    let finDeSemana: Bool
    let estado: EstadoAsistencia?
    let feriado: String?
    let licencias: [String]
    let entrada: String?
    let salida: String?

    var condiciones: [String] {
        var resultado: [String] = []
        if finDeSemana { resultado.append("Fin de semana") }
        if let feriado { resultado.append("Feriado: \(feriado)") }
        resultado += licencias.map { "Licencia aprobada: \($0)" }
        return resultado
    }

    var situacion: String { estado?.titulo ?? (futuro ? "Fecha futura" : "Sin datos de asistencia") }
}

func fechaMunicipal(_ ahora: Date = Date()) -> String { formatoFechaPerfil(zonaMunicipal).string(from: ahora) }

func fechaLegible(_ fecha: String) -> String { fecha.split(separator: "-").reversed().joined(separator: "/") }

func calendarioDeMes(_ mes: MesPerfil, hoy: String, registros: [AsistenciaDiaria], licencias: [SolicitudLicencia]) -> [[DiaPerfil?]] {
    var calendario = Calendar(identifier: .gregorian)
    calendario.timeZone = zonaUtcPerfil
    guard let fechaInicial = calendario.date(from: DateComponents(year: mes.anio, month: mes.numero, day: 1)),
          let numeros = calendario.range(of: .day, in: .month, for: fechaInicial) else { return [] }
    let inicio = (calendario.component(.weekday, from: fechaInicial) + 5) % 7
    let asistencia = Dictionary(registros.map { ($0.fecha, $0) }, uniquingKeysWith: { primero, _ in primero })
    let aprobadas = licencias.filter { $0.estado == .aprobada }
    var celdas = [DiaPerfil?](repeating: nil, count: inicio)
    for numero in numeros {
        let fecha = mes.fecha(numero)
        let registro = asistencia[fecha]
        let futuro = fecha > hoy
        var vistos = Set<String>()
        let tipos = aprobadas.filter { ($0.desde...$0.hasta).contains(fecha) }.map(\.tipo).filter { vistos.insert($0).inserted }
        celdas.append(DiaPerfil(fecha: fecha, numero: numero, futuro: futuro, finDeSemana: (inicio + numero - 1) % 7 >= 5,
                                estado: futuro ? nil : registro?.estado, feriado: registro?.feriado,
                                licencias: tipos,
                                entrada: futuro ? nil : registro?.entrada, salida: futuro ? nil : registro?.salida))
    }
    while celdas.count % 7 != 0 { celdas.append(nil) }
    return stride(from: 0, to: celdas.count, by: 7).map { Array(celdas[$0..<$0 + 7]) }
}

func leerAsistenciaPerfil(_ datos: [String: Any], mes: MesPerfil) throws -> [AsistenciaDiaria] {
    guard let filas = datos["dias"] as? [[String: Any]] else { throw ErrorAsistencia("respuesta_invalida") }
    let dias = try filas.map { fila in
        let fecha = try validarFechaPerfil(fila["fecha"])
        guard fecha.hasPrefix(mes.clave + "-") else { throw ErrorAsistencia("respuesta_invalida") }
        return AsistenciaDiaria(fecha: fecha, estado: (fila["estado"] as? String).flatMap(EstadoAsistencia.init(rawValue:)),
                               feriado: textoPerfil(fila["feriado"]), entrada: horaPerfil(fila["entrada"]), salida: horaPerfil(fila["salida"]))
    }
    guard Set(dias.map(\.fecha)).count == dias.count else { throw ErrorAsistencia("respuesta_invalida") }
    return dias
}

func leerLicenciasPerfil(_ datos: [String: Any]) throws -> [SolicitudLicencia] {
    guard let filas = datos["licencias"] as? [[String: Any]] else { throw ErrorAsistencia("respuesta_invalida") }
    let solicitudes = try filas.map { fila in
        let desde = try validarFechaPerfil(fila["desde"])
        let hasta = try validarFechaPerfil(fila["hasta"])
        guard let id = textoPerfil(fila["id"]), let tipo = textoPerfil(fila["tipo"]), desde <= hasta else {
            throw ErrorAsistencia("respuesta_invalida")
        }
        return SolicitudLicencia(id: id, tipo: tipo, desde: desde, hasta: hasta,
                                 estado: (fila["estado"] as? String).flatMap(EstadoLicencia.init(rawValue:)) ?? .desconocida)
    }
    guard Set(solicitudes.map(\.id)).count == solicitudes.count else { throw ErrorAsistencia("respuesta_invalida") }
    return solicitudes.sorted { $0.desde == $1.desde ? $0.id < $1.id : $0.desde > $1.desde }
}

func asistenciaDeDemostracion(_ mes: MesPerfil) -> [AsistenciaDiaria] {
    calendarioDeMes(mes, hoy: mes.fecha(31), registros: [], licencias: licenciasDeDemostracion(mes.anio)).flatMap { $0.compactMap { $0 } }.map { dia in
        if dia.numero == 12 { return AsistenciaDiaria(fecha: dia.fecha, feriado: "Feriado de ejemplo") }
        if dia.finDeSemana || !dia.licencias.isEmpty { return AsistenciaDiaria(fecha: dia.fecha) }
        if dia.numero.isMultiple(of: 7) { return AsistenciaDiaria(fecha: dia.fecha, estado: .ausencia) }
        if dia.numero.isMultiple(of: 4) { return AsistenciaDiaria(fecha: dia.fecha, estado: .tardanza, entrada: "08:19", salida: "14:00") }
        return AsistenciaDiaria(fecha: dia.fecha, estado: .correcta, entrada: "07:56", salida: "14:03")
    }
}

func licenciasDeDemostracion(_ anio: Int) -> [SolicitudLicencia] {
    [SolicitudLicencia(id: "4", tipo: "Licencia anual", desde: "\(anio)-12-15", hasta: "\(anio)-12-17", estado: .aprobada),
     SolicitudLicencia(id: "3", tipo: "Licencia personal", desde: "\(anio)-11-23", hasta: "\(anio)-11-24", estado: .rechazada),
     SolicitudLicencia(id: "2", tipo: "Licencia por estudio", desde: "\(anio)-08-08", hasta: "\(anio)-08-09", estado: .pendiente),
     SolicitudLicencia(id: "1", tipo: "Licencia anual", desde: "\(anio)-01-15", hasta: "\(anio)-01-17", estado: .aprobada)]
}

private func formatoFechaPerfil(_ zona: TimeZone) -> DateFormatter {
    let formato = DateFormatter()
    formato.locale = Locale(identifier: "en_US_POSIX")
    formato.calendar = Calendar(identifier: .gregorian)
    formato.timeZone = zona
    formato.dateFormat = "yyyy-MM-dd"
    return formato
}

private func validarFechaPerfil(_ valor: Any?) throws -> String {
    let formato = formatoFechaPerfil(zonaUtcPerfil)
    guard let fecha = textoPerfil(valor), let dia = formato.date(from: fecha), formato.string(from: dia) == fecha else {
        throw ErrorAsistencia("respuesta_invalida")
    }
    return fecha
}

private func textoPerfil(_ valor: Any?) -> String? {
    guard let texto = (valor as? String)?.trimmingCharacters(in: .whitespacesAndNewlines), !texto.isEmpty else { return nil }
    return texto
}

private func horaPerfil(_ valor: Any?) -> String? {
    guard let hora = valor as? String, hora.range(of: #"\A(?:[01][0-9]|2[0-3]):[0-5][0-9]\z"#, options: .regularExpression) != nil else { return nil }
    return hora
}
