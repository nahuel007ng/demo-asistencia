import CoreText
import SwiftUI
import UIKit

enum MunicipalColors {
    static let background = colorSrgb(PaletaOscura.fondo)
    static let surface = colorSrgb(PaletaOscura.superficie)
    static let ink = colorSrgb(PaletaOscura.texto)
    static let muted = colorSrgb(PaletaOscura.secundario)
    static let blue = colorSrgb(PaletaOscura.institucional)
    static let sky = colorSrgb(PaletaOscura.primario)
    static let action = colorSrgb(PaletaOscura.acento)
    static let error = colorSrgb(PaletaOscura.error)
}

func colorSrgb(_ valor: Int) -> Color {
    Color(.sRGB, red: Double((valor >> 16) & 255) / 255, green: Double((valor >> 8) & 255) / 255,
          blue: Double(valor & 255) / 255)
}

struct PanelResultadoFichada: View {
    let resultado: ResultadoFichada

    private var fondo: Color { colorSrgb(colorResultado(resultado.tono)) }

    private var tinta: Color {
        resultado.tono == .confirmacion || resultado.tono == .error ? MunicipalColors.ink : MunicipalColors.surface
    }

    private var icono: String {
        switch resultado.tono {
        case .confirmacion: return "checkmark"
        case .error, .observacion: return "exclamationmark.triangle"
        case .aviso: return "info.circle"
        case .pendiente: return "clock"
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Image(systemName: icono)
                .font(.system(size: 28, weight: .semibold))
                .frame(width: 52, height: 52)
                .background(tinta.opacity(0.14), in: Circle())
                .accessibilityHidden(true)
            Text(resultado.titulo).font(MunicipalType.bold(32, relativeTo: .title))
            if let detalle = resultado.detalle {
                Text(detalle).font(MunicipalType.roman(17))
            }
        }
        .foregroundStyle(tinta)
        .padding(20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            let forma = RoundedRectangle(cornerRadius: 24, style: .continuous)
            forma.fill(fondo)
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

extension View {
    func anunciarResultadoFichada(_ resultado: ResultadoFichada?) -> some View {
        onChange(of: resultado) { nuevoResultado in
            guard UIAccessibility.isVoiceOverRunning, let nuevoResultado else { return }
            let anuncio = [nuevoResultado.titulo, nuevoResultado.detalle].compactMap { $0 }.joined(separator: ". ")
            UIAccessibility.post(notification: .announcement, argument: anuncio)
        }
    }
}

enum MunicipalType {
    static func roman(_ size: CGFloat, relativeTo style: Font.TextStyle = .body) -> Font {
        .custom("HelveticaNeueLTStd-Roman", size: size, relativeTo: style)
    }

    static func medium(_ size: CGFloat, relativeTo style: Font.TextStyle = .body) -> Font {
        .custom("HelveticaNeueLTStd-Md", size: size, relativeTo: style)
    }

    static func bold(_ size: CGFloat, relativeTo style: Font.TextStyle = .body) -> Font {
        .custom("HelveticaNeueLTStd-Bd", size: size, relativeTo: style)
    }
}

enum MunicipalAssets {
    #if SWIFT_PACKAGE
    static let bundle = Bundle.module
    #else
    static let bundle = Bundle.main
    #endif

    static func registerFonts() {
        #if SWIFT_PACKAGE
        let names = ["helvetica_neue_roman", "helvetica_neue_medium", "helvetica_neue_bold"]
        for name in names {
            guard let url = bundle.url(forResource: name, withExtension: "otf") else { continue }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
        #endif
    }
}

struct MunicipalBackdrop: View {
    @Environment(\.accessibilityReduceTransparency) private var solid

    var body: some View {
        GeometryReader { proxy in
            let radius = max(proxy.size.width * 0.72, proxy.size.height * 0.42, 1)
            ZStack {
                MunicipalColors.background
                if !solid {
                    RadialGradient(
                        stops: [
                            .init(color: MunicipalColors.sky.opacity(0.10), location: 0),
                            .init(color: MunicipalColors.sky.opacity(0.04), location: 0.52),
                            .init(color: MunicipalColors.sky.opacity(0), location: 1),
                        ],
                        center: UnitPoint(x: 0.12, y: 0.12),
                        startRadius: 0,
                        endRadius: radius
                    )
                    RadialGradient(
                        colors: [MunicipalColors.blue.opacity(0.12), MunicipalColors.blue.opacity(0)],
                        center: UnitPoint(x: 0.92, y: 0.84),
                        startRadius: 0,
                        endRadius: radius
                    )
                }
            }
        }
        .accessibilityHidden(true)
    }
}

struct MunicipalPage<Content: View, Action: View>: View {
    @ViewBuilder var content: () -> Content
    @ViewBuilder var action: () -> Action
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        GeometryReader { proxy in
            let gutter: CGFloat = proxy.size.width < 360 ? 12 : 20
            let pinAction = proxy.size.height < 520 || dynamicTypeSize >= .xxLarge
            VStack(spacing: 0) {
                GeometryReader { viewport in
                    ScrollView {
                        VStack(alignment: .leading, spacing: pinAction ? 12 : 16) {
                            content()
                            if !pinAction { action() }
                        }
                        .frame(maxWidth: 560, alignment: .leading)
                        .padding(.horizontal, gutter)
                        .padding(.vertical, pinAction ? 8 : 16)
                        .frame(maxWidth: .infinity, minHeight: viewport.size.height)
                    }
                }
                if pinAction {
                    action()
                        .frame(maxWidth: 560)
                        .padding(.horizontal, gutter)
                        .padding(.vertical, 8)
                }
            }
        }
    }
}

extension View {
    func municipalGlass(cornerRadius: CGFloat = 24) -> some View {
        background {
            let forma = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
            forma.fill(MunicipalColors.surface)
                .overlay { forma.strokeBorder(MunicipalColors.sky.opacity(0.25)) }
        }
    }
}

struct BrandLockup: View {
    let title: String

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            IsologotipoMunicipal().frame(maxWidth: 280)
            Text(title)
                .font(MunicipalType.bold(32, relativeTo: .largeTitle))
                .foregroundStyle(MunicipalColors.ink)
                .accessibilityAddTraits(.isHeader)
        }
    }
}

struct IsologotipoMunicipal: View {
    var body: some View {
        Image("isologotipo_catamarca_blanco", bundle: .main)
            .resizable().scaledToFit()
            .accessibilityLabel("Catamarca Capital")
    }
}

struct PantallaCargaMunicipal: View {
    var body: some View {
        VStack(spacing: 12) {
            IsologotipoMunicipal().aspectRatio(640.0 / 220.0, contentMode: .fit).frame(maxWidth: 300)
            Text("Cargando asistencia…")
                .font(MunicipalType.roman(16))
                .foregroundStyle(MunicipalColors.muted)
        }
        .padding(.horizontal, 16)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(MunicipalColors.background.ignoresSafeArea())
    }
}

struct AvisoDeInterfaz: View {
    let texto: String

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            Image(systemName: "exclamationmark.triangle").foregroundStyle(MunicipalColors.error).accessibilityHidden(true)
            Text(texto).font(MunicipalType.roman(16)).foregroundStyle(MunicipalColors.ink)
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .municipalGlass(cornerRadius: 12)
    }
}

