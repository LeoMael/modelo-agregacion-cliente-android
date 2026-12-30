#!/usr/bin/env bash
# Funciones comunes de los escenarios (Cap. III, sección 3.10). Se cargan con: source comun.sh
# Requisitos: adb en el PATH, un único dispositivo conectado, git, python3, curl.
set -euo pipefail

RAIZ_PROTOTIPO="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
RESULTADOS="${RESULTADOS:-$RAIZ_PROTOTIPO/pruebas/resultados}"
REPETICIONES="${REPETICIONES:-30}"
CALENTAMIENTO="${CALENTAMIENTO:-5}"
ADB="${ADB:-adb}"
MAX_INVALIDAS="${MAX_INVALIDAS:-5}"   # intentos inválidos seguidos de una misma ejecución antes de abortar
ESPERA_MAX="${ESPERA_MAX:-600}"       # segundos que se espera a que vuelvan adb o el VPS antes de abortar

PAQUETE_NUCLEO="edu.ejemplo.nucleo"
PAQUETE_LINEA_BASE="edu.ejemplo.lineabase"

# APK de cada caso (variante debug). Se pueden cambiar con variables de entorno.
APK_NUCLEO="${APK_NUCLEO:-$RAIZ_PROTOTIPO/nucleo-host/app/build/outputs/apk/debug/app-debug.apk}"
APK_LINEA_BASE="${APK_LINEA_BASE:-$RAIZ_PROTOTIPO/linea-base/app/build/outputs/apk/debug/app-debug.apk}"

# Servidor simulado: el mismo URL_VPS con que se compiló el núcleo (se puede fijar por entorno).
URL_VPS="${URL_VPS:-$(grep -h 'URL_VPS' "$RAIZ_PROTOTIPO/nucleo-host/app/build.gradle.kts" 2>/dev/null \
  | grep -o 'https\?://[^\\"]*' | head -1 || true)}"

paquete_de() {
  case "$1" in
    biblioteca) echo "edu.ejemplo.servicio.biblioteca" ;;
    calendario) echo "edu.ejemplo.servicio.calendario" ;;
    alquilaya)  echo "pe.alquilaya.servicio" ;;
    *) echo "caso desconocido: $1" >&2; return 1 ;;
  esac
}

apk_de() {
  local var="APK_$(echo "$1" | tr '[:lower:]' '[:upper:]')"
  echo "${!var:-$RAIZ_PROTOTIPO/servicios/$1/app/build/outputs/apk/debug/app-debug.apk}"
}

codigo_config() { [ "$1" = linea-base ] && echo O1 || echo O2; }

# I1/I2 en O₂: líneas cambiadas en nucleo-host/ respecto del commit registrado al iniciar la serie
# ($COMMIT_SERIE), incluidos archivos nuevos sin registrar en git (cada línea cuenta como agregada).
# Como la serie solo arranca con nucleo-host/ limpio, cualquier valor > 0 es un cambio hecho durante ella.
lineas_cambiadas_nucleo() {
  local base="${1:-$COMMIT_SERIE}" cambiadas nuevas
  cambiadas=$(git -C "$RAIZ_PROTOTIPO" diff --numstat "$base" -- nucleo-host/ | awk '{s+=$1+$2} END {print s+0}')
  nuevas=$(git -C "$RAIZ_PROTOTIPO" ls-files --others --exclude-standard -- nucleo-host/ | (cd "$RAIZ_PROTOTIPO" && xargs -r cat) | wc -l)
  echo $(( cambiadas + nuevas ))
}

# Último commit que tocó la carpeta (o HEAD si aún no tiene commits propios).
commit_de() {
  local c; c="$(git -C "$RAIZ_PROTOTIPO" log -1 --format=%H -- "$1" 2>/dev/null || true)"
  echo "${c:-$(git -C "$RAIZ_PROTOTIPO" rev-parse HEAD)}"
}

pid_de() { "$ADB" shell pidof "$1" 2>/dev/null | tr -d '\r' || true; }

instalado() { "$ADB" shell pm list packages "$1" | tr -d '\r' | grep -qx "package:$1"; }

abrir_app() { "$ADB" shell am start -W -n "$1/$2" >/dev/null; }

# --- Línea base -------------------------------------------------------------------------------
# I1/I2 en O₁: líneas agregadas + eliminadas fuera del módulo del servicio (determinista). No se
# cuentan los ganchos de prueba de src/debug, que son instrumentación y tampoco cambian en O₂.
lineas_del_parche() { git apply --numstat "$1" | grep -v '/src/debug/' | awk '{s+=$1+$2} END {print s+0}'; }

