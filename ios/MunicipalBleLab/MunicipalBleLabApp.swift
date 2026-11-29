import SwiftUI

@main
struct MunicipalBleLabApp: App {
    @StateObject private var lab = LabController()

    init() {
        MunicipalAssets.registerFonts()
    }

    var body: some Scene {
        WindowGroup {
            LabScreen(lab: lab)
                .preferredColorScheme(.light)
        }
    }
}