extension View {
    func transicionDePantalla<Destino: Equatable>(_ destino: Destino) -> some View {
        modifier(TransicionMunicipal(destino: destino))
    }
}

private struct TransicionMunicipal<Destino: Equatable>: ViewModifier {
    let destino: Destino
    @Environment(\.accessibilityReduceMotion) private var reducirMovimiento
    @State private var progreso: Double = 0

    func body(content: Content) -> some View {
        let duracion = duracionTransicion(reducirMovimiento: reducirMovimiento)
        let valor = duracion == 0 ? 1 : progreso
        content
            .opacity(0.62 + 0.38 * valor)
            .offset(y: 8 * (1 - valor))
            .task(id: destino) {
                guard duracion > 0 else { progreso = 1; return }
                withTransaction(Transaction(animation: nil)) { progreso = 0 }
                await esperarCuadroMunicipal()
                guard !Task.isCancelled else { return }
                withAnimation(.easeOut(duration: duracion)) { progreso = 1 }
            }
    }
}

@MainActor
func esperarCuadroMunicipal() async {
    await withCheckedContinuation { continuacion in
        EsperaDeCuadro(continuacion).iniciar()
    }
}

@MainActor
private final class EsperaDeCuadro: NSObject {
    private let continuacion: CheckedContinuation<Void, Never>
    private var enlace: CADisplayLink?
    private var cuadros = 0

