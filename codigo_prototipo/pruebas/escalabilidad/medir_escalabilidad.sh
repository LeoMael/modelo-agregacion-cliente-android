#!/usr/bin/env bash
# Escenario «escalar» (prueba de escalabilidad): con N servicios sintéticos instalados (N en $NIVELES) y
# en cada perfil de RAM ($PERFILES GB), mide en ciclos repetidos:
#   descubrimiento (arranque en frío del núcleo) · activación de los N+1 servicios (sondeo ESTADO) ·
#   latencia de un evento publicado a N suscriptores · CPU y memoria PSS en reposo · muertes de procesos
#   (low memory killer) y reenlace · ANR y caídas · batería (batterystats, si el dispositivo la estima).
# Usa el APK del núcleo de la medición principal, sin recompilarlo ni cambiar su código: los N servicios
# se incorporan solo instalándolos (y, con CATALOGO=vps, aprobándolos en el catálogo del VPS).
#
# Reanudable como medir_todo.sh: los niveles completos se saltan; un nivel a medias se aparta a
# resultados/_incompletas/ y se repite entero. Al final ejecuta analizar_escalabilidad.py.
# Uso: pruebas/escalabilidad/medir_escalabilidad.sh [perfiles en GB…]      (por defecto: $PERFILES)
#      NIVELES="1 5 10" REPETICIONES=3 CALENTAMIENTO=1 RESULTADOS_ESC=… para un piloto.
set -euo pipefail
source "$(dirname "$0")/config.sh"
source "$RAIZ_PROTOTIPO/pruebas/escenarios/comun.sh"     # escribir_json, esperar_linea, bufer_desbordado… (sin cambios)
export MSYS_NO_PATHCONV=1                                 # que Git Bash no convierta /data/local/tmp…
RAIZ_PROTOTIPO="$(ruta_win "$RAIZ_PROTOTIPO")"            # …por eso todas las rutas van en formato mixto (C:/…)
PERFILES_A_MEDIR="${*:-$PERFILES}"
mkdir -p "$RESULTADOS_ESC"
BITACORA="$RESULTADOS_ESC/bitacora.txt"
exec > >(tee -a "$BITACORA") 2>&1
A="$ADB"
NMAX_NIVELES=$(for n in $NIVELES; do echo "$n"; done | sort -n | tail -1)
PARAR_AL_SATURAR="${PARAR_AL_SATURAR:-1}"   # 1 = tras un nivel con fallo funcional en ≥ la mitad de los ciclos, no se miden los mayores

# --- Comprobaciones previas -------------------------------------------------------------------
titulo "Prueba de escalabilidad ($(date '+%F %H:%M')): perfiles $PERFILES_A_MEDIR GB · N = $NIVELES · $CALENTAMIENTO + $REPETICIONES ciclos"
estado_git="$(git -C "$RAIZ_PROTOTIPO" status --porcelain -- nucleo-host)" || { error "git status falló en $RAIZ_PROTOTIPO"; exit 3; }
[ -z "$estado_git" ] || { error "nucleo-host/ tiene cambios sin confirmar: la prueba se hace con el núcleo del commit medido."; exit 3; }
for f in "$APK_NUCLEO_ESC" "$APK_PUBLICADOR"; do [ -f "$f" ] || { error "Falta $f (entorno_windows/preparar.sh)"; exit 1; }; done
for i in $(seq 1 "$NMAX_NIVELES"); do
  [ -f "$APK_SINTETICOS/$(paquete_sintetico "$i").apk" ] || { error "Falta el APK sintético $i: ejecute generar_sinteticos.sh"; exit 1; }
done
SHA_NUCLEO="$(sha256sum "$APK_NUCLEO_ESC" | cut -d' ' -f1)"
COMMIT_NUCLEO="$(commit_de nucleo-host)"

