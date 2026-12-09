# Municipal BLE Lab

Laboratorio nativo del sistema de asistencia del municipio de Catamarca. Mide, en dispositivos físicos, si un identificador BLE que cambia cada 15 segundos se puede emitir desde Android y recibir en Android e iOS durante una fichada corta, con la pantalla encendida.

El diseño del sistema está en [`assets/Especificacion_Sistema_Asistencia_Municipal.md`](assets/Especificacion_Sistema_Asistencia_Municipal.md). Las mediciones del 25 de octubre de 2026 están en [`results/INFORME.md`](results/INFORME.md). El estado del proyecto y los pasos siguientes están en [`results/ESTADO.md`](results/ESTADO.md).

El arranque predeterminado abre el laboratorio. La demo medida clasifica el BLE con el índice de la ventana UTC y el modo Kiosco simula la fichada con un secreto mock. Los componentes del contrato productivo se conectan mediante la integración municipal. El estado de ambos flujos está en [`results/ESTADO.md`](results/ESTADO.md).

## Integrar la fichada productiva

La variante **Asistencia · Pruebas** usa la API del ambiente de pruebas. El [contrato de fichadas](protocol/CONTRATO_FICHADAS.md) describe el intercambio con la API. Configurá el origen HTTPS con el valor de la guía del responsable de backend. Usá el origen sin el sufijo `/v1`.

1. En la tablet Android, instalá la variante de integración. Elegí **Kiosco** al abrirla. Ingresá el identificador del kiosco, el identificador de la clave, la ventana inicial y el secreto hexadecimal de la entrega privada. Guardá la clave y tocá **Iniciar kiosco**. Cuando el reloj esté sincronizado y la baliza esté activa, aparece el QR.
2. En el teléfono Android, instalá el mismo APK y elegí **Agente**. En iOS, abrí la variante de integración. Ingresá el legajo y su código. Después del alta, tocá **Entrada** o **Salida** y apuntá al QR del kiosco. Si probás ambos movimientos con el mismo agente, esperá a que cambie la ventana del QR.
3. Si la app muestra **Pendiente de sincronización**, recuperá la conexión y volvé a la pantalla de fichada. Si el alta queda sin confirmar, pedile al responsable que revise el intento con el legajo y la hora. Si confirma que podés volver a enrolar el teléfono, tocá **Preparar reintento**. Si la sesión requiere recuperación, pedile al responsable que revise la instalación. Conservá los datos de la app si hay fichadas pendientes.

Para rotar la clave del kiosco, detené la emisión y tocá **Cargar otra clave**. Ingresá la próxima clave antes del cambio de ventana. La app elige la clave según la ventana de cada huella. Tras iniciar, el kiosco comprueba la hora cada minuto. La última muestra válida sirve durante cinco minutos.

El laboratorio abre en Kiosco, Marcar y Laboratorio en Android. En iOS abre en Marcar y Laboratorio. La pestaña **Laboratorio** conserva la medición y la exportación.

Si querés recorrer el nuevo perfil con datos ficticios, abrí **Laboratorio** y tocá **Ver perfil de demostración**. En **Asistencia · Pruebas**, abrí **Perfil** después del alta para consultar los datos de tu cuenta cuando la API municipal publique las rutas. [Contrato del perfil](protocol/CONTRATO_PERFIL.md)

Los bytes del laboratorio están en [`protocol/SPEC.md`](protocol/SPEC.md). El procedimiento de campo está en [`results/PLAN_DE_PRUEBAS.md`](results/PLAN_DE_PRUEBAS.md).

## Apariencia y accesibilidad

La app usa el tema oscuro institucional. El inicio del agente muestra una bienvenida, las acciones de entrada y salida y la tarjeta **Marcaciones recientes**. La tarjeta muestra la hora local de captura y el estado de cada marcación de los últimos siete días. Si un registro anterior carece de una hora de captura recuperable, la app lo conserva fuera de la tarjeta.

Las transiciones respetan la preferencia de reducción de movimiento del sistema. El kiosco actualiza el QR sin transición. El arranque nativo muestra un fondo oscuro. La pantalla de carga de la app muestra el isologotipo centrado con su proporción original.

El escáner abre a pantalla completa. Durante la lectura, el marco naranja pulsa. Si el sistema pide reducir el movimiento, el marco se mantiene fijo. Cuando la app lee el par QR y Bluetooth, el marco pasa a verde. Si vence el plazo o un error interrumpe la lectura, pasa a rojo. El estado que devuelve la API se muestra en el inicio.

