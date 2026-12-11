import AVFoundation
import SwiftUI
import UIKit
import Vision

struct QrScanner: UIViewControllerRepresentable {
    var onText: (String) -> Void
    var onError: () -> Void

    func makeUIViewController(context: Context) -> QrScannerController {
        let controller = QrScannerController()
        controller.onText = onText
        controller.onError = onError
        return controller
    }

    func updateUIViewController(_ controller: QrScannerController, context: Context) {
        controller.onText = onText
        controller.onError = onError
    }

    static func dismantleUIViewController(_ controller: QrScannerController, coordinator: ()) {
        controller.detener()
    }
}

final class QrScannerController: UIViewController, AVCaptureVideoDataOutputSampleBufferDelegate {
    var onText: ((String) -> Void)?
    var onError: (() -> Void)?
    private let session = AVCaptureSession()
    private let queue = DispatchQueue(label: "dev.municipal.blelab.qr")
    private let preview = AVCaptureVideoPreviewLayer()
    private var lastText: String?

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .black
        preview.session = session
        preview.videoGravity = .resizeAspectFill
        view.layer.addSublayer(preview)
        guard let device = AVCaptureDevice.default(for: .video),
              let input = try? AVCaptureDeviceInput(device: device),
              session.canAddInput(input) else {
            DispatchQueue.main.async { [weak self] in self?.onError?() }
            return
        }
        session.addInput(input)
        let output = AVCaptureVideoDataOutput()
        output.alwaysDiscardsLateVideoFrames = true
        output.setSampleBufferDelegate(self, queue: queue)
        guard session.canAddOutput(output) else {
            DispatchQueue.main.async { [weak self] in self?.onError?() }
            return
        }
        session.addOutput(output)
        queue.async { [weak self] in self?.session.startRunning() }
    }

    override func viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        preview.frame = view.bounds
    }

    func detener() {
        onText = nil
        onError = nil
        queue.async { [session] in
            if session.isRunning { session.stopRunning() }
        }
    }

    func captureOutput(
        _ output: AVCaptureOutput,
        didOutput sampleBuffer: CMSampleBuffer,
        from connection: AVCaptureConnection
    ) {
        guard let pixel = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
        let request = VNDetectBarcodesRequest { [weak self] request, _ in
            guard let self else { return }
            let values = request.results as? [VNBarcodeObservation]
            let text = values?.first { $0.symbology == .qr }?.payloadStringValue
            guard let text, text != self.lastText else { return }
            self.lastText = text
            DispatchQueue.main.async { self.onText?(text) }
        }
        request.symbologies = [.qr]
        try? VNImageRequestHandler(cvPixelBuffer: pixel, orientation: .right).perform([request])
    }
}

extension View {
    func ventanaEscaneo<Detalle: View>(
        fase: Binding<FaseEscaneo?>, onQr: @escaping (String) -> Void, onError: @escaping () -> Void,
        cancelar: @escaping () -> Void, @ViewBuilder detalle: @escaping () -> Detalle
    ) -> some View {
        fullScreenCover(isPresented: Binding(
            get: { fase.wrappedValue != nil },
            set: { if !$0 { cancelar() } }
        )) {
            VentanaEscaneo(fase: fase, onQr: onQr, onError: onError, cancelar: cancelar, detalle: detalle)
        }
    }
}

private struct VentanaEscaneo<Detalle: View>: View {
    @Binding var fase: FaseEscaneo?
    let onQr: (String) -> Void
    let onError: () -> Void
    let cancelar: () -> Void
    let detalle: () -> Detalle

    var body: some View {
        GeometryReader { espacio in
            if let fase {
                let apaisada = espacio.size.width >= 620 && espacio.size.height < espacio.size.width * 0.75
                let ancho = max(0, min(apaisada ? 860 : 520, espacio.size.width - 32))
                let altura = min(400, max(120, espacio.size.height * (apaisada ? 0.84 : 0.57)))
                ScrollView {
                    Group {
                        if apaisada {
                            HStack(spacing: 16) {
                                recuadro(fase, altura: altura).frame(width: (ancho - 16) * 0.55)
                                controles(fase)
                            }
                        } else {
                            VStack(spacing: 12) {
                                recuadro(fase, altura: altura)
                                controles(fase)
                            }
                        }
                    }
                    .frame(width: ancho)
                    .padding(.vertical, 16)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .background(MunicipalColors.background.ignoresSafeArea())
        .tint(MunicipalColors.sky)
        .interactiveDismissDisabled()
        .onDisappear { if fase != nil { cancelar() } }
        .task(id: fase) {
            guard let fase, fase != .leyendo else { return }
            do { try await Task.sleep(nanoseconds: duracionResultadoEscaneoNs) } catch { return }
            if self.fase == fase { self.fase = nil }
        }
    }

    private func recuadro(_ fase: FaseEscaneo, altura: CGFloat) -> some View {
        ZStack {
            MunicipalColors.surface
            if fase == .leyendo { QrScanner(onText: onQr, onError: onError) }
            MarcoEscaneo(fase: fase).allowsHitTesting(false).accessibilityHidden(true)
        }
        .frame(height: altura)
        .clipShape(RoundedRectangle(cornerRadius: 24))
    }

    private func controles(_ fase: FaseEscaneo) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(fase.mensaje).font(MunicipalType.bold(22, relativeTo: .title2))
                .foregroundStyle(MunicipalColors.ink).accessibilityAddTraits(.isHeader)
            if fase == .leyendo {
                detalle()
                MunicipalAction(title: "Cancelar", enabled: true, borde: true, action: cancelar)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .onChange(of: fase) { nueva in
            if nueva != .leyendo { UIAccessibility.post(notification: .announcement, argument: nueva.mensaje) }
        }
    }
}

private struct MarcoEscaneo: View {
    let fase: FaseEscaneo
    @Environment(\.accessibilityReduceMotion) private var reducirMovimiento
    @State private var intensidad = 1.0

    var body: some View {
        GeometryReader { espacio in
            let lado = min(min(espacio.size.width, espacio.size.height) * 0.68, 280)
            let marco = RoundedRectangle(cornerRadius: 15)
            let color = colorSrgb(fase.color)
            let brillo = fase.pulsa(reducirMovimiento: reducirMovimiento) ? intensidad : 1
            ZStack {
                marco.stroke(.black.opacity(0.68), lineWidth: 7)
                marco.stroke(color.opacity(0.16 * brillo), lineWidth: 18)
                marco.stroke(color.opacity(0.36 * brillo), lineWidth: 9)
                marco.stroke(color.opacity(brillo), lineWidth: 3)
            }
            .frame(width: lado, height: lado)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
        .task(id: fase.pulsa(reducirMovimiento: reducirMovimiento)) {
            guard fase.pulsa(reducirMovimiento: reducirMovimiento) else { return }
            intensidad = 1
            await Task.yield()
            guard !Task.isCancelled else { return }
            withAnimation(.easeInOut(duration: 0.95).repeatForever(autoreverses: true)) { intensidad = 0.58 }
        }
    }
}
