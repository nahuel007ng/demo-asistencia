# Contrato del perfil del agente

Propuesta para el responsable de backend. Las rutas son de consulta. La app envía `Authorization: Bearer <token>` y las cabeceras de la sesión municipal. La API obtiene el agente desde el token y devuelve sus datos. Si la sesión venció, devuelve `401` con `code: sesion_invalida`. Si la consulta es válida y carece de resultados, devuelve `200` con una lista vacía.

## Foto del agente

Para mostrar la foto en el perfil, agregá el campo opcional `foto_jpeg` a `GET /v1/me`. Usá un JPEG de hasta 256 × 256 píxeles y 10 KiB. Codificá el archivo en Base64 estándar, sin prefijos ni saltos de línea. El [contrato de identidad](CONTRATO_FICHADAS.md#nombre-del-agente) define la comprobación de la cuenta antes de mostrar los datos. Si falta la foto o la app no puede leerla, el perfil muestra una silueta.

## Asistencia de un mes

`GET /v1/me/asistencia?mes=AAAA-MM` devuelve un objeto con la lista `dias`. Cada elemento pertenece al mes pedido. La API devuelve como máximo un elemento por fecha. Usa el calendario civil de Catamarca.

| Campo | Contenido |
| --- | --- |
| `fecha` | Fecha civil en formato `AAAA-MM-DD`. |
| `estado` | `asistencia_correcta`, `tardanza` o `ausencia` si el área responsable determinó el estado. Si falta una decisión, el campo queda ausente o nulo. |
| `feriado` | Nombre del feriado si corresponde. Incluye feriados futuros del mes. |
| `entrada`, `salida` | Horas locales en formato `HH:mm` si están disponibles. |

La app muestra la decisión que recibe. Si la fecha es futura, muestra los indicadores de calendario vigentes. Si falta el registro de un día transcurrido, muestra `Sin datos de asistencia`. La API aplica el calendario laboral y compensa las excepciones que correspondan antes de informar una ausencia o tardanza.

## Solicitudes de licencia

`GET /v1/me/licencias` devuelve un objeto con la lista `licencias`. Incluye las solicitudes del agente y las licencias aprobadas que afecten el calendario del año corriente. Usa JSON y respeta el límite de respuesta de 16 KiB del cliente móvil.

| Campo | Contenido |
| --- | --- |
| `id` | Identificador estable y único de la solicitud, como cadena. |
| `tipo` | Nombre de la licencia que puede ver el agente. |
| `desde`, `hasta` | Fechas civiles inclusivas en formato `AAAA-MM-DD`. |
| `estado` | `pendiente`, `aprobada`, `rechazada` o `cancelada`. |

Si una licencia está aprobada, la app indica sus días en el calendario, incluso si cruzan meses. Si el período cruza años, el calendario muestra la parte del año que se consulta. La sección Licencias muestra el estado de cada solicitud recibida.
