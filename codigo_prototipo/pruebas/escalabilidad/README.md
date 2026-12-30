# Prueba de escalabilidad (escenario «escalar»)

Ampliación de la evaluación (OE4, métricas complementarias): **cuántos servicios soporta la aplicación
base y qué recursos necesita el dispositivo**, con N = 1 a 50 servicios y en cuatro perfiles de RAM
(2,5, 3, 4 y 8 GB). No interviene en la contrastación de las hipótesis; describe el costo y el límite
práctico del modelo. Propuesta de texto para los Cap. III y IV: [`propuesta_tesis.md`](propuesta_tesis.md).

Se mide con **el mismo APK del núcleo de la medición principal** (commit `4827283`, sin recompilar ni
cambiar su código): los N servicios se incorporan solo instalándolos y aprobándolos en el catálogo.
Que el núcleo escale a 50 servicios sin cambios es, además, evidencia de extensibilidad.

| Archivo | Qué hace |
|---|---|
| `config.sh` | Niveles, perfiles, repeticiones, tiempos de la ventana de reposo y rutas. Carga `../entorno_windows/config.sh` (o `../entorno/config.sh` en Linux). |
| `generar_sinteticos.sh` | Crea la clave del «publicador sintético» (fuera de git), genera 50 servicios a partir de Calendario académico (un *product flavor* por paquete `edu.ejemplo.sintetico.sNN`, con su manifiesto), los compila (≈ 3 min) y escribe `catalogo/catalogo_escalabilidad.json`. |
| `preparar_avd.sh` | Crea `esc_api35_2_5g`, `_3g`, `_4g` y `_8g`: copia de `tesis_api35` (Pixel 6, API 35, 4 núcleos, 6 GB de datos) que solo cambia `hw.ramSize`. `tesis_api35` no se toca. |
| `medir_escalabilidad.sh` | Experimento completo y **reanudable** (como `medir_todo.sh`): por perfil, arranca su AVD, prepara el dispositivo y mide cada nivel N. |
| `medir_escalabilidad.bat` | Lanzador con doble clic o por WMI; impide que Windows se suspenda (usa `../entorno_windows/mantener_despierto.ps1`). |
| `analizar_escalabilidad.py` | Ciclos → `ciclos.csv`, `resumen.csv` (media, DE, mín., máx., IC 95 %), `saturacion.csv` y `figuras/*.png`. |
| `catalogo/vps_catalogo.sh` | `agregar` / `quitar` / `estado` de las entradas sintéticas en el catálogo del VPS (con respaldo fechado y comprobación). |
| `piloto/` | Piloto: 3 GB, N = 1, 5 y 10, 1 + 3 ciclos por nivel. |

`_generado/` (proyecto, APK, archivos temporales) y `resultados/` no se suben a git hasta terminar.

## Pasos

```bash
cd 06_prototipo
pruebas/escalabilidad/generar_sinteticos.sh      # una vez (clave + 50 APK + catálogo)
pruebas/escalabilidad/preparar_avd.sh            # una vez (cuatro AVD)
pruebas/escalabilidad/catalogo/vps_catalogo.sh agregar   # opcional, ver «Catálogo»
pruebas/escalabilidad/medir_escalabilidad.sh     # o doble clic en medir_escalabilidad.bat
```

Requisitos: los de `../entorno_windows/` (`preparar.sh` en verde: JDK 21, SDK, APK del núcleo y de
AlquilaYa compilados con las claves reales) y `nucleo-host/` sin cambios sin confirmar. Al terminar,
`catalogo/vps_catalogo.sh quitar` deja el catálogo del VPS como estaba.

## Diseño

**Servicios sintéticos.** Cada uno es Calendario académico con otro `applicationId` y otro manifiesto
(nombre «Sintético NN», punto de extensión `menu`, suscrito a `alquilaya.visita.agendada`, sin red ni
ámbitos), firmado con la clave sintética y con la `HUELLA_NUCLEO` real. El código Kotlin no cambia. El
publicador del evento es AlquilaYa (real). Con N sintéticos, el núcleo registra **N + 1 servicios**.