if [ "$CATALOGO" = auto ]; then
  en_vps="$(curl -fsS --max-time 10 "${URL_VPS%/}/catalogo.json" 2>/dev/null | "$PYTHON" -c \
    'import json,sys; print(sum(s["paquete"].startswith(sys.argv[1]+".") for s in json.load(sys.stdin)["servicios"]))' "$PREFIJO_SINTETICO" 2>/dev/null || echo 0)"
  if [ "$en_vps" -ge "$NMAX_NIVELES" ]; then CATALOGO=vps; else CATALOGO=local; fi
fi
case "$CATALOGO" in
  vps)   ok "Catálogo: el del VPS (aprueba las entradas sintéticas); el núcleo lo descarga en cada descubrimiento" ;;
  local) [ -f "$CATALOGO_ESC" ] || { error "Falta $CATALOGO_ESC (generar_sinteticos.sh)"; exit 1; }
         aviso "Catálogo: copia guardada del núcleo (catalogo/catalogo_escalabilidad.json) con la red del núcleo bloqueada" ;;
  *) error "CATALOGO debe ser auto, vps o local"; exit 2 ;;
esac

# --- Emulador ----------------------------------------------------------------------------------
en_marcha() { "$A" devices 2>/dev/null | tr -d '\r' | grep -q '^emulator-.*device$'; }
detener_emulador() {
  "$A" emu kill >/dev/null 2>&1 || true
  for _ in $(seq 1 40); do en_marcha || break; sleep 1; done
  sleep 3
}
arrancar_emulador() {   # $1 AVD, $2 «limpio» para -wipe-data
  local avd="$1" extra=() log; log="$(ruta_win "${TMPDIR:-/tmp}")/emulador-$avd.log"
  [ "${2:-}" = limpio ] && extra=(-wipe-data)
  if [ "${REUSAR_EMULADOR:-0}" = 1 ] && en_marcha && [ "$("$A" emu avd name 2>/dev/null | head -1 | tr -d '\r')" = "$avd" ]; then
    ok "$avd ya estaba en marcha (REUSAR_EMULADOR=1)"; return 0
  fi
  en_marcha && detener_emulador
  "$A" start-server >/dev/null 2>&1
  nohup "$EMULADOR" -avd "$avd" -no-window -no-audio -no-boot-anim -no-snapshot -accel on "${extra[@]}" >"$log" 2>&1 &
  local pid=$! t=0
  while [ $t -lt 420 ]; do
    kill -0 $pid 2>/dev/null || { error "El emulador $avd se detuvo al arrancar (registro: $log)"; return 1; }
    [ "$("$A" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
    sleep 5; t=$((t + 5))
  done
  [ $t -lt 420 ] || { error "El emulador $avd no terminó de arrancar en 7 min"; return 1; }
  for k in window_animation_scale transition_animation_scale animator_duration_scale; do "$A" shell settings put global $k 0; done
  "$A" shell settings put global hide_error_dialogs 1          # un diálogo de ANR no bloquea la serie (el ANR queda en el registro)
  "$A" shell settings put global verifier_verify_adb_installs 0
  "$A" shell svc power stayon true; "$A" shell input keyevent 82 >/dev/null 2>&1 || true
  "$A" logcat -G 16M >/dev/null 2>&1 || true
  local mem; mem="$("$A" shell cat /proc/meminfo | tr -d '\r' | awk '/MemTotal/ {print int($2/1024)}')"
  ok "$avd iniciado en ${t} s (Android $("$A" shell getprop ro.build.version.release | tr -d '\r'), $mem MB visibles)"
}
# Espera a que el sistema quede en reposo (carga de 1 min < 1,5 con 4 núcleos; máx. $1 s).
esperar_reposo() {
  local lim=$(( $(date +%s) + ${1:-240} )) c
  while [ "$(date +%s)" -lt "$lim" ]; do
    c="$("$A" shell cat /proc/loadavg | cut -d' ' -f1 | tr -d '\r')"
    awk -v c="$c" 'BEGIN { exit !(c < 1.5) }' && return 0
    sleep 10
  done
  aviso "El sistema no bajó de carga 1,5 (última: $c); se continúa"
}

# --- Estado del dispositivo -----------------------------------------------------------------------
red_nucleo() {   # on|off (solo modo local): bloqueo por paquete con el cortafuegos de Android (OEM_DENY_3)
  "$A" shell cmd connectivity set-chain3-enabled true >/dev/null 2>&1 || true
  # Devuelve error si el paquete ya está en el estado pedido: se comprueba el estado final.
  "$A" shell cmd connectivity set-package-networking-enabled "$([ "$1" = on ] && echo true || echo false)" "$PAQ_NUCLEO" >/dev/null 2>&1 || true
  local e; e="$("$A" shell cmd connectivity get-package-networking-enabled "$PAQ_NUCLEO" | tr -d '\r')"
  case "$1:$e" in on:*allow*|off:*deny*) ;; *) error "No se pudo dejar la red del núcleo en «$1» ($e)"; return 1 ;; esac
}
inyectar_catalogo() {   # copia guardada del núcleo (AlmacenCatalogoPrefs) = catálogo con las entradas sintéticas
  "$PYTHON" - "$CATALOGO_ESC" "$GENERADO/catalogo.xml" <<'PY'
import html, sys
j = open(sys.argv[1], encoding="utf-8").read()
with open(sys.argv[2], "w", encoding="utf-8", newline="\n") as f:
    f.write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n")
    f.write('    <string name="ultima_copia">' + html.escape(j, quote=True) + "</string>\n</map>\n")
PY
  "$A" shell am force-stop "$PAQ_NUCLEO"
  "$A" push "$GENERADO/catalogo.xml" /data/local/tmp/catalogo_esc.xml >/dev/null
  "$A" shell chmod 644 /data/local/tmp/catalogo_esc.xml
  "$A" shell run-as "$PAQ_NUCLEO" cp /data/local/tmp/catalogo_esc.xml shared_prefs/catalogo.xml
}
instalado_p() { "$A" shell pm list packages "$1" | tr -d '\r' | grep -qx "package:$1"; }
preparar_dispositivo() {
  instalado_p "$PAQ_NUCLEO" || "$A" install -r "$APK_NUCLEO_ESC" >/dev/null
  instalado_p "$PAQ_PUBLICADOR" || "$A" install -r "$APK_PUBLICADOR" >/dev/null
  [ "$CATALOGO" = local ] && red_nucleo on
  # Sesión iniciada (como en la medición principal). Requiere el VPS. En modo local, si el VPS no
  # responde, se sigue sin sesión (la app base queda en su pantalla de inicio de sesión) y se registra.
  # Un perfil no mezcla ciclos con y sin sesión: al reanudarlo debe repetirse el mismo estado.
  if "$PYTHON" "$RAIZ_PROTOTIPO/pruebas/entorno/iniciar_sesion.py" nucleo; then SESION=true
  elif [ "$CATALOGO" = local ] && [ "${EXIGIR_SESION:-0}" != 1 ]; then
    SESION=false; aviso "Sin sesión (¿VPS caído?): se mide con la app base en la pantalla de inicio de sesión"
  else error "No se pudo iniciar sesión y el modo $CATALOGO la necesita"; return 1; fi
  local previa; previa="$(grep -o '"sesion": [a-z]*' "$PERFIL_DIR/perfil.json" 2>/dev/null | cut -d' ' -f2 || true)"
  if [ -n "$previa" ] && [ "$previa" != "$SESION" ]; then
    error "El perfil se empezó con sesion=$previa y ahora es $SESION: aparte $PERFIL_DIR o restablezca el VPS"; return 1
  fi
  if [ "$CATALOGO" = local ]; then red_nucleo off; inyectar_catalogo; else red_nucleo on; fi
  # Script del dispositivo: CPU (jiffies) y prioridad de cada proceso del modelo.
  cat > "$GENERADO/esc_cpu.sh" <<'SH'
grep -c '^cpu[0-9]' /proc/stat
head -1 /proc/stat
ps -A -o PID,NAME | while read pid name; do
  case "$name" in edu.ejemplo.*|pe.alquilaya.*)
    s=$(sed 's/^.*) //' /proc/$pid/stat 2>/dev/null) || continue
    set -- $s; echo "$name $pid ${12} ${13} $(cat /proc/$pid/oom_score_adj 2>/dev/null)";;
  esac
