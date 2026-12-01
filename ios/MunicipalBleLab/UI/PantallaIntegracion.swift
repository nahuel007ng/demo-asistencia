import SwiftUI
import UIKit

@MainActor
struct PantallaIntegracion: View {
    @StateObject private var modelo: ModeloIntegracion
    @Environment(\.scenePhase) private var fase
    @State private var legajo = ""
    @State private var codigo = ""

    init(origen: String) {
        _modelo = StateObject(wrappedValue: ModeloIntegracion(origen: origen))
    }

    var body: some View {
        Group {
            if let fichadas = modelo.fichadas {
                ProductionAttendanceScreen(service: fichadas, legajo: modelo.legajo, avisoSesion: modelo.aviso)
            } else {
                ScrollView {
                    VStack(alignment: .leading, spacing: 16) {
                        Text("Enrolar teléfono").font(MunicipalType.bold(28)).accessibilityAddTraits(.isHeader)
                        if let aviso = modelo.aviso { Text(aviso).foregroundStyle(.red) }
                        if modelo.mostrarFormulario {
                            TextField("Legajo", text: $legajo).keyboardType(.numberPad).textFieldStyle(.roundedBorder)
                            SecureField("Código de enrolamiento", text: $codigo)
                                .textInputAutocapitalization(.never).autocorrectionDisabled().textFieldStyle(.roundedBorder)
                            Button(modelo.ocupado ? "Enrolando…" : "Enrolar teléfono") {
                                let codigoIngresado = codigo
                                codigo = ""
                                modelo.enrolar(legajo: legajo, codigo: codigoIngresado)
                            }
                            .buttonStyle(.borderedProminent)
                            .disabled(modelo.ocupado || legajo.trimmingCharacters(in: .whitespaces).isEmpty || codigo.isEmpty)
                        } else if modelo.ocupado {
                            ProgressView("Abriendo la instalación…")
                        }
                    }
                    .padding(24)
                    .frame(maxWidth: 680, alignment: .leading)
                }
                .background { MunicipalBackdrop().ignoresSafeArea() }
                .tint(MunicipalColors.blue)
            }
        }
        .task { await modelo.abrir() }
        .task(id: fase == .active && modelo.fichadas != nil) {
            guard fase == .active, modelo.fichadas != nil else { return }
            await modelo.actualizarPerfil()
            while !Task.isCancelled {
                await modelo.actualizarAviso()
                do { try await Task.sleep(nanoseconds: 5_000_000_000) } catch { return }
            }
        }
    }
}

@MainActor
private final class ModeloIntegracion: ObservableObject {
    @Published private(set) var fichadas: ProductionCheckIns?
    @Published private(set) var legajo: String?
    @Published private(set) var aviso: String?
    @Published private(set) var ocupado = true
    @Published private(set) var mostrarFormulario = false
    private let integracion: IntegracionIOS?

    init(origen: String) {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.1.0"
        integracion = URL(string: origen).flatMap { try? IntegracionIOS(origen: $0, version: version, modelo: UIDevice.current.model) }
    }

    func abrir() async {
        defer { ocupado = false }
        guard let integracion else {
            aviso = "Falta configurar una URL de pruebas válida."
            return
        }
        do {
            let estado = try await integracion.sesion.estado()
            if let identidad = estado.sesion?.identidad {
                if fichadas == nil { fichadas = try integracion.fichadas(identidad) }
                legajo = identidad.legajo
                mostrarFormulario = false
                await actualizarAviso()
            } else if estado.altaSinConfirmar {
                mostrarFormulario = false
                aviso = ErrorAsistencia("alta_sin_confirmacion").mensaje
            } else {
                mostrarFormulario = true
            }
        } catch {
            aviso = "No se pudo abrir el registro de la instalación. Contactá al responsable."
        }
    }

    func enrolar(legajo: String, codigo: String) {
        guard let integracion, !ocupado else { return }
        ocupado = true
        aviso = nil
        Task {
            do {
                _ = try await integracion.sesion.enrolar(legajo: legajo, codigo: codigo)
            } catch {
                aviso = (error as? ErrorAsistencia ?? ErrorAsistencia("servicio_no_disponible")).mensaje
            }
            await abrir()
        }
    }

    func actualizarPerfil() async {
        if let verificado = try? await integracion?.sesion.perfil() { legajo = verificado }
    }

    func actualizarAviso() async {
        guard let estado = try? await integracion?.sesion.estado() else { return }
        aviso = estado.requiereRecuperacion
            ? "La sesión requiere recuperación. Contactá al responsable. Las fichadas pendientes siguen guardadas."
            : nil
    }
}
