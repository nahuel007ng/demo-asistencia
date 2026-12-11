# Demo de asistencia municipal — Informe de conclusiones

**Versión:** 1.0 — conclusiones de la demo al 27 de octubre de 2026
**Tipo:** informe de decisiones y resultados del laboratorio
**Propósito:** dejar en un solo texto qué se propuso antes del prototipo, qué midió la radio, qué se sumó en la simulación QR + BLE y qué quedó afuera.
**Estado:** la radio está medida en tres equipos. La lectura del QR es preliminar: se vio en el kiosco Android y en los receptores Android e iOS. Este texto no certifica el producto, no cierra el contrato con la API y no reemplaza las fuentes de abajo.

| Qué | Dónde vive el detalle |
| --- | --- |
| Diseño del sistema, antes y después de esta demo | [`assets/Especificacion_Sistema_Asistencia_Municipal.md`](../assets/Especificacion_Sistema_Asistencia_Municipal.md) |
| Cifras de la radio del 25 de octubre de 2026 | [`results/INFORME.md`](INFORME.md) y las sesiones en `assets/analizados/` |
| Etapa y cómo leer el 99 % | [`results/ESTADO.md`](ESTADO.md) |
| Bytes del ensayo QR + BLE | [`protocol/SPEC.md`](../protocol/SPEC.md), sección C, y [`protocol/fixtures/simulation.json`](../protocol/fixtures/simulation.json) |

Las cifras de la radio se citan tal como quedaron en el informe del 25 de octubre. Este archivo no las corrige.

## Convenciones

- **[CERRADO EN LA DEMO]**: decisión tomada con el código y, cuando corresponde, con hardware.
- **[VISTO, SIN SERIE]**: se probó en un teléfono y funcionó. No hay exportación ni una serie de 20 intentos.
- **[DESCARTADO]**: se consideró y no queda para el prototipo. La razón está en la misma fila.
- **[FUERA DE ESTA DEMO]**: sigue en el diseño del producto. Esta app no lo implementa porque no hace falta para probar la radio y el QR.
- **[ABIERTO]**: todavía no hay decisión de producto ni medición suficiente.

## Resumen

| Asunto | Estado | Conclusión de esta demo |
| --- | --- | --- |
| Formato de radio | [CERRADO EN LA DEMO] | BLE propio: service data de 9 bytes, leído por la pila BLE en Android y en iOS. |
| Método de emisión | [CERRADO EN LA DEMO] | Reiniciar el anuncio en cada ventana de 15 segundos. |
| Período | [CERRADO EN LA DEMO] | 15 segundos. En esta muestra no hizo falta pasarlo a 30. |
| Un anuncio para las dos plataformas | [CERRADO EN LA DEMO] | El mismo BLE propio lo recibió el Note 14 y el iPhone 11. |
| Kiosco | [CERRADO EN LA DEMO] | Solo Android. iOS solo recibe. |
| GPS | [CERRADO EN LA DEMO] | No entra en la fichada. |
| QR en el kiosco Android | [VISTO, SIN SERIE] | El kiosco muestra el QR de la ventana. Se probó en el equipo. |
| Lectura del QR | [VISTO, SIN SERIE] | El receptor Android y el receptor iOS lo escanearon. |
| Par QR + BLE y mock en el teléfono | [CERRADO EN LA DEMO] como código | Implementado y cubierto por el vector compartido en Kotlin. Falta la serie en hardware. |
| API, firma, cola de 72 horas, entrada y salida | [FUERA DE ESTA DEMO] | Siguen en el diseño. Esta app no los prueba. |

## 1. De dónde salió la idea

El municipio de Catamarca necesita reemplazar las planillas de papel por un registro de entrada y salida. La escala de planificación es del orden de 5.000 empleados y 50 o más edificios, más cuadrillas. El agente ficha cuando llega y cuando se retira. La captura no impone turnos ni rechaza por llegar tarde.

Antes de escribir esta app, el diseño ya había fijado el mecanismo de sede:

