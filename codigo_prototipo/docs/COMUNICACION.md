# Formas de comunicación

Hay dos canales y solo dos: **IPC en el dispositivo** (núcleo ↔ servicio, por el contrato) y
**HTTPS** (cada aplicación con su propio servidor). La especificación exacta está en
`../contrato/PROTOCOLO.md`; aquí se explica cómo se usa y por qué.

## 1. En el dispositivo: servicio enlazado + `Messenger`

| Dirección | Componente que atiende | Cómo se encuentra | Operaciones |
|---|---|---|---|
| núcleo → servicio | `ContratoService` del servicio (acción `edu.ejemplo.contrato.SERVICIO`) | El núcleo lo descubre con `queryIntentServices` y se enlaza por nombre de componente | `ESTADO`, `OBTENER_TARJETA`, `EVENTO` |
| servicio → núcleo | `CapacidadesService` del núcleo (acción `edu.ejemplo.nucleo.CAPACIDADES`) | El servicio declara `<queries><package android:name="edu.ejemplo.nucleo"/>` | `PEDIR_AMBITO`, `PUBLICAR_EVENTO`, `SUSCRIBIR` |
| servicio → núcleo (UI) | `ConsentimientoActivity` (acción `edu.ejemplo.nucleo.CONSENTIMIENTO`) | `registerForActivityResult` desde la actividad del servicio en primer plano | consentimiento de un ámbito |
| núcleo → servicio (UI) | Actividad declarada en el punto de extensión | `Intent` explícito con `contract_version`, `contexto`, `referencia` | vista completa, acción contextual |

**Por qué `Messenger` y no AIDL** (ADR-006, T1): no exige compartir archivos `.aidl` entre proyectos
(serían un artefacto compartido, contra ADR-003), atiende los pedidos en cola en un solo hilo (sin
programación concurrente en el servicio) y alcanza para el volumen del prototipo. Además entrega
`Message.sendingUid`, con el que cada lado verifica quién le habla.

### Forma de cada mensaje

Un `Bundle` con claves de texto (sin clases propias, para no compartir código):

```
pedido:    op · id_pedido · contract_version · [ambito · referencia · evento · datos · tarjeta]
respuesta: op · id_pedido · estado (OK|ERROR) · [codigo · reintentable · pedir_consentimiento · datos]
```

`datos` es siempre un texto JSON validable con los esquemas de `contrato/ambitos/` o
`contrato/eventos/`. JSON es solo el formato; el contrato es la especificación completa (INV-05).
El núcleo valida los datos de cada evento con su esquema antes de entregarlo (`ValidadorDeEventos`
en `:eventos`); si no lo cumplen, responde `DATOS_INVALIDOS` y no lo entrega.

### Secuencias

**Tarjeta en la pantalla de inicio**

```mermaid
sequenceDiagram
    participant N as Núcleo (E4)
    participant S as ContratoService del servicio
    N->>S: bindService(componente)
    N->>S: OBTENER_TARJETA {id_pedido, tarjeta}
    alt responde en < 3 s
        S-->>N: OK {datos: {"titulo","texto"}}
    else no responde / muere
        N->>N: TIEMPO_AGOTADO o binderDied → servicio NO_DISPONIBLE (solo su tarjeta muestra el error)
    end
```

**Ámbito con consentimiento** (ADR-007, punto 2)

```mermaid
sequenceDiagram
    participant S as Servicio (primer plano)
    participant B as Núcleo: Capacidades (E5)
    participant U as Núcleo: pantalla de consentimiento
    participant V as VPS
    S->>B: PEDIR_AMBITO {ambito}
    B->>B: ¿aprobado? ¿ámbito declarado?
    B-->>S: ERROR SIN_CONSENTIMIENTO, pedir_consentimiento = true
    S->>U: startActivityForResult(CONSENTIMIENTO, ambito)
    U->>U: getCallingActivity() → servicio; muestra el motivo del manifiesto
    U-->>S: RESULT_OK (concedido)
    S->>B: PEDIR_AMBITO {ambito}
    B->>V: (si hace falta) GET /aula/... o POST /identidad/token
    B-->>S: OK {datos}
```

