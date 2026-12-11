import SwiftUI
import UIKit

@MainActor
struct PantallaIntegracion: View {
    @StateObject private var modelo: ModeloIntegracion
    @Environment(\.scenePhase) private var fase
    @State private var legajo = ""
    @State private var codigo = ""
    @State private var confirmarReintento = false

    init(origen: String) {
        _modelo = StateObject(wrappedValue: ModeloIntegracion(origen: origen))
    }

    var body: some View {
        Group {
            if ruta == .carga {
                PantallaCargaMunicipal()
            } else if let fichadas = modelo.fichadas {
                TabView {
                    ProductionAttendanceScreen(service: fichadas, nombre: modelo.perfil?.nombre, avisoSesion: modelo.aviso)
                        .tabItem { Label("Marcar", systemImage: "qrcode.viewfinder") }
                    PantallaPerfil(nombre: modelo.perfil?.nombre, legajo: modelo.legajo, demostracion: false, foto: modelo.perfil?.foto,
                                   cargarMes: modelo.consultarAsistencia, cargarLicencias: { _ in try await modelo.consultarLicencias() })
                        .tabItem { Label("Perfil", systemImage: "person.crop.circle") }
                }
                    .id(ObjectIdentifier(fichadas))
                    .transicionDePantalla(ruta)
            } else {
                formulario.transicionDePantalla(ruta)
            }
        }
        .alert("Confirmá la revisión del alta", isPresented: $confirmarReintento) {
            Button("Cancelar", role: .cancel) {}
            Button("Continuar") { modelo.prepararReintento() }
        } message: {
            Text("Si el responsable confirmó que podés volver a enrolar el teléfono, tocá Continuar.")
        }
        .task {
            if !modelo.lecturaLista { await esperarCuadroMunicipal() }
            if !Task.isCancelled { await modelo.abrir() }
        }
        .task(id: fase == .active ? modelo.fichadas.map(ObjectIdentifier.init) : nil) {
            guard fase == .active, modelo.fichadas != nil else { return }
            await modelo.actualizarPerfil()
            while !Task.isCancelled {
                await modelo.actualizarAviso()
                do { try await Task.sleep(nanoseconds: 5_000_000_000) } catch { return }
            }
        }
    }

    private var ruta: RutaInicial {
        let destino: RutaInicial = modelo.fichadas != nil ? .fichada : .enrolamiento
        return rutaDeInicio(lecturaLista: modelo.lecturaLista, destino: destino)
    }

    private var formulario: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text("Enrolar teléfono").font(MunicipalType.bold(32, relativeTo: .largeTitle)).accessibilityAddTraits(.isHeader)
                if let aviso = modelo.aviso { AvisoDeInterfaz(texto: aviso) }
                if modelo.mostrarFormulario {
                    VStack(alignment: .leading, spacing: 12) {
                        campo("Legajo") {
                            TextField("Legajo", text: $legajo).keyboardType(.numberPad)
                        }
                        campo("Código de enrolamiento") {
                            SecureField("Código de enrolamiento", text: $codigo)
                                .textInputAutocapitalization(.never).autocorrectionDisabled()
                        }
                        MunicipalAction(title: modelo.ocupado ? "Enrolando…" : "Enrolar teléfono",
                            enabled: !modelo.ocupado && !legajo.trimmingCharacters(in: .whitespaces).isEmpty && !codigo.isEmpty) {
                            let codigoIngresado = codigo
                            codigo = ""
                            modelo.enrolar(legajo: legajo, codigo: codigoIngresado)
                        }
                    }
                    .padding(16)
                    .municipalGlass()
                } else if modelo.altaSinConfirmar {
                    MunicipalAction(title: "Preparar reintento", enabled: !modelo.ocupado) { confirmarReintento = true }
                }
            }
            .padding(20)
            .frame(maxWidth: 460, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .background { MunicipalBackdrop().ignoresSafeArea() }
    }

    private func campo<Control: View>(_ etiqueta: String, @ViewBuilder control: () -> Control) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(etiqueta).font(MunicipalType.medium(15)).accessibilityHidden(true)
            control().font(MunicipalType.roman(16)).textFieldStyle(.plain)
                .padding(12).frame(minHeight: 48)
                .overlay { RoundedRectangle(cornerRadius: 12).strokeBorder(MunicipalColors.muted) }
        }
    }
}

@MainActor
private final class ModeloIntegracion: ObservableObject {
    @Published private(set) var fichadas: ProductionCheckIns?
    @Published private(set) var perfil: PerfilSesion?
    @Published private(set) var aviso: String?
    @Published private(set) var ocupado = true
    @Published private(set) var mostrarFormulario = false
    @Published private(set) var altaSinConfirmar = false
    @Published private(set) var lecturaLista = false
    private var identidadActual: IdentidadInstalacion?
    var legajo: String? { identidadActual?.legajo }
    private let integracion: IntegracionIOS?

    init(origen: String) {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "0.1.0"
        integracion = URL(string: origen).flatMap { try? IntegracionIOS(origen: $0, version: version, modelo: UIDevice.current.model) }
    }

    func abrir() async {
        defer {
            ocupado = false
            lecturaLista = true
        }
        guard let integracion else {
            aviso = "Falta configurar una URL de pruebas válida."
            return
        }
        do {
            let estado = try await integracion.sesion.estado()
            altaSinConfirmar = estado.altaSinConfirmar
            if let identidad = estado.sesion?.identidad {
                if identidadActual != identidad {
                    perfil = nil
                    fichadas = try integracion.fichadas(identidad)
                    identidadActual = identidad
                }
                mostrarFormulario = false
                await actualizarAviso()
            } else if estado.altaSinConfirmar {
                limpiarPerfil()
                mostrarFormulario = false
                aviso = ErrorAsistencia("alta_sin_confirmacion").mensaje
            } else {
                limpiarPerfil()
                mostrarFormulario = true
            }
        } catch {
            aviso = "No se pudo abrir el registro de la instalación. Contactá al responsable."
        }
    }

    private func limpiarPerfil() {
        identidadActual = nil
        perfil = nil
        fichadas = nil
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
        let identidad = identidadActual
        let verificado = try? await integracion?.sesion.perfilDelAgente()
        if !Task.isCancelled && identidad == identidadActual { perfil = verificado }
    }

    func consultarAsistencia(_ mes: MesPerfil) async throws -> [AsistenciaDiaria] {
        guard let integracion, let identidadActual else { throw ErrorAsistencia("sesion_invalida") }
        return try await integracion.sesion.asistenciaDelAgente(identidadActual, mes: mes)
    }

    func consultarLicencias() async throws -> [SolicitudLicencia] {
        guard let integracion, let identidadActual else { throw ErrorAsistencia("sesion_invalida") }
        return try await integracion.sesion.licenciasDelAgente(identidadActual)
    }

    func prepararReintento() {
        guard let integracion, !ocupado else { return }
        ocupado = true
        Task {
            do {
                try await integracion.sesion.prepararReintentoAlta()
                aviso = nil
                await abrir()
            } catch {
                aviso = "No se pudo preparar el reintento. Contactá al responsable."
                ocupado = false
            }
        }
    }

    func actualizarAviso() async {
        guard let estado = try? await integracion?.sesion.estado() else { return }
        aviso = estado.requiereRecuperacion
            ? "La sesión requiere recuperación. Contactá al responsable. Las marcaciones pendientes siguen guardadas."
            : nil
    }
}
