# Plan de trabajo para poner en marcha el prototipo y medir

Orden recomendado. Cada paso dice qué hacer, con qué y cómo saber que quedó bien.

| # | Paso | Cómo | Listo cuando |
|---|---|---|---|
| 0 | Aprobar la ADR-007 | Revisar `04_arquitectura/decisiones/ADR-007_…md` y cambiar su estado a ACEPTADA | Estado ✅ ACEPTADA; luego actualizar el Anexo C a v0.2 |
| 1 | Preparar la máquina | Android Studio (incluye el SDK y JDK 17+), un emulador API 30+ o un teléfono con depuración USB | `adb devices` lista el dispositivo |
| 2 | Generar claves | `docs/SEGURIDAD.md` §4: núcleo, Biblioteca y Calendario (institucionales), AlquilaYa (otra clave) | Cuatro `.jks` fuera del repositorio y sus huellas anotadas |
| 3 | Desplegar el VPS | `vps/README.md` | `curl https://<dominio>/salud` → `ok` |
| 4 | Completar configuración | Huellas en `vps/config/catalogo.json` y `HUELLA_NUCLEO`; dominio en `URL_VPS` / `URL_SERVIDOR`; huella del núcleo en `contrato/PROTOCOLO.md` §10 | `docker compose restart servidor` y catálogo visible en `/catalogo.json` |
| 5 | Compilar | Abrir cada carpeta en Android Studio (o `./gradlew :app:assembleDebug`): `nucleo-host`, `servicios/*`, `linea-base` | APK debug de las cinco apps |
| 6 | Prueba de humo del modelo | Instalar núcleo → iniciar sesión (`ana`/`ana1234`) → instalar los tres servicios → ver menú y tarjetas → abrir Biblioteca (pide consentimiento) → AlquilaYa agenda visita → aparece en Calendario | Todo funciona y `adb logcat -s MEDICION` muestra los eventos |
| 7 | Prueba de humo de la línea base | Desinstalar el núcleo y los servicios; instalar `linea-base`; repetir el recorrido | Misma funcionalidad |
| 8 | Medir O₁ y O₂ | `pruebas/README.md` (`./todo.sh linea-base`, luego `./todo.sh modelo`) | `pruebas/resultados/resumen.csv` completo |
| 9 | Indicadores estáticos | `python3 pruebas/metricas/estaticas.py` y `./gradlew test -PsoloJvm=true` en `nucleo-host` | `estaticas.json` (I4, I9) y pruebas en verde |
| 10 | Redactar resultados | Llenar 4.3 y 4.4 del borrador con `resumen.csv` y la contrastación de HE1–HE3 | Cap. IV completo |

## Si algo falla en la prueba de humo

| Síntoma | Causa probable | Qué revisar |
|---|---|---|
| El servicio no aparece en el menú | No aprobado en el catálogo (paquete o huella) o manifiesto inválido | Sección «Servicios rechazados» de la app base; `python3 kit/validar_manifiesto.py` |
| Todas las respuestas del núcleo se ignoran en el servicio | `HUELLA_NUCLEO` distinta de la huella real del núcleo | `keytool -list -v` del `.jks` del núcleo |
| `SIN_CONEXION` en todo | Dominio mal escrito o sin TLS válido | `curl https://<dominio>/salud` desde el teléfono (navegador) |
| AlquilaYa: «no aceptó la credencial» | El servidor se reinició sin clave persistente (`RUTA_CLAVE_JWK`) entre la emisión y el uso del token, o pasaron más de 5 min | En Compose la clave persiste en el volumen `secretos`; volver a agendar |
| El servicio funciona solo en debug | Falta configurar `HUELLA_NUCLEO` (C10) | `servicios/<caso>/app/build.gradle.kts` |

## Lo que ya está verificado y lo que no (al 2026-10-16)

| Parte | Estado |
|---|---|
| Lógica del núcleo (E3–E6, `:protocolo`, `:aula`) y reglas de arquitectura | ✅ compila y pasa 60 pruebas (`./gradlew test -PsoloJvm=true`) |
| Servidor simulado | ✅ compila y pasa 9 pruebas; imagen Docker y Compose con Caddy probados en local |
| Código Android sin interfaz (adaptadores del núcleo, `ContratoService`, clientes, ganchos de prueba, `:core` y módulos de la línea base, anfitrión del kit) | ✅ compila contra la API 35 real (`android-all` de Robolectric), sin advertencias, con *stubs* solo para `BuildConfig` y `ContextCompat` |
| XML de Android (manifiestos, recursos) | ✅ bien formados; todo componente con `intent-filter` declara `exported`; todo receptor exportado exige permiso |
| Pantallas Compose y compilación con AGP | ⚠️ **no compiladas**: el entorno de desarrollo no tiene acceso al repositorio Maven de Google. Se compilan en el paso 5 |
| Scripts de escenarios | ✅ sintaxis y flujo ensayados con un `adb` simulado; ⚠️ falta el ensayo con dispositivo (paso 8) |
| Analizador de métricas | ✅ 19 pruebas con registros sintéticos (analizar.py y estaticas.py) |
| Parches de la línea base | ✅ se aplican y se deshacen limpiamente con `patch -p1` |