- Cada agente ficha desde su celular, Android o iOS.
- El kiosco, fijo o de cuadrilla, es Android. Si el encargado no tiene un equipo compatible, la municipalidad puede prestar uno. No hay kiosco iOS.
- La evidencia de sede son dos valores distintos, generados por el mismo kiosco cada 15 segundos: un QR en pantalla y una baliza BLE que se anuncia durante toda la ventana.
- El teléfono no se empareja con el kiosco. Lee el QR con la cámara y escucha el anuncio.
- El secreto vive en el kiosco y en la API. La app del agente no lo conoce y no calcula los códigos.
- El kiosco no necesita Internet para emitir. Sí necesita una hora confiable.
- No se usa GPS en la fichada normal, en la contingencia ni en las cuadrillas.
- Sin red, la app de producto guardaría la fichada y la presentaría después, con un límite inicial de 72 horas. Eso no significa aceptación automática.
- Si el par no cierra, se reintenta. Si falla otra vez, se sugiere la fichada asistida y el reintento sigue disponible.

Ese diseño está en la especificación. Los PDF de origen son el flujo de negocio entre API y mobile, y el modelo de kiosco del 23 de octubre de 2026. Las conversaciones posteriores sacaron el GPS, fijaron los 15 segundos, dejaron el kiosco solo en Android y pidieron un laboratorio nativo antes de afirmar que la rotación BLE es compatible.

La razón de usar QR y BLE juntos, y no uno solo, ya estaba escrita:

- Con solo QR, una foto del código vigente se puede compartir mientras sigue válido.
- Con QR y un BLE fijo, la baliza se copia una vez y se reemite sin vencimiento.
- Con QR y un BLE que rota, una foto vieja no alcanza: hace falta también el valor que el kiosco está anunciando en ese momento, por otro canal.

El límite aceptado desde el diseño: el BLE rotativo no prueba la distancia. Una retransmisión en el momento, o un teléfono que invente los datos, sigue siendo un riesgo residual. No se cubre con GPS.

## 2. Qué es esta demo

Este repositorio es el laboratorio que la especificación pide antes de hablar de compatibilidad. No es la app municipal ni la API. Identificador `dev.municipal.blelab`, versión `0.1.0`. Android emite y recibe. iOS solo recibe. No hay Flutter, React Native ni bibliotecas BLE de terceros. La pantalla está en español y el código, en inglés.

Hubo dos cortes.

**Corte de radio, 25 de octubre de 2026.** El identificador era el índice de la ventana UTC, el mismo cálculo en los dos teléfonos, sin secreto y sin QR. Sirvió para ver si el anuncio llega, cuánto tarda y si el código viejo se queda en el aire. Esas sesiones están en `assets/analizados/`.

**Corte de simulación, esta sesión.** El kiosco Android genera el QR y el BLE con un secreto mock de laboratorio. El receptor, Android o iOS, abre la cámara y el BLE a la vez. Un mock en el mismo proceso comprueba el par. No hay red. El modo que anuncia el índice de ventana sigue en la app, para poder repetir las pruebas del 25 de octubre. El modo kiosco no lo reemplaza.

El secreto compartido entre kiosco y receptor existe solo en este ensayo, porque no hay servidor. En el producto la app del agente no tiene el secreto y quien valida es la API.

## 3. Decisiones que la demo cierra

### 3.1 BLE propio, leído directo por la pila BLE

El prototipo se queda con un anuncio legacy de service data, de 9 bytes:

```text
versión 0x01 | flags | identificador uint32 | período uint16 | potencia medida
service UUID  C4A15E20-6B17-4D3E-9F80-11A2B3C4D5E6
```

Android lo lee con `BluetoothLeScanner`. iOS lo lee con Core Bluetooth, en primer plano, y filtra el service UUID en la app. No se agrega la lista de servicios de 128 bits: no entra en los 31 bytes del anuncio legacy.

Se eligió este formato porque los dos agentes pueden ver los mismos bytes con la API de BLE. iBeacon no dio ese resultado en el par Android: el emisor registró sus callbacks y el receptor quedó en cero observaciones. En iOS, además, Core Bluetooth no entrega el payload iBeacon a la app; ese formato obligaría a Core Location y a otro criterio de lectura. Con el anuncio propio hay una sola regla para Android y para iOS.

### 3.2 Reiniciar el anuncio en cada ventana

En cada borde de ventana el kiosco corta el anuncio y lo vuelve a iniciar, con el código nuevo. El intervalo es 100 ms, el anuncio no es conectable, no hay identificador fijo y la potencia de transmisión es alta. Las dos pantallas quedan encendidas: el kiosco porque muestra el QR, el agente porque tiene la app abierta. En iOS no hay modo de segundo plano.

