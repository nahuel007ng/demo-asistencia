import SwiftUI
import UIKit

struct CheckInScreen: View {
    @ObservedObject var lab: LabController

    private var phase: String {
        lab.state.checkIn.listening ? "listening" : (lab.state.checkIn.phase.isEmpty ? "idle" : lab.state.checkIn.phase)
    }

    var body: some View {
        let fade = UIAccessibility.isReduceMotionEnabled ? 0.0 : 0.25
        ZStack {
            if phase == "listening" {
                listening
                    .transition(.opacity)
            } else {
                result
                    .transition(.opacity)
            }
        }
        .animation(.easeOut(duration: fade), value: phase)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(MunicipalColors.background)
    }

    private var listening: some View {
        let check = lab.state.checkIn
        let elapsed = max(check.elapsedMs, 0)
        let remainingMs = max(Simulation.checkInLimitMs - elapsed, 0)
        return ZStack {
            QrScanner { text in lab.onQrText(text) }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .ignoresSafeArea()
            ViewfinderFrame()
                .allowsHitTesting(false)
            VStack {
                Spacer()
                VStack(alignment: .leading, spacing: 12) {
                Text(CheckInCopy.listening)
                    .font(MunicipalType.medium(18))
                    .foregroundStyle(MunicipalColors.ink)
                statusLine(systemImage: "viewfinder", title: "QR leído", seen: check.qrText != nil)
                statusLine(systemImage: "dot.radiowaves.left.and.right", title: "Baliza oída", seen: check.bleIdentifier != nil)
                CountdownRing(
                    progress: Double(remainingMs) / Double(Simulation.checkInLimitMs),
                    secondsLabel: String(Int(remainingMs / 1000)),
                    caption: "segundos para cerrar el par"
                )
                .frame(maxWidth: .infinity)
                }
                .padding(16)
                .municipalGlass()
                .padding(16)
            }
        }
    }

    private var result: some View {
        let check = lab.state.checkIn
        let again = phase == "retry" || phase == "assisted"
        let captureBusy = lab.state.capturePhase == "running" || lab.state.capturePhase == "gap"
        return VStack(alignment: .leading, spacing: 16) {
            BrandLockup()
            if lab.state.locationState == "denegada" || lab.state.bluetoothState == "sin permiso" {
                Button("Abrir ajustes") { openAppSettings() }
                    .font(MunicipalType.medium(16))
            }
            if phase == "accepted" || phase == "retry" || phase == "assisted" {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 10) {
                        Image(systemName: phase == "accepted" ? "checkmark" : "exclamationmark.triangle")
                            .font(.system(size: 22, weight: .semibold))
                            .foregroundStyle(phase == "accepted" ? MunicipalColors.success : MunicipalColors.action)
                            .accessibilityHidden(true)
                        Text(check.message)
                            .font(MunicipalType.bold(22))
                            .foregroundStyle(MunicipalColors.ink)
                    }
                    if phase == "accepted" {
                        if let qr = check.qrText {
                            Text(qr)
                                .font(.system(.footnote, design: .monospaced))
                                .foregroundStyle(MunicipalColors.ink)
                        }
                        Text("BLE \(formatBle(check.bleIdentifier)) · ventana \(check.step.map(String.init) ?? "—")")
                            .font(MunicipalType.roman(15))
                            .foregroundStyle(MunicipalColors.muted)
                    }
                }
                .padding(16)
                .frame(maxWidth: .infinity, alignment: .leading)
                .municipalGlass()
            }
            if captureBusy {
                Text("La captura de laboratorio está en curso.")
                    .font(MunicipalType.roman(15))
                    .foregroundStyle(MunicipalColors.muted)
            }
            Spacer()
            MunicipalAction(title: again ? "Intentar de nuevo" : "Fichar", enabled: !captureBusy) {
                lab.startCheckIn()
            }
        }
        .padding(24)
    }

    private func statusLine(systemImage: String, title: String, seen: Bool) -> some View {
        HStack(spacing: 10) {
            Image(systemName: systemImage)
                .foregroundStyle(seen ? MunicipalColors.success : MunicipalColors.muted)
                .accessibilityHidden(true)
            Text(seen ? title : "\(title), todavía no")
                .font(seen ? MunicipalType.medium(17) : MunicipalType.roman(17))
                .foregroundStyle(MunicipalColors.ink)
        }
    }
}

private struct ViewfinderFrame: View {
    var body: some View {
        GeometryReader { geo in
            let inset: CGFloat = 48
            let arm: CGFloat = 28
            let bottom = geo.size.height - inset - 180
            Path { path in
                corner(&path, x: inset, y: inset, dx: arm, dy: arm)
                corner(&path, x: geo.size.width - inset, y: inset, dx: -arm, dy: arm)
                corner(&path, x: inset, y: bottom, dx: arm, dy: -arm)
                corner(&path, x: geo.size.width - inset, y: bottom, dx: -arm, dy: -arm)
            }
            .stroke(Color.white, lineWidth: 3)
        }
    }

    private func corner(_ path: inout Path, x: CGFloat, y: CGFloat, dx: CGFloat, dy: CGFloat) {
        path.move(to: CGPoint(x: x, y: y))
        path.addLine(to: CGPoint(x: x + dx, y: y))
        path.move(to: CGPoint(x: x, y: y))
        path.addLine(to: CGPoint(x: x, y: y + dy))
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
