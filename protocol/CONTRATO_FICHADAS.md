# Contrato de fichadas municipales

**API v1 · QR v3 y BLE propio**

Este contrato define el intercambio entre la app móvil de asistencia de Catamarca y la API municipal. Abarca entradas y salidas en línea y diferidas. El responsable de backend implementa la API. La app confirma la fichada cuando la API devuelve el identificador de la marcación guardada.

## Solicitud de fichada

La app envía `POST /v1/fichadas` por HTTPS. Usa el token de la sesión municipal y el mismo evento firmado en cada reenvío.

```http
POST /v1/fichadas HTTP/1.1
Authorization: Bearer <token_de_sesion>
Content-Type: application/json

{"jws":"<encabezado>.<contenido>.<firma>"}
```

El cuerpo admite hasta 8192 bytes. El objeto externo, el encabezado protegido, el contenido y la evidencia admiten solo los campos definidos. Cada campo es obligatorio. Rechaza valores nulos y claves duplicadas.

### Contenido firmado

La app inicia la cámara y el escaneo BLE en el mismo intento. Detiene ambos al identificar el primer par compatible o al llegar a 15 segundos.

| Campo | Tipo y origen |
| --- | --- |
| `aud` | Cadena. Identifica el ambiente que recibe el evento. La app y la API usan el mismo valor acordado. |
| `event_id` | UUID v4 en minúsculas. La app lo genera una vez por captura y lo conserva en los reenvíos. |
| `action` | Cadena `entrada` o `salida`. El agente la elige antes de capturar. |
| `captured_at` | Fecha y hora RFC 3339 en UTC, con sufijo `Z`. La app la toma del reloj del teléfono al completar el par. Admite años desde 1970 y hasta 9 dígitos de fracción de segundo. |
| `evidence.qr` | Cadena ASCII de 100 a 172 caracteres. Es el texto completo del QR, tal como se leyó. |
| `evidence.ble_code` | Cadena base64url sin relleno. Codifica los 10 bytes de datos de servicio BLE observados. Su longitud es de 14 caracteres. |
| `evidence.qr_elapsed_ms` | Entero de 0 a 15.000. Tiempo monotónico desde el inicio del intento hasta la lectura del QR. |
| `evidence.ble_elapsed_ms` | Entero de 0 a 15.000. Tiempo monotónico desde el mismo inicio hasta la lectura BLE. |

Contenido decodificado del vector de prueba.

```json
{
  "aud": "asistencia-pruebas",
  "event_id": "b6eb25e1-3c18-4f88-b433-3e9ef817812a",
  "action": "entrada",
  "captured_at": "2027-01-15T08:00:08.240Z",
  "evidence": {
    "qr": "v3|kiosco-014|k03|120000000|bndHeay8fL2jIlHni0Q1CQ|tphX_rNvhChyb4qcVk-UeA|t84pRLcQEoXGu4ux6UU9kQ|cYVhYk3_ADjP8eTO8pW6UQ",
    "ble_code": "4gzmNn6HM1G19g",
    "qr_elapsed_ms": 860,
    "ble_elapsed_ms": 1240
  }
}
```

### Firma e identidad

El encabezado protegido contiene `alg: ES256`, `typ: asistencia.fichada.v1` y `kid`. El campo `kid` es el identificador de la clave pública de la instalación. Usa de 1 a 128 caracteres de `[A-Za-z0-9_-]`.

La firma usa ECDSA P-256 con SHA-256. El tercer segmento contiene `R || S`. Cada entero ocupa 32 bytes en orden de mayor a menor peso. Codifica los tres segmentos con base64url canónico sin relleno. Verifica la firma sobre los segmentos recibidos del encabezado y del contenido, unidos por un punto.

La API resuelve el agente desde el token de la sesión. Verifica que la clave de `kid` pertenezca a ese agente. Para una fichada nueva, exige que el agente y la instalación estén habilitados. La app usa una clave protegida por hardware si está disponible. El almacenamiento seguro de la plataforma es válido cuando el teléfono usa una clave de software.

La API obtiene el legajo del padrón. Obtiene la sede o cuadrilla del registro del kiosco en la ventana BLE validada. La solicitud prescinde de legajo, DNI, nombre, GPS, fotos, RSSI y secretos del kiosco.

### Acuerdos pendientes de identidad

El contrato de fichadas parte de una sesión vigente y una clave de instalación registrada. El responsable de backend y el equipo móvil deben acordar dos flujos.

