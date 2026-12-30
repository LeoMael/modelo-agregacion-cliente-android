# Protocolo del contrato · v0.2

Todo usa APIs estándar de Android. Ningún servicio depende de una biblioteca del núcleo.

## 1. Nombres fijos

| Constante | Valor |
|---|---|
| Paquete de la aplicación base (núcleo) | `edu.ejemplo.nucleo` |
| Acción que declara un servicio | `edu.ejemplo.contrato.SERVICIO` |
| Meta-dato con el manifiesto del servicio | `edu.ejemplo.contrato.MANIFIESTO` (recurso `res/raw`) |
| Acción del componente de capacidades del núcleo | `edu.ejemplo.nucleo.CAPACIDADES` |
| Acción de la pantalla de consentimiento del núcleo | `edu.ejemplo.nucleo.CONSENTIMIENTO` |
| Versión del contrato | `0.2` (MAYOR.MENOR) |

## 2. Declaraciones

**Servicio** (`AndroidManifest.xml`):

```xml
<queries>
    <package android:name="edu.ejemplo.nucleo" />
</queries>
<application>
    <service android:name=".contrato.ContratoService" android:exported="true">
        <intent-filter>
            <action android:name="edu.ejemplo.contrato.SERVICIO" />
        </intent-filter>
        <meta-data android:name="edu.ejemplo.contrato.MANIFIESTO"
                   android:resource="@raw/manifiesto_servicio" />
    </service>
</application>
```

**Núcleo**: `<queries>` con un `<intent>` por la acción `edu.ejemplo.contrato.SERVICIO`; servicio exportado con la acción `CAPACIDADES`; actividad exportada con la acción `CONSENTIMIENTO`.

## 3. Mensajes (`Messenger` + `Bundle`)

Cada mensaje lleva un `Bundle` en `Message.data`. Las respuestas se envían al `Message.replyTo` del pedido.

| Clave | Tipo | Uso |
|---|---|---|
| `op` | String | Operación (sección 4) |
| `id_pedido` | String | Identificador del pedido; la respuesta lo repite (correlación y medición) |
| `estado` | String | `OK` o `ERROR` (solo en respuestas) |
| `codigo` | String | Código de error (sección 5) |
| `reintentable` | Boolean | Si tiene sentido repetir el pedido |
| `pedir_consentimiento` | Boolean | Solo con `SIN_CONSENTIMIENTO`: el servicio puede abrir la pantalla de consentimiento (sección 6) |
| `datos` | String | JSON del ámbito, de la tarjeta o del evento |
| `ambito` | String | Ámbito pedido |
| `referencia` | String | Referencia a un elemento del núcleo (por ejemplo, el id de una tarea) |
| `evento` | String | Nombre del evento |
| `tarjeta` | String | Id de la tarjeta declarada en el manifiesto |
| `contract_version` | String | Versión del contrato |

## 4. Operaciones

| `op` | Quién envía → quién recibe | Entrada | Respuesta `OK` |
|---|---|---|---|
| `ESTADO` | núcleo → servicio | — | `contract_version` |
| `OBTENER_TARJETA` | núcleo → servicio | `tarjeta` | `datos` = `{"titulo": "...", "texto": "...", "accion": "..."?}` |
| `EVENTO` | núcleo → servicio suscrito | `evento`, `datos` | `OK` (sin datos) |
| `PEDIR_AMBITO` | servicio → núcleo | `ambito`, `referencia`? | `datos` según `ambitos/<ambito>.schema.json` |
| `PUBLICAR_EVENTO` | servicio → núcleo | `evento`, `datos` | `OK` |
| `SUSCRIBIR` | servicio → núcleo | `evento` | `OK` si el evento está declarado en `suscribe` (la entrega no depende de esta operación) |

## 5. Errores

`MANIFIESTO_INVALIDO`, `VERSION_INCOMPATIBLE`, `NO_APROBADO`, `AMBITO_NO_DECLARADO`, `SIN_CONSENTIMIENTO`, `SIN_CONEXION`, `TIEMPO_AGOTADO`, `SERVICIO_NO_DISPONIBLE`, `NUCLEO_NO_DISPONIBLE`, `NO_ENCONTRADO`, `ERROR_INTERNO`.
Se agregan `EVENTO_NO_DECLARADO` (publicar o suscribir un evento que no figura en el manifiesto) y `DATOS_INVALIDOS` (los datos de un evento no cumplen `eventos/<evento>.schema.json`; no reintentable: repetir el mismo pedido daría el mismo resultado).

