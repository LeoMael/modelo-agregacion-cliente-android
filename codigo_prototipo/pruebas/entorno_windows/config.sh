#!/usr/bin/env bash
# Configuración del entorno de medición en Windows (Git Bash). La cargan preparar.sh, emulador.sh,
# medir_todo.sh y ejecutar.sh de esta carpeta. Fija lo que cambia en Windows y luego carga la
# configuración común de ../entorno/config.sh, que no se modifica (es la misma de la laptop con Linux).
#
# Diferencias con Linux que se resuelven aquí, sin tocar los scripts compartidos:
#  - Android SDK en %LOCALAPPDATA%\Android\Sdk; ejecutables .exe y .bat.
#  - Rutas en formato mixto (C:/Users/...): las entienden bash, git, Java, Gradle, adb y Python.
#  - JDK 21 en las rutas típicas de Windows (Android Studio trae uno en jbr/).
#  - El «python3» de Git Bash es el atajo de la Tienda de Microsoft: bin/python3 lo reemplaza por el
#    Python real (variable PYTHON), con E/S en UTF-8.

if [ -z "${BASH_VERSION:-}" ]; then echo "Ejecute estos scripts con Git Bash." >&2; exit 1; fi
case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) ;;
  *) echo "entorno_windows/ es solo para Windows (Git Bash). En Linux use pruebas/entorno/." >&2; exit 1 ;;
esac

WIN_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd -W)"            # C:/.../pruebas/entorno_windows

# Ruta en formato mixto (C:/a/b), la que entienden a la vez bash y los programas nativos de Windows.
ruta_win() { cygpath -m "$1"; }

# Android SDK
if [ -z "${ANDROID_HOME:-}" ]; then
  ANDROID_HOME="${ANDROID_SDK_ROOT:-${LOCALAPPDATA:+$(ruta_win "$LOCALAPPDATA")/Android/Sdk}}"
fi
export ANDROID_HOME="$(ruta_win "$ANDROID_HOME")"
export ADB="$(ruta_win "${ADB:-$ANDROID_HOME/platform-tools/adb.exe}")"

# JDK 21: si no está fijado, se busca en las rutas típicas de Windows (la configuración común lo valida).
buscar_jdk21_windows() {
  local c
  for c in "${JAVA_HOME:-}" "C:/Program Files/Android/Android Studio/jbr" "C:/Program Files/Android Studio/jbr" \
           "${LOCALAPPDATA:+$(ruta_win "$LOCALAPPDATA")/Programs/Android Studio/jbr}" \
           "C:/Program Files/Java/jdk-21"* "C:/Program Files/Eclipse Adoptium/jdk-21"* \
           "C:/Program Files/Microsoft/jdk-21"*; do
    [ -n "$c" ] && [ -x "$c/bin/javac" ] && "$c/bin/java" -version 2>&1 | grep -q '"21' && { ruta_win "$c"; return 0; }
  done
  return 1
}
JAVA_HOME="$(buscar_jdk21_windows || true)"
if [ -n "$JAVA_HOME" ]; then export JAVA_HOME; else unset JAVA_HOME; fi

# Python real (no el atajo de WindowsApps). Se puede fijar con PYTHON=<ruta a python.exe>.
buscar_python() {
  local c r
  for c in "${PYTHON:-}" python py; do
    [ -n "$c" ] || continue
    r="$(command -v "$c" 2>/dev/null)" || continue
    case "$r" in */WindowsApps/*) continue ;; esac
    if [ "$c" = py ]; then r="$(py -3 -c 'import sys; print(sys.executable)' 2>/dev/null | tr -d '\r')" || continue; fi
    "$r" -c 'import sys; sys.exit(sys.version_info < (3, 9))' 2>/dev/null && { ruta_win "$r"; return 0; }
  done
  return 1
}
PYTHON="$(buscar_python || true)"
export PYTHON PYTHONUTF8=1 PYTHONIOENCODING=utf-8
# bin/python3 (llama a $PYTHON) va antes que el atajo de WindowsApps; platform-tools para adb a mano.
export PATH="$(cygpath -u "$WIN_DIR/bin"):$(cygpath -u "$ANDROID_HOME/platform-tools"):$PATH"

# Configuración común (AVD, imagen, paquetes del SDK, claves, CLAVE_DE, ok/aviso/error/titulo).
source "$(cygpath -u "$WIN_DIR/../entorno/config.sh")"

# Lo que la configuración común fija con nombres de Linux:
RAIZ_PROTOTIPO="$(ruta_win "$RAIZ_PROTOTIPO")"; RAIZ_REPO="$(ruta_win "$RAIZ_REPO")"
ENTORNO_DIR="$(ruta_win "$ENTORNO_DIR")"
CLAVES_PROTOTIPO="$(ruta_win "$CLAVES_PROTOTIPO")"
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager.bat"
AVDMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager.bat"
EMULADOR="$ANDROID_HOME/emulator/emulator.exe"
APKSIGNER="$ANDROID_HOME/build-tools/35.0.0/apksigner.bat"
# Carpeta de los AVD (la misma regla que usa el emulador).
if [ -n "${ANDROID_AVD_HOME:-}" ]; then AVD_HOME="$ANDROID_AVD_HOME"
elif [ -n "${ANDROID_USER_HOME:-}" ]; then AVD_HOME="$ANDROID_USER_HOME/avd"
elif [ -n "${ANDROID_SDK_HOME:-}" ]; then AVD_HOME="$ANDROID_SDK_HOME/.android/avd"
else AVD_HOME="$USERPROFILE/.android/avd"; fi
AVD_HOME="$(ruta_win "$AVD_HOME")"
# Los resultados, si se dan con barras invertidas (C:\...), se pasan a formato mixto.
[ -n "${RESULTADOS:-}" ] && export RESULTADOS="$(ruta_win "$RESULTADOS")"
true
