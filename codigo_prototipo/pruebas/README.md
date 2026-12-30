# Pruebas del prototipo (objetivo específico 4)

Ejecución de los escenarios de la Tabla 3.x sobre la **línea base (O₁)** y el **modelo (O₂)**, y
cálculo de los indicadores I1–I9 (Cap. III, secciones 3.8–3.10).

```
pruebas/
├── escenarios/   scripts adb: incorporar, retirar, comunicar, reposo, fallar, todo (+ comun.sh)
├── linea-base/   parches que retiran cada módulo de la línea base (I1/I2 de O₁)
├── metricas/     analizar.py (registros → fichas y resumen), estaticas.py (I4, I9, RA3),
│                 graficos.py (diagramas de caja O₁ vs O₂) y sus pruebas
├── fichas/       plantilla de la ficha del Anexo E
└── resultados/   (se crea al ejecutar) una carpeta por serie con serie.json y una por ejecución
                  con meta.json y medicion.log
```

## 1. Preparación (una vez)

1. Servidor simulado desplegado y accesible por HTTPS (`../vps/README.md`); `URL_VPS/salud` → `ok`.
   Los scripts toman `URL_VPS` de `nucleo-host/app/build.gradle.kts` (o de la variable de entorno).
2. Dispositivo o emulador Android 11+ (API 30+) conectado por `adb`, con la pantalla desbloqueada,
   sin otras apps abiertas, modo avión desactivado y la misma red en todas las sesiones.
3. **Confirmar (commit) todo cambio en `nucleo-host/` y `linea-base/`**, incluido el dominio en
   `URL_VPS`. Cada serie aborta si `git status --porcelain` no está vacío en esas carpetas: I1/I2 se
   miden contra el commit registrado al iniciar la serie y un cambio sin confirmar se contaría como
   modificación del núcleo (refutaría HE1 por un artefacto de la medición).
4. Compilar las variantes **debug** (incluyen los ganchos de prueba, protegidos con el permiso
   `DUMP`, que solo tiene el shell de adb):

   ```bash
   (cd nucleo-host && ./gradlew :app:assembleDebug)
   for s in biblioteca calendario alquilaya; do (cd servicios/$s && ./gradlew :app:assembleDebug); done
   (cd linea-base && ./gradlew :app:assembleDebug)
   ```
5. Anotar en la bitácora el modelo del dispositivo, la versión de Android y los *commits* (también
   quedan en `serie.json` de cada serie).
6. Las dos configuraciones no se instalan a la vez. **Orden fijo: primero toda la serie de O₁
   (línea base) y luego toda la de O₂ (modelo)**, desinstalando la otra antes de empezar.

## 2. Ejecución

```bash
cd pruebas/escenarios
./todo.sh linea-base     # 1.º: O₁
./todo.sh modelo         # 2.º: O₂
```

O por partes: `./incorporar.sh modelo biblioteca`, `./comunicar.sh linea-base`,
`./fallar.sh modelo alquilaya b`, etc. Cada script es una **serie** (configuración × escenario ×
caso): al empezar comprueba el árbol de git, amplía el búfer de logcat (`adb logcat -G 16M`), anota el
commit en `serie.json` y se niega a escribir sobre una serie que ya tenga resultados.

Cada serie hace **5 ejecuciones de calentamiento y 30 medidas** (`CALENTAMIENTO=` y `REPETICIONES=`).
Las de calentamiento **se registran** (carpeta `NN.calentamiento`, código con `C`, p. ej.
`E-O2-incorporar-biblioteca-C03`) **y se descartan**: no aparecen en `fichas.csv` ni en el resumen.

| Escenario | Qué hace el script | Indicadores |
|---|---|---|
| incorporar | O₂: `adb install` del servicio con la app base abierta. O₁: deshace el parche del módulo, recompila e instala | I1, I3, tiempos |
| retirar | O₂: `pm uninstall`. O₁: aplica el parche, recompila e instala | I2, tiempos |
| comunicar | Publica `alquilaya.visita.agendada` (gancho de prueba) y espera la recepción en Calendario | I6, tiempo |
| fallar a–d | (a) `am force-stop`, (b) excepción, (c) sin respuesta, (d) sin red; luego sondea la app base y los demás | I7, I8 |
| reposo | Sondea los tres servicios y lee la memoria PSS de cada proceso (`dumpsys meminfo`) | tiempo de respuesta y memoria (complementarias) |

