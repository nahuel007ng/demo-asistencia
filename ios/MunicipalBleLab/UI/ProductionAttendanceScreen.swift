import AVFoundation
import CoreBluetooth
import SwiftUI

@MainActor
public struct ProductionAttendanceScreen: View {
    @StateObject private var model: ProductionAttendanceModel
    @Environment(\.scenePhase) private var scene
    @Environment(\.dynamicTypeSize) private var tamanoLetra
    private let nombre: String?
    private let avisoSesion: String?

    public init(service: ProductionCheckIns, nombre: String? = nil, avisoSesion: String? = nil) {
        _model = StateObject(wrappedValue: ProductionAttendanceModel(service: service))
        self.nombre = nombre
        self.avisoSesion = avisoSesion
    }

    public var body: some View {
        ScrollViewReader { lector in
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text(nombre.map { "Te damos la bienvenida, \($0)" } ?? "Te damos la bienvenida")
                        .font(MunicipalType.bold(32, relativeTo: .largeTitle)).accessibilityAddTraits(.isHeader)
                    if let resultado = model.resultado {
                        PanelResultadoFichada(resultado: resultado)
                    }
                    if let avisoSesion { AvisoDeInterfaz(texto: avisoSesion) }
                    if model.requiereAjustes { Button("Abrir ajustes de la app") { openAppSettings() } }
                    if !model.message.isEmpty { Text(model.message).font(MunicipalType.roman(16)).foregroundStyle(MunicipalColors.muted) }
                    Group {
                        if tamanoLetra >= .xxLarge {
                            VStack(spacing: 8) { botones }
                                .padding(14)
                        } else {
                            HStack(spacing: 10) { botones }
                                .padding(14)
                        }
                    }
                    .municipalGlass()
                    TimelineView(.periodic(from: Date(), by: 15)) { _ in
                        historial(ahora: Date())
                    }
                }
                .padding(20)
                .frame(maxWidth: 680, alignment: .leading)
                .id("inicio-de-fichada")
            }
            .onChange(of: model.resultado) { resultado in
                if resultado != nil { lector.scrollTo("inicio-de-fichada", anchor: .top) }
            }
        }
        .background { MunicipalBackdrop().ignoresSafeArea() }
        .tint(MunicipalColors.sky)
        .anunciarResultadoFichada(model.resultado)
        .task(id: scene == .active) {
            guard scene == .active else { return }
            await model.synchronizeWhileVisible()
        }
        .onChange(of: scene) { fase in
            if fase == .background { model.cancelarEscaneo() }
        }
        .ventanaEscaneo(fase: $model.faseEscaneo, onQr: model.qr, onError: model.informarFalloDeCamara,
                        cancelar: model.cancelarEscaneo) { EmptyView() }
    }

    private func historial(ahora: Date) -> some View {
        let recientes = marcacionesRecientes(model.records, ahora: ahora)
        return VStack(alignment: .leading, spacing: 10) {
            Text("Marcaciones recientes").font(MunicipalType.bold(22, relativeTo: .title2)).accessibilityAddTraits(.isHeader)
            if recientes.isEmpty {
                Text("Todavía no hay marcaciones en los últimos 7 días.").foregroundStyle(MunicipalColors.muted)
            }
            ForEach(recientes) { registro in
                if registro.id != recientes.first?.id { Divider() }
                VStack(alignment: .leading, spacing: 4) {
                    Text(registro.action.capitalized).font(MunicipalType.medium(16))
                    if let fecha = registro.fechaCaptura {
                        Text(fechaVisible(fecha)).font(MunicipalType.roman(14, relativeTo: .subheadline))
                    }
                    Text(registro.state.message).font(MunicipalType.roman(14, relativeTo: .subheadline))
                        .foregroundStyle(MunicipalColors.muted)
                }
            }
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .municipalGlass()
    }

    @ViewBuilder
    private var botones: some View {
        MunicipalAction(title: "Entrada", enabled: !model.busy) { model.start("entrada") }
        MunicipalAction(title: "Salida", enabled: !model.busy, borde: true) { model.start("salida") }
    }
}

@MainActor
private final class ProductionAttendanceModel: ObservableObject {
    @Published private(set) var message = ""
    @Published var faseEscaneo: FaseEscaneo?
    private var escuchando: Bool { attempt != nil }
    @Published private(set) var busy = false
    @Published private(set) var records: [PendingCheckIn] = []
    @Published private(set) var identificadorIntento: String?
    @Published private var falloDelIntento: String?
    @Published private(set) var requiereAjustes = false
    private let service: ProductionCheckIns
    private var attempt: ProductionCapture?
    private var startMillis = 0
    private var action = "entrada"
    private var failures = 0
    private var timeout: Task<Void, Never>?
    private var solicitudCamara: UUID?

    var resultado: ResultadoFichada? {
        ResultadoFichada.productivo(accion: action, identificador: identificadorIntento, registros: records, fallo: falloDelIntento)
    }

