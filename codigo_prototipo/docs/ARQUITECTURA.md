# Arquitectura del prototipo

Cómo el código de `06_prototipo/` materializa el modelo MAC-µK (Cap. IV): qué pieza implementa cada
elemento (E1–E6), cómo se hace cumplir cada regla (RA1–RA6) y en qué se diferencia de la línea base.
Las decisiones que lo sustentan están en `04_arquitectura/decisiones/` (ADR-001 a ADR-008).

## 1. Vista de contexto

```mermaid
flowchart LR
    subgraph Dispositivo["Dispositivo Android (un proceso por app)"]
        N["Aplicación base<br/>edu.ejemplo.nucleo"]
        B["Biblioteca<br/>(institucional)"]
        C["Calendario académico<br/>(institucional)"]
        A["AlquilaYa<br/>(terceros)"]
    end
    subgraph VPS["VPS (HTTPS, Caddy + Ktor)"]
        I["Sistemas simulados de la institución<br/>/auth · /aula · /identidad · /catalogo.json · JWKS"]
        SB["Servidor de Biblioteca<br/>/biblioteca"]
        SA["Servidor de AlquilaYa<br/>/alquilaya"]
    end
    N <-- "Binder + Messenger (contrato)" --> B
    N <-- "Binder + Messenger (contrato)" --> C
    N <-- "Binder + Messenger (contrato)" --> A
    N -- HTTPS --> I
    B -- HTTPS --> SB
    A -- "HTTPS + JWT (aud = AlquilaYa)" --> SA
```

- Cada servicio es **otra aplicación**, en su propio proceso, firmada por su publicador.
- Los servicios no se ven entre sí (RA3): todo pasa por el contrato con el núcleo.
- Cada servicio habla con **su** servidor (RA4). En el VPS conviven, por economía, los servidores
  simulados de la institución y de dos servicios, pero son rutas independientes: ninguna reúne ni
  transforma respuestas de varios servicios.

## 2. Builds independientes

```
06_prototipo/
├── contrato/            documentos y esquemas (lo único compartido; sin código)
├── nucleo-host/         núcleo: :app + módulos Kotlin puros
├── servicios/{biblioteca, calendario, alquilaya}/   un build Gradle cada uno
├── kit/{plantilla-servicio, host-pruebas}/          un build cada uno + validar_manifiesto.py
├── linea-base/          O₁: un único proyecto multimódulo
├── vps/                 servidor simulado (Ktor), Docker Compose y Caddy (TLS)
└── pruebas/             escenarios adb, métricas y fichas
```

No hay `settings.gradle.kts` en la raíz que una los builds. Un servicio copia del contrato las
constantes que necesita (`contrato/Protocolo.kt`), no importa código del núcleo (ADR-003, I9).

## 3. Vista interna del núcleo (E1–E6)

```mermaid
flowchart TB
    app[":app<br/>UI, adaptadores Android"] --> registro & ciclo & broker & eventos & aula & protocolo
    registro[":registro<br/>E3"] --> protocolo[":protocolo<br/>contrato, errores, JSON"]
    ciclo[":ciclo-vida<br/>E4"] --> registro
    broker[":broker<br/>E5"] --> registro
    eventos[":eventos<br/>E6"] --> registro
    aula[":aula<br/>cliente HTTPS del VPS"] --> broker
    test[":arquitectura-test<br/>Konsist + revisión de builds"] -.verifica.-> app
```

| Elemento | Dónde | Qué hace |
|---|---|---|
| E1 Núcleo | `nucleo-host/app` (`NucleoApp`, `Contenedor`) | Crea y conecta E3–E6; dibuja los puntos de extensión que declaran los servicios registrados. No nombra ningún servicio |
| E2 Contrato | `contrato/` + `:protocolo` | Operaciones, claves del `Bundle`, errores, versión, esquemas |
| E3 Registro | `:registro` + `plataforma/DescubridorAndroid`, `ReceptorPaquetes`, `Huellas` | Descubre por acción + metadato, valida el manifiesto, verifica paquete + huella en el catálogo (última copia válida si no hay red) |
| E4 Ciclo de vida | `:ciclo-vida` (`Supervisor`) + `plataforma/ConectorServicios` | Enlaza, aplica tiempos límite (3 s / 10 s), detecta `binderDied` y desconexiones, marca *no disponible* y vuelve a enlazarse en segundo plano (1 s, 2 s, 4 s; máximo 3). No repite pedidos |
| E5 Broker | `:broker` + `plataforma/CapacidadesService`, `ui/ConsentimientoActivity` | Única vía a identidad y datos: ámbito declarado → consentimiento → datos; seudónimo por servicio; token con audiencia |
| E6 Bus | `:eventos` + `ConectorServicios.entregar` | Valida los datos con el esquema del evento (`ValidadorDeEventos`; si no cumplen, `DATOS_INVALIDOS`) y entrega cada evento a los servicios aprobados que lo declararon en `eventos.suscribe` |

