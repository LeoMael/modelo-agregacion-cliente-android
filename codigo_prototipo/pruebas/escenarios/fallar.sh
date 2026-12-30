#!/usr/bin/env bash
# Escenario «fallar» (I7, I8).   Uso: fallar.sh modelo|linea-base <caso> <tipo>
#   tipo a: terminación del proceso (am force-stop)       tipo b: excepción no controlada
#   tipo c: falta de respuesta (supera el tiempo límite)   tipo d: sin conexión con su servidor
# Tras el fallo se sondea la aplicación base y los demás servicios; se compara el PID de la app base.
# El tipo d es la bandera ModoDePrueba.SIN_RED, que solo actúa en el cliente HTTP del servicio: el par
# calendario-d se excluye porque Calendario académico no usa red (la bandera no tendría efecto).
source "$(dirname "$0")/comun.sh"
CONFIG="$1"; CASO="$2"; TIPO="$3"; uso_config "$CONFIG"
PAQ="$(paquete_de "$CASO")"
case "$TIPO" in a|b|c|d) ;; *) echo "tipo de fallo desconocido: $TIPO (a, b, c o d)" >&2; exit 2 ;; esac
if [ "$CASO" = calendario ] && [ "$TIPO" = d ]; then
  echo "El par calendario-d está excluido: Calendario académico no usa red (ver pruebas/README.md)." >&2
  exit 2
fi
iniciar_serie "$CONFIG" "fallar-$TIPO" "$CASO"
# Sin el diálogo «La app se detuvo», que Android muestra cuando un proceso se cae varias veces seguidas:
# mientras está abierto, el proceso que falló sigue vivo con el hilo principal bloqueado (mismo PID,
# no atiende broadcasts, que vencen a los 60 s). Oculto, el sistema lo termina de inmediato.
"$ADB" shell settings put global hide_error_dialogs 1 >/dev/null

if [ "$CONFIG" = modelo ]; then
  APP="$PAQUETE_NUCLEO"; ACT=".ui.MainActivity"
  fijar_modo() { "$ADB" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.FALLO -n "$PAQ/.contrato.ReceptorDeFallos" --es modo "$1" >/dev/null; }
  matar() { "$ADB" shell am force-stop "$PAQ"; }
  # La vista del servicio carga sus datos por red al abrirse: ejercita la bandera SIN_RED. Pero solo
  # llega a su servidor con sus consentimientos concedidos (Biblioteca necesita identidad.basica): se
  # registran antes con el gancho de prueba del núcleo, como si el estudiante ya los hubiera aceptado.
  abrir_vista() {
    "$ADB" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.CONSENTIMIENTO -n "$PAQUETE_NUCLEO/.prueba.ReceptorConsentimiento" --es servicio "$PAQ" >/dev/null
    abrir_app "$PAQ" ".MainActivity"
  }
  # Si el servicio se cayó dos veces en menos de 60 s (fallo b), Android lo marca como «malo» y descarta
  # en silencio los broadcasts de adb hasta que se lo inicie en primer plano: fijar_modo no llegaría y
  # seguiría el modo guardado de la ejecución anterior. Se abre como lo haría el estudiante, solo si no
  # está en ejecución; abrir_app devuelve luego el núcleo al frente.
  rehabilitar() { [ -n "$(pid_de "$PAQ")" ] || abrir_app "$PAQ" ".MainActivity"; }
else
  APP="$PAQUETE_LINEA_BASE"; ACT=".MainActivity"
  fijar_modo() { "$ADB" shell am broadcast -f 0x20 -a edu.ejemplo.prueba.FALLO -n "$APP/.prueba.ReceptorDeFallos" --es modulo "$CASO" --es modo "$1" >/dev/null; }
  # En la línea base el módulo no tiene proceso propio: terminarlo es terminar la aplicación.
  matar() { "$ADB" shell am force-stop "$APP"; }
  # Vista completa del módulo (actividad de prueba en src/debug del propio módulo): es la que pide datos
  # a su servidor. La pantalla principal no usa la red del módulo y el sondeo solo consulta el estado.
  abrir_vista() { abrir_app "$APP" "edu.ejemplo.lineabase.$CASO.prueba.VistaModuloActivity"; }
  rehabilitar() { :; }   # abrir_app inicia la app en primer plano antes de fijar el modo del fallo
fi

# Criterio de invalidez del escenario (lo llama causas_de_invalidez): el fallo debe constar como aplicado
# en MEDICION (b, c: el receptor fijó el modo en el servicio del caso; d: el cliente HTTP lo inyectó).
# Si no consta, falló el instrumento y la ejecución se repite.
causas_del_escenario() {
  local srv log="$DIR_EJ/medicion.log" patron=""
  srv="$([ "$CONFIG" = modelo ] && echo "$PAQ" || echo "$CASO")"
  case "$TIPO" in
    b) patron="\"modo_de_prueba\".*\"servicio\":\"$srv\",\"modo\":\"EXCEPCION\"" ;;
    c) patron="\"modo_de_prueba\".*\"servicio\":\"$srv\",\"modo\":\"SIN_RESPUESTA\"" ;;
    d) patron="\"fallo_red_inyectado\".*\"servicio\":\"$srv\"" ;;
  esac
  [ -z "$patron" ] || grep -Eq "$patron" "$log" 2>/dev/null || echo fallo_no_aplicado
}


una() {
  local n="$1" cal="$2" d="$DIR_EJ" id="$ID_EJ"
  rehabilitar
  fijar_modo ninguno
  abrir_app "$APP" "$ACT"
  sleep 1
  local pid_antes; pid_antes="$(pid_de "$APP")"
  iniciar_registro "$d/medicion.log"
  case "$TIPO" in
    a) matar ;;
    b) fijar_modo excepcion ;;
    c) fijar_modo sin_respuesta ;;
    d) fijar_modo sin_red; abrir_vista; sleep 3; "$ADB" shell input keyevent KEYCODE_BACK ;;
  esac
  sleep 1
  sondear "$APP" "$id"   # en b) y c) el sondeo es lo que hace llegar la operación al servicio
  esperar_linea "$d/medicion.log" "\"sondeo_inicio\".*$id" 10 || true
  sleep 6                # tiempo límite del contrato (3 s) con margen
  local pid_despues; pid_despues="$(pid_de "$APP")"
  terminar_registro
  fijar_modo ninguno
  escribir_meta "$d" fecha="$(date -Iseconds)" pid_antes="$pid_antes" pid_despues="$pid_despues"
}
repetir una
echo "Listo: $SERIE_DIR"