Actualizar el payload de un `AdvertisingSet` sin reiniciar el conjunto también se implementó y se midió. Quedó fuera del prototipo. En régimen no dejó código viejo, pero después de apagar el Bluetooth de la tablet el código anterior siguió en el aire junto con el nuevo. Reiniciar volvió sin ese código viejo.

### 3.3 Período de 15 segundos

El período del prototipo es 15 segundos. En el instante exacto del límite, el identificador ya es el de la ventana nueva. En esta muestra la visita corta se sostuvo con 15 segundos. No hizo falta alargarla a 30 para estos tres equipos.

Durante esos 15 segundos el kiosco repite el mismo anuncio unas 150 veces. Una fichada necesita una lectura vigente del QR y una del BLE. No necesita los 150 anuncios.

### 3.4 Cómo se leyó la serie de 20 intentos

La serie del 25 de octubre no es el porcentaje de teléfonos ni de fichadas. Cada intento espera como máximo 5 segundos el código vigente y después hay 2 segundos de pausa. Si el código llega antes, el intento termina ahí. 18 de 20 es el 90 % de esa serie de intentos. P95 y P99 de la pantalla son latencias de los intentos que salieron bien.

El 99 % de la especificación (§11.3) era la hipótesis de que el 99 % de esos intentos de hasta 5 segundos saliera bien. El 99 % que importa para la asistencia es otro: de las personas frente al kiosco, cuántas obtienen el QR y el BLE vigentes y pueden marcar. Tres equipos y series de 20 no miden todavía ese 99 % de visitas. Sí alcanzan para no leer 18 de 20 como una radio que apenas funciona.

En la fichada de la simulación esa serie no se usa. La espera de 15 segundos empieza cuando la persona toca Fichar, con la cámara y el BLE a la vez, y corta al primer par válido.

### 3.5 QR y BLE distintos, derivados del secreto mock

En el modo kiosco el `uint32` del anuncio deja de ser el índice de ventana. Pasa a ser el valor derivado del secreto. El QR lleva otro valor, de la misma ventana. La codificación es la del ensayo. No aprueba el contrato con el servidor.

```text
secreto    = lab-secreto-mock
kiosco_id  = lab-kiosco-01
T          = floor(unix_s / 15), entero de 8 bytes, big-endian

QR         = v2|lab-kiosco-01|{token}|{T}
token      = TOTP HMAC-SHA1 de 6 dígitos, período 15, clave = secreto

BLE        = primeros 4 bytes de HMAC-SHA256(K_ble, T)
K_ble      = HMAC-SHA256(secreto, "asis-ble-v1")
```

El contador que entra en el HMAC es `T` en 8 bytes. No es el texto decimal de `T`. El período del TOTP es 15 segundos. El anuncio se reinicia en cada borde, junto con el QR, a partir del mismo `T`.

Un par es válido si se cumplen las cuatro condiciones:

1. El QR trae `v2`, el kiosco de laboratorio, un token de 6 dígitos y el `step`.
2. El token es el TOTP de ese `step`.
3. El BLE es el valor de ese `step`, del anterior o del siguiente.
4. El `step` está a lo sumo a una ventana del reloj del teléfono.

Así una foto vieja no pasa, y una lectura en el cambio de ventana sí. Antes de una prueba en hardware, el reloj del kiosco y el del receptor tienen que estar a menos de unos 15 segundos. Si difieren un minuto, el ensayo falla aunque la radio esté bien.

La generación está escrita dos veces, en Kotlin y en Swift, contra `protocol/fixtures/simulation.json`, y se comprueba antes de abrir la cámara. En esta máquina corrió el test de Kotlin. Los XCTest de Swift quedaron escritos y no se ejecutaron: no hay Mac.

### 3.6 Comprobación en el teléfono, sin red

Con el par leído el receptor arma un payload de ensayo y se lo entrega a un mock en el mismo proceso. El mock vuelve a comprobar el par. No abre una conexión y no es el cuerpo de la API.

```text
kind = lab-checkin
kioskId, token, step, bleIdentifier, qrText
```

El secreto no entra en el payload. Tampoco el legajo, la firma, la entrada o la salida, ni el GPS.

Si el mock acepta dentro de los 15 segundos, la pantalla dice `Ingreso correcto` y muestra el texto del QR, el identificador BLE y la ventana. Si vence el techo, dice `No se pudo marcar. Intentá de nuevo.` Al segundo fallo seguido dice `Si sigue sin poder, pedile al encargado una fichada asistida. Podés intentar otra vez.` y deja el reintento disponible. Ese aviso es texto. No abre el flujo del encargado.

