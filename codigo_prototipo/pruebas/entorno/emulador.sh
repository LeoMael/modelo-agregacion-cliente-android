#!/usr/bin/env bash
# Arranca el dispositivo virtual de la medición sin ventana y espera a que termine de iniciar.
# Si el emulador estable se cae con KVM (pasó con el kernel 7.2 de la laptop), instala el canario y
# reintenta. Uso: pruebas/entorno/emulador.sh [detener]
set -euo pipefail
source "$(dirname "$0")/config.sh"
LOG="${TMPDIR:-/tmp}/emulador-$AVD.log"

en_marcha() { "$ADB" devices 2>/dev/null | grep -q '^emulator-.*device$'; }

if [ "${1:-}" = detener ]; then
  "$ADB" emu kill >/dev/null 2>&1 || true; ok "Emulador detenido"; exit 0
fi
if en_marcha; then ok "El emulador ya está en marcha"; exit 0; fi

arrancar() {
  "$ADB" start-server >/dev/null 2>&1
  nohup "$EMULADOR" -avd "$AVD" -no-window -no-audio -no-boot-anim -no-snapshot >"$LOG" 2>&1 &
  local pid=$! t=0
  while [ $t -lt 300 ]; do
    kill -0 $pid 2>/dev/null || return 1                     # se cayó
    [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && return 0
    sleep 5; t=$((t + 5))
  done
  return 1
}

titulo "Emulador ($AVD)"
if ! arrancar; then
  aviso "El emulador se detuvo al arrancar (registro: $LOG). Instalo el emulador canario y reintento."
  "$SDKMANAGER" --channel=3 --install emulator >/dev/null
  arrancar || { error "No arrancó tampoco el canario. Revise $LOG"; exit 1; }
fi
"$ADB" shell settings put global window_animation_scale 0 >/dev/null
"$ADB" shell settings put global transition_animation_scale 0 >/dev/null
"$ADB" shell settings put global animator_duration_scale 0 >/dev/null
"$ADB" shell svc power stayon true >/dev/null
"$ADB" shell input keyevent 82 >/dev/null 2>&1 || true   # desbloquear
ok "Iniciado: $("$EMULADOR" -version 2>/dev/null | head -1 | sed 's/ (.*//'), Android $("$ADB" shell getprop ro.build.version.release | tr -d '\r')"