# Aplica (o con -R deshace) un parche sobre linea-base/, sin depender de la ruta del repositorio.
# Si el script se interrumpe con un parche aplicado, se deshace al salir (el árbol queda como estaba).
# Un parche que no se aplica es una falla del instrumento: se aborta la serie.
PARCHE_PENDIENTE=""
aplicar_parche() {
  if [ "$1" = "-R" ]; then
    patch -s -R -p1 -d "$RAIZ_PROTOTIPO/linea-base" < "$2" || { echo "ERROR: no se pudo deshacer $2" >&2; exit 6; }
    PARCHE_PENDIENTE=""
  else
    patch -s -p1 -d "$RAIZ_PROTOTIPO/linea-base" < "$1" || { echo "ERROR: no se pudo aplicar $1" >&2; exit 6; }
    PARCHE_PENDIENTE="$1"
  fi
}
restaurar_linea_base() { [ -n "$PARCHE_PENDIENTE" ] && aplicar_parche -R "$PARCHE_PENDIENTE" || true; }
trap restaurar_linea_base EXIT

construir_e_instalar_linea_base() {
  (cd "$RAIZ_PROTOTIPO/linea-base" && ./gradlew -q ${GRADLE_ARGS:-} :app:assembleDebug) && "$ADB" install -r "$APK_LINEA_BASE" >/dev/null
}

# --- Estado del instrumento ------------------------------------------------------------------
adb_conectado() { [ "$("$ADB" get-state 2>/dev/null | tr -d '\r')" = device ]; }

vps_sano() { [ -n "$URL_VPS" ] && [ "$(curl -fsS --max-time 5 "${URL_VPS%/}/salud" 2>/dev/null)" = ok ]; }

# ¿Se llenó el búfer main de logcat durante la ejecución? (se vacía al iniciar cada registro, así
# que un consumo ≥ 90 % de la capacidad indica que logd empezó a podar líneas).
bufer_desbordado() {
  "$ADB" logcat -b main -g 2>/dev/null | tr -d '\r' | python3 -c '
import re, sys
u = {"": 1, "b": 1, "k": 1024, "kb": 1024, "kib": 1024, "m": 1 << 20, "mb": 1 << 20, "mib": 1 << 20,
     "g": 1 << 30, "gb": 1 << 30, "gib": 1 << 30}
m = re.search(r"ring buffer is\s*([\d.]+)\s*([KMG]?i?B?)\s*\(\s*([\d.]+)\s*([KMG]?i?B?)\s*consumed", sys.stdin.read(), re.I)
if not m:
    sys.exit(1)
b = lambda v, x: float(v) * u.get(x.lower(), 1)
sys.exit(0 if b(m[3], m[4]) >= 0.9 * b(m[1], m[2]) else 1)'
}

# Antes de cada ejecución: espera (sin contarla) a que haya dispositivo y a que el VPS responda.
esperar_instrumento() {
  if ! adb_conectado; then
    echo "Esperando el dispositivo (adb)…" >&2
    timeout "$ESPERA_MAX" "$ADB" wait-for-device || { echo "ERROR: el dispositivo no volvió en ${ESPERA_MAX} s." >&2; exit 4; }
  fi
  local limite=$(( $(date +%s) + ESPERA_MAX ))
  until vps_sano; do
    [ "$(date +%s)" -ge "$limite" ] && { echo "ERROR: ${URL_VPS:-(URL_VPS sin definir)}salud no responde «ok»." >&2; exit 4; }
    echo "El VPS no responde en ${URL_VPS%/}/salud; se reintenta en 10 s…" >&2
    sleep 10
  done
}

# --- Serie --------------------------------------------------------------------------------------
# Una serie empieza solo si nucleo-host/ y linea-base/ no tienen cambios sin confirmar: I1/I2 se
# miden contra el commit registrado aquí y un cambio previo se contaría como modificación del núcleo.
comprobar_arbol_limpio() {
  local sucio; sucio="$(git -C "$RAIZ_PROTOTIPO" status --porcelain -- nucleo-host linea-base)"
  if [ -n "$sucio" ]; then
    {
      echo "ERROR: hay cambios sin confirmar en nucleo-host/ o linea-base/:"
      echo "$sucio"
      echo "Confírmelos (git commit) o descártelos antes de iniciar la serie: I1/I2 se miden contra el"
      echo "commit registrado al inicio y cualquier cambio previo se contaría como modificación del núcleo."
    } >&2
    exit 3
  fi
  local otros; otros="$(git -C "$RAIZ_PROTOTIPO" status --porcelain -- servicios)"
  [ -z "$otros" ] || echo "Aviso: servicios/ tiene cambios sin confirmar; commit_servicio no los refleja." >&2
}

