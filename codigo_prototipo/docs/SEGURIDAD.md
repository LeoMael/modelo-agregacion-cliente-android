# Seguridad del prototipo

Qué se protege, de quién, con qué mecanismo y qué riesgos se aceptan conscientemente. El prototipo usa
**datos ficticios** (ADR-002), pero los mecanismos son los de un despliegue real, porque la tesis
afirma que el modelo integra servicios de terceros sin dar acceso indebido a los datos del estudiante.

## 1. Activos y actores

| Activo | Dónde vive |
|---|---|
| Sesión del estudiante y clave de seudónimos | almacenamiento privado del núcleo (`AlmacenSesion`) |
| Datos del aula y de identidad | VPS (sistemas simulados de la institución) |
| Decisiones de consentimiento | almacenamiento privado del núcleo |
| Clave privada de firma de los JWT | volumen `secretos` del VPS (`clave-firma.jwk`, permisos 600) |
| Claves de firma de las apps (núcleo y cada publicador) | máquina de cada publicador (nunca en el repositorio) |

Actores: el estudiante; la institución (opera núcleo, catálogo y VPS); publicadores institucionales y
**de terceros** (AlquilaYa); y un **atacante** que puede instalar apps en el dispositivo o escuchar la red.

## 2. Amenazas y mitigaciones

| # | Amenaza | Mitigación | Dónde |
|---|---|---|---|
| A1 | Una app no aprobada se presenta como servicio (o usa el paquete de uno aprobado) | El núcleo solo registra servicios cuyo **paquete y huella SHA-256 del certificado** figuran como aprobados en el catálogo; lo comprueba al descubrir y **en cada mensaje** (`sendingUid` → paquete → huella) | `Registro`, `Catalogo.aprueba`, `CapacidadesService`, `Huellas` |
| A2 | Una app se hace pasar por el núcleo ante un servicio | El servicio verifica `sendingUid` → paquete `edu.ejemplo.nucleo` → huella publicada. Sin huella configurada, **solo la variante debug** acepta (C10) | `VerificadorNucleo` |
| A3 | Un servicio obtiene datos que no declaró o sin permiso del estudiante | Broker: aprobado → ámbito conocido → **declarado** → **consentimiento** → datos. El consentimiento lo decide el estudiante en una pantalla del núcleo que identifica al llamador con `getCallingActivity()` | `Broker`, `ConsentimientoActivity` |
| A4 | Dos servicios cruzan sus datos para perfilar al estudiante | **Seudónimo distinto por servicio** (HMAC-SHA256 con clave por estudiante); el bus no revela quién publica un evento | `Seudonimo`, `Seudonimos`, `BusDeEventos` |
| A5 | Un servicio reutiliza ante otro servidor el token que recibió | JWT RS256 con `aud` = paquete del servicio, `iss` fijo, `exp` 5 min, `jti`; el servidor del servicio verifica firma (JWKS), emisor, audiencia y vigencia. Solo se emiten tokens para audiencias **aprobadas** | `EmisorDeTokens`, `VerificadorDeTokens`, `/identidad/token` |
| A6 | Escucha o alteración en la red | Solo HTTPS (`cleartextTrafficPermitted="false"`), TLS de Let's Encrypt en Caddy, redirección 80→443 y HSTS. El puerto del servidor (8080) no se publica fuera de Docker | `network_security_config.xml`, `Caddyfile`, `docker-compose.yml` |
| A7 | Robo de la clave de firma de los JWT | Se genera en el VPS, vive en un volumen propio con permisos 600, el contenedor corre sin privilegios (UID 10001) y **el JWKS publicado solo trae la parte pública** (lo comprueba `ServidorTest`) | `Seguridad.kt`, `Dockerfile` |
| A8 | Los ganchos de prueba se usan para provocar fallos en una app publicada | Solo existen en `src/debug/`; los receptores exigen el permiso `android.permission.DUMP` (solo shell de adb y sistema). La variante release no los incluye | `ReceptorDeFallos`, `ReceptorSondeo`, `ReceptorPublicar` |
| A9 | Fuga de datos personales por los registros | La bitácora `MEDICION` solo registra eventos, paquetes, códigos y tiempos; nunca nombres, tokens ni seudónimos completos | `BitacoraLogcat`, `Medicion` |
| A10 | Copia de seguridad que extrae la sesión | `android:allowBackup="false"` en todas las apps | manifiestos |
| A11 | Un servicio retirado conserva permisos | Al desinstalarse, el núcleo **olvida sus consentimientos** y cierra su conexión (ADR-007, punto 5) | `Contenedor.alRetirar` |
| A12 | Catálogo no disponible o alterado | Se descarga por HTTPS; si falla, se usa la **última copia válida** guardada; nunca se aprueba por omisión | `Registro.obtenerCatalogo` |

