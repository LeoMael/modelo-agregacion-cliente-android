#!/usr/bin/env bash
# Rendimiento en reposo (métricas complementarias, Cap. III): tiempo de respuesta de una operación
# (ESTADO por el contrato en O₂; llamada directa en O₁) y memoria PSS de cada proceso.
# Uso: reposo.sh modelo|linea-base      Requisito: sesión iniciada y los tres servicios integrados.
source "$(dirname "$0")/comun.sh"
CONFIG="$1"; uso_config "$CONFIG"
iniciar_serie "$CONFIG" reposo todos

if [ "$CONFIG" = modelo ]; then
  APP="$PAQUETE_NUCLEO"; ACT=".ui.MainActivity"
  PROCESOS=("$PAQUETE_NUCLEO" "$(paquete_de biblioteca)" "$(paquete_de calendario)" "$(paquete_de alquilaya)")
else
  APP="$PAQUETE_LINEA_BASE"; ACT=".MainActivity"
  PROCESOS=("$PAQUETE_LINEA_BASE")
fi

# PSS total en KB de un proceso (0 si no está en ejecución).
pss_kb() {
  "$ADB" shell dumpsys meminfo "$1" 2>/dev/null | tr -d '\r' \
    | awk '/TOTAL PSS:/ {print $3; exit} /^ *TOTAL +[0-9]/ {print $2; exit}' | grep -E '^[0-9]+$' || echo 0
}

una() {
  local n="$1" cal="$2" d="$DIR_EJ" id="$ID_EJ"
  abrir_app "$APP" "$ACT"
  sleep 2
  iniciar_registro "$d/medicion.log"
  sondear "$APP" "$id"          # enlaza los servicios y mide la respuesta de cada uno
  esperar_linea "$d/medicion.log" "\"sondeo_inicio\".*$id" 10 || true
  sleep 4
  terminar_registro
  local pares=() p
  for p in "${PROCESOS[@]}"; do pares+=("pss_kb_$p=$(pss_kb "$p")"); done
  escribir_meta "$d" fecha="$(date -Iseconds)" "${pares[@]}"
}
repetir una
echo "Listo: $SERIE_DIR"