**Evento entre servicios** (escenario «comunicar»)

```mermaid
sequenceDiagram
    participant A as AlquilaYa
    participant E as Núcleo: bus (E6)
    participant C as Calendario
    A->>E: PUBLICAR_EVENTO alquilaya.visita.agendada {fecha, hora, direccion}
    E->>E: ¿declarado en eventos.publica? → buscar aprobados con eventos.suscribe
    E-->>A: OK
    E->>C: EVENTO {evento, datos}   (Calendario no sabe quién lo publicó)
    C-->>E: OK
```

### Tiempos límite y errores

- 3 s para operaciones locales (`ESTADO`, `OBTENER_TARJETA`, `EVENTO`, `PUBLICAR_EVENTO`);
  10 s para ámbitos que requieren red. Un servicio responde la tarjeta con datos guardados, sin red.
- Códigos: `MANIFIESTO_INVALIDO`, `VERSION_INCOMPATIBLE`, `NO_APROBADO`, `AMBITO_NO_DECLARADO`,
  `SIN_CONSENTIMIENTO`, `SIN_CONEXION`, `TIEMPO_AGOTADO`, `SERVICIO_NO_DISPONIBLE`,
  `NUCLEO_NO_DISPONIBLE`, `NO_ENCONTRADO`, `ERROR_INTERNO`, `EVENTO_NO_DECLARADO`, `DATOS_INVALIDOS`.
- Reintentos: el núcleo no repite pedidos (lo decide quien pidió, con `reintentable`); si pierde el
  enlace con un servicio, vuelve a enlazarse en segundo plano tras 1 s, 2 s y 4 s (máximo 3), sin
  enviar operaciones ni retrasar los pedidos explícitos (`Supervisor` + `ConectorServicios`).
- Versionado `MAYOR.MENOR`: el núcleo acepta servicios con el mismo `MAYOR` y un `MENOR` igual o
  inferior al suyo (`Version.compatible`); un cambio menor solo agrega.

## 2. En la red: HTTPS

| Ruta (VPS) | Quién la usa | Autenticación | Simula |
|---|---|---|---|
| `POST /auth/login` | Núcleo | usuario y clave (ficticios) → token de sesión opaco + clave de seudónimos | inicio de sesión institucional |
| `GET /aula/cursos`, `/aula/tareas[/id]` | Núcleo (para E5 y su propia pantalla) | `Bearer` token de sesión | aula virtual |
| `POST /identidad/token` | Núcleo (ámbito `identidad.token`) | `Bearer` sesión; audiencia debe estar **aprobada** en el catálogo | servidor de autorización |
| `GET /.well-known/jwks.json` | Servidores de los servicios | pública | clave pública para verificar JWT |
| `GET /catalogo.json` | Núcleo (E3) | pública (integridad por TLS) | catálogo de servicios aprobados |
| `GET /biblioteca/prestamos/{seudonimo}` | Biblioteca | el seudónimo (nivel L1-local) | servidor propio de Biblioteca |
| `GET /alquilaya/cuartos`, `POST /alquilaya/visitas` | AlquilaYa | `Bearer` JWT con `aud = pe.alquilaya.servicio` (L1-verificable) | servidor propio de AlquilaYa |

- Solo HTTPS: `cleartextTrafficPermitted="false"` en todas las apps y redirección 80 → 443 en Caddy.
- El núcleo nunca reenvía al servidor de un servicio ni recibe respuestas de él (RA4).
- Los niveles de identidad (ADR-005): **L0** sin identidad (Calendario), **L1-local** seudónimo por
  servicio (Biblioteca), **L1-verificable** token firmado con audiencia (AlquilaYa).

## 3. Línea base, para contraste

En O₁ no hay IPC: los módulos son clases del mismo proceso y se llaman directamente; la comunicación
AlquilaYa → Calendario es una función que `:app` asigna en código. Los mismos servidores HTTPS se usan
igual, para que la diferencia medida sea solo la forma de integración.
