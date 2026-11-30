import SwiftUI
import UIKit
import AVFoundation

struct CheckInScreen: View {
    @ObservedObject var lab: LabController

    var body: some View {
        Group {
            if lab.state.checkIn.listening {
                listening
            } else {
                result
            }
        }
        .anunciarResultadoFichada(resultado)
    }

    private var resultado: ResultadoFichada? {
        let fichada = lab.state.checkIn
        return ResultadoFichada.laboratorio(fase: fichada.phase, motivo: fichada.message)
    }

    private var listening: some View {
        GeometryReader { proxy in
            let wide = proxy.size.width >= 620 && proxy.size.height < proxy.size.width * 0.75
            let width = max(0, min(wide ? 860 : 520, proxy.size.width - 24))
            let cameraHeight = min(400, max(120, wide ? proxy.size.height - 24 : proxy.size.height * 0.57))
            ScrollView {
                Group {
                    if wide {
                        HStack(spacing: 12) {
                            camera(height: cameraHeight)
                                .frame(width: (width - 12) * 0.55)
                            listeningStatus
                        }
                    } else {
                        VStack(spacing: 12) {
                            camera(height: cameraHeight)
                            listeningStatus
                        }
                    }
                }
                .frame(width: width)
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity)
            }
        }
    }

    private func camera(height: CGFloat) -> some View {
        let shape = RoundedRectangle(cornerRadius: 24, style: .continuous)
        return QrScanner { text in lab.onQrText(text) }
            .frame(maxWidth: .infinity)
            .frame(height: height)
            .clipShape(shape)
            .overlay {
                let viewfinder = ViewfinderFrame()
                ZStack {
                    viewfinder.stroke(.black.opacity(0.64), style: StrokeStyle(lineWidth: 6, lineCap: .round, lineJoin: .round))
                    viewfinder.stroke(.white, style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
                    shape.strokeBorder(.white.opacity(0.42))
                }
                .allowsHitTesting(false)
                .accessibilityHidden(true)
            }
    }

    private var listeningStatus: some View {
        let check = lab.state.checkIn
        let remainingMs = max(Simulation.checkInLimitMs - max(check.elapsedMs, 0), 0)
        return VStack(alignment: .leading, spacing: 8) {
            Text(CheckInCopy.listening)
                .font(MunicipalType.medium(17, relativeTo: .headline))
                .foregroundStyle(MunicipalColors.navy)
                .accessibilityAddTraits(.isHeader)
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
                BrandLockup(title: "Fichar asistencia")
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
                            .foregroundStyle(MunicipalColors.navy)
                    } else {
                        Text("Acercá el teléfono al kiosco y apuntá al QR.")
                            .font(MunicipalType.medium(17))
                            .foregroundStyle(MunicipalColors.navy)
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
            MunicipalAction(title: reintento ? "Intentar de nuevo" : "Fichar",
                            enabled: !captureBusy && check.phase != "preparando") {
                lab.startCheckIn()
            }
        }
    }

    private func statusLine(systemImage: String, title: String, seen: Bool) -> some View {
        let tint = seen ? MunicipalColors.teal : MunicipalColors.navy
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

private struct ViewfinderFrame: Shape {
    func path(in rect: CGRect) -> Path {
        let side = min(min(rect.width, rect.height) * 0.68, 280)
        let arm = min(side * 0.18, 28)
        let left = rect.midX - side / 2
        let right = left + side
        let top = rect.midY - side / 2
        let bottom = top + side
        return Path { path in
            func corner(x: CGFloat, y: CGFloat, dx: CGFloat, dy: CGFloat) {
                path.move(to: CGPoint(x: x, y: y + dy))
                path.addLine(to: CGPoint(x: x, y: y))
                path.addLine(to: CGPoint(x: x + dx, y: y))
            }
            corner(x: left, y: top, dx: arm, dy: arm)
            corner(x: right, y: top, dx: -arm, dy: arm)
            corner(x: left, y: bottom, dx: arm, dy: -arm)
            corner(x: right, y: bottom, dx: -arm, dy: -arm)
        }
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