Tiempos límite: **3 s** para operaciones locales y **10 s** para ámbitos que requieren red.

**Reintentos.** El núcleo no repite pedidos: un pedido que falla termina con su código y el campo `reintentable`, y repetirlo lo decide quien lo hizo. Lo que el núcleo reintenta es el **enlace**: si pierde el enlace con un servicio (el proceso terminó o se desconectó), vuelve a enlazarse en segundo plano tras 1 s, 2 s y 4 s, y después de 3 intentos sin éxito deja de hacerlo hasta el siguiente pedido. El reenlace no envía operaciones ni retrasa los pedidos: un pedido a un servicio sin enlace se enlaza de inmediato.

## 6. Consentimiento

1. El servicio pide un ámbito con `PEDIR_AMBITO`.
2. Si el estudiante aún no decidió, el núcleo responde `ERROR` + `SIN_CONSENTIMIENTO` + `pedir_consentimiento = true`.
3. El servicio, que está en primer plano, abre la actividad del núcleo con la acción `edu.ejemplo.nucleo.CONSENTIMIENTO` y el extra `ambito`, **esperando un resultado** (`registerForActivityResult`).
4. El núcleo identifica al servicio que la abrió (`getCallingActivity()`), verifica que esté aprobado y que haya declarado el ámbito, y muestra el **motivo** del manifiesto.
5. La actividad devuelve `RESULT_OK` si el estudiante concede; el servicio repite `PEDIR_AMBITO`.
6. Si el estudiante niega, el núcleo guarda la negativa y responde `SIN_CONSENTIMIENTO` con `pedir_consentimiento = false` hasta que la revoque desde la aplicación base.

*Por qué:* Android limita que una aplicación en segundo plano (el núcleo) abra actividades; quien está en primer plano es el servicio.

## 7. Eventos

- Nombres: `origen.objeto.accion` (por ejemplo, `alquilaya.visita.agendada`).
- Un servicio solo publica eventos que declaró en `eventos.publica`; el núcleo publica los eventos `aula.*`.
- El núcleo entrega cada evento con `EVENTO` a todos los servicios **aprobados** que lo declararon en `eventos.suscribe`, enlazándose a su `ContratoService`. No se informa quién lo publicó.
- Los datos del evento se validan con `eventos/<evento>.schema.json` (campos requeridos, tipos, formatos y patrones; sin campos adicionales). Si no lo cumplen, `PUBLICAR_EVENTO` responde `DATOS_INVALIDOS` y el evento no se entrega a nadie. Los eventos del núcleo (`aula.*`) cumplen el mismo esquema. Un evento sin esquema en el contrato solo exige que `datos` sea un objeto JSON.

## 8. Vista completa y acción contextual

El núcleo abre la actividad declarada con un `Intent` explícito y los extras `contract_version`, y, para la acción contextual, `contexto` (por ejemplo, `aula.tarea`) y `referencia`. El servicio **no** recibe los datos del elemento: los pide con `PEDIR_AMBITO`.

## 9. Identidad

- `identidad.basica`: `id_seudonimo` = HMAC-SHA256 con la **clave de seudónimos** que el servidor de autorización entrega al núcleo al iniciar sesión, sobre `id_estudiante + ":" + id_servicio`, en hexadecimal.
- `identidad.token`: JWT RS256 emitido por el servidor de autorización para el núcleo con `aud` = id del servicio, `sub` = `id_seudonimo`, `exp` = 5 minutos. El servidor del servicio lo verifica con `/.well-known/jwks.json`.

## 10. Verificaciones de seguridad obligatorias

| Lado | Verificación |
|---|---|
| Núcleo, en cada mensaje recibido | `Message.sendingUid` → paquete → está en el catálogo, **aprobado** y con la huella SHA-256 registrada |
| Servicio, en cada mensaje recibido | `Message.sendingUid` → paquete `edu.ejemplo.nucleo` → huella SHA-256 del núcleo publicada en esta especificación |
| Ambos | Solo HTTPS (`cleartextTrafficPermitted="false"`); no registrar datos personales en el log |

Huella SHA-256 del certificado del núcleo: `D7:23:A6:41:3A:25:97:05:3B:D0:1C:5B:34:1A:53:60:F8:B4:4F:ED:1B:6F:77:1F:A0:0F:BF:D7:BC:56:B2:63`.
Mientras un servicio no tenga configurada esta huella, solo su variante *debug* acepta mensajes del paquete del núcleo; la variante *release* los rechaza (C10).
