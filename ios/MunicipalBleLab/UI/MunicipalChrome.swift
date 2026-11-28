import CoreText
import SwiftUI
import UIKit

enum MunicipalColors {
    static let background = Color.white
    static let surface = Color(red: 249 / 255, green: 250 / 255, blue: 251 / 255)
    static let ink = Color(red: 17 / 255, green: 24 / 255, blue: 39 / 255)
    static let muted = Color(red: 107 / 255, green: 114 / 255, blue: 128 / 255)
    static let blue = Color(red: 15 / 255, green: 76 / 255, blue: 148 / 255)
    static let sky = Color(red: 69 / 255, green: 181 / 255, blue: 219 / 255)
    static let action = Color(red: 240 / 255, green: 144 / 255, blue: 27 / 255)
    static let success = Color(red: 69 / 255, green: 128 / 255, blue: 59 / 255)
}

enum MunicipalType {
    static func roman(_ size: CGFloat) -> Font { .custom("HelveticaNeueLTStd-Roman", size: size) }
    static func medium(_ size: CGFloat) -> Font { .custom("HelveticaNeueLTStd-Md", size: size) }
    static func bold(_ size: CGFloat) -> Font { .custom("HelveticaNeueLTStd-Bd", size: size) }
}

enum MunicipalFonts {
    static func register() {
        let names = ["helvetica_neue_roman", "helvetica_neue_medium", "helvetica_neue_bold"]
        for name in names {
            let url = Bundle.main.url(forResource: name, withExtension: "otf")
                ?? Bundle.main.url(forResource: name, withExtension: "otf", subdirectory: "Fonts")
            guard let url else { continue }
            CTFontManagerRegisterFontsForURL(url as CFURL, .process, nil)
        }
    }
}

struct MunicipalGlassModifier: ViewModifier {
    var cornerRadius: CGFloat

    @ViewBuilder
    func body(content: Content) -> some View {
        let shape = RoundedRectangle(cornerRadius: cornerRadius, style: .continuous)
        if UIAccessibility.isReduceTransparencyEnabled {
            content.background(MunicipalColors.surface, in: shape)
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
        content
            .background(.ultraThinMaterial, in: shape)
            .overlay(alignment: .top) {
                LinearGradient(colors: [Color.white.opacity(0.75), .clear], startPoint: .top, endPoint: .bottom)
                    .frame(height: 12)
                    .clipShape(shape)
                    .allowsHitTesting(false)
            }
            .shadow(color: Color(red: 0, green: 0.14, blue: 0.33).opacity(0.12), radius: 12, y: 6)
    }
}

extension View {
    func municipalGlass(cornerRadius: CGFloat = 28) -> some View {
        modifier(MunicipalGlassModifier(cornerRadius: cornerRadius))
    }
}

struct BrandLockup: View {
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Image("isologotipo_catamarca")
                .resizable()
                .scaledToFit()
                .frame(height: 58)
                .accessibilityLabel("Municipalidad de San Fernando del Valle de Catamarca")
            Text("Asistencia")
                .font(MunicipalType.bold(28))
                .foregroundStyle(MunicipalColors.blue)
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
                .font(MunicipalType.bold(18))
                .foregroundStyle(MunicipalColors.ink.opacity(enabled ? 1 : 0.38))
                .frame(maxWidth: .infinity, minHeight: 48)
                .background(MunicipalColors.action.opacity(enabled ? 1 : 0.38), in: Capsule())
        }
        .buttonStyle(MunicipalPressStyle())
        .disabled(!enabled)
    }
}

private struct MunicipalPressStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .opacity(configuration.isPressed && !UIAccessibility.isReduceMotionEnabled ? 0.72 : 1)
            .animation(UIAccessibility.isReduceMotionEnabled ? nil : .easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

struct CountdownRing: View {
    var progress: Double
    var secondsLabel: String
    var caption: String

    var body: some View {
        VStack(spacing: 4) {
            ZStack {
                Circle()
                    .trim(from: 0, to: 1)
                    .stroke(MunicipalColors.blue.opacity(0.15), style: StrokeStyle(lineWidth: 8, lineCap: .round))
                Circle()
                    .trim(from: 0, to: CGFloat(min(max(progress, 0), 1)))
                    .stroke(MunicipalColors.blue, style: StrokeStyle(lineWidth: 8, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                    .animation(UIAccessibility.isReduceMotionEnabled ? nil : .easeOut(duration: 0.2), value: progress)
                Text(secondsLabel)
                    .font(MunicipalType.bold(28))
                    .monospacedDigit()
                    .foregroundStyle(MunicipalColors.ink)
            }
            .frame(width: 112, height: 112)
            .padding(8)
            Text(caption)
                .font(MunicipalType.roman(13))
                .foregroundStyle(MunicipalColors.muted)
        }
    }
}

struct MunicipalSectionBar: View {
    let labels: [String]
    let selected: Int
    let onSelect: (Int) -> Void

    var body: some View {
        HStack(spacing: 0) {
            ForEach(labels.indices, id: \.self) { index in
                Button(labels[index]) { onSelect(index) }
                    .buttonStyle(.plain)
                    .font(index == selected ? MunicipalType.bold(15) : MunicipalType.medium(15))
                    .foregroundStyle(index == selected ? MunicipalColors.blue : MunicipalColors.muted)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .background {
                        if index == selected {
                            Capsule().fill(MunicipalColors.blue.opacity(0.12)).padding(4)
                        }
                    }
                    .animation(UIAccessibility.isReduceMotionEnabled ? nil : .spring(response: 0.35, dampingFraction: 0.86), value: selected)
            }
        }
        .padding(.horizontal, 8)
        .municipalGlass()
        .padding(.horizontal, 16)
    }
}
