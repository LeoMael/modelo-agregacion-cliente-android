# Entorno de medición en Windows (Git Bash)

Versión para Windows de `../entorno/` (que sigue siendo la de Linux, sin cambios). Se ejecuta en
**Git Bash** (viene con Git para Windows). Los escenarios de `../escenarios/` y las métricas de
`../metricas/` son **los mismos** y no se modifican: esta carpeta solo prepara el entorno para que
funcionen en Windows. Los resultados tienen el mismo formato que en Linux.

| Archivo | Qué hace |
|---|---|
| `config.sh` | Fija lo que cambia en Windows y carga `../entorno/config.sh` (AVD, imagen, claves). |
| `bin/python3` | En Git Bash `python3` es el atajo de la Tienda: este lo reemplaza por el Python real (`$PYTHON`). |
| `preparar.sh` | Como el de Linux: finales de línea, WHPX, disco, RAM, herramientas, SDK, AVD, claves, compilación, VPS. |
| `emulador.sh` | Arranca `tesis_api35` sin ventana con WHPX (`-accel on`) o lo detiene (`emulador.sh detener`). |
| `medir_todo.sh` | Experimento completo y reanudable, igual que el de Linux (llama a los mismos escenarios). |
| `ejecutar.sh` | Corre un escenario o una métrica a mano con el entorno cargado. |
| `medir.bat` | Lanzador con doble clic: abre Git Bash, ejecuta `medir_todo.sh` e impide que Windows se suspenda mientras dura. |
| `mantener_despierto.ps1` | Lo usa `medir.bat`: pide «sin suspensión» con `SetThreadExecutionState` mientras la medición dura. |

## Pasos

```bash
cd 06_prototipo
pruebas/entorno_windows/preparar.sh        # se puede repetir sin riesgo
pruebas/entorno_windows/medir_todo.sh      # emulador + O₁ + O₂ + análisis (unas 4 h; reservar 5 h)
```

Antes: claves en `..\claves_prototipo\` junto a la carpeta del repositorio (o `CLAVES_PROTOTIPO=`)
y red sin inspección de HTTPS (casa o datos del celular).

### Dejarla corriendo: `medir.bat`

En lugar del segundo comando se puede hacer **doble clic en `medir.bat`** (en el Explorador:
`06_prototipo\pruebas\entorno_windows\`). Hace lo mismo que `medir_todo.sh` y además:

- busca el `bash.exe` de Git para Windows y ejecuta `medir_todo.sh` desde `06_prototipo/`;
- **impide que Windows se suspenda** mientras dura: un PowerShell en segundo plano
  (`mantener_despierto.ps1`) llama a `SetThreadExecutionState(ES_CONTINUOUS | ES_SYSTEM_REQUIRED)`.
  No cambia la configuración de energía: el pedido termina cuando acaba la medición o se cierra la
  ventana, y la pantalla sí puede apagarse;
- al final deja la ventana abierta con el resumen (dónde quedaron los resultados y el siguiente paso).

Es **reanudable** igual que `medir_todo.sh`: si se corta, se vuelve a abrir y salta las series
completas. Desde `cmd` acepta los mismos argumentos (`medir.bat modelo`) y las mismas variables
(`set REPETICIONES=...` antes de llamarlo). La medición exige `nucleo-host/` y `linea-base/` sin
cambios sin confirmar (commit antes de lanzarla). Checklist previa y qué hacer al terminar:
[`notas/medicion_en_pc.md`](../../../notas/medicion_en_pc.md#lanzar-la-medición).

Una serie suelta: `pruebas/entorno_windows/ejecutar.sh pruebas/escenarios/comunicar.sh linea-base`.

## Diferencias con Linux

- **Finales de línea.** Con `core.autocrlf=true`, git saca los `.sh`, `.py` y `.patch` con CRLF y bash
  y `patch` fallan. `preparar.sh` fija `core.autocrlf=input` **solo en este clon** y pasa a LF los
  archivos de `06_prototipo/` cuyo contenido es el registrado (no cambia nada en git).
- **Aceleración:** WHPX (Plataforma del hipervisor de Windows) en lugar de KVM.
- **Rutas:** en formato mixto (`C:/Users/...`) para que las entiendan bash, Gradle, Java y adb.
  `local.properties` y `firma.properties` se escriben así.
- **No instala programas de Windows:** si falta el JDK 21 o Python, `preparar.sh` dice el comando
  `winget` y se detiene. Encuentra el JDK de Android Studio (`jbr`) y el SDK en `%LOCALAPPDATA%\Android\Sdk`.
- `adb` en Windows termina las líneas con `\r\n`: los scripts de esta carpeta lo quitan donde comparan.