    private lazy var scanner: CustomScanner = {
        let scanner = CustomScanner(serviceUUID: ProductionEvidence.serviceUUID)
        scanner.onPacket = { [weak self] data, _ in self?.ble(data) }
        scanner.onState = { [weak self] state in
            guard let self, self.escuchando else { return }
            if state == .poweredOn { self.scanner.start() }
            _ = self.informarFalloBluetooth(state)
        }
        return scanner
    }()

    init(service: ProductionCheckIns) {
        self.service = service
    }

    func start(_ action: String) {
        guard !busy && faseEscaneo == nil else { return }
        self.action = action
        identificadorIntento = nil
        falloDelIntento = nil
        requiereAjustes = false
        message = ""
        busy = true
        let solicitud = UUID()
        solicitudCamara = solicitud
        Task {
            let concedido = await AVCaptureDevice.requestAccess(for: .video)
            guard solicitudCamara == solicitud else { return }
            solicitudCamara = nil
            defer { busy = false }
            guard concedido else {
                requiereAjustes = true
                falloDelIntento = "Habilitá la cámara en los ajustes para marcar."
                return
            }
            guard !informarFalloBluetooth(scanner.managerState) else { return }
            startMillis = Self.monotonicMillis()
            attempt = ProductionCapture()
            faseEscaneo = .leyendo
            scanner.start()
            timeout = Task {
                do {
                    try await Task.sleep(nanoseconds: UInt64(ProductionEvidence.attemptMillis) * 1_000_000)
                } catch { return }
                guard escuchando else { return }
                failures += 1
                fallarEscaneo(failures == 1 ? "No se detectó un par válido de QR y Bluetooth. Intentá de nuevo."
                    : "No se detectó un par válido. Pedile al encargado una marcación asistida o volvé a intentar.")
            }
        }
    }

    private func informarFalloBluetooth(_ estado: CBManagerState) -> Bool {
        let motivo: String
        switch estado {
        case .poweredOff:
            motivo = "Encendé Bluetooth para marcar."
        case .unauthorized:
            requiereAjustes = true
            motivo = "Habilitá el permiso de Bluetooth en los ajustes para marcar."
        case .unsupported:
            motivo = "Este equipo no admite Bluetooth de baja energía."
        default:
            return false
        }
        if escuchando { fallarEscaneo(motivo) }
        else { falloDelIntento = motivo }
        return true
    }

    func cancelarEscaneo() {
        if solicitudCamara != nil {
            solicitudCamara = nil
            busy = false
        }
        detenerLectura()
        faseEscaneo = nil
    }

    func informarFalloDeCamara() {
        guard escuchando else { return }
        fallarEscaneo("No se pudo abrir la cámara. Intentá de nuevo.")
    }

    private func fallarEscaneo(_ motivo: String) {
        detenerLectura()
        faseEscaneo = .error
        falloDelIntento = motivo
    }

    private func detenerLectura() {
        timeout?.cancel()
        timeout = nil
        if escuchando { scanner.stop() }
        attempt = nil
    }

    func qr(_ text: String) {
        if let pair = attempt?.observeQR(text, millis: Self.monotonicMillis() - startMillis) { finish(pair) }
    }

    private func ble(_ data: Data) {
        if let pair = attempt?.observeBLE(data, millis: Self.monotonicMillis() - startMillis) { finish(pair) }
    }

    private func finish(_ pair: CapturedEvidence) {
        let capturedAt = Date()
        let kind = action
        detenerLectura()
        faseEscaneo = .correcto
        busy = true
        failures = 0
        message = "Guardando marcación"
        Task {
            defer { busy = false }
            do {
                let saved = try await service.enqueue(action: kind, evidence: pair, capturedAt: capturedAt)
                if !records.contains(where: { $0.id == saved.id }) { records.insert(saved, at: 0) }
                identificadorIntento = saved.id
                message = ""
            } catch {
                message = ""
                falloDelIntento = "No se pudo guardar la marcación. Verificá la instalación e intentá de nuevo."
                return
            }
            await synchronize()
        }
    }

    func synchronizeWhileVisible() async {
        while !Task.isCancelled {
            await synchronize()
            do { try await Task.sleep(nanoseconds: 15_000_000_000) } catch { return }
        }
    }

    private func synchronize() async {
        do {
            let recibos = try await service.synchronize()
            let previo = records.first { $0.id == identificadorIntento }
            if let previo, !recibos.contains(where: { $0.id == previo.id }) {
                records = [previo] + recibos
            } else {
                records = recibos
            }
        } catch {
            if !Task.isCancelled { message = "No se pudo abrir o sincronizar el registro. Intentá de nuevo." }
        }
    }

    private static func monotonicMillis() -> Int {
        Int(DispatchTime.now().uptimeNanoseconds / 1_000_000)
    }
}