## 3. Riesgos aceptados (y por qué)

| Riesgo | Por qué se acepta en el prototipo | En un despliegue real |
|---|---|---|
| `/biblioteca/prestamos/{seudonimo}` no exige token | Es el nivel **L1-local** (ADR-005): el seudónimo es un valor de 256 bits que solo conocen el dispositivo del estudiante y el servidor | Subir a L1-verificable (token con audiencia) si los datos lo justifican |
| La sesión y la clave de seudónimos se guardan en `SharedPreferences` privadas | El sistema operativo aísla los datos por UID; los datos son ficticios | Cifrarlas con Android Keystore (`EncryptedSharedPreferences` o equivalente) |
| `/auth/login` sin límite de intentos | Simula el inicio de sesión institucional, que está fuera del alcance | Lo provee el sistema de identidad de la institución |
| El catálogo no está firmado (solo TLS) | TLS ya autentica al VPS; el catálogo lo publica la misma institución | Firmar el catálogo para poder distribuirlo por otros canales |

## 4. Claves y huellas: procedimiento

Ninguna clave va al repositorio (`.gitignore` excluye `*.jks`, `*.keystore`, `firma.properties`,
`.env`, `*.jwk`).

**1. Clave de firma de cada app** (una para el núcleo y una por publicador; AlquilaYa debe tener una
distinta de la institucional, para que el caso de terceros sea real):

```bash
keytool -genkeypair -v -keystore nucleo.jks -alias nucleo -keyalg RSA -keysize 3072 -validity 10000
keytool -list -v -keystore nucleo.jks -alias nucleo | grep SHA256   # huella SHA-256
```

**2. `firma.properties`** en la raíz del proyecto de esa app (`nucleo-host/`, `servicios/<caso>/`):

```properties
archivo=nucleo.jks
clave=<contraseña del almacén>
alias=nucleo
clave_alias=<contraseña de la clave>
```

**3. Publicar las huellas:**
- la del **núcleo** en `contrato/PROTOCOLO.md` §10 y en `HUELLA_NUCLEO` de cada servicio
  (`servicios/<caso>/app/build.gradle.kts`, formato `AA:BB:...` en mayúsculas);
- la de **cada servicio** en el catálogo (`vps/config/catalogo.json`, campo `huellas_sha256`).

**4. Secretos del VPS:** `CLAVE_SEUDONIMOS_B64` en `vps/.env` (`openssl rand -base64 32`); la clave de
los JWT se genera sola al primer arranque en el volumen `secretos` (respaldarla: si se pierde, los
tokens vigentes dejan de verificarse y basta con volver a pedirlos).

## 5. Verificaciones automáticas relacionadas

| Prueba | Qué comprueba |
|---|---|
| `nucleo-host` · `BrokerTest`, `RegistroTest`, `CatalogoTest` | orden de verificaciones del broker; rechazo por huella, por versión y por manifiesto; última copia del catálogo |
| `nucleo-host` · `SeudonimoTest` + `vps` · `ServidorTest` (vector compartido) | el núcleo y el servidor calculan el mismo seudónimo; servicios distintos reciben valores distintos |
| `vps` · `ServidorTest` | audiencias no aprobadas, tokens falsificados, vencidos o de otra audiencia rechazados; JWKS sin parte privada; aislamiento de datos entre estudiantes |
| `kit/host-pruebas` | violaciones del contrato del lado del servicio (manual, durante el desarrollo) |