I4, I9 y RA3 son estáticos: no los mide ningún escenario, sino `metricas/estaticas.py`.

### Total de ejecuciones por configuración

| Escenario | Series (casos) | Medidas (× 30) | Calentamiento (× 5) |
|---|---|---|---|
| incorporar | 3 | 90 | 15 |
| retirar | 3 | 90 | 15 |
| comunicar | 1 (AlquilaYa → Calendario) | 30 | 5 |
| fallar a–d | 11 (4 tipos × 3 casos, sin calendario-d) | 330 | 55 |
| reposo | 1 (los tres servicios a la vez) | 30 | 5 |
| **Total por configuración** | **19 series** | **570** | **95** |
| **O₁ + O₂** | 38 series | **1140** | **190** |

En total se ejecutan 665 por configuración y 1330 en el experimento, más las ejecuciones inválidas
que se repitan. `fichas.csv` tiene 660 filas válidas por configuración: cada ejecución de reposo da
cuatro (una por servicio y el total).

## 3. Análisis

```bash
python3 pruebas/metricas/analizar.py      # → resultados/fichas.csv y resultados/resumen.csv
python3 pruebas/metricas/estaticas.py     # → resultados/estaticas.json (I4, I9, RA3)
python3 pruebas/metricas/graficos.py      # → resultados/figuras/*.png (diagramas de caja O₁ vs O₂)
(cd nucleo-host && ./gradlew test -PsoloJvm=true)   # pruebas de arquitectura (I4, RA1) y de la lógica
python3 -m unittest pruebas/metricas/test_analizar.py pruebas/metricas/test_estaticas.py
```

Cada ficha se identifica como **`E-[config]-[escenario]-[caso]-[NN]`**, p. ej.
`E-O1-fallar-b-biblioteca-07` (en reposo, el caso de la ficha es el servicio o `total`).

`resumen.csv` trae, por configuración, escenario y caso: `n` (ejecuciones válidas), `invalidas`,
% de éxito y, para cada medida, media, mediana, desviación estándar, mínimo, máximo e intervalo de
confianza del 95 % (t de Student), además de los indicadores:

| Columna | Qué es |
|---|---|
| `tiempo_*_ms` | `tiempo_ms`: comunicar y reposo, reloj monotónico del dispositivo |
| `total_host_*_ms` | `tiempo_total_host_ms`: incorporar y retirar, **O₁ y O₂**, reloj de pared del host desde el inicio de la acción hasta la disponibilidad (O₂: el descubrimiento registró el cambio; O₁: parche + compilación + instalación terminadas). Es la medida comparable entre configuraciones |
| `descubrimiento_*_ms` | `tiempo_descubrimiento_ms`: incorporar y retirar, **solo O₂**, reloj del dispositivo, `paquete_instalado`/`paquete_retirado` → `descubrimiento_fin` |
| `memoria_*_mb` | reposo: PSS por servicio (O₂) y total |
| `I1_max_lineas`, `I2_max_lineas` | líneas cambiadas en el núcleo al incorporar / retirar |
| `I3_operativo_sin_recompilar_pct` | **solo incorporar**: % de ejecuciones en que el servicio quedó operativo (resultado Éxito: en O₂, aparece en `descubrimiento_fin.paquetes`) sin recompilar el núcleo. En O₁ es 0 por construcción |
| `I6_por_contrato_pct` | entregas registradas por el núcleo / eventos recibidos (ver alcance en §4) |
| `I7_…`, `I8_…` | % de ejecuciones de fallar con núcleo operativo / con los demás servicios operativos |

## 4. Validez de la medición

- Mismos servicios, datos, servidor, dispositivo y scripts en O₁ y O₂; solo cambia la integración.
- Los tiempos del dispositivo usan `SystemClock.elapsedRealtimeNanos()` (monotónico y común a todos
  los procesos). El tiempo del host incluye la latencia de adb y el sondeo del registro cada 0,2 s.
- Los ganchos de prueba (`src/debug`) no forman parte de la variante release ni se cuentan en I1/I2.

### Ejecuciones inválidas (criterios fijados a priori)

