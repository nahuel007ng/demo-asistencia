import SwiftUI

@main
struct MunicipalBleLabApp: App {
    @StateObject private var lab = LabController()
    @State private var laboratorioListo = false
    private let origenPruebas = Bundle.main.object(forInfoDictionaryKey: "AsistenciaOrigenPruebas") as? String

    init() {
        MunicipalAssets.registerFonts()
    }

    var body: some Scene {
        WindowGroup {
            Group {
                if let origenPruebas, !origenPruebas.isEmpty {
                    PantallaIntegracion(origen: origenPruebas)
                } else {
                    let ruta = rutaDeInicio(lecturaLista: laboratorioListo, destino: .laboratorio)
                    Group {
                        if ruta == .carga { PantallaCargaMunicipal() }
                        else { LabScreen(lab: lab).transicionDePantalla(ruta) }
                    }
                    .task {
                        guard !laboratorioListo else { return }
                        await esperarCuadroMunicipal()
                        if !Task.isCancelled { laboratorioListo = true }
                    }
                }
            }
            .background(MunicipalColors.background.ignoresSafeArea())
            .foregroundStyle(MunicipalColors.ink)
            .tint(MunicipalColors.sky)
            .preferredColorScheme(.dark)
        }
    }
}