Kiosco y receptor exportan el mismo esquema `blelab.session` versión 1. `qr_shown` anota cada ventana del kiosco. `checkin` anota la fichada. Esos dos tipos no suman errores de radio. El campo `protocol` del registro sigue siendo `custom`.

## 4. Resultados de la radio

Medido el 25 de octubre de 2026. App `0.1.0`. Los dos equipos tenían la pantalla encendida y la app visible.

| Equipo | Modelo | Sistema | Papel |
| --- | --- | --- | --- |
| Redmi Pad Pro | 2405CRPFDG | Android 16 | Emisor hacia el Note 14 |
| Redmi Note 14 | 24117RN76L | Android 16, HyperOS | Receptor del Pad. Emisor hacia el iPhone |
| iPhone 11 | iPhone12,1 | iOS 26.3.1 | Receptor del Note 14 |

La configuración que queda es BLE propio, Reiniciar, 15 segundos, 100 ms, no conectable, sin identificador fijo, gracia 0 en el modo de medición, potencia alta.

### 4.1 Android, de cerca

BLE propio y Reiniciar. El Note 14 vio todas las ventanas del Pad Pro: 585 observaciones, códigos 119520736 a 119520742, RSSI mediano −46 dBm, sin código viejo y sin errores. El código nuevo apareció a unos 0,15 s del límite. La primera separación fue de 10,2 s porque la emisión arrancó a mitad de ventana. Las demás quedaron entre 14,8 y 15,1 s.

La captura de 5 segundos, 20 intentos, dio 20 de 20. Media 75 ms, mediana 55 ms, P95 163 ms, máximo 204 ms. RSSI mediano −48 dBm.

iBeacon, en el mismo par y de cerca, dio cero observaciones en el receptor. El emisor sí registró sus callbacks.

### 4.2 Android, a 3–3,5 m

BLE propio, los dos métodos, 20 de 20 en cada uno.

| Método | Mediana | Peor caso | RSSI mediano |
| --- | --- | --- | --- |
| Reiniciar | 55 ms | 1929 ms, en un límite de ventana | −68 dBm |
| Actualizar | 43 ms | 2005 ms, en un límite de ventana | −69 dBm |

Al apagar el Bluetooth de la tablet, Reiniciar tardó unos 8 s en volver y no dejó el código anterior: 19 de 20. Actualizar tardó unos 21 s y el código viejo siguió llegando junto con los nuevos: también 19 de 20, con un fallo `not_current` por ese código viejo.

Al apagar el Bluetooth del Note 14 durante unos 10 s, con el Pad en Reiniciar, la recepción volvió sin código viejo: 19 de 20. El fallo fue un paquete de la ventana siguiente que llegó mientras la radio se apagaba.

### 4.3 iPhone, de cerca

El Note 14 emitió BLE propio con Reiniciar. El iPhone recibió unos 75 segundos y vio todos los códigos que realmente salieron al aire. La captura fue 18 de 20, mediana 118 ms, RSSI mediano −55 dBm.

Los dos fallos fueron `not_current`. A las 22:01:45 el Redmi volvió a anunciar 119531046 en lugar de pasar a 119531047, y a las 22:02:00 saltó a 119531048. El 047 no estuvo en el aire. En la emisión siguiente, de 22:12:17 a 22:14:34, nueve rotaciones seguidas, del 119531089 al 119531098, ese salto no se repitió.

### 4.4 iPhone, a 3,5 m

Una visita de 29,4 s, de 22:13:58 a 22:14:28. El primer paquete llegó a los 90 ms. Hubo 389 observaciones, RSSI mediano −67 dBm, entre −64 y −90. El iPhone vio 119531095 y, en los dos límites que cayeron adentro, 096 a las 22:14:00,391 y 097 a las 22:14:15,396. El 098 salió cuando la recepción ya estaba cerrada. `missedWindows` quedó en 0. Los seis paquetes clasificados `previous` son el código viejo durante los primeros 0,2 s de cada cambio. La separación mediana entre paquetes fue 52 ms. Dos huecos de 1,5 s y 1,7 s no hicieron perder el código.

Esa visita es la única de la serie de 3,5 m que quedó exportada. El emisor de esa prueba es el Note 14.