    init(_ continuacion: CheckedContinuation<Void, Never>) {
        self.continuacion = continuacion
    }

    func iniciar() {
        let enlace = CADisplayLink(target: self, selector: #selector(terminarCuadro))
        self.enlace = enlace
        enlace.add(to: .main, forMode: .common)
    }

    @objc private func terminarCuadro() {
        cuadros += 1
        guard cuadros == 2 else { return }
        enlace?.invalidate()
        enlace = nil
        continuacion.resume()
    }
}

struct MunicipalAction: View {
    let title: String
    var enabled = true
    var borde = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(MunicipalType.bold(17))
                .multilineTextAlignment(.center)
                .foregroundStyle(enabled && !borde ? MunicipalColors.surface : MunicipalColors.ink)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(enabled && !borde ? MunicipalColors.sky : MunicipalColors.surface, in: Capsule())
                .overlay { Capsule().strokeBorder(MunicipalColors.sky.opacity(borde ? 0.73 : 0)) }
                .opacity(enabled ? 1 : 0.65)
        }
        .buttonStyle(MunicipalPressStyle())
        .disabled(!enabled)
    }
}

private struct MunicipalPressStyle: ButtonStyle {
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed && !reduceMotion ? 0.98 : 1)
            .animation(reduceMotion ? nil : .easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

struct CountdownRing: View {
    var progress: Double
    var secondsLabel: String
    var caption: String
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle().strokeBorder(MunicipalColors.sky.opacity(0.25), lineWidth: 4)
                Circle()
                    .trim(from: 0, to: CGFloat(min(max(progress, 0), 1)))
                    .stroke(MunicipalColors.sky, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .padding(2)
                    .animation(reduceMotion ? nil : .easeOut(duration: 0.2), value: progress)
                Text(secondsLabel)
                    .font(.custom("HelveticaNeueLTStd-Bd", fixedSize: 17))
                    .monospacedDigit()
                    .foregroundStyle(MunicipalColors.ink)
            }
            .frame(width: 48, height: 48)
            Text(caption)
                .font(MunicipalType.roman(14, relativeTo: .subheadline))
                .foregroundStyle(MunicipalColors.ink)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(secondsLabel) \(caption)")
    }
}

struct MunicipalSectionBar: View {
    let selected: Int
    let onSelect: (Int) -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 0) {
            tab("Marcar", symbol: "qrcode.viewfinder", index: 0)
            tab("Laboratorio", symbol: "flask", index: 1)
        }
        .padding(4)
        .municipalGlass(cornerRadius: 28)
        .frame(maxWidth: 460)
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
    }

    private func tab(_ title: String, symbol: String, index: Int) -> some View {
        let isSelected = index == selected
        return Button(action: { onSelect(index) }) {
            VStack(spacing: 2) {
                Image(systemName: symbol)
                    .font(.system(size: 17, weight: .medium))
                    .accessibilityHidden(true)
                Text(title)
                    .font(isSelected ? MunicipalType.bold(14, relativeTo: .subheadline) : MunicipalType.medium(14, relativeTo: .subheadline))
                    .lineLimit(1)
                    .minimumScaleFactor(0.55)
            }
            .foregroundStyle(isSelected ? MunicipalColors.surface : MunicipalColors.muted)
            .padding(.vertical, 4)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background {
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(isSelected ? MunicipalColors.sky : MunicipalColors.surface)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .animation(reduceMotion ? nil : .easeOut(duration: duracionTransicion(reducirMovimiento: false)), value: selected)
    }
}
