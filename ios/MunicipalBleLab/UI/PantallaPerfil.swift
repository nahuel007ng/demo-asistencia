import SwiftUI

struct PantallaPerfil: View {
    let nombre: String?
    let legajo: String?
    let demostracion: Bool
    var cerrar: (() -> Void)?
    let cargarMes: (MesPerfil) async throws -> [AsistenciaDiaria]
    let cargarLicencias: (Int) async throws -> [SolicitudLicencia]
    @Environment(\.scenePhase) private var escena
    @Environment(\.dynamicTypeSize) private var tamanoLetra
    @State private var hoy = fechaMunicipal()

    var body: some View {
        GeometryReader { espacio in
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let cerrar { Button("Volver al laboratorio", action: cerrar).frame(minHeight: 44) }
                    Text("Perfil").font(MunicipalType.bold(32, relativeTo: .largeTitle)).accessibilityAddTraits(.isHeader)
                    if demostracion { AvisoDeInterfaz(texto: "Datos de demostración") }
                    if nombre != nil || legajo != nil {
                        VStack(alignment: .leading, spacing: 4) {
                            if let nombre { Text(nombre).font(MunicipalType.bold(22, relativeTo: .title2)) }
                            if let legajo { Text("Legajo \(legajo)").foregroundStyle(MunicipalColors.muted) }
                        }
                        .padding(16)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .municipalGlass()
                    }
                    let anio = Int(hoy.prefix(4)) ?? 1
                    let mes = Int(hoy.dropFirst(5).prefix(2)) ?? 1
                    PerfilDelAnio(anio: anio, mesActual: mes, hoy: hoy,
                                  vistaLista: espacio.size.width < 355 || tamanoLetra.isAccessibilitySize,
                                  cargarMes: cargarMes, cargarLicencias: cargarLicencias)
                        .id(anio)
                }
                .padding(16)
                .frame(maxWidth: 660, alignment: .leading)
                .frame(maxWidth: .infinity)
            }
        }
        .foregroundStyle(MunicipalColors.ink)
        .tint(MunicipalColors.sky)
        .background(MunicipalColors.background.ignoresSafeArea())
        .onChange(of: escena) { fase in if fase == .active { hoy = fechaMunicipal() } }
    }
}

private struct ConsultaPerfil<T> {
    var datos: T?
    var fallo = false
}

private struct PerfilDelAnio: View {
    let anio: Int
    let hoy: String
    let vistaLista: Bool
    let cargarMes: (MesPerfil) async throws -> [AsistenciaDiaria]
    let cargarLicencias: (Int) async throws -> [SolicitudLicencia]
    @Environment(\.accessibilityReduceMotion) private var reducirMovimiento
    @State private var mes: Int
    @State private var asistencia: [MesPerfil: ConsultaPerfil<[AsistenciaDiaria]>] = [:]
    @State private var licencias = ConsultaPerfil<[SolicitudLicencia]>()
    @State private var reintentarMes = 0
    @State private var reintentarLicencias = 0
    @State private var diaElegido: DiaPerfil?

    init(anio: Int, mesActual: Int, hoy: String, vistaLista: Bool,
         cargarMes: @escaping (MesPerfil) async throws -> [AsistenciaDiaria],
         cargarLicencias: @escaping (Int) async throws -> [SolicitudLicencia]) {
        self.anio = anio
        self.hoy = hoy
        self.vistaLista = vistaLista
        self.cargarMes = cargarMes
        self.cargarLicencias = cargarLicencias
        _mes = State(initialValue: mesActual)
    }

    private var mesVisible: MesPerfil { MesPerfil(anio: anio, numero: mes) }

    var body: some View {
        tarjetaAsistencia
            .task(id: "\(mes)-\(reintentarMes)") { await consultarMes(mesVisible) }
            .sheet(item: $diaElegido) { dia in detalle(dia) }
        tarjetaLicencias
            .task(id: reintentarLicencias) { await consultarLicencias() }
    }

