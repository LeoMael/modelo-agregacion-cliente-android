#!/usr/bin/env bash
# Escenario «incorporar» (I1, I3, tiempos).   Uso: incorporar.sh modelo|linea-base <caso>
#   modelo:     se instala el APK del servicio con la aplicación base en ejecución.
#   linea-base: se agrega el módulo al proyecto (parche inverso), se recompila y se reinstala la app.
# Tiempos: tiempo_total_host_ms (ambas: del inicio de la acción en el host a la disponibilidad:
# descubrimiento registrado en O₂, instalación terminada en O₁); en O₂, analizar.py calcula además
# tiempo_descubrimiento_ms con el reloj del dispositivo (paquete_instalado → descubrimiento_fin).
source "$(dirname "$0")/comun.sh"
CONFIG="$1"; CASO="$2"; uso_config "$CONFIG"
PAQ="$(paquete_de "$CASO")"
iniciar_serie "$CONFIG" incorporar "$CASO"

if [ "$CONFIG" = modelo ]; then
  instalado "$PAQUETE_NUCLEO" || "$ADB" install -r "$APK_NUCLEO" >/dev/null
  una() {
    local n="$1" cal="$2" d="$DIR_EJ"
    instalado "$PAQ" && "$ADB" uninstall "$PAQ" >/dev/null
    abrir_app "$PAQUETE_NUCLEO" ".ui.MainActivity"
    iniciar_registro "$d/medicion.log"
    local t0; t0=$(date +%s%N)
    "$ADB" install "$(apk_de "$CASO")" >/dev/null
    local ok=false
    esperar_linea "$d/medicion.log" "\"descubrimiento_fin\".*\"paquetes\":\"[^\"]*$PAQ" 20 && ok=true
    local t1; t1=$(date +%s%N)
    terminar_registro
    # I1: líneas cambiadas en el núcleo desde el commit registrado al iniciar la serie (debe ser 0).
    escribir_meta "$d" fecha="$(date -Iseconds)" commit_servicio="$(commit_de "servicios/$CASO")" \
      lineas_nucleo="$(lineas_cambiadas_nucleo)" recompilo_nucleo=false exito=$ok \
      tiempo_total_host_ms=$(( (t1 - t0) / 1000000 ))
  }
else
  PARCHE="$RAIZ_PROTOTIPO/pruebas/linea-base/retirar_$CASO.patch"
  una() {
    local n="$1" cal="$2" d="$DIR_EJ"
    # Preparación (no se mide): la app instalada NO tiene el módulo.
    aplicar_parche "$PARCHE"
    construir_e_instalar_linea_base >/dev/null
    # Incorporar = deshacer el parche: include, dependencia, navegación y cableado del módulo.
    iniciar_registro "$d/medicion.log"
    local t0; t0=$(date +%s%N)
    aplicar_parche -R "$PARCHE"
    local ok=false
    construir_e_instalar_linea_base && ok=true
    local t1; t1=$(date +%s%N)
    terminar_registro
    escribir_meta "$d" fecha="$(date -Iseconds)" commit_servicio="$(commit_de "linea-base/feature/$CASO")" \
      lineas_nucleo="$(lineas_del_parche "$PARCHE")" recompilo_nucleo=true exito=$ok \
      tiempo_total_host_ms=$(( (t1 - t0) / 1000000 ))
  }
fi
repetir una
echo "Listo: $SERIE_DIR"
