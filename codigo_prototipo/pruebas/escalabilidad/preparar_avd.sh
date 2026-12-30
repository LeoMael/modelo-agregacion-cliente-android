#!/usr/bin/env bash
# Crea un dispositivo virtual por perfil de RAM (esc_api35_2g, _3g, _4g, _8g) con la MISMA imagen y
# configuración que tesis_api35 (Pixel 6, API 35 google_apis x86_64, 4 núcleos, 6 GB de datos, mismo
# vm.heapSize). Solo cambia hw.ramSize: la RAM es el factor que separa las gamas. tesis_api35 no se toca.
# Uso: pruebas/escalabilidad/preparar_avd.sh [perfiles…]      (por defecto: $PERFILES)
set -euo pipefail
source "$(dirname "$0")/config.sh"
REF="$AVD_HOME/tesis_api35.avd/config.ini"
[ -f "$REF" ] || { error "No encuentro el AVD de referencia ($REF). Ejecute entorno_windows/preparar.sh"; exit 1; }

fijar() {   # $1 archivo, $2 clave, $3 valor
  if grep -q "^$2=" "$1"; then sed -i "s|^$2=.*|$2=$3|" "$1"; else echo "$2=$3" >> "$1"; fi
}

titulo "Dispositivos virtuales de la prueba de escalabilidad"
for gb in ${@:-$PERFILES}; do
  avd="$(avd_de "$gb")"; cfg="$AVD_HOME/$avd.avd/config.ini"
  if ! "$EMULADOR" -list-avds 2>/dev/null | tr -d '\r' | grep -qx "$avd"; then
    echo no | "$AVDMANAGER" create avd -n "$avd" -k "$IMAGEN" -d "$AVD_PERFIL" >/dev/null
  fi
  # Mismos valores que el AVD de referencia en lo que afecta a la medición; solo cambia la RAM.
  for k in hw.cpu.ncore disk.dataPartition.size vm.heapSize hw.keyboard hw.gpu.enabled hw.gpu.mode \
           hw.lcd.density hw.lcd.height hw.lcd.width hw.battery hw.audioInput hw.audioOutput; do
    v="$(grep "^$k=" "$REF" | cut -d= -f2- | tr -d '\r')"; [ -n "$v" ] && fijar "$cfg" "$k" "$v"
  done
  fijar "$cfg" hw.ramSize "$(RAM_MB_DE "$gb")"
  ok "$avd: $(grep '^hw.ramSize=' "$cfg" | cut -d= -f2) MB, $(grep '^hw.cpu.ncore=' "$cfg" | cut -d= -f2) núcleos, datos $(grep '^disk.dataPartition.size=' "$cfg" | cut -d= -f2)"
done
