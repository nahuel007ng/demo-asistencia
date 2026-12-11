import SwiftUI
import UIKit
import AVFoundation

struct CheckInScreen: View {
    @ObservedObject var lab: LabController

    @Environment(\.scenePhase) private var escena
    @State private var faseEscaneo: FaseEscaneo?

    var body: some View {
        result
            .anunciarResultadoFichada(resultado)
            .onChange(of: lab.state.checkIn.phase) { nueva in
                faseEscaneo = faseEscaneoDeLaboratorio(faseEscaneo, faseMarcacion: nueva)
            }
            .onChange(of: escena) { nueva in
                if nueva == .background { cancelarEscaneo() }
            }
            .ventanaEscaneo(fase: $faseEscaneo, onQr: lab.onQrText, onError: {
                lab.interrumpirEscaneoDeMarcacion("No se pudo abrir la cámara. Intentá de nuevo.")
            }, cancelar: cancelarEscaneo) {
                listeningStatus
            }
    }

    private func cancelarEscaneo() {
        faseEscaneo = nil
        lab.cancelarMarcacion()
    }

    private var resultado: ResultadoFichada? {
        let fichada = lab.state.checkIn
        return ResultadoFichada.laboratorio(fase: fichada.phase, motivo: fichada.message)
    }

    private var listeningStatus: some View {
        let check = lab.state.checkIn
        let remainingMs = max(Simulation.checkInLimitMs - max(check.elapsedMs, 0), 0)
        return VStack(alignment: .leading, spacing: 8) {
            statusLine(systemImage: "viewfinder", title: "QR leído", seen: check.qrText != nil)
            statusLine(systemImage: "dot.radiowaves.left.and.right", title: "Baliza oída", seen: check.bleIdentifier != nil)
            CountdownRing(
                progress: Double(remainingMs) / Double(Simulation.checkInLimitMs),
                secondsLabel: String((remainingMs + 999) / 1000),
                caption: "segundos para cerrar el par"
            )
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .municipalGlass()
    }

    private var result: some View {
        let check = lab.state.checkIn
        let resultadoActual = resultado
        let reintento = resultadoActual?.tono == .error
        let accepted = check.phase == "accepted"
        let captureBusy = lab.state.capturePhase == "running" || lab.state.capturePhase == "gap"
        let permisoCamara = AVCaptureDevice.authorizationStatus(for: .video)
        return MunicipalPage {
            if let resultadoActual {
                PanelResultadoFichada(resultado: resultadoActual)
            } else {
                BrandLockup(title: "Marcar asistencia")
            }
            if lab.state.locationState == "denegada" || lab.state.bluetoothState == "sin permiso" ||
                (check.phase == "bloqueada" && (permisoCamara == .denied || permisoCamara == .restricted)) {
                Button("Abrir ajustes") { openAppSettings() }
                    .font(MunicipalType.medium(16))
            }
            if resultadoActual == nil || accepted {
                VStack(alignment: .leading, spacing: 8) {
                    if accepted {
                        if let qr = check.qrText {
                            Text(qr)
                                .font(.system(.footnote, design: .monospaced))
                                .foregroundStyle(MunicipalColors.ink)
                        }
                        Text("BLE \(formatBle(check.bleIdentifier)) · ventana \(check.step.map(String.init) ?? "—")")
                            .font(MunicipalType.roman(15))
                            .foregroundStyle(MunicipalColors.ink)
                    } else {
                        Text("Acercá el teléfono al kiosco y apuntá al QR.")
                            .font(MunicipalType.medium(17))
                            .foregroundStyle(MunicipalColors.ink)
                    }
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .municipalGlass()
            }
            if captureBusy {
                Text("La captura de laboratorio está en curso.")
                    .font(MunicipalType.roman(15))
                    .foregroundStyle(MunicipalColors.ink)
            }
        } action: {
            MunicipalAction(title: reintento ? "Intentar de nuevo" : "Marcar",
                            enabled: !captureBusy && check.phase != "preparando") {
                lab.startCheckIn()
            }
        }
    }

    private func statusLine(systemImage: String, title: String, seen: Bool) -> some View {
        let tint = seen ? MunicipalColors.sky : MunicipalColors.muted
        return HStack(spacing: 8) {
            Image(systemName: systemImage)
                .frame(width: 18)
                .accessibilityHidden(true)
            Text(seen ? title : "\(title), todavía no")
                .font(seen ? MunicipalType.medium(14, relativeTo: .subheadline) : MunicipalType.roman(14, relativeTo: .subheadline))
        }
        .foregroundStyle(tint)
    }
}

private func formatBle(_ code: Int64?) -> String {
    guard let code else { return "—" }
    let masked = UInt64(bitPattern: code) & 0xFFFFFFFF
    return String(format: "%llu (%08llX)", masked, masked)
}

func openAppSettings() {
    guard let url = URL(string: UIApplication.openSettingsURLString) else { return }
    UIApplication.shared.open(url)
}
