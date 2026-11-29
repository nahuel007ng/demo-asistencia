import AVFoundation
import CoreBluetooth
import SwiftUI

@MainActor
public struct ProductionAttendanceScreen: View {
    @StateObject private var model: ProductionAttendanceModel
    @Environment(\.scenePhase) private var scene

    public init(service: ProductionCheckIns) {
        _model = StateObject(wrappedValue: ProductionAttendanceModel(service: service))
    }

    public var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Fichar asistencia").font(MunicipalType.bold(24)).accessibilityAddTraits(.isHeader)
                if !model.message.isEmpty { Text(model.message) }
                if model.listening {
                    QrScanner(onText: model.qr).frame(height: 300)
                } else {
                    HStack(spacing: 12) {
                        Button("Entrada") { model.start("entrada") }
                        Button("Salida") { model.start("salida") }
                    }
                    .buttonStyle(.borderedProminent)
                    .disabled(model.busy)
                }
                ForEach(model.records.prefix(12)) { record in
                    Text("\(record.action.capitalized) · \(record.state.message)")
                }
            }
            .padding(20)
            .frame(maxWidth: 680, alignment: .leading)
        }
        .background { MunicipalBackdrop().ignoresSafeArea() }
        .tint(MunicipalColors.blue)
        .task(id: scene == .active) {
            guard scene == .active else { return }
            await model.synchronizeWhileVisible()
        }
        .onChange(of: scene) { phase in if phase != .active { model.cancelAttempt() } }
        .onDisappear { model.cancelAttempt() }
    }
}

@MainActor
private final class ProductionAttendanceModel: ObservableObject {
    @Published private(set) var message = ""
    @Published private(set) var listening = false
    @Published private(set) var busy = false
    @Published private(set) var records: [PendingCheckIn] = []
    private let service: ProductionCheckIns
    private var attempt: ProductionCapture?
    private var startMillis = 0
    private var action = "entrada"
    private var failures = 0
    private var timeout: Task<Void, Never>?

    private lazy var scanner: CustomScanner = {
        let scanner = CustomScanner(serviceUUID: ProductionEvidence.serviceUUID)
        scanner.onPacket = { [weak self] data, _ in self?.ble(data) }
        scanner.onState = { [weak self] state in
            guard let self, self.listening else { return }
            if state == .poweredOn { self.scanner.start() }
            if state == .poweredOff || state == .unauthorized || state == .unsupported {
                self.cancelAttempt()
                self.message = "Habilitá Bluetooth para fichar."
            }
        }
        return scanner
    }()

    init(service: ProductionCheckIns) {
        self.service = service
    }

    func start(_ action: String) {
        guard !busy && !listening else { return }
        busy = true
        Task {
            defer { busy = false }
            guard await AVCaptureDevice.requestAccess(for: .video) else {
                message = "Habilitá la cámara en los ajustes para fichar."
                return
            }
            if [.poweredOff, .unauthorized, .unsupported].contains(scanner.managerState) {
                message = "Habilitá Bluetooth para fichar."
                return
            }
            self.action = action
            startMillis = Self.monotonicMillis()
            attempt = ProductionCapture()
            listening = true
            message = "Leyendo QR y Bluetooth"
            scanner.start()
            timeout = Task {
                do {
                    try await Task.sleep(nanoseconds: UInt64(ProductionEvidence.attemptMillis) * 1_000_000)
                } catch { return }
                guard listening else { return }
                cancelAttempt()
                failures += 1
                message = failures == 1 ? "No se pudo marcar. Intentá de nuevo."
                    : "Si sigue fallando, pedile al encargado una fichada asistida. Podés reintentar."
            }
        }
    }

    func cancelAttempt() {
        timeout?.cancel()
        timeout = nil
        if listening { scanner.stop() }
        attempt = nil
        listening = false
        if message == "Leyendo QR y Bluetooth" { message = "" }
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
        cancelAttempt()
        busy = true
        failures = 0
        message = "Guardando fichada"
        Task {
            defer { busy = false }
            do {
                let saved = try await service.enqueue(action: kind, evidence: pair, capturedAt: capturedAt)
                if !records.contains(where: { $0.id == saved.id }) { records.insert(saved, at: 0) }
                message = ""
            } catch {
                message = "No se pudo guardar la fichada. Verificá la instalación e intentá de nuevo."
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
            records = try await service.synchronize()
        } catch {
            if !Task.isCancelled { message = "No se pudo abrir o sincronizar el registro. Intentá de nuevo." }
        }
    }

    private static func monotonicMillis() -> Int {
        Int(DispatchTime.now().uptimeNanoseconds / 1_000_000)
    }
}
