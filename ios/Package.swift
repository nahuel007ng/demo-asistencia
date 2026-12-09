// swift-tools-version: 6.0

import PackageDescription
import Foundation

let package: Package
if ProcessInfo.processInfo.environment["ASISTENCIA_PRUEBAS_LOGICA"] == "1" {
    package = Package(
    name: "MunicipalBleLab",
    products: [.library(name: "MunicipalBleLab", targets: ["MunicipalBleLab"])],
    targets: [
        .target(name: "MunicipalBleLab", path: "MunicipalBleLab", sources: ["Core/SesionAsignada.swift", "Core/HistorialMarcaciones.swift", "Core/PerfilAgente.swift", "UI/IdentidadVisual.swift"],
                swiftSettings: [.swiftLanguageMode(.v5)]),
        .testTarget(name: "PruebasIntegracion", dependencies: ["MunicipalBleLab"], path: "PruebasIntegracion",
                    swiftSettings: [.swiftLanguageMode(.v5)])
    ]
    )
} else {
    package = Package(
    name: "MunicipalBleLab",
    platforms: [
        .iOS(.v15),
    ],
    products: [
        .library(
            name: "MunicipalBleLab",
            targets: ["MunicipalBleLab"]
        ),
    ],
    targets: [
        .target(
            name: "MunicipalBleLab",
            path: "MunicipalBleLab",
            exclude: ["Info.plist", "PrivacyInfo.xcprivacy", "IdentidadMunicipal.xcassets"],
            resources: [
                .process("Fonts"),
            ],
            swiftSettings: [
                .swiftLanguageMode(.v5),
            ]
        ),
        .testTarget(name: "PruebasIntegracion", dependencies: ["MunicipalBleLab"], path: "PruebasIntegracion",
                    swiftSettings: [.swiftLanguageMode(.v5)]),
    ]
    )
}