**Niveles y perfiles.** N ∈ {1, 5, 10, 20, 30, 40, 50} en ascenso (se instala solo la diferencia
con `adb install-multi-package`) × perfiles de 2,5, 3, 4 y 8 GB. Solo cambia la RAM; los núcleos de
CPU, la imagen, la pantalla, el disco y el montón de ART (576 MB) son los de `tesis_api35`. Cada perfil
empieza con los datos del AVD borrados (`-wipe-data`). **No hay perfil de 2 GB:** el emulador 37.2.13
con la imagen API 35 eleva cualquier valor menor a 2560 MB («Increasing RAM size to 2560MB»), también
con una pantalla de 720 × 1600, y no admite parámetros del kernel para limitarla. Todos los perfiles
tienen además el *swap* comprimido en RAM (zram) que trae la imagen.

**Ciclo** (1 de calentamiento, descartado, y 10 medidos por nivel). Cada ciclo empieza en frío:

1. `am force-stop` del núcleo, de AlquilaYa y de los N sintéticos; se comprueba que no quede ningún
   proceso del modelo (si queda alguno, el ciclo es inválido y se repite).
2. **Descubrimiento**: se abre la app base (`am start -W`); `descubrimiento_inicio → descubrimiento_fin`
   (reloj monotónico del dispositivo) del primer descubrimiento que registra los N + 1.
3. **Activación**: sondeo `ESTADO` (gancho `ReceptorSondeo`) a los N + 1; enlaza los procesos en frío.
4. **Evento**: AlquilaYa publica `alquilaya.visita.agendada` (gancho `ReceptorPublicar`); latencia
   `evento_publicado` (núcleo) → `evento_recibido` de cada sintético: media, mediana y máximo.
5. **Reposo**: 10 s de asentamiento y una ventana de 15 s (`ASENTAR_S`, `VENTANA_S`; el piloto usó
   15 s y 20 s) con la CPU de cada proceso (`/proc/<pid>/stat`)
   y del sistema (`/proc/stat`), su `oom_score_adj` y `batterystats` (batería desenchufada y contadores a cero).
   La ventana la cronometra `top -b -d 15 -n 2`, que deja el proceso ajeno al modelo con más CPU
   (`cpu_ajena_principal`), para explicar los picos de actividad del sistema.
6. **Memoria**: `dumpsys meminfo` global (PSS de cada proceso, RAM libre, usada y perdida) y `/proc/meminfo`.
7. **Recuperación**: segundo sondeo; si el *low memory killer* mató algún servicio, el núcleo lo vuelve a
   enlazar (el ciclo de vida registra `servicio_no_disponible`, `reintento_programado` y `reenlace`).
8. **Registro del sistema**: `lowmemorykiller`, `am_kill` (sin los *force-stop* propios), `am_proc_died`,
   `am_anr` y `am_crash`.

Esperas máximas: 60 s para el descubrimiento, 45 s por sondeo y 30 s para el evento. Una espera agotada
es un resultado, no se repite. Con `PARAR_AL_SATURAR=1` (por defecto), si en al menos la mitad de los
ciclos de un nivel el descubrimiento no registra a los N + 1, el evento no llega o el segundo sondeo no
se completa, los niveles mayores de ese perfil no se miden (`no_medido.json`). Un sondeo en frío lento
no detiene el perfil, para no perder la memoria de los niveles altos.

**Invalidez** (falla del instrumento, se repite el ciclo): la de `pruebas/README.md` §4 (adb
desconectado, marcas perdidas, búfer de logcat desbordado, VPS caído en modo `vps`) más
`estado_inicial_no_frio`.

**Saturación** (criterios fijados antes de medir; `saturacion.csv` da el primer N de cada uno):
S1, fallo funcional (registro incompleto, evento no entregado a los N o segundo sondeo incompleto);
S2, el *low memory killer* mata algún proceso del modelo; S3, ANR o caída de un proceso del modelo;
S4, lentitud: algún pedido del sondeo en frío no se responde dentro del tiempo límite local del
contrato (3 s), o el descubrimiento o la latencia del evento al último suscriptor lo superan en media.
El punto de saturación del perfil es el menor N que cumple alguno.