La visita de referencia, con el kiosco ya anunciando, queda en unos 15 segundos en Android y unos 30 segundos en iOS. En la muestra el primer paquete bueno llegó en menos de un segundo, y el peor acierto rondó los 2 segundos.

## 5. Resultados del QR en esta sesión

El 27 de octubre de 2026 se probó el QR en los mismos papeles de la demo. Es una lectura preliminar. No hay JSON exportado de esa pasada, no hay serie de 20 intentos y no hay latencias nuevas.

| Papel | Qué se vio |
| --- | --- |
| Kiosco Android | Muestra el QR de la ventana. |
| Receptor Android | Escanea ese QR y extrae su texto. |
| Receptor iOS | Escanea ese QR y extrae su texto. |

Eso cubre la generación en el kiosco y la lectura en los dos receptores. La radio que lleva el otro valor de la misma ventana es la que ya se midió el 25 de octubre, con el anuncio propio y Reiniciar.

Lo que esta pasada todavía no anota con números:

- El par QR + BLE cerrado en un mismo gesto, con los relojes a menos de unos 15 segundos.
- El corte al primer par válido y el tiempo hasta `Ingreso correcto`.
- El aviso de reintento al cumplir los 15 segundos, y la sugerencia de fichada asistida al segundo fallo.
- Una serie repetible, exportada, como las del 25 de octubre.

El salto de ventana del Note 14 sigue siendo parte del ensayo: el kiosco no puede dejar en el aire un código de una ventana vencida. Hay que mirarlo cuando roten juntos el QR y el BLE.

## 6. Cómo quedó el ensayo en la app

1. El kiosco Android, en modo Kiosco, deja la radio en BLE propio, Reiniciar, 15 segundos, 100 ms y no conectable. Muestra el QR y reinicia el anuncio en cada ventana.
2. La persona, en el receptor Android o iOS, toca Fichar. Se abren la cámara y el BLE propio. Empieza la espera de hasta 15 segundos.
3. Al primer par válido el mock acepta, la pantalla dice `Ingreso correcto` y muestra QR, BLE y ventana.
4. Si vencen los 15 segundos, pide otro intento. Al segundo fallo seguido sugiere la asistencia asistida y deja el reintento.
5. Kiosco y receptor exportan la sesión. `qr_shown` y `checkin` quedan en ese registro para depurar un fallo.

El modo que anuncia el índice de ventana sigue disponible en iBeacon y en BLE propio. La serie de capturas de 5 segundos sigue siendo la del laboratorio de radio. La fichada no la usa.

## 7. Qué no se implementó

### 7.1 Descartado por la evidencia o por el alcance del prototipo

| Qué | Por qué no queda |
| --- | --- |
| iBeacon como formato del prototipo | En el par Android el receptor no vio observaciones. En iOS ese payload no lo entrega Core Bluetooth. |
| Actualizar el payload sin reiniciar el anuncio | Después de apagar el Bluetooth del emisor, el código viejo siguió en el aire. |
| Período de 30 segundos, y la comparativa de 10 segundos, como decisión | La visita corta se sostuvo en 15 segundos en estos tres equipos. |
| Gracia de 2 segundos en el modo de medición | El default quedó en 0. En la fichada simulada la tolerancia es otra: la ventana del QR o una contigua, no un margen de 2 segundos sobre el índice UTC. |
| Identificador fijo y anuncio conectable | La prueba estática puede fijar el código. El prototipo rota y no se empareja. |
| Lista de servicios de 128 bits dentro del anuncio legacy | No entra en los 31 bytes. El UUID se filtra en la app. |
| Emisión con la pantalla apagada, segundo plano en iOS y sesión de varias horas | La fichada de referencia es corta y con la app visible. No se midieron. |
| Kiosco iOS | El diseño lo excluye. iOS solo recibe. |
| ESP32 como kiosco de esta demo | No estaba disponible. El Pad Pro y el Note 14 alcanzaron para emitir. Sigue como candidato futuro de hardware, no como resultado. |
| Flutter, React Native y bibliotecas BLE de terceros | Se usó la API del sistema para ver el anuncio real. |
| Serie de 5 segundos por 20 intentos como forma de fichar | Esa serie mide la radio. La fichada escucha de corrido hasta 15 segundos y corta al primer par válido. |
| Reemplazar el modo de índice de ventana | Sigue para repetir las pruebas del 25 de octubre. |
| TOTP de 30 segundos y contador en texto decimal | El ensayo usa período 15 y `T` en 8 bytes big-endian. Una librería TOTP con el default de 30 segundos no genera este vector. |
| Secreto mock dentro de la app del agente, como regla de producto | Está en los dos modos solo para comprobar el par sin servidor. En el producto el secreto no sale del kiosco y de la API. |
| GPS de respaldo, posición del encargado y trazas de cuadrilla | El documento de API del 23 de octubre de 2026 los proponía. La decisión posterior los sacó. Esta demo no los mide. |

