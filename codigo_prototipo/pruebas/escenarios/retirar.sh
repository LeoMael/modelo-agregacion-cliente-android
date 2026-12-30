#!/usr/bin/env bash
# Escenario «retirar» (I2, tiempos).   Uso: retirar.sh modelo|linea-base <caso>
# Tiempos como en incorporar.sh: tiempo_total_host_ms en ambas configuraciones y, en O₂,
# tiempo_descubrimiento_ms (paquete_retirado → descubrimiento_fin, reloj del dispositivo).
source "$(dirname "$0")/comun.sh"
CONFIG="$1"; CASO="$2"; uso_config "$CONFIG"
PAQ="$(paquete_de "$CASO")"
iniciar_serie "$CONFIG" retirar "$CASO"

if [ "$CONFIG" = modelo ]; then
  instalado "$PAQUETE_NUCLEO" || "$ADB" install -r "$APK_NUCLEO" >/dev/null
  una() {
    local n="$1" cal="$2" d="$DIR_EJ"
    instalado "$PAQ" || "$ADB" install "$(apk_de "$CASO")" >/dev/null
    abrir_app "$PAQUETE_NUCLEO" ".ui.MainActivity"
    sleep 2   # que el descubrimiento inicial termine
    iniciar_registro "$d/medicion.log"
    local t0; t0=$(date +%s%N)
    "$ADB" shell pm uninstall "$PAQ" >/dev/null
    local ok=false
    esperar_linea "$d/medicion.log" "\"paquete_retirado\".*$PAQ" 20 && \
      esperar_linea "$d/medicion.log" "\"descubrimiento_fin\"" 20 && ok=true
    local t1; t1=$(date +%s%N)
    terminar_registro
    escribir_meta "$d" fecha="$(date -Iseconds)" commit_servicio="$(commit_de "servicios/$CASO")" \
      lineas_nucleo="$(lineas_cambiadas_nucleo)" recompilo_nucleo=false exito=$ok \
      tiempo_total_host_ms=$(( (t1 - t0) / 1000000 ))
  }
else
  PARCHE="$RAIZ_PROTOTIPO/pruebas/linea-base/retirar_$CASO.patch"
  una() {
    local n="$1" cal="$2" d="$DIR_EJ"
    # Preparación (no se mide): la app instalada tiene el módulo.
    construir_e_instalar_linea_base >/dev/null
    iniciar_registro "$d/medicion.log"
    local t0; t0=$(date +%s%N)
    aplicar_parche "$PARCHE"
    local ok=false
    construir_e_instalar_linea_base && ok=true
    local t1; t1=$(date +%s%N)
    terminar_registro
    aplicar_parche -R "$PARCHE"   # volver al estado con el módulo
    escribir_meta "$d" fecha="$(date -Iseconds)" commit_servicio="$(commit_de "linea-base/feature/$CASO")" \
      lineas_nucleo="$(lineas_del_parche "$PARCHE")" recompilo_nucleo=true exito=$ok \
      tiempo_total_host_ms=$(( (t1 - t0) / 1000000 ))
  }
fi
repetir una
echo "Listo: $SERIE_DIR"
