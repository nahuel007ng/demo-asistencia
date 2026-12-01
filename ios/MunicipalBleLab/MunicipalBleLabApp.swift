import SwiftUI

@main
struct MunicipalBleLabApp: App {
    @StateObject private var lab = LabController()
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
                    LabScreen(lab: lab)
                }
            }.preferredColorScheme(.light)
        }
    }
}