La lógica de E3–E6 está en módulos **Kotlin puros** (sin Android, ADR-007 punto 6): se prueba con
JUnit en cualquier máquina (`./gradlew test -PsoloJvm=true`, 91 pruebas). `:app` solo adapta Android
a los puertos de esos módulos (`FuenteDeServicios`, `AlmacenDeCatalogo`, `Bitacora`, etc.).

## 4. Cómo se hace cumplir cada regla

| Regla | Mecanismo en el código | Verificación automática |
|---|---|---|
| RA1 Dependencia invertida | `:app` no importa paquetes de servicios; los builds del núcleo no los referencian | `ReglasDelModeloTest` (Konsist sobre `nucleo-host/` + revisión de `*.gradle.kts`/`libs.versions.toml`); `pruebas/metricas/estaticas.py` (I4) |
| RA2 Enlace tardío | Descubrimiento en ejecución + `ACTION_PACKAGE_ADDED/REMOVED` | Escenarios incorporar/retirar: I1 = I2 = 0, I3 = 100 % |
| RA3 Mutuamente ignorantes | Los servicios solo conocen el paquete del núcleo (`<queries>`), nunca el de otro servicio; el bus no informa el publicador | `estaticas.py` (I9) y revisión de `<queries>` |
| RA4 Sin intermediario de agregación | Cada servicio llama a su propio servidor; el VPS no tiene rutas que combinen servicios | Revisión manual de las rutas de `vps/servidor/.../Servidor.kt`: ninguna llama a otra ni combina respuestas |
| RA5 Mínimo privilegio | `Broker.pedirAmbito`: aprobado → ámbito conocido → declarado → consentimiento → sesión → datos | `BrokerTest` |
| RA6 Fallo contenido | Proceso por servicio; el núcleo nunca ejecuta código del servicio; tiempos límite y `binderDied`; reenlace en segundo plano que no bloquea pedidos | `SupervisorTest`; escenario fallar a–d: I7 = I8 = 100 % |

## 5. Línea base (O₁)

`linea-base/` implementa **la misma funcionalidad** (Anexo H) con la práctica habitual de
modularización de Android: un proyecto, `:app` + `:core` + un `:feature:*` por servicio.

| Aspecto | Línea base (O₁) | Modelo (O₂) |
|---|---|---|
| Integración de un servicio | `include` en `settings`, dependencia en `app/build.gradle.kts`, pantalla y tarjeta en `MainActivity`, cableado en `LineaBaseApp` | Instalar su APK |
| Comunicación AlquilaYa → Calendario | Llamada directa cableada en `:app` (`alquilaYa.alAgendar = { calendario.agregarVisita(...) }`) | Evento del contrato a través de E6 |
| Datos del estudiante | `:core` (`Institucion`) entregado a cada módulo | Ámbitos declarados + consentimiento (E5) |
| Fallos | Mismo proceso: una excepción no controlada termina toda la app | Proceso propio: el núcleo marca el servicio como no disponible |

Los parches de `pruebas/linea-base/retirar_<caso>.patch` contienen exactamente lo que hay que tocar
fuera del módulo para retirar cada servicio (10, 41 y 20 líneas en `main`, sin contar los ganchos de
prueba): es el valor de I1/I2 de O₁ frente al 0 esperado en O₂.

## 6. Instrumentación

- Registro de mediciones: una línea JSON por evento en Logcat con la etiqueta `MEDICION` y el reloj
  monotónico (`BitacoraLogcat`, `Medicion` en la línea base). Nunca incluye datos personales.
- Ganchos de prueba solo en la variante *debug* (`src/debug/`), protegidos con el permiso `DUMP`:
  `ReceptorDeFallos` (modos excepción / sin respuesta / sin red), `ReceptorSondeo` (I7, I8) y
  `ReceptorPublicar` (comunicar). Ver `pruebas/README.md`.