- **Sesión municipal.** Definir cómo obtiene y renueva la app el token del agente.
- **Enrolamiento.** Definir cómo registra la app la clave pública de la instalación y cómo la API asigna el `kid` y vincula la clave al agente.

#### Ambiente de pruebas del 1 de diciembre de 2026

La guía del responsable de backend, revisión `1.0.0-draft.19`, define el alta por legajo y código. El cliente firma el nonce en DER. La API devuelve `device_id`. El cliente usa ese valor en minúscula como `kid` y conserva la clave del alta. La renovación usa una firma DER sobre el token y la hora. Si se pierde la respuesta después de enviar la renovación, la app conserva la cola y solicita recuperar la sesión. La guía indica que el servidor invalida la sesión si el cliente reutiliza el token anterior.

En el ambiente de pruebas, `POST /v1/enrolamientos` devuelve `422 REQUEST_INVALIDO` cuando falla la validación del formato. El cuerpo incluye `request_id` y puede indicar el campo rechazado en `errors[].pointer`. La app informa el rechazo y permite corregir los datos. Si la respuesta queda sin confirmar, el responsable verifica el intento antes de preparar el reintento.

### Nombre del agente

Para personalizar la bienvenida, agregá el campo opcional `nombre` al JSON de `GET /v1/me`. Devolvé el nombre para mostrar tal como figura en el padrón del agente de la sesión. La app verifica `legajo` y `device_id` antes de usar el campo. Si el nombre falta, tiene otro tipo o queda vacío al quitar los espacios de los extremos, la app muestra un saludo genérico.

Para el responsable de backend. Confirmar los dos bordes de vigencia en la guía. Este contrato cambia a modo diferido en el límite de 15 segundos y calcula el desfase contra la última ventana del par. La guía usa «hasta 15 s» y menciona la ventana del QR para el desfase. La app toma el modo y la decisión del recibo de la API.

## Evidencia del kiosco

El kiosco Android cambia el QR y reinicia el anuncio BLE en cada ventana. Cada ventana dura 15 segundos y usa `T = floor(unix_utc_seconds / 15)`. El kiosco y la API comparten un secreto aleatorio de 32 bytes por kiosco y versión de clave. La app del agente compara huellas públicas. La API autentica la evidencia con el secreto.

Usa ocho campos en el QR. Sepáralos con `|`.

```text
v3|kiosco_id|clave_id|T|huella_anterior|huella_actual|huella_siguiente|tag
```

- `kiosco_id` y `clave_id` usan el patrón ASCII `[a-z0-9][a-z0-9_-]{0,31}`. El campo `T` usa un entero decimal sin signo ni ceros iniciales, entre 1 y 16893486718.
- Para cada cálculo binario, `contador(n)` representa `n` como entero sin signo de 8 bytes en orden de mayor a menor peso. La operación `||` concatena bytes.
- Cada clave y cada código usan el secreto asignado a su ventana. Si la clave cambia en un borde, la huella contigua usa el secreto de esa ventana.
- El dato de servicio BLE usa el UUID `A60C6017-68BD-491A-AD3D-0B0294B6A2CC`. Contiene solo `codigo_ble(T)`. Usa un anuncio BLE legacy no conectable, con un límite de 31 bytes. Incluye los indicadores del controlador si este los agrega.

```text
clave_qr = HMAC-SHA256(secreto, ASCII("asis-qr-v3"))
clave_ble = HMAC-SHA256(secreto, ASCII("asis-ble-v3"))

codigo_ble(n) = primeros 10 bytes de HMAC-SHA256(clave_ble(n), contador(n))
huella(n) = primeros 16 bytes de SHA-256(
  ASCII("asis-ble-commit-v3") || contador(n) || codigo_ble(n)
)
tag = primeros 16 bytes de HMAC-SHA256(clave_qr(T), ASCII(prefijo_qr))
```

El prefijo incluye desde `v3` hasta `huella_siguiente`, con sus separadores. Codifica las tres huellas y el `tag` en base64url canónico sin relleno. El orden de las huellas corresponde a `T−1`, `T` y `T+1`.

### Verificar un par

