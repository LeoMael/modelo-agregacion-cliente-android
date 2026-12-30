#!/usr/bin/env bash
# Experimento completo y desatendido en Windows: O₁ (línea base) y luego O₂ (modelo), en el orden del
# Cap. III. Es ../entorno/medir_todo.sh con tres cambios: carga la configuración de Windows, arranca el
# emulador con emulador.sh de esta carpeta y llama a Python por $PYTHON. Las series las ejecutan los
# MISMOS escenarios de ../escenarios/ (sin cambios), con los mismos resultados y el mismo formato.
# Se puede reanudar: las series completas se saltan y una serie a medias se aparta a
# resultados/_incompletas/ y se repite entera.
# Uso: pruebas/entorno_windows/medir_todo.sh [linea-base|modelo|ambas]     (por defecto: ambas)
#      REPETICIONES/CALENTAMIENTO/RESULTADOS como en comun.sh.
set -euo pipefail
source "$(dirname "$0")/config.sh"
ESC="$RAIZ_PROTOTIPO/pruebas/escenarios"
export RESULTADOS="$(ruta_win "${RESULTADOS:-$RAIZ_PROTOTIPO/pruebas/resultados}")"
REPETICIONES="${REPETICIONES:-30}"; export REPETICIONES
QUE="${1:-ambas}"
BITACORA="$RESULTADOS/bitacora.txt"
mkdir -p "$RESULTADOS"
exec > >(tee -a "$BITACORA") 2>&1

[ -n "$JDK21" ] || { error "Falta el JDK 21: ejecute primero pruebas/entorno_windows/preparar.sh"; exit 1; }
[ -n "$PYTHON" ] || { error "Falta Python: ejecute primero pruebas/entorno_windows/preparar.sh"; exit 1; }
"$WIN_DIR/emulador.sh"
URL_VPS="$(grep -h 'URL_VPS' "$RAIZ_PROTOTIPO/nucleo-host/app/build.gradle.kts" | grep -o 'https\?://[^\\"]*' | head -1)"
curl -fsS --max-time 10 "${URL_VPS%/}/salud" >/dev/null 2>&1 \
  || { error "No hay HTTPS válido hacia ${URL_VPS%/} (¿servidor caído o red que intercepta HTTPS?). Ejecute preparar.sh."; exit 1; }

apk() { case "$1" in nucleo) echo "$RAIZ_PROTOTIPO/nucleo-host/app/build/outputs/apk/debug/app-debug.apk";;
        linea-base) echo "$RAIZ_PROTOTIPO/linea-base/app/build/outputs/apk/debug/app-debug.apk";;
        *) echo "$RAIZ_PROTOTIPO/servicios/$1/app/build/outputs/apk/debug/app-debug.apk";; esac; }
paquete() { case "$1" in nucleo) echo edu.ejemplo.nucleo;; linea-base) echo edu.ejemplo.lineabase;;
            biblioteca) echo edu.ejemplo.servicio.biblioteca;; calendario) echo edu.ejemplo.servicio.calendario;;
            alquilaya) echo pe.alquilaya.servicio;; esac; }
desinstalar() { local p; for a in "$@"; do p=$(paquete "$a"); "$ADB" uninstall "$p" >/dev/null 2>&1 || true; done; }
instalar() { for a in "$@"; do "$ADB" install -r "$(apk "$a")" >/dev/null; done; }

# serie <config> <escenario> <caso> <script...>: salta si está completa; aparta si está a medias.
serie() {
  local cfg="$1" esc="$2" caso="$3"; shift 3
  local dir="$RESULTADOS/$cfg/$esc/$caso"
  # «|| true»: si la carpeta aún no existe, find falla y con pipefail + set -e cortaría el script
  # (el mismo error está en ../entorno/medir_todo.sh).
  local hechas; hechas=$({ find "$dir" -maxdepth 1 -regex '.*/[0-9][0-9]' 2>/dev/null || true; } | wc -l)
  if [ "$hechas" -ge "$REPETICIONES" ]; then ok "$cfg · $esc · $caso: ya completa ($hechas)"; return 0; fi
  if [ -d "$dir" ] && [ -n "$(ls -A "$dir")" ]; then
    local aparte="$RESULTADOS/_incompletas/$(date +%Y%m%d-%H%M%S)/$cfg/$esc"
    mkdir -p "$aparte"; mv "$dir" "$aparte/"
    aviso "$cfg · $esc · $caso: estaba a medias ($hechas); se apartó a ${aparte#$RESULTADOS/} y se repite"
  fi
  echo "  → $cfg · $esc · $caso ($(date +%H:%M))"
  "$@" </dev/null
}

sesion() { "$PYTHON" "$ENTORNO_DIR/iniciar_sesion.py" "$1"; }

configuracion() {
  local cfg="$1"
  titulo "Configuración $cfg ($(date '+%F %H:%M'))"
  if [ "$cfg" = linea-base ]; then
    desinstalar nucleo biblioteca calendario alquilaya
    instalar linea-base
    sesion linea-base
  else
    desinstalar linea-base
    instalar nucleo biblioteca calendario alquilaya
    sesion nucleo
  fi
  for caso in biblioteca calendario alquilaya; do
    serie "$cfg" incorporar "$caso" "$ESC/incorporar.sh" "$cfg" "$caso"
    serie "$cfg" retirar "$caso" "$ESC/retirar.sh" "$cfg" "$caso"
  done
  # Estado completo antes de comunicar, reposo y fallar.
  if [ "$cfg" = linea-base ]; then
    (cd "$RAIZ_PROTOTIPO/linea-base" && ./gradlew -q ${GRADLE_ARGS:-} :app:assembleDebug) && instalar linea-base
    sesion linea-base
  else
    instalar biblioteca calendario alquilaya
    sesion nucleo
  fi
  serie "$cfg" comunicar alquilaya-calendario "$ESC/comunicar.sh" "$cfg"
  serie "$cfg" reposo todos "$ESC/reposo.sh" "$cfg"
  for caso in biblioteca calendario alquilaya; do
    for tipo in a b c d; do
      [ "$caso-$tipo" = calendario-d ] && continue   # Calendario no usa red (Cap. III, 3.9)
      serie "$cfg" "fallar-$tipo" "$caso" "$ESC/fallar.sh" "$cfg" "$caso" "$tipo"
    done
  done
  ok "Configuración $cfg terminada ($(date +%H:%M))"
}

case "$QUE" in
  linea-base|modelo) configuracion "$QUE" ;;
  ambas) configuracion linea-base; configuracion modelo ;;
  *) error "Uso: medir_todo.sh [linea-base|modelo|ambas]"; exit 2 ;;
esac

titulo "Análisis"
"$PYTHON" "$RAIZ_PROTOTIPO/pruebas/metricas/analizar.py" "$RESULTADOS"
"$PYTHON" "$RAIZ_PROTOTIPO/pruebas/metricas/estaticas.py" >/dev/null && ok "estaticas.json"
"$PYTHON" "$RAIZ_PROTOTIPO/pruebas/metricas/graficos.py" "$RESULTADOS" && ok "Gráficos"
ok "Resultados en ${RESULTADOS#$RAIZ_REPO/}. Avise a Claude para llevarlos a la tesis."