## Alcance del laboratorio

- Android emite y recibe. iOS solo recibe.
- Dos protocolos independientes, medidos para elegir uno: iBeacon y un anuncio BLE legacy con *service data*. La demo se quedó con el anuncio propio.
- Identificador de 32 bits derivado de la ventana UTC. También se puede fijar para la prueba estática.
- Dos métodos de emisión en Android: reiniciar el anuncio, o actualizar el payload con `AdvertisingSet` sin reiniciar el conjunto. La demo se quedó con reiniciar.
- Métricas con el reloj monotónico del equipo que mide. La resta de relojes de pared entre dos teléfonos no es una latencia.
- CSV y JSON de aciertos y de fallos. Un arranque rechazado queda en su propia sesión.

## Estructura

```text
AGENTS.md    Instrucciones para quien modifica este repositorio
android/     Kotlin. :core sin Android, :app con emisor, receptor y pantalla
ios/         Swift y SwiftUI. Solo receptor. Proyecto Xcode y paquete xtool
protocol/    Especificación y vectores compartidos
results/     Informe, estado del proyecto, plan de pruebas y plantillas
assets/      Especificación del sistema y sesiones exportadas de la demo
```

El laboratorio usa el identificador `dev.municipal.blelab`. La integración usa `dev.municipal.blelab.pruebas`. Ambas variantes usan la versión `0.1.0`.

`results/exports/` no se versiona. Las sesiones de esta demo están en `assets/` y en `assets/analizados/`.

## Tecnologías

El flujo de ramas, PR, CI y merge manual está en [CONTRIBUTING.md](CONTRIBUTING.md).

| Pieza | Versión en este repositorio |
| --- | --- |
| Kotlin | 2.1.20 |
| Android Gradle Plugin | 8.13.0 |
| Gradle | 8.13, con wrapper |
| compileSdk / targetSdk | 36 |
| minSdk | 24 (Android 7.0) |
| Jetpack Compose | BOM 2025.01.00 |
| JDK usado para compilar aquí | 21, el JBR de Android Studio |
| iOS deployment target | 15.0 |
| Swift | 5 |
| Xcode de referencia | 15 o superior para el `.xcodeproj`, sin `CLMonitor`. La instalación en el iPhone 11 usó el SDK de Xcode 27.1 con xtool |

No hay Flutter, React Native ni bibliotecas BLE de terceros.

## Compilar Android

