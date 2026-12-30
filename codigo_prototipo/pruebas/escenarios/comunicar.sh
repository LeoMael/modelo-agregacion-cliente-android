#!/usr/bin/env bash
# Escenario «comunicar» (I6, tiempo): AlquilaYa publica alquilaya.visita.agendada y Calendario
# académico debe recibirlo.   Uso: comunicar.sh modelo|linea-base
# Requisito: aplicación base con sesión iniciada; en el modelo, los tres servicios instalados.
# Alcance de I6: cuenta las entregas que pasan por el canal del contrato (pedido EVENTO registrado
# por el núcleo) sobre los eventos que el destinatario anotó como recibidos en esta ejecución; no
# detecta canales paralelos. La ausencia de referencias directas entre servicios (RA3) se verifica
# aparte, estáticamente, con metricas/estaticas.py (referencias_entre_servicios).
source "$(dirname "$0")/comun.sh"
CONFIG="$1"; uso_config "$CONFIG"
CASO=alquilaya-calendario
iniciar_serie "$CONFIG" comunicar "$CASO"

if [ "$CONFIG" = modelo ]; then
  APP="$PAQUETE_NUCLEO"; ACT=".ui.MainActivity"
  PUBLICADOR="pe.alquilaya.servicio/.contrato.ReceptorPublicar"
else
  APP="$PAQUETE_LINEA_BASE"; ACT=".MainActivity"
  PUBLICADOR="$PAQUETE_LINEA_BASE/.prueba.ReceptorPublicar"
fi

una() {
  local n="$1" cal="$2" d="$DIR_EJ" id="$ID_EJ"
  abrir_app "$APP" "$ACT"
  iniciar_registro "$d/medicion.log"
  "$ADB" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.PUBLICAR -n "$PUBLICADOR" --es id "$id" >/dev/null
  local ok=false
  esperar_linea "$d/medicion.log" "\"evento_recibido\"" 15 && esperar_linea "$d/medicion.log" "\"publicacion_de_prueba\"" 15 && ok=true
  terminar_registro
  escribir_meta "$d" fecha="$(date -Iseconds)" exito=$ok
}
repetir una
echo "Listo: $SERIE_DIR"