### 7.2 Dejado de lado a propósito

Sigue escrito en la especificación. No se implementó porque esta etapa prueba el teléfono, no el sistema completo. No son rechazos del diseño.

| Qué | Por qué no está en esta app |
| --- | --- |
| API, autenticación, persistencia, idempotencia y auditoría | La simulación no llama a la red. El mock no es el contrato. |
| Homologación del algoritmo con el servidor | El ensayo usa la concreción del §4.2 para poder generar y leer. Aprobar longitud, vectores y seis dígitos en producción es del equipo de API. |
| Firma del agente, enrolamiento, Play Integrity, App Attest y recambio de teléfono | El ensayo no tiene usuarios. |
| Entrada y salida, legajo y cola offline de 72 horas | Dependen de la API. El payload de laboratorio no los lleva. |
| Umbrales de 5 y 60 minutos, y la validación histórica de una fichada diferida | Política de producto. El ensayo solo acepta el `step` a lo sumo a una ventana del reloj del teléfono. |
| Reloj operativo del kiosco: RTC, deriva máxima, resincronización | El ensayo usa el reloj UTC del equipo. |
| Fichada asistida del encargado | En el receptor es un texto. No abre el flujo ni llama a la API. |
| Más modelos, más locales, lote de hardware | La muestra alcanza para elegir la radio y ver el QR. No alcanza para el 99 % de visitas del municipio. |

## 8. Qué queda abierto

1. Anotar en hardware el par completo: QR y BLE de la misma ventana, corte al primer par válido, reintento y segundo fallo, con relojes a menos de unos 15 segundos y con la sesión exportada.
2. Ver si el salto de ventana observado en el Note 14 se repite cuando el QR y el BLE rotan juntos.
3. Cerrar con el equipo de API el contrato de bytes, la tolerancia online, la validación de una fichada de hasta 72 horas y si el token de seis dígitos alcanza.
4. Definir el reloj del kiosco de producción: deriva, resincronización y qué hace si arranca sin hora válida.
5. Enrolamiento, firma, attestation y recambio de teléfono.
6. Ampliar la muestra de teléfonos y de locales antes de hablar del 99 % operativo.
7. Elegir el hardware definitivo de kiosco. El ESP32 queda para después de este piloto, si todavía hace falta un equipo más barato que una tablet.

## 9. Lectura frente al sistema

La demo responde una pregunta de viabilidad: un Android puede anunciar un código que rota cada 15 segundos, y un Android y un iPhone pueden leerlo en una visita corta, con la app abierta. El mismo anuncio sirve para los dos. A eso se sumó el QR del kiosco y la lectura en los dos receptores.

Eso no es el registro de asistencia del municipio. Falta la API, la identidad del agente, la cola offline y una muestra más amplia. La evidencia de hardware sigue siendo un Pad Pro, un Note 14 y un iPhone 11, más una pasada preliminar del QR sin serie contada.

## Fuentes

1. [`assets/Especificacion_Sistema_Asistencia_Municipal.md`](../assets/Especificacion_Sistema_Asistencia_Municipal.md). Diseño al 25 de octubre de 2026, a partir del flujo de negocio, del modelo de API del 23 de octubre de 2026 y de las conversaciones que sacaron el GPS y pidieron el laboratorio.
2. [`results/INFORME.md`](INFORME.md). Mediciones de radio del 25 de octubre de 2026. Las cifras de la sección 4 salen de ahí.
3. [`results/ESTADO.md`](ESTADO.md). Cómo se lee la serie de 20 intentos, la espera de 15 segundos y el alcance de la simulación.
4. [`protocol/SPEC.md`](../protocol/SPEC.md), sección C, y [`protocol/fixtures/simulation.json`](../protocol/fixtures/simulation.json). Bytes del ensayo.
5. Pasada preliminar del QR, 27 de octubre de 2026, informada sobre el kiosco Android y los receptores Android e iOS. Sin exportación en `assets/`.
