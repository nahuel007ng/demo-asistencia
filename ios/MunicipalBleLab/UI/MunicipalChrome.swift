import CoreText
import SwiftUI
import UIKit

enum MunicipalColors {
    static let background = Color.white
    static let surface = Color(red: 249 / 255, green: 250 / 255, blue: 251 / 255)
    static let ink = Color(red: 17 / 255, green: 24 / 255, blue: 39 / 255)
    static let muted = Color(red: 107 / 255, green: 114 / 255, blue: 128 / 255)
    static let navy = Color(red: 0, green: 36 / 255, blue: 84 / 255)
    static let blue = Color(red: 15 / 255, green: 76 / 255, blue: 148 / 255)
    static let sky = Color(red: 69 / 255, green: 181 / 255, blue: 219 / 255)
    static let action = Color(red: 240 / 255, green: 144 / 255, blue: 27 / 255)
    static let teal = Color(red: 0, green: 81 / 255, blue: 81 / 255)
    static let error = Color(red: 220 / 255, green: 38 / 255, blue: 38 / 255)
}

struct PanelResultadoFichada: View {
    let resultado: ResultadoFichada

    private var fondo: Color {
        switch resultado.tono {
        case .confirmacion: return MunicipalColors.teal
        case .error: return MunicipalColors.error
        case .observacion: return MunicipalColors.action.opacity(0.18)
        case .aviso: return MunicipalColors.sky.opacity(0.16)
        }
    }

    private var tinta: Color {
        resultado.tono == .confirmacion || resultado.tono == .error ? .white : MunicipalColors.navy
    }

    private var icono: String {
        switch resultado.tono {
        case .confirmacion: return "checkmark"
        case .error, .observacion: return "exclamationmark.triangle"
        case .aviso: return "clock"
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
            forma.fill(.white).overlay { forma.fill(fondo) }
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
                            .init(color: MunicipalColors.sky.opacity(0.26), location: 0),
                            .init(color: MunicipalColors.sky.opacity(0.10), location: 0.52),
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

private struct MunicipalGlassModifier: ViewModifier {
    var cornerRadius: CGFloat
    @Environment(\.accessibilityReduceTransparency) private var solid

    @ViewBuilder
    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        if solid {
            content.background {
                shape.fill(MunicipalColors.surface)
                    .overlay { shape.strokeBorder(MunicipalColors.blue.opacity(0.22)) }
            }
        } else {
            liquid(content, shape: shape)
        }
    }

    @ViewBuilder
    private func liquid(_ content: Content, shape: RoundedRectangle) -> some View {
        #if compiler(>=6.2)
        if #available(iOS 26, *) {
            content.glassEffect(.regular, in: shape)
        } else {
            frosted(content, shape: shape)
        }
        #else
        frosted(content, shape: shape)
        #endif
    }

    private func frosted(_ content: Content, shape: RoundedRectangle) -> some View {
        let glaze = LinearGradient(
            colors: [.white.opacity(0.78), MunicipalColors.sky.opacity(0.10), MunicipalColors.blue.opacity(0.06)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
        let rim = LinearGradient(
            colors: [.white, MunicipalColors.sky.opacity(0.42), MunicipalColors.blue.opacity(0.22)],
            startPoint: .topLeading,
            endPoint: .bottomTrailing
        )
        return content.background {
            shape.fill(.regularMaterial)
                .overlay { shape.fill(glaze) }
                .overlay { shape.strokeBorder(rim) }
                .shadow(color: MunicipalColors.navy.opacity(0.12), radius: 8, y: 4)
        }
    }
}

extension View {
    func municipalGlass(cornerRadius: CGFloat = 24) -> some View {
        modifier(MunicipalGlassModifier(cornerRadius: cornerRadius))
    }
}

struct BrandLockup: View {
    let title: String
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Image("isologotipo_catamarca.png", bundle: MunicipalAssets.bundle)
                .resizable()
                .scaledToFit()
                .frame(height: dynamicTypeSize >= .xxLarge ? 58 : 72)
                .accessibilityLabel("Municipalidad de San Fernando del Valle de Catamarca")
            Text(title)
                .font(MunicipalType.bold(32, relativeTo: .largeTitle))
                .foregroundStyle(MunicipalColors.navy)
                .accessibilityAddTraits(.isHeader)
        }
    }
}

struct MunicipalAction: View {
    let title: String
    var enabled = true
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(MunicipalType.bold(17))
                .multilineTextAlignment(.center)
                .foregroundStyle(enabled ? MunicipalColors.ink : MunicipalColors.muted)
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(enabled ? MunicipalColors.action : MunicipalColors.surface, in: Capsule())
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
                Circle().strokeBorder(MunicipalColors.blue.opacity(0.17), lineWidth: 4)
                Circle()
                    .trim(from: 0, to: CGFloat(min(max(progress, 0), 1)))
                    .stroke(MunicipalColors.blue, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .padding(2)
                    .animation(reduceMotion ? nil : .easeOut(duration: 0.2), value: progress)
                Text(secondsLabel)
                    .font(.custom("HelveticaNeueLTStd-Bd", fixedSize: 17))
                    .monospacedDigit()
                    .foregroundStyle(MunicipalColors.navy)
            }
            .frame(width: 48, height: 48)
            Text(caption)
                .font(MunicipalType.roman(14, relativeTo: .subheadline))
                .foregroundStyle(MunicipalColors.navy)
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
            tab("Fichar", symbol: "qrcode.viewfinder", index: 0)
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
            .foregroundStyle(isSelected ? MunicipalColors.blue : MunicipalColors.navy)
            .padding(.vertical, 4)
            .frame(maxWidth: .infinity, minHeight: 48)
            .background {
                RoundedRectangle(cornerRadius: 24, style: .continuous)
                    .fill(MunicipalColors.sky.opacity(isSelected ? 0.23 : 0))
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .animation(reduceMotion ? nil : .easeOut(duration: 0.18), value: selected)
    }
}