Hace falta Android Studio reciente, el SDK 36 y un JDK 17 o 21. En esta máquina el `java` del PATH es JDK 25 y no debe correr Gradle. El JBR de Android Studio sí compiló.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
Set-Location android
.\gradlew.bat :core:test :app:assembleLaboratorioDebug
```

Para compilar la variante de integración, usá el origen de la guía en `$origen` y ejecutá el siguiente comando.

```powershell
.\gradlew.bat :core:test :app:testIntegracionDebugUnitTest :app:assembleIntegracionDebug "-PorigenAsistenciaPruebas=$origen"
```

Los APK quedan en `android/app/build/outputs/apk/laboratorio/debug/` y `android/app/build/outputs/apk/integracion/debug/`. Instalá el APK con Android Studio o `adb install -r`. Para la prueba de fichada, usá equipos con radio BLE y una tablet que pueda anunciar datos de servicio.

Si el emulador Android está iniciado y el Bluetooth está encendido, ejecutá la prueba del inicio y del escáner con ADB. Desde `android/`, usá el JDK 21 para compilar la app y la prueba.

```powershell
.\gradlew.bat :app:assembleLaboratorioDebug :app:assembleLaboratorioDebugAndroidTest
adb install -r app/build/outputs/apk/laboratorio/debug/app-laboratorio-debug.apk
adb install -r app/build/outputs/apk/androidTest/laboratorio/debug/app-laboratorio-debug-androidTest.apk
adb shell am instrument -w -r dev.municipal.blelab.test/dev.municipal.blelab.VerificacionMarcaciones
```

Para la variante de integración, usá `IntegracionDebug` en las tareas, `integracion` en las rutas de los APK y `dev.municipal.blelab.pruebas.test` como paquete de la prueba. La prueba usa registros locales de prueba y un par QR y BLE controlado. También comprueba el vencimiento con la cámara del emulador abierta.

## Compilar iOS

El camino para abrir la app en un Mac es `ios/MunicipalBleLab.xcodeproj`, scheme `MunicipalBleLab`, un iPhone o iPad con iOS 15 o superior, y un Development Team en Signing. El identificador ya es `dev.municipal.blelab`. xtool no compila un `.xcodeproj`.

Los tests leen `protocol/fixtures` desde el árbol del repositorio, no desde una copia. En el scheme de test:

```text
xcodebuild test -project ios/MunicipalBleLab.xcodeproj -scheme MunicipalBleLab -destination 'platform=iOS Simulator,name=iPhone 15'
```

En esta PC no hay Mac. La instalación en el iPhone 11 se hizo con el paquete SwiftPM (`ios/Package.swift`, `ios/xtool.yml`) y [xtool](https://github.com/xtool-org/xtool) 1.23.0 dentro de Ubuntu 24.04 en WSL2, con el SDK extraído de Xcode 27.1. La firma usó una clave de API de App Store Connect. El `.ipa` se instaló por USB. El bundle que queda en el teléfono lleva un prefijo que xtool agrega al identificador original. El nombre visible es BLE Lab.

Para compilar la variante de integración con xtool, ejecutá estos comandos desde `ios/` en WSL. Usá el origen de la guía en `$origen`.

```bash
ASISTENCIA_PRUEBAS_LOGICA=1 swift test --manifest-cache none --scratch-path .build/pruebas-integracion
python3 compilar_pruebas.py "$origen" ../artefactos/asistencia-integracion-ios.ipa
```

Si el equipo de firma está configurado para ese identificador, agregá `--firmar` al segundo comando para instalar el IPA. En Xcode, pasá `ASISTENCIA_ORIGEN_PRUEBAS` y configurá `PRODUCT_BUNDLE_IDENTIFIER=dev.municipal.blelab.pruebas` en la compilación de pruebas.

## Permisos

Android no usa `neverForLocation`. El escaneo puede servir para acreditar presencia y no se filtran balizas de la API.

- Hasta API 30, el receptor pide ubicación precisa en ejecución. Bluetooth y Bluetooth Admin son de instalación, limitados a ese API. Si el servicio de ubicación del sistema está apagado, el escaneo no arranca.
- Desde API 31, el receptor pide dispositivos cercanos (`BLUETOOTH_SCAN` y `BLUETOOTH_CONNECT`) y ubicación precisa junto con aproximada, como exige Android para solicitar precisión. Para escanear sigue requiriendo la precisa. El emisor pide `BLUETOOTH_ADVERTISE` y `BLUETOOTH_CONNECT`, sin ubicación.
- Desde API 33 se pide el permiso de notificaciones para el servicio en primer plano.
- La emisión y la recepción largas corren en un servicio `connectedDevice` con la pantalla encendida. Si el sistema lo corta, el evento queda registrado: es un dato del experimento, no un fallo a esconder.

iOS pide ubicación When In Use solo para iBeacon, mediante Core Location y `startRangingBeacons(satisfying:)`. El BLE propio usa Core Bluetooth. No hay modos de segundo plano. La pantalla permanece despierta mientras la recepción está activa. Si el permiso queda denegado, el botón abre los ajustes de la app.

## Emisor Android

La pestaña Emisor elige protocolo, método, período (10, 15 o 30 segundos), intervalo (100, 250 o 1000 ms) y si el anuncio es conectable. Apagado, el anuncio es legacy no conectable. Encendido, también es escaneable, que es lo que la API exige para un anuncio conectable legacy.

El identificador de cada ventana es `floor(unixUtc / período) mod 2^32`. Major son los 16 bits altos y minor los bajos. Con identificador fijo no hay rotación: el mismo payload queda al aire, para la prueba estática. Sin ese interruptor, el código cambia en el borde UTC y los anuncios se repiten durante la ventana.

- `Reiniciar` llama a `BluetoothLeAdvertiser.startAdvertising()`. En cada rotación detiene y vuelve a emitir, con una pausa corta.
- `Actualizar` usa `startAdvertisingSet()` y `setAdvertisingData()`. Solo se ofrece si la API es 26 o superior y existe anunciante. El intervalo mínimo público de `AdvertisingSet` es 100 ms.

Si el chip informa que no admite advertising múltiple, la opción igual se puede probar. `FEATURE_UNSUPPORTED` queda en el registro. Bluetooth apagado durante una sesión abierta se anota, se corta la radio y se reanuda al volver, con un evento `recovery`. Una revocación de permiso no se reanuda sola.

## Receptores

Los dos receptores eligen iBeacon o BLE propio, el período esperado, una gracia de borde de 0, 1 o 2 segundos y, si hace falta, el código esperado. Vacío, la captura acepta la ventana actual o un `previous` dentro de la gracia.

La captura espera como máximo 5 segundos y, si el código vigente llega antes, termina en ese momento. Después hay 2 segundos de pausa. El valor por defecto es 20 repeticiones, editable de 1 a 500. Esos 20 son intentos de laboratorio, no anuncios dentro de la ventana de 15 segundos: el anuncio sale cada 100 ms y una fichada necesita una sola lectura vigente. Cada intento escribe `capture_attempt` con éxito o con `no_signal` / `not_current`. No hay reintentos silenciosos.

Android escucha con `BluetoothLeScanner` en modo de baja latencia, solo anuncios legacy, y reporta duplicados. iBeacon se filtra por company id `0x004C`, tipo `02 15` y el UUID del laboratorio; major y minor quedan fuera de la máscara. El BLE propio se filtra por service data del UUID propio.

iOS no ve el fabricante de un iBeacon por Core Bluetooth. El ranging es el de Core Location y suele rondar un aviso por segundo. Puede repetir el major y minor anterior: cada entrega se guarda y se clasifica. El BLE propio escanea sin filtro de servicio, porque el anuncio no incluye la lista de 128 bits (no entra en 31 bytes junto con el service data), y se queda con los paquetes cuyo `CBAdvertisementDataServiceDataKey` trae el UUID del laboratorio. El interruptor de duplicados pide `AllowDuplicates`. iOS puede ignorarlo si baja el brillo o si la app deja de estar activa. Al pasar a segundo plano se escribe `APP_INACTIVE`; al volver, `recovery`.

El agrupado de la lista es solo visual. El archivo guarda cada anuncio.

## Métricas y exportación

En la pantalla, el resumen muestra intentos, porcentaje, media, P50, P95 y P99 de las capturas exitosas, el tiempo hasta un código mayor que el anterior, ventanas omitidas estimadas con el reloj local, clases `current` / `previous` / `next` / `other`, errores y recuperaciones. El porcentaje es de intentos de esa serie. P95 y P99 son latencias de los intentos que salieron bien. Ninguno de los dos es la proporción de fichadas del municipio. Si el porcentaje de la muestra llega a 99, el texto lo dice. Una muestra chica no decide el sistema. La lectura operativa está en [`results/ESTADO.md`](results/ESTADO.md).

Los percentiles son nearest-rank: posición `ceil(p/100*N)` desde 1. Los timeouts no entran en el percentil. Las ventanas omitidas se estiman entre la primera y la última observación; si el tramo supera 20 000 ventanas, el resumen dice que no está estimado.

Android guarda la sesión en `Documents/sessions` de la app (`getExternalFilesDir`). iOS la guarda en Documents del sandbox. Cada carpeta tiene `events.csv`, `events.jsonl`, `summary.json` y, al exportar, `session.json`. El esquema es `blelab.session` versión 1. La plantilla vacía está en [`results/templates/session.json`](results/templates/session.json). La hoja para comparar equipos es [`results/templates/comparacion.csv`](results/templates/comparacion.csv).

Para la latencia de una captura hay que usar `capture_latency_ms` o la resta de `monotonic_ms` del mismo archivo. `wall_time_utc` sirve para ver en qué ventana cayó el código, no para restar el emisor contra el receptor.

## Configuración que hereda el prototipo

Medida el 25 de octubre de 2026. Los números están en el [informe](results/INFORME.md).

| Parámetro | Valor |
| --- | --- |
| Protocolo | BLE propio |
| Método de emisión | Reiniciar el anuncio en cada ventana |
| Período | 15 s |
| Intervalo | 100 ms |
| Conectable | No |
| Identificador fijo | No |
| Gracia | 0. En el laboratorio solo vale el código de la ventana actual |
| Potencia | Alta en el emisor |
| Pantalla | Encendida en el kiosco y en el agente |

La visita de referencia, con el kiosco ya anunciando, es de unos 15 segundos en Android y unos 30 segundos en iOS.

## Estado al 25 de octubre de 2026

| Pieza | Implementado | Compilado | En hardware |
| --- | --- | --- | --- |
| Codec, ventanas, percentiles y exportación | sí, Kotlin y Swift | Kotlin sí, `:core:test` | la lógica, contra `protocol/fixtures`; la radio, en la demo |
| Emisor Android, reinicio y `AdvertisingSet` | sí | sí, `:app:assembleDebug` | sí. El prototipo usa reinicio. `AdvertisingSet` exige API 26 y quedó medido |
| Escáner Android de los dos protocolos | sí | sí, el mismo APK | sí. iBeacon dio cero observaciones en el par Android de la demo |
| Pantalla Android y servicio en primer plano | sí | sí, el mismo APK | sí, con la pantalla encendida. El servicio es `connectedDevice` |
| Receptor iOS, ranging y Core Bluetooth | sí | sí, con xtool 1.23.0, instalado en el iPhone 11 | sí para el BLE propio, en primer plano. El `.xcodeproj` no se abrió en un Mac |
| Tests XCTest del receptor iOS | sí, los mismos vectores | no en un Mac | el algoritmo de Swift está escrito contra los mismos vectores; XCTest no se ejecutó |

`:core:test` y `:app:assembleDebug` terminaron en `BUILD SUCCESSFUL` con el JDK 21 de Android Studio, en Windows. El APK de depuración se instaló por `adb` en el Redmi Note 14 y en el Redmi Pad Pro.

## Límites que siguen vigentes

- El modo medido sigue anunciando el índice de la ventana UTC. El modo Kiosco, solo Android, deriva el QR y el BLE del secreto mock. La app del producto no guarda el secreto: lo valida la API, y esa validación queda fuera de este repositorio.
- Al cruzar la ventana, el iPhone vio el código anterior unos 0,2 s. Core Bluetooth no entrega el fabricante de un iBeacon. El prototipo usa el anuncio propio.
- `AllowDuplicates` se degrada con la pantalla atenuada o la app en segundo plano. No hay `UIBackgroundModes`. La demo se hizo con la pantalla encendida y la app visible.
- El mínimo público de `AdvertisingSetParameters.setInterval` es 160 unidades de 0,625 ms, o sea 100 ms.
- Reiniciar el advertising puede cambiar la dirección privada resoluble. Se eligió ese método porque actualizar el payload dejó el código viejo en el aire después de apagar el Bluetooth del emisor.
- Android puede omitir los flags en un anuncio no conectable. El interruptor conectable sigue en el laboratorio para comparar ese caso. El prototipo anuncia no conectable.
- Un equipo con Android 7 puede no tener modo periférico. La app lo muestra y no emite. Los equipos medidos son Android 16.
- Algunos fabricantes filtran duplicados en el escáner aunque se pidan todos los anuncios.
- Los relojes de dos equipos no están sincronizados. Restar `wall_time_utc` entre emisor y receptor no es una latencia.
- El emisor iOS no existe. El kiosco es Android.
- No se usa extended advertising, para no dejar afuera radios viejos.
- La muestra es un Pad Pro, un Note 14 y un iPhone 11, a unos 3–3,5 m. En iOS la serie de cerca fue 18 de 20 intentos, por un salto de ventana del emisor. Eso no es la proporción de teléfonos que no pueden fichar.

## Próximos pasos

La radio BLE ya está elegida. La simulación QR + BLE está en la app y no llama a la red. La codificación está en [`protocol/SPEC.md`](protocol/SPEC.md), sección C. El detalle operativo está en [`results/ESTADO.md`](results/ESTADO.md).

En Android, el protocolo Kiosco muestra el QR y anuncia el BLE propio con Reiniciar. La pantalla dedica el espacio principal al QR y mantiene visibles el estado de la baliza, la cuenta regresiva y el botón del kiosco.

En el receptor de Android y de iOS, Marcar abre la cámara y el BLE a la vez. El panel muestra **Marcación de prueba correcta** si el teléfono acepta el par. Si falta un par válido o un permiso, muestra **No se pudo marcar** y el motivo. Los datos del ensayo se pueden exportar desde Laboratorio.

Falta la pasada en el Pad Pro, el Note 14 y el iPhone 11, con los relojes a menos de unos 15 segundos.

## Fuera de alcance de este repositorio

Usuarios, base municipal, API, validación en un servidor, enrolamiento, cola offline, fichada asistida, segundo plano real, extended advertising, emisor iOS y publicación en tiendas.

El QR entra solo como simulación de laboratorio. Las decisiones de backend siguen abiertas en la especificación y no las cierra esta app.