iniciar_serie() {      # $1 config, $2 escenario, $3 caso
  SERIE_CONFIG="$1"; SERIE_ESCENARIO="$2"; SERIE_CASO="$3"
  SERIE_DIR="$RESULTADOS/$1/$2/$3"
  comprobar_arbol_limpio
  if [ -d "$SERIE_DIR" ] && [ -n "$(ls -A "$SERIE_DIR")" ]; then
    echo "ERROR: la serie ya tiene resultados en $SERIE_DIR. Muévalos o bórrelos antes de repetirla." >&2
    exit 3
  fi
  esperar_instrumento
  "$ADB" logcat -G 16M >/dev/null 2>&1 || echo "Aviso: no se pudo ampliar el búfer de logcat a 16 MB." >&2
  COMMIT_SERIE="$(git -C "$RAIZ_PROTOTIPO" rev-parse HEAD)"
  COMMIT_NUCLEO="$(commit_de "$([ "$1" = modelo ] && echo nucleo-host || echo linea-base)")"
  mkdir -p "$SERIE_DIR"
  escribir_json "$SERIE_DIR/serie.json" config="$1" escenario="$2" caso="$3" inicio="$(date -Iseconds)" \
    commit_serie="$COMMIT_SERIE" commit_nucleo="$COMMIT_NUCLEO" url_vps="$URL_VPS" \
    repeticiones="$REPETICIONES" calentamiento="$CALENTAMIENTO" \
    dispositivo="$("$ADB" shell getprop ro.product.model 2>/dev/null | tr -d '\r')" \
    android="$("$ADB" shell getprop ro.build.version.release 2>/dev/null | tr -d '\r')"
}

# Carpeta e identificador de la ejecución en curso: E-[config]-[escenario]-[caso]-[NN]
# (las de calentamiento llevan C delante del número y su carpeta termina en .calentamiento).
nueva_ejecucion() {    # $1 n.º de repetición, $2 ¿calentamiento?
  local nn c=""; nn="$(printf '%02d' "$1")"
  DIR_EJ="$SERIE_DIR/$nn"
  if [ "$2" = true ]; then DIR_EJ="$DIR_EJ.calentamiento"; c=C; fi
  ID_EJ="E-$(codigo_config "$SERIE_CONFIG")-$SERIE_ESCENARIO-$SERIE_CASO-$c$nn"
  mkdir -p "$DIR_EJ"
}

# --- Registro de mediciones -------------------------------------------------------------
# Cada ejecución guarda su propio archivo con las líneas MEDICION de todos los procesos. El script
# escribe además dos marcas propias (inicio y fin) con el id de la ejecución: si falta alguna, el
# registro se perdió y la ejecución es inválida.
marca() { "$ADB" shell "log -p i -t MEDICION '{\"evento\":\"marca_script\",\"fase\":\"$1\",\"id\":\"$ID_EJ\"}'" >/dev/null 2>&1 || true; }
patron_marca() { echo "\"marca_script\",\"fase\":\"$1\",\"id\":\"$ID_EJ\""; }

iniciar_registro() {   # $1 = archivo de salida
  ARCHIVO_REGISTRO="$1"
  "$ADB" logcat -c
  "$ADB" logcat -v epoch -s MEDICION:I > "$1" &
  PID_LOGCAT=$!
  sleep 0.5
  marca inicio
}

terminar_registro() {
  marca fin
  esperar_linea "$ARCHIVO_REGISTRO" "$(patron_marca fin)" 5 || true
  kill "$PID_LOGCAT" 2>/dev/null || true; wait "$PID_LOGCAT" 2>/dev/null || true
}

# Espera hasta que una línea del registro cumpla una expresión de grep -E (máx. $3 s).
esperar_linea() {      # $1 = archivo, $2 = patrón, $3 = segundos
  local limite=$(( $(date +%s) + ${3:-15} ))
  while [ "$(date +%s)" -lt "$limite" ]; do
    grep -Eq "$2" "$1" && return 0
    sleep 0.2
  done
  return 1
}