done
SH
  "$A" push "$GENERADO/esc_cpu.sh" /data/local/tmp/esc_cpu.sh >/dev/null
}
ajustar_instalados() {   # deja instalados exactamente s01…sN
  local n="$1" hay faltan=() i p
  hay="$("$A" shell pm list packages "$PREFIJO_SINTETICO" | tr -d '\r' | sed 's/^package://')"
  for p in $hay; do i=$((10#${p##*.s})); [ "$i" -gt "$n" ] && "$A" uninstall "$p" >/dev/null; done
  for i in $(seq 1 "$n"); do p="$(paquete_sintetico "$i")"; grep -qx "$p" <<<"$hay" || faltan+=("$APK_SINTETICOS/$p.apk"); done
  if [ ${#faltan[@]} -gt 0 ]; then
    "$A" install-multi-package "${faltan[@]}" >/dev/null 2>&1 || for f in "${faltan[@]}"; do "$A" install -r "$f" >/dev/null; done
  fi
  local total; total="$("$A" shell pm list packages "$PREFIJO_SINTETICO" | tr -d '\r' | grep -c . || true)"
  [ "$total" -eq "$n" ] || { error "Quedaron $total servicios sintéticos instalados en vez de $n"; return 1; }
}
paquetes_modelo() { echo "$PAQ_NUCLEO $PAQ_PUBLICADOR"; for i in $(seq 1 "$1"); do paquete_sintetico "$i"; done; }

# --- Un ciclo -------------------------------------------------------------------------------------
contar() { grep -cE "$2" "$1" 2>/dev/null || true; }
esperar_cuenta() {   # $1 archivo, $2 patrón, $3 cuántas, $4 s
  local lim=$(( $(date +%s) + $4 ))
  while [ "$(date +%s)" -lt "$lim" ]; do [ "$(contar "$1" "$2")" -ge "$3" ] && return 0; sleep 0.3; done
  return 1
}
ciclo() {   # $1 n.º, $2 ¿calentamiento?
  local n="$1" cal="$2" nn d id log t0 to_desc=false to_act=false to_ev=false to_rec=false
  nn="$(printf '%02d' "$n")"; d="$NIVEL_DIR/$nn"; id="E-ESC-${GB}g-N$(printf '%02d' "$N")-$nn"
  [ "$cal" = true ] && { d="$d.calentamiento"; id="E-ESC-${GB}g-N$(printf '%02d' "$N")-C$nn"; }
  DIR_EJ="$d"; ID_EJ="$id"; mkdir -p "$d"; log="$d/medicion.log"
  # 1. Estado frío: núcleo y servicios detenidos, registros vacíos.
  "$A" shell "for p in $(paquetes_modelo "$N" | tr '\n' ' '); do am force-stop \$p; done"
  sleep 2
  VIVOS_INICIO="$("$A" shell ps -A -o NAME | tr -d '\r' | grep -cE '^(edu\.ejemplo\.|pe\.alquilaya\.)' || true)"
  "$A" logcat -b all -c
  "$A" logcat -v epoch -s MEDICION:I > "$log" & local plog=$!
  sleep 0.5; marca inicio
  # 2. Descubrimiento: arranque en frío del núcleo (Application.onCreate → descubrir()).
  t0=$(date +%s%N)
  "$A" shell am start -W -n "$PAQ_NUCLEO/.ui.MainActivity" | tr -d '\r' > "$d/am_start.txt"
  esperar_linea "$log" "\"descubrimiento_fin\",\"registrados\":$((N + 1))," 60 || to_desc=true
  local t_desc_host=$(( ($(date +%s%N) - t0) / 1000000 ))
  sleep 3
  # 3. Activación: sondeo ESTADO a los N+1 servicios registrados (enlaza los procesos en frío).
  "$A" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.SONDEO -n "$PAQ_NUCLEO/.prueba.ReceptorSondeo" --es id "$id-s1" >/dev/null
  esperar_cuenta "$log" "\"sondeo_servicio\",\"id\":\"$id-s1\"" $((N + 1)) 45 || to_act=true
  # 4. Evento: AlquilaYa publica alquilaya.visita.agendada; lo reciben los N sintéticos suscritos.
  "$A" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.PUBLICAR -n "$PAQ_PUBLICADOR/.contrato.ReceptorPublicar" --es id "$id" >/dev/null
  esperar_cuenta "$log" '"evento_recibido"' "$N" 30 || to_ev=true
  esperar_linea "$log" '"publicacion_de_prueba"' 10 || true
  # 5. Reposo: se deja asentar y se mide CPU (y batería) en una ventana fija.
  sleep "$ASENTAR_S"
  if [ "$BATERIA" = 1 ]; then "$A" shell dumpsys battery unplug; "$A" shell dumpsys batterystats --reset >/dev/null; fi
  "$A" shell sh /data/local/tmp/esc_cpu.sh | tr -d '\r' > "$d/cpu_ini.txt"
  # La ventana la mide top: su segunda vuelta da el % de CPU de cada proceso en esos VENTANA_S segundos,
  # lo que permite atribuir la actividad ajena al modelo (servicios del sistema, compilación de fondo…).
  "$A" shell top -b -d "$VENTANA_S" -n 2 -m 12 | tr -d '\r' > "$d/top.txt" || sleep "$VENTANA_S"
  "$A" shell sh /data/local/tmp/esc_cpu.sh | tr -d '\r' > "$d/cpu_fin.txt"
  if [ "$BATERIA" = 1 ]; then
    "$A" shell dumpsys batterystats | tr -d '\r' | sed -n '/Estimated power use/,/^$/p' > "$d/bateria.txt"
    "$A" shell dumpsys battery reset
  fi
  # 6. Memoria en reposo: PSS por proceso y del sistema.
  "$A" shell dumpsys meminfo | tr -d '\r' > "$d/meminfo.txt"
  "$A" shell cat /proc/meminfo | tr -d '\r' > "$d/proc_meminfo.txt"
  # 7. Recuperación: segundo sondeo (el núcleo vuelve a enlazar a los servicios que hayan muerto).
  "$A" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.SONDEO -n "$PAQ_NUCLEO/.prueba.ReceptorSondeo" --es id "$id-s2" >/dev/null
  esperar_cuenta "$log" "\"sondeo_servicio\",\"id\":\"$id-s2\"" $((N + 1)) 45 || to_rec=true
  marca fin; esperar_linea "$log" "$(patron_marca fin)" 5 || true
  kill "$plog" 2>/dev/null || true; wait "$plog" 2>/dev/null || true
  # 8. Registro del sistema: low memory killer, muertes, ANR y caídas.
  "$A" logcat -d -b main,system,events,crash -v epoch | tr -d '\r' \
    | grep -E 'lowmemorykiller|am_kill|am_proc_died|am_anr|am_crash|killinfo|ANR in|FATAL EXCEPTION|am_low_memory' > "$d/sistema.log" || true
  escribir_meta "$d" id="$id" perfil_gb="$GB" avd="$AVD_ESC" n_sinteticos="$N" repeticion="$n" calentamiento="$cal" \
    fecha="$(date -Iseconds)" catalogo="$CATALOGO" sesion="$SESION" commit_nucleo="$COMMIT_NUCLEO" sha256_apk_nucleo="$SHA_NUCLEO" \
    procesos_modelo_vivos_al_inicio="$VIVOS_INICIO" tiempo_descubrimiento_host_ms="$t_desc_host" ventana_s="$VENTANA_S" asentar_s="$ASENTAR_S" \
    espera_agotada_descubrimiento="$to_desc" espera_agotada_activacion="$to_act" \
    espera_agotada_evento="$to_ev" espera_agotada_recuperacion="$to_rec"
}
# Criterios de invalidez (fallas del instrumento), los mismos de pruebas/README.md §4.
invalidez() {
  local c=()
  if ! adb_conectado; then c+=(adb_desconectado); else
    { grep -Eq "$(patron_marca inicio)" "$DIR_EJ/medicion.log" && grep -Eq "$(patron_marca fin)" "$DIR_EJ/medicion.log"; } || c+=(registro_perdido)
    bufer_desbordado && c+=(bufer_logcat_desbordado)
  fi
  [ "$CATALOGO" = vps ] && { vps_sano || c+=(vps_caido); }
  [ "${VIVOS_INICIO:-0}" -eq 0 ] || c+=(estado_inicial_no_frio)   # el ciclo debe empezar sin procesos del modelo
  local IFS=,; echo "${c[*]:-}"
}
ciclo_valido() {   # repite un ciclo inválido (hasta MAX_INVALIDAS) con el mismo número
  local n="$1" cal="$2" k=0 causas
  while :; do
    if [ "$CATALOGO" = vps ]; then esperar_instrumento; else adb_conectado || timeout "$ESPERA_MAX" "$A" wait-for-device; fi
    ciclo "$n" "$cal" || true
    causas="$(invalidez)"
    escribir_meta "$DIR_EJ" invalida="$([ -n "$causas" ] && echo true || echo false)" causa="$causas"
    [ -z "$causas" ] && return 0
    k=$((k + 1)); mv "$DIR_EJ" "$DIR_EJ.invalida-$k"
    aviso "Ciclo $ID_EJ inválido ($causas): se repite ($k de $MAX_INVALIDAS)"
    [ "$k" -ge "$MAX_INVALIDAS" ] && { error "Demasiados ciclos inválidos seguidos"; exit 5; }
  done
}
# ¿Fallo funcional en al menos la mitad de los ciclos medidos del nivel? (para PARAR_AL_SATURAR)
# Solo cuenta lo que impide medir con los servicios ya activos: que el descubrimiento no registre a los
# N + 1, que el evento no llegue o que el segundo sondeo no se complete. Un sondeo en frío lento (S4)
# no detiene el perfil, para no perder la memoria de los niveles altos.
nivel_saturado() {
  local f=0 t=0 m
  for m in "$NIVEL_DIR"/[0-9][0-9]/meta.json; do
    t=$((t + 1))
    grep -qE '"espera_agotada_(descubrimiento|evento|recuperacion)": true' "$m" && f=$((f + 1))
  done
  [ "$t" -gt 0 ] && [ $((2 * f)) -ge "$t" ]
}

# --- Perfiles y niveles ---------------------------------------------------------------------------
limpiar() { en_marcha && { [ "$CATALOGO" = local ] && red_nucleo on; "$A" shell dumpsys battery reset; } >/dev/null 2>&1 || true; }
trap 'limpiar; restaurar_linea_base' EXIT
for GB in $PERFILES_A_MEDIR; do
  AVD_ESC="$(avd_de "$GB")"; PERFIL_DIR="$RESULTADOS_ESC/${GB}g"
  pendientes=0
  for N in $NIVELES; do
    hechas=$({ find "$PERFIL_DIR/N$(printf '%02d' "$N")" -maxdepth 1 -regex '.*/[0-9][0-9]' 2>/dev/null || true; } | wc -l)
    [ "$hechas" -ge "$REPETICIONES" ] || [ -f "$PERFIL_DIR/N$(printf '%02d' "$N")/no_medido.json" ] || pendientes=$((pendientes + 1))
  done
  if [ "$pendientes" -eq 0 ]; then ok "Perfil ${GB} GB: ya completo"; continue; fi
  titulo "Perfil ${GB} GB ($AVD_ESC) — $(date +%H:%M)"
  limpio=""; [ -d "$PERFIL_DIR" ] || limpio=limpio      # perfil nuevo: datos de usuario borrados
  arrancar_emulador "$AVD_ESC" "$limpio"
  esperar_reposo 300
  preparar_dispositivo
  mkdir -p "$PERFIL_DIR"
  escribir_json "$PERFIL_DIR/perfil.json" perfil_gb="$GB" avd="$AVD_ESC" inicio="$(date -Iseconds)" catalogo="$CATALOGO" sesion="$SESION" \
    commit_nucleo="$COMMIT_NUCLEO" sha256_apk_nucleo="$SHA_NUCLEO" niveles="$NIVELES" repeticiones="$REPETICIONES" \
    calentamiento="$CALENTAMIENTO" ventana_s="$VENTANA_S" asentar_s="$ASENTAR_S" \
    emulador="$("$EMULADOR" -version 2>/dev/null | head -1 | tr -d '\r' | sed 's/ (.*//')" \
    android="$("$A" shell getprop ro.build.version.release | tr -d '\r')" \
    dispositivo="$("$A" shell getprop ro.product.model | tr -d '\r')" \
    memtotal_kb="$("$A" shell cat /proc/meminfo | awk '/MemTotal/ {print $2}' | tr -d '\r')" \
    nucleos="$("$A" shell grep -c '^processor' /proc/cpuinfo | tr -d '\r')"
  saturado=false
  for N in $NIVELES; do
    NIVEL_DIR="$PERFIL_DIR/N$(printf '%02d' "$N")"
    hechas=$({ find "$NIVEL_DIR" -maxdepth 1 -regex '.*/[0-9][0-9]' 2>/dev/null || true; } | wc -l)
    if [ "$hechas" -ge "$REPETICIONES" ]; then ok "${GB} GB · N = $N: ya completo"; nivel_saturado && saturado=true; continue; fi
    if [ "$saturado" = true ] && [ "$PARAR_AL_SATURAR" = 1 ]; then
      mkdir -p "$NIVEL_DIR"; escribir_json "$NIVEL_DIR/no_medido.json" motivo="saturacion_en_nivel_menor" fecha="$(date -Iseconds)"
      aviso "${GB} GB · N = $N: no se mide (el perfil ya saturó en un nivel menor)"; continue
    fi
    if [ -d "$NIVEL_DIR" ] && [ -n "$(ls -A "$NIVEL_DIR")" ]; then
      aparte="$RESULTADOS_ESC/_incompletas/$(date +%Y%m%d-%H%M%S)/${GB}g"; mkdir -p "$aparte"; mv "$NIVEL_DIR" "$aparte/"
      aviso "${GB} GB · N = $N: estaba a medias ($hechas); se apartó y se repite"
    fi
    echo "  → ${GB} GB · N = $N ($(date +%H:%M))"
    ajustar_instalados "$N"
    sleep 5; esperar_reposo 120
    mkdir -p "$NIVEL_DIR"
    escribir_json "$NIVEL_DIR/nivel.json" perfil_gb="$GB" n_sinteticos="$N" inicio="$(date -Iseconds)"
    for i in $(seq 1 "$CALENTAMIENTO"); do ciclo_valido "$i" true; done
    for i in $(seq 1 "$REPETICIONES"); do ciclo_valido "$i" false; done
    escribir_json "$NIVEL_DIR/nivel.json" fin="$(date -Iseconds)"
    nivel_saturado && { saturado=true; aviso "${GB} GB · N = $N: fallo funcional en ≥ la mitad de los ciclos"; }
  done
  limpiar
  detener_emulador
  ok "Perfil ${GB} GB terminado ($(date +%H:%M))"
done

titulo "Análisis"
"$PYTHON" "$ESC_DIR/analizar_escalabilidad.py" "$RESULTADOS_ESC"
ok "Resultados en ${RESULTADOS_ESC#$RAIZ_REPO/}"