**Batería.** No es medible en el emulador: su `power_profile` es genérico (capacidad de 1000 mAh,
consumo calculado de 0 mAh y ninguna app con estimación en el piloto). Se registra igual
(`bateria.txt`) como evidencia y se reporta la CPU, que es la variable de la que el modelo de energía
de Android deriva el consumo de las apps.

### Catálogo: dos modos (`CATALOGO=auto|vps|local`)

El núcleo descarga el catálogo de `URL_VPS` (constante de compilación, `BuildConfig.URL_VPS`) en cada
descubrimiento; la variante debug no tiene un gancho ni una propiedad para cambiarla, y el TLS con
certificados del sistema impide redirigirla con `adb reverse` o con un proxy. Hay dos vías sin cambiar
el código del núcleo:

- **`vps` (preferida).** Las 50 entradas sintéticas se agregan al catálogo publicado
  (`catalogo/vps_catalogo.sh agregar`). El núcleo las descarga como en el uso real. Es lo que mide el
  descubrimiento tal como lo hace el modelo. `auto` elige este modo si el VPS ya publica las entradas.
- **`local` (piloto).** Se usa el respaldo sin conexión del propio núcleo (ADR-007, punto 5): si la
  descarga falla, usa la última copia válida guardada en `shared_prefs/catalogo.xml`. El script
  bloquea la red **solo del núcleo** (`cmd connectivity set-package-networking-enabled false`,
  cortafuegos de Android) y escribe esa copia con `run-as` (el APK debug es *debuggable*). El
  descubrimiento no incluye la descarga (≈ 100 ms casi constantes con N: en una prueba suelta, con
  1–2 servicios, fue de unos 240 ms con descarga y de unos 145 ms sin ella). La red se devuelve al terminar.

### Sesión

Como en la medición principal, cada perfil empieza con la sesión iniciada (`ana`, con
`../entorno/iniciar_sesion.py`), que necesita el VPS. En modo `local`, si el VPS no responde, el perfil
se mide **sin sesión** (la app base queda en su pantalla de inicio de sesión, sin la lista de servicios)
y queda anotado (`sesion` en `perfil.json` y en cada `meta.json`); `EXIGIR_SESION=1` lo impide. Un
perfil no puede reanudarse con un estado de sesión distinto del que tenía. Para la corrida completa,
conviene el VPS en línea y la sesión iniciada en los cuatro perfiles.

## Duración estimada

Del piloto (2026-11-18, 3 GB, N = 1, 5 y 10): preparar un perfil tomó unos 6 min (arranque con datos
borrados en 50 s, hasta 5 min de espera a que el sistema quede en reposo, sesión y catálogo) y cada ciclo
unos 50–60 s con N ≤ 10, instalaciones incluidas. Para N = 20–50 se estiman 70–90 s por ciclo (más
procesos que detener, activar y leer). Con los tiempos de reposo actuales (10 s + 15 s, 10 s menos por
ciclo que en el piloto):

| Parte | Por perfil | 4 perfiles |
|---|---|---|
| Preparación (arranque, reposo, sesión, catálogo) | ≈ 7 min | ≈ 28 min |
| N = 1, 5, 10: 3 × 11 ciclos × ≈ 45 s | ≈ 25 min | ≈ 1 h 40 min |
| N = 20–50: 4 × 11 ciclos × ≈ 70 s | ≈ 51 min | ≈ 3 h 25 min |
| Instalaciones y espera de reposo entre niveles | ≈ 6 min | ≈ 24 min |
| **Total** | **≈ 1 h 30 min** | **≈ 6 h** (reservar 7 h 30 min) |

Con 10 ciclos medidos por nivel (el valor por defecto desde el 2026-11-19). El diseño inicial usaba 5
(≈ 3 h 40 min); se subió a 10 para estrechar el intervalo de confianza de las medias.

Un perfil que satura (S1 en la mitad de los ciclos) deja de medir sus niveles mayores y dura menos.