# Criterios de invalidez, fijados a priori (pruebas/README.md §4). Imprime las causas separadas por
# comas, o nada si la ejecución es válida. Un error del sistema con el instrumento sano NO invalida.
causas_de_invalidez() {
  local c=() log="$DIR_EJ/medicion.log"
  if ! adb_conectado; then
    c+=(adb_desconectado)
  else
    { grep -Eq "$(patron_marca inicio)" "$log" && grep -Eq "$(patron_marca fin)" "$log"; } 2>/dev/null || c+=(registro_perdido)
    bufer_desbordado && c+=(bufer_logcat_desbordado)
  fi
  vps_sano || c+=(vps_caido)
  if declare -F causas_del_escenario >/dev/null; then   # criterio propio del escenario (p. ej. fallar.sh)
    local e; e="$(causas_del_escenario)"; [ -z "$e" ] || c+=("$e")
  fi
  local IFS=,; echo "${c[*]:-}"
}

# --- Sondeo del escenario «fallar» ---------------------------------------------------------
sondear() {            # $1 = paquete de la app base, $2 = id de la ejecución
  "$ADB" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.SONDEO \
    -n "$1/.prueba.ReceptorSondeo" --es id "$2" >/dev/null
}

# --- Metadatos de cada ejecución ------------------------------------------------------------
# Escribe (o completa, si ya existe) un JSON con pares clave=valor. Los valores numéricos y
# true/false van sin comillas; los commits y los identificadores siempre como texto.
escribir_json() {      # $1 = archivo, resto = clave=valor
  local salida="$1"; shift
  python3 - "$salida" "$@" <<'PY'
import json, os, sys
salida, pares = sys.argv[1], sys.argv[2:]
meta = json.load(open(salida, encoding="utf-8")) if os.path.exists(salida) else {}
for p in pares:
    k, _, v = p.partition("=")
    if v in ("true", "false"):
        meta[k] = v == "true"
    elif k.startswith("commit") or k in ("id", "causa"):
        meta[k] = v
    else:
        try:
            meta[k] = int(v)
        except ValueError:
            meta[k] = v
json.dump(meta, open(salida, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
PY
}
escribir_meta() { local d="$1"; shift; escribir_json "$d/meta.json" "$@"; }

# Ejecuta una repetición hasta que sea válida. Las inválidas se conservan como NN.invalida-K
# (con invalida=true y su causa en meta.json) y se repiten con el mismo número.
ejecutar_hasta_valida() {   # $1 función, $2 n.º, $3 ¿calentamiento?
  local fn="$1" n="$2" cal="$3" intento=0 estado causas
  while :; do
    nueva_ejecucion "$n" "$cal"
    esperar_instrumento
    # Dentro de un «if», set -e no corta la función: un comando que falla (p. ej. adb) no aborta la
    # serie, sino que la ejecución se juzga después con los criterios de invalidez.
    if "$fn" "$n" "$cal"; then estado=0; else estado=$?; fi
    causas="$(causas_de_invalidez)"
    escribir_meta "$DIR_EJ" config="$SERIE_CONFIG" escenario="$SERIE_ESCENARIO" caso="$SERIE_CASO" \
      repeticion="$n" calentamiento="$cal" id="$ID_EJ" commit_serie="$COMMIT_SERIE" commit_nucleo="$COMMIT_NUCLEO" \
      estado_script="$estado" invalida="$([ -n "$causas" ] && echo true || echo false)" causa="$causas"
    [ -z "$causas" ] && return 0
    intento=$(( intento + 1 ))
    mv "$DIR_EJ" "$DIR_EJ.invalida-$intento"
    echo "Ejecución $ID_EJ inválida ($causas): se repite (intento $intento de $MAX_INVALIDAS)." >&2
    [ "$intento" -ge "$MAX_INVALIDAS" ] && { echo "ERROR: demasiadas ejecuciones inválidas seguidas; se aborta." >&2; exit 5; }
  done
}

# Repite una función: primero el calentamiento (se registra y se descarta) y luego las repeticiones.
repetir() {            # $1 = función que recibe (n.º de repetición, ¿es calentamiento?)
  local i
  for i in $(seq 1 "$CALENTAMIENTO"); do ejecutar_hasta_valida "$1" "$i" true; done
  for i in $(seq 1 "$REPETICIONES"); do ejecutar_hasta_valida "$1" "$i" false; done
}

uso_config() {
  case "${1:-}" in
    modelo|linea-base) ;;
    *) echo "La configuración debe ser 'modelo' (O₂) o 'linea-base' (O₁)." >&2; exit 2 ;;
  esac
}