1. Verifica que el kiosco esté habilitado. Obtén su clave para `T`. Comprueba que el identificador coincida con `clave_id`. Recalcula el `tag` sobre el prefijo recibido y compáralo en tiempo constante.
2. Busca una huella que coincida con el código BLE recibido. Para `T−1`, exige `ble_elapsed_ms ≤ qr_elapsed_ms`. Para `T+1`, exige `ble_elapsed_ms ≥ qr_elapsed_ms`. Para `T`, admite ambos órdenes.
3. Obtén la clave del mismo kiosco para la ventana BLE que coincide. Recalcula el código con esa clave y compáralo en tiempo constante. Si la evidencia falla, devuelve `422` con `evidencia_invalida`.

Conserva las claves retiradas por rotación durante el plazo de admisión diferida. Si se revoca una clave por compromiso, bloquea las fichadas nuevas que dependan de ella.

## Vigencia y decisión

La API fija `received_at` al recibir el evento, en UTC. Para cada ventana `n`, el inicio es `15 × n` segundos Unix y el fin llega 15 segundos después. La primera y la última ventana del par se determinan por sus índices de QR y BLE.

| Hora de recepción | Decisión |
| --- | --- |
| Antes del inicio de la última ventana menos 2 s | Rechaza con `evidencia_futura`. |
| Desde ese límite y antes del fin de la primera ventana más 15 s | Usa `online`. Si el resto de las verificaciones pasa, confirma la fichada. |
| Desde el fin de la primera ventana más 15 s y hasta el fin de la ventana del QR más 72 h, inclusive | Usa `diferida`. Evalúa el desfase del teléfono. |
| Después del fin de la ventana del QR más 72 h | Rechaza con `evidencia_vencida`. |

En una fichada diferida, calcula la distancia entre `captured_at` y el intervalo de la última ventana del par. Si la hora cae en ese intervalo o coincide con uno de sus límites, la distancia es cero. En los demás casos, usa la distancia hasta el extremo más cercano.

| Desfase | Decisión | Motivo |
| --- | --- | --- |
| Hasta 5 min | `aceptada` | Se omite. |
| Más de 5 min y hasta 60 min | `aceptada_con_observacion` | `desfase_horario` |
| Más de 60 min | `en_revision` | `desfase_requiere_revision` |

La firma vincula el evento a una instalación. El par acredita códigos válidos para el kiosco y las ventanas verificadas. El teléfono declara la hora de captura. La fichada diferida admite el riesgo de reutilización de evidencia histórica.

## Registro y reenvío

La API devuelve el resultado guardado si el mismo agente reenvía el mismo `event_id` con el mismo encabezado y contenido firmados. Lo devuelve aunque la evidencia haya vencido desde la primera recepción. Conserva las claves públicas de instalaciones retiradas para verificar estos reenvíos. Si el encabezado o el contenido cambian, devuelve `409` con `id_evento_en_conflicto`.

Cada agente puede registrar una acción por kiosco y ventana del **QR**. Un evento en revisión reserva esa ventana. Otro evento del mismo agente, kiosco y ventana devuelve `409` con `ventana_ya_registrada`, aunque cambie la acción. Otros agentes pueden fichar con el mismo QR.

Aplica la reserva de ventana y guarda la decisión en una sola transacción. Cuando confirmes la fichada, guarda la marcación en esa misma transacción. Conserva el resultado por agente y evento. En auditoría, guarda el agente, la instalación, el kiosco, la sede o cuadrilla, las ventanas verificadas, la hora de recepción, la decisión y su motivo. Excluye de los registros operativos los tokens, los secretos, el JWS y los valores QR y BLE.

## Respuestas y consulta

Las respuestas usan JSON. Las decisiones guardadas devuelven un recibo con `event_id`, `decision` y `received_at`. Los errores de solicitud devuelven un objeto con `code`.

| HTTP en el POST | Decisión | Efecto |
| --- | --- | --- |
| `201` | `aceptada` | Guarda la marcación e incluye `checkin_id`. |
| `201` | `aceptada_con_observacion` | Guarda la marcación e incluye `checkin_id` y `reason`. |
| `202` | `en_revision` | Guarda el evento para revisión. Incluye `reason`. Omite `checkin_id`. |
| `422` | `rechazada` | Guarda el rechazo por evidencia inválida, futura o vencida. Incluye `reason`. |

Cuando la API determina el modo, incluye `modo_validacion` con `online` o `diferida`. Cuando autentica la evidencia, incluye `kiosk_window_utc` con `start` y `end` de la última ventana del par. `checkin_id` es un UUID que identifica una marcación guardada.

Recibo de confirmación para el evento de prueba.