    private var tarjetaAsistencia: some View {
        VStack(alignment: .leading, spacing: 12) {
            EncabezadoPerfil(titulo: "Asistencia")
            HStack(spacing: 4) {
                Button { moverMes(-1) } label: { Image(systemName: "chevron.left").frame(minWidth: 44, minHeight: 44) }
                    .disabled(mesVisible.desplazar(-1) == nil).accessibilityLabel("Mes anterior")
                Text(mesVisible.titulo).font(MunicipalType.medium(17, relativeTo: .headline))
                    .frame(maxWidth: .infinity).multilineTextAlignment(.center).accessibilityAddTraits(.isHeader)
                Button { moverMes(1) } label: { Image(systemName: "chevron.right").frame(minWidth: 44, minHeight: 44) }
                    .disabled(mesVisible.desplazar(1) == nil).accessibilityLabel("Mes siguiente")
            }
            if vistaLista {
                LazyVStack(alignment: .leading, spacing: 3) {
                    ForEach(semanas(mesVisible).flatMap { $0.compactMap { $0 } }) { dia in
                        Button { diaElegido = dia } label: {
                            Text(describirDia(dia)).multilineTextAlignment(.leading)
                                .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
                        }
                    }
                }
            } else {
                TabView(selection: $mes) {
                    ForEach(1...12, id: \.self) { numero in
                        calendario(MesPerfil(anio: anio, numero: numero)).tag(numero)
                    }
                }
                .tabViewStyle(.page(indexDisplayMode: .never))
                .frame(height: 330)
            }
            leyenda
            EstadoDeConsulta(consulta: asistencia[mesVisible] ?? ConsultaPerfil(), seccion: "asistencia") { reintentarMes += 1 }
        }
        .padding(12)
        .municipalGlass()
    }

    private func moverMes(_ diferencia: Int) {
        guard let siguiente = mesVisible.desplazar(diferencia) else { return }
        withAnimation(reducirMovimiento ? nil : .easeInOut(duration: 0.2)) { mes = siguiente.numero }
    }

    private func semanas(_ mes: MesPerfil) -> [[DiaPerfil?]] {
        calendarioDeMes(mes, hoy: hoy, registros: asistencia[mes]?.datos ?? [], licencias: licencias.datos ?? [])
    }

    private func calendario(_ mes: MesPerfil) -> some View {
        let dias = ["Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"]
        let semanas = semanas(mes)
        return VStack(spacing: 3) {
            ForEach(dias.indices, id: \.self) { posicion in
                HStack(spacing: 2) {
                    Text(dias[posicion]).font(MunicipalType.roman(11, relativeTo: .caption))
                        .foregroundStyle(MunicipalColors.muted).frame(width: 25, alignment: .leading).accessibilityHidden(true)
                    ForEach(semanas.indices, id: \.self) { semana in
                        if let dia = semanas[semana][posicion] {
                            CeldaPerfil(dia: dia, hoy: dia.fecha == hoy) { diaElegido = dia }
                        } else {
                            Color.clear.frame(maxWidth: .infinity, minHeight: 44).accessibilityHidden(true)
                        }
                    }
                }
            }
        }
    }