Una ejecución es **inválida** solo si falla el instrumento, nunca por el resultado del sistema medido:

| Causa (`causa` en meta.json) | Criterio objetivo |
|---|---|
| `adb_desconectado` | `adb get-state` ≠ `device` al terminar la ejecución |
| `registro_perdido` | falta en `medicion.log` alguna de las dos marcas MEDICION que escribe el propio script (`marca_script` de inicio y de fin, con el id de la ejecución) |
| `vps_caido` | `URL_VPS/salud` no responde `ok` al terminar. Antes de cada ejecución el script espera (sin contarla) a que adb y `/salud` respondan; si no vuelven en `ESPERA_MAX` s, aborta |
| `bufer_logcat_desbordado` | `adb logcat -b main -g` informa un consumo ≥ 90 % de la capacidad (el búfer se vacía al empezar cada ejecución y se amplía a 16 MB al empezar la serie) |
| `fallo_no_aplicado` | solo en fallar b–d: falta en `medicion.log` la evidencia de que el fallo se aplicó al servicio del caso (`modo_de_prueba` con `EXCEPCION` o `SIN_RESPUESTA`; `fallo_red_inyectado` en d). Lo comprueban `fallar.sh` (repite la ejecución) y `analizar.py` (no la cuenta) |

La inválida se conserva como `NN.invalida-K` (con `invalida: true` y la causa en `meta.json`) y se
**repite** con el mismo número; tras `MAX_INVALIDAS` (5) seguidas se aborta la serie. En `fichas.csv`
aparece marcada (`invalida = Sí`, `causa`); `analizar.py` la excluye del resumen y cuenta cuántas hubo
por grupo (`invalidas`). Un error con el instrumento sano (p. ej. el servicio no aparece, la
compilación falla o la app se cae) **es evidencia**: queda como resultado Error y no se repite.

### Alcance de cada instrumento

- **I6** solo observa el canal del contrato: compara las entregas `EVENTO` que registra el núcleo con
  los eventos que Calendario anota como recibidos en esa ejecución. No detecta un canal paralelo entre
  servicios. Por eso RA3 se verifica además **estáticamente**: `estaticas.py` informa
  `referencias_entre_servicios`, el número de veces que un servicio nombra el paquete de otro en su
  código Kotlin, cadenas, recursos, `<queries>`/AndroidManifest, manifiesto JSON o configuración de
  build (O₂), o que un módulo feature nombra el paquete o el proyecto Gradle de otro (O₁). En O₁ los
  módulos no se conocen entre sí: la comunicación AlquilaYa → Calendario la cablea `:app`
  (`LineaBaseApp.Modulos`, `alquilaYa.alAgendar → calendario.agregarVisita`), lo que se refleja en I4.
- **Fallo d (sin red)** no corta la red del dispositivo: activa la bandera `ModoDePrueba.SIN_RED`, que
  hace fallar el cliente HTTP del servicio. **Se excluye el par calendario-d** porque Calendario
  académico no usa red propia (la bandera no tendría efecto); `fallar.sh` lo rechaza.
- **Caídas repetidas (fallo b):** `fallar.sh` fija `settings put global hide_error_dialogs 1`. Con el diálogo «La app se detuvo» (Android lo muestra cuando un proceso se cae varias veces seguidas) el proceso que falló seguía vivo, con el mismo PID y el hilo principal bloqueado: I7 lo contaba como operativo y cada broadcast posterior esperaba 60 s. Además, tras dos caídas en menos de 60 s Android marca el paquete como «malo» y descarta en silencio los broadcasts de adb; en O₂, si el servicio no está en ejecución, `fallar.sh` lo abre en primer plano antes de fijar el modo (en O₁ ya lo hace `abrir_app`).
- **Fallo d en ambas configuraciones:** en O₁, `abrir_vista` abre la pantalla del módulo con la actividad de prueba `VistaModuloActivity` (en el `src/debug` de cada módulo, protegida con `DUMP`), que llama al cliente HTTP del módulo; en O₂, concede antes el consentimiento con el gancho `ReceptorConsentimiento` del núcleo y abre el servicio. En ambas, `ModoDePrueba.comprobarRed` escribe `fallo_red_inyectado` en MEDICION, lo que permite comprobar que el fallo ocurrió.