```json
{
  "event_id": "b6eb25e1-3c18-4f88-b433-3e9ef817812a",
  "decision": "aceptada",
  "received_at": "2027-01-15T08:00:09Z",
  "modo_validacion": "online",
  "kiosk_window_utc": {
    "start": "2027-01-15T08:00:00Z",
    "end": "2027-01-15T08:00:15Z"
  },
  "checkin_id": "4b3f6ed9-5cb1-4d03-8c62-91be5842a211"
}
```

Con `GET /v1/fichadas/{event_id}`, el agente habilitado consulta su propio recibo y recibe `200`. Si el evento no existe para ese agente, la API devuelve `404` con `evento_no_encontrado`. El sistema municipal resuelve la revisión. La consulta entrega el estado actualizado.

| HTTP | `code` | Cuándo se devuelve |
| --- | --- | --- |
| `400` | `solicitud_invalida`, `evento_invalido` | El cuerpo, el JWS o el contenido firmado no cumplen el contrato. |
| `401` | `sesion_invalida` | Falta la sesión o el token no es válido. |
| `403` | `firma_o_instalacion_invalida`, `agente_o_instalacion_inhabilitados`, `agente_inhabilitado` | Falla la autorización, la firma o la habilitación. |
| `409` | `id_evento_en_conflicto`, `ventana_ya_registrada` | Hay un conflicto de evento o de ventana. |
| `415` | `contenido_no_admitido` | El POST omite `Content-Type` o usa un tipo distinto de `application/json`. |
| `429` | `demasiados_intentos` | La API limita los intentos inválidos por cuenta e instalación. Incluye `Retry-After` en segundos. |
| `503` | `servicio_no_disponible` | Una dependencia necesaria impide resolver el evento. |

Sin conexión, la app guarda el JWS firmado en una cola cifrada y muestra **Pendiente de sincronización**. Si vence la espera de red o recibe `429` o `5xx`, conserva el JWS y reintenta. Si recibe `Retry-After`, espera el tiempo indicado. Si recibe `401`, solicita renovar la sesión del mismo agente. Tras recibir `202`, consulta el evento por su ID. Muestra **Marcación registrada** o **Marcación registrada con observación** cuando recibe la decisión correspondiente con `checkin_id`.

## Datos para la integración

Antes de la prueba conjunta, acuerda el origen HTTPS, el valor de `aud` y el acceso a la sesión de prueba. Prepara un agente, una instalación y un kiosco habilitados en el mismo ambiente. Android entrega la clave pública de la instalación en SPKI DER. iOS entrega el punto P-256 X9.63 sin comprimir. El registro del kiosco debe resolver la sede o cuadrilla y las claves por ventana.

El ejemplo usa `T = 120000000`. Para reproducirlo, usa como secreto de `T−1` los octetos hexadecimales consecutivos de `00` a `1F`, inclusive. Usa para `T` y `T+1` los octetos de `20` a `3F`, inclusive. Los códigos base64url esperados para `T−1`, `T` y `T+1` son `qq_LnkLB0Tr7cQ`, `4gzmNn6HM1G19g` y `vUm8LalQ23J5lA`. Usa estas claves solo en pruebas.

### Pruebas de aceptación

- Confirma el ejemplo con la hora de recepción indicada. Rechaza el mismo QR con `Vo0JNTR-lF4t7A`, el código BLE de otro kiosco.
- Confirma una lectura en cada lado de un cambio de ventana cuando el orden coincide. Rechaza el orden inverso. Cubre un cambio de clave en ese borde.
- Rechaza un QR alterado, una firma alterada y una clave de instalación de otro agente.
- Prueba ambos lados de los límites de 2 s, 15 s adicionales, 72 h, 5 min y 60 min. Comprueba el resultado exacto en cada límite.
- Simula una pérdida de respuesta después de guardar. Reenvía el evento con un token renovado de la misma cuenta. Comprueba que vuelve el mismo `checkin_id`.
- Envía al mismo tiempo dos eventos del mismo agente para la misma ventana. Comprueba que solo se guarda una marcación. Envía la misma evidencia desde un segundo agente y comprueba que puede fichar.
- Comprueba la consulta de un evento propio en revisión. Comprueba que otra cuenta recibe `404`. Verifica `429` y `Retry-After` al superar el límite de intentos.

Archivos de apoyo del repositorio. [Esquema OpenAPI](fichadas.openapi.yaml) y [vector de prueba v3](fixtures/production-v3.json).