    private var leyenda: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 132), alignment: .leading)], alignment: .leading, spacing: 6) {
            ForEach(EstadoAsistencia.allCases, id: \.self) { estado in
                HStack(spacing: 4) {
                    Text(estado.simbolo).bold().foregroundStyle(colorAsistencia(estado)).accessibilityHidden(true)
                    Text(estado.titulo)
                }
            }
            Text("F Feriado")
            Text("L Licencia aprobada")
            Text("Sáb y dom · Fin de semana")
        }
        .font(MunicipalType.roman(13, relativeTo: .footnote))
        .foregroundStyle(MunicipalColors.muted)
    }

    private func detalle(_ dia: DiaPerfil) -> some View {
        let situacion = !dia.futuro && asistencia[mesVisible]?.datos == nil ? "Asistencia no disponible" : dia.situacion
        return ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                EncabezadoPerfil(titulo: fechaLegible(dia.fecha))
                Text(situacion)
                ForEach(dia.condiciones, id: \.self) { Text($0) }
                if let entrada = dia.entrada { Text("Entrada \(entrada)") }
                if let salida = dia.salida { Text("Salida \(salida)") }
                Button("Cerrar") { diaElegido = nil }.frame(minHeight: 44)
            }
            .padding(20)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .background(MunicipalColors.background.ignoresSafeArea())
    }

    private var tarjetaLicencias: some View {
        VStack(alignment: .leading, spacing: 10) {
            EncabezadoPerfil(titulo: "Licencias")
            EstadoDeConsulta(consulta: licencias, seccion: "licencias") { reintentarLicencias += 1 }
            if let datos = licencias.datos {
                if datos.isEmpty { Text("Todavía no hay solicitudes de licencia.").foregroundStyle(MunicipalColors.muted) }
                ForEach(datos) { solicitud in
                    if solicitud.id != datos.first?.id { Divider() }
                    VStack(alignment: .leading, spacing: 3) {
                        Text(solicitud.tipo).font(MunicipalType.medium(17, relativeTo: .headline))
                        Text("\(fechaLegible(solicitud.desde)) al \(fechaLegible(solicitud.hasta))").foregroundStyle(MunicipalColors.muted)
                        Text(solicitud.estado.titulo).font(MunicipalType.medium(15))
                    }
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .municipalGlass()
    }

    private func consultarMes(_ mes: MesPerfil) async {
        asistencia[mes] = ConsultaPerfil()
        do {
            let datos = try await cargarMes(mes)
            if !Task.isCancelled { asistencia[mes] = ConsultaPerfil(datos: datos) }
        } catch {
            if !Task.isCancelled { asistencia[mes] = ConsultaPerfil(fallo: true) }
        }
    }

    private func consultarLicencias() async {
        licencias = ConsultaPerfil()
        do {
            let datos = try await cargarLicencias(anio)
            if !Task.isCancelled { licencias = ConsultaPerfil(datos: datos) }
        } catch {
            if !Task.isCancelled { licencias = ConsultaPerfil(fallo: true) }
        }
    }
}

private struct CeldaPerfil: View {
    let dia: DiaPerfil
    let hoy: Bool
    let elegir: () -> Void

    var body: some View {
        let color = dia.estado.map(colorAsistencia) ?? MunicipalColors.muted
        let borde = hoy ? MunicipalColors.sky : color.opacity(dia.finDeSemana || dia.estado != nil ? 0.65 : 0.21)
        let forma = RoundedRectangle(cornerRadius: 8)
        let indicios = [dia.estado?.simbolo, dia.feriado == nil ? nil : "F", dia.licencias.isEmpty ? nil : "L"].compactMap { $0 }
        Button(action: elegir) {
            VStack(spacing: 0) {
                Text(String(dia.numero)).font(MunicipalType.medium(14, relativeTo: .subheadline))
                if !indicios.isEmpty { Text(indicios.joined(separator: " ")).font(MunicipalType.roman(11, relativeTo: .caption)) }
            }
            .foregroundStyle(MunicipalColors.ink)
            .frame(maxWidth: .infinity, minHeight: 44)
            .background(color.opacity(dia.estado == nil ? 0.04 : 0.22), in: forma)
            .overlay { forma.strokeBorder(borde, lineWidth: hoy ? 2 : 1) }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(describirDia(dia))
    }
}

private struct EncabezadoPerfil: View {
    let titulo: String
    var body: some View { Text(titulo).font(MunicipalType.bold(22, relativeTo: .title2)).accessibilityAddTraits(.isHeader) }
}

private struct EstadoDeConsulta<T>: View {
    let consulta: ConsultaPerfil<T>
    let seccion: String
    let reintentar: () -> Void

    var body: some View {
        if consulta.datos == nil {
            Text(consulta.fallo ? "No se pudo consultar \(seccion)." : "Cargando \(seccion)…").foregroundStyle(MunicipalColors.muted)
            if consulta.fallo { Button("Reintentar \(seccion)", action: reintentar).frame(minHeight: 44) }
        }
    }
}

private func describirDia(_ dia: DiaPerfil) -> String {
    ([fechaLegible(dia.fecha), dia.situacion] + dia.condiciones).joined(separator: ". ")
}

private func colorAsistencia(_ estado: EstadoAsistencia) -> Color {
    switch estado {
    case .correcta: return colorSrgb(PaletaOscura.confirmacion)
    case .tardanza: return colorSrgb(0xF6C445)
    case .ausencia: return colorSrgb(PaletaOscura.error)
    }
}
