#!/usr/bin/env bash
# Configuración de la prueba de escalabilidad (escenario «escalar»). La cargan todos los scripts de esta
# carpeta. Carga primero el entorno de Windows (../entorno_windows/config.sh: ADB, SDK, JDK, Python,
# claves) y fija lo propio del experimento. Todo se puede cambiar con variables de entorno.

ESC_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) source "$ESC_DIR/../entorno_windows/config.sh"; ESC_DIR="$(cygpath -m "$ESC_DIR")" ;;
  *) source "$ESC_DIR/../entorno/config.sh"; ruta_win() { echo "$1"; }; PYTHON="${PYTHON:-python3}"
     AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.android/avd}"; APKSIGNER="$ANDROID_HOME/build-tools/35.0.0/apksigner" ;;
esac

# --- Servicios sintéticos ---------------------------------------------------------------------
N_MAX="${N_MAX:-50}"                                   # cuántos se generan (s01 … sNN)
PREFIJO_SINTETICO="edu.ejemplo.sintetico"              # applicationId = $PREFIJO_SINTETICO.sNN
GENERADO="$ESC_DIR/_generado"                          # proyecto y APK generados (ignorado por git)
APK_SINTETICOS="$GENERADO/apk"
CLAVE_SINTETICA="$CLAVES_PROTOTIPO/sintetico.jks"      # clave del «publicador sintético», FUERA de git
FIRMA_SINTETICA="$CLAVES_PROTOTIPO/sintetico.firma.properties"
CATALOGO_ESC="$ESC_DIR/catalogo/catalogo_escalabilidad.json"   # catálogo vigente + entradas sintéticas
paquete_sintetico() { printf '%s.s%02d\n' "$PREFIJO_SINTETICO" "$1"; }

# --- Diseño ------------------------------------------------------------------------------------
NIVELES="${NIVELES:-1 5 10 20 30 40 50}"               # N = servicios sintéticos suscriptores
PERFILES="${PERFILES:-2.5 3 4 8}"                       # GB de RAM del dispositivo virtual (2,5 = mínimo que el
                                                        # emulador 37.2.13 admite con la imagen API 35: sube 2048 a 2560 MB)
REPETICIONES="${REPETICIONES:-10}"                      # ciclos medidos por nivel
CALENTAMIENTO="${CALENTAMIENTO:-1}"                     # ciclos descartados por nivel (se registran)
ASENTAR_S="${ASENTAR_S:-10}"                            # espera tras el evento, antes de la ventana de reposo
VENTANA_S="${VENTANA_S:-15}"                            # ventana de reposo: CPU y batería
LIMITE_CONTRATO_MS=3000                                 # tiempo límite local del contrato (Contrato.kt)
# Catálogo: «vps» (las entradas sintéticas están en el catálogo publicado) o «local» (copia guardada del
# núcleo + red del núcleo bloqueada). «auto» elige vps si el catálogo publicado ya las tiene.
CATALOGO="${CATALOGO:-auto}"
BATERIA="${BATERIA:-1}"                                 # 1 = registra batterystats en cada ciclo

# --- Dispositivos virtuales --------------------------------------------------------------------
avd_de() { echo "esc_api35_$(echo "$1" | tr . _)g"; }   # esc_api35_2_5g, _3g, _4g, _8g (tesis_api35 no se toca)
RAM_MB_DE() { awk -v g="$1" 'BEGIN { printf "%d", g * 1024 }'; }

# --- Apps ---------------------------------------------------------------------------------------
PAQ_NUCLEO=edu.ejemplo.nucleo
PAQ_PUBLICADOR=pe.alquilaya.servicio                    # publicador real del evento (AlquilaYa)
EVENTO_ESC=alquilaya.visita.agendada
APK_NUCLEO_ESC="${APK_NUCLEO_ESC:-$RAIZ_PROTOTIPO/nucleo-host/app/build/outputs/apk/debug/app-debug.apk}"
APK_PUBLICADOR="${APK_PUBLICADOR:-$RAIZ_PROTOTIPO/servicios/alquilaya/app/build/outputs/apk/debug/app-debug.apk}"
RESULTADOS_ESC="$(ruta_win "${RESULTADOS_ESC:-$ESC_DIR/resultados}")"

URL_VPS="${URL_VPS:-$(grep -h 'URL_VPS' "$RAIZ_PROTOTIPO/nucleo-host/app/build.gradle.kts" | grep -o 'https\?://[^\\"]*' | head -1)}"
true
