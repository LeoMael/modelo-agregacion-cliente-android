#!/usr/bin/env bash
# Configuración común del entorno de medición (la cargan preparar.sh, emulador.sh y medir_todo.sh).
# Todo se puede cambiar con variables de entorno, de modo que sirva igual en el PC y en la laptop.

ENTORNO_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
RAIZ_PROTOTIPO="$(cd "$ENTORNO_DIR/../.." && pwd)"          # 06_prototipo/
RAIZ_REPO="$(cd "$RAIZ_PROTOTIPO/.." && pwd)"

# Android SDK
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
AVDMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager"
export ADB="${ADB:-$ANDROID_HOME/platform-tools/adb}"
EMULADOR="$ANDROID_HOME/emulator/emulator"

# Paquetes del SDK que usa el prototipo (Cap. III, Tabla de software)
API=35
IMAGEN="system-images;android-$API;google_apis;x86_64"
PAQUETES_SDK=("platform-tools" "emulator" "platforms;android-$API" "build-tools;35.0.0" "$IMAGEN")

# Dispositivo virtual de la medición (Cap. III, Tabla de equipos)
AVD="${AVD:-tesis_api35}"
AVD_PERFIL="${AVD_PERFIL:-pixel_6}"
AVD_NUCLEOS="${AVD_NUCLEOS:-4}"
# Modo de poca memoria (laptop de 16 GB): POCA_RAM=1 reduce la RAM del emulador y de Gradle.
if [ "${POCA_RAM:-0}" = 1 ]; then
  AVD_RAM="${AVD_RAM:-2048}"
  export GRADLE_ARGS="${GRADLE_ARGS:--Dorg.gradle.jvmargs=-Xmx1g -Pkotlin.compiler.execution.strategy=in-process}"
else
  AVD_RAM="${AVD_RAM:-3072}"
fi

# Claves de firma: FUERA del repositorio (se copian por USB, nunca por git).
CLAVES_PROTOTIPO="${CLAVES_PROTOTIPO:-$(cd "$RAIZ_REPO/.." && pwd)/claves_prototipo}"

# Proyectos de Gradle con app Android: carpeta → nombre de la clave (vacío = sin firma propia)
declare -A CLAVE_DE=(
  [nucleo-host]=nucleo
  [servicios/biblioteca]=biblioteca
  [servicios/calendario]=calendario
  [servicios/alquilaya]=alquilaya
  [linea-base]=""
)

# JDK 21: Gradle 8.14 no funciona con Java 25.
buscar_jdk21() {
  local c
  for c in "${JAVA_HOME:-}" /usr/lib/jvm/temurin-21-jdk /usr/lib/jvm/java-21-temurin-jdk \
           /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-21-openjdk-amd64 /usr/lib/jvm/jdk-21*; do
    [ -n "$c" ] && [ -x "$c/bin/javac" ] && "$c/bin/java" -version 2>&1 | grep -q '"21' && { echo "$c"; return 0; }
  done
  return 1
}
JDK21="$(buscar_jdk21 || true)"
[ -n "$JDK21" ] && export JAVA_HOME="$JDK21"

ok()    { printf '  \033[32m✓\033[0m %s\n' "$*"; }
aviso() { printf '  \033[33m!\033[0m %s\n' "$*"; }
error() { printf '  \033[31m✗\033[0m %s\n' "$*" >&2; }
titulo(){ printf '\n\033[1m%s\033[0m\n' "$*"; }
