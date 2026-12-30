#!/usr/bin/env bash
# Prepara el equipo para medir O₁ y O₂ (PC o laptop). Es idempotente: se puede ejecutar varias veces.
# Hace: KVM, JDK 21, herramientas, Android SDK + imagen API 35, AVD, local.properties, firma.properties
# (desde las claves fuera del repo, verificando las huellas), compilación de las 5 apps debug,
# árbol de git limpio y VPS en línea. Lo que exige sudo lo pide en la terminal.
# Uso: pruebas/entorno/preparar.sh            (POCA_RAM=1 para la laptop de 16 GB)
set -euo pipefail
source "$(dirname "$0")/config.sh"

instalar_paquetes() {   # instalar_paquetes <dnf> <apt> <pacman>
  if command -v dnf >/dev/null; then sudo dnf install -y $1
  elif command -v apt-get >/dev/null; then sudo apt-get update -qq && sudo apt-get install -y $2
  elif command -v pacman >/dev/null; then sudo pacman -S --needed --noconfirm $3
  else error "No reconozco el gestor de paquetes: instale a mano: $1"; exit 1; fi
}

titulo "1. Sistema"
[ "$(uname -s)" = Linux ] || { error "Hace falta Linux (los scripts son bash y el emulador usa KVM)."; exit 1; }
ok "Linux $(uname -r)"
if [ -e /dev/kvm ]; then
  if [ -r /dev/kvm ] && [ -w /dev/kvm ]; then ok "KVM disponible"
  else aviso "Sin permiso sobre /dev/kvm: agrego el usuario al grupo kvm (cierre sesión y vuelva a entrar)."
       sudo usermod -aG kvm "$USER"; fi
else error "No hay /dev/kvm: active la virtualización (VT-x/AMD-V) en la BIOS."; exit 1; fi
libre_gb=$(df -BG --output=avail "$HOME" | tail -1 | tr -dc 0-9)
[ "$libre_gb" -ge 10 ] && ok "Disco: ${libre_gb} GB libres" || aviso "Disco: solo ${libre_gb} GB libres (se recomiendan 10 GB o más)"
ram_gb=$(free -g | awk '/^Mem:/{print $2}')
if [ "$ram_gb" -lt 20 ] && [ "${POCA_RAM:-0}" != 1 ]; then
  aviso "RAM de ${ram_gb} GB: conviene POCA_RAM=1 (emulador con 2 GB y Gradle limitado)."
else ok "RAM: ${ram_gb} GB"; fi

titulo "2. Herramientas"
faltan=()
for h in git curl unzip patch python3 openssl; do command -v $h >/dev/null || faltan+=("$h"); done
[ ${#faltan[@]} -eq 0 ] || instalar_paquetes "${faltan[*]}" "${faltan[*]}" "${faltan[*]}"
ok "git, curl, unzip, patch, openssl y python3"
if [ -z "$JDK21" ]; then
  aviso "Falta el JDK 21: lo instalo."
  instalar_paquetes java-21-openjdk-devel openjdk-21-jdk jdk21-openjdk
  JDK21="$(buscar_jdk21)"; export JAVA_HOME="$JDK21"
fi
ok "JDK 21: $JAVA_HOME"
if ! python3 -c 'import matplotlib' 2>/dev/null; then
  aviso "Falta matplotlib: lo instalo."
  instalar_paquetes python3-matplotlib python3-matplotlib python-matplotlib || python3 -m pip install --user matplotlib
fi
ok "Python $(python3 -c 'import sys;print(sys.version.split()[0])') con matplotlib"

titulo "3. Android SDK ($ANDROID_HOME)"
if [ ! -x "$SDKMANAGER" ]; then
  aviso "Faltan las command-line tools: las descargo."
  tmp="$(mktemp -d)"
  curl -fL -o "$tmp/clt.zip" https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  unzip -q "$tmp/clt.zip" -d "$tmp" && rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"; rm -rf "$tmp"
fi
yes | "$SDKMANAGER" --licenses >/dev/null 2>&1 || true
"$SDKMANAGER" --install "${PAQUETES_SDK[@]}" >/dev/null
ok "Paquetes: ${PAQUETES_SDK[*]}"
ok "Emulador: $("$EMULADOR" -version 2>/dev/null | head -1)"

titulo "4. Dispositivo virtual ($AVD)"
if ! "$EMULADOR" -list-avds 2>/dev/null | grep -qx "$AVD"; then
  echo no | "$AVDMANAGER" create avd -n "$AVD" -k "$IMAGEN" -d "$AVD_PERFIL" >/dev/null
fi
CFG="$HOME/.android/avd/$AVD.avd/config.ini"
fijar() { grep -q "^$1" "$CFG" && sed -i "s|^$1 *=.*|$1=$2|" "$CFG" || echo "$1=$2" >> "$CFG"; }
fijar hw.cpu.ncore "$AVD_NUCLEOS"; fijar hw.ramSize "$AVD_RAM"; fijar hw.keyboard yes
ok "$AVD: $AVD_PERFIL, $AVD_NUCLEOS núcleos, $AVD_RAM MB, imagen API $API x86_64"

titulo "5. Proyectos: local.properties y firma.properties"
for p in nucleo-host servicios/biblioteca servicios/calendario servicios/alquilaya linea-base kit/plantilla-servicio kit/host-pruebas; do
  [ -d "$RAIZ_PROTOTIPO/$p" ] && echo "sdk.dir=$ANDROID_HOME" > "$RAIZ_PROTOTIPO/$p/local.properties"
done
ok "local.properties (ignorados por git)"
[ -d "$CLAVES_PROTOTIPO" ] || { error "No encuentro las claves en $CLAVES_PROTOTIPO. Cópielas por USB desde la laptop o fije CLAVES_PROTOTIPO=<carpeta>."; exit 1; }
huella() {  # huella <clave>
  local pass; pass=$(grep '^clave=' "$CLAVES_PROTOTIPO/$1.firma.properties" | cut -d= -f2-)
  "$JAVA_HOME/bin/keytool" -J-Duser.language=en -list -v -keystore "$CLAVES_PROTOTIPO/$1.jks" \
    -storepass "$pass" -alias "$1" 2>/dev/null | awk '/SHA256:/{print $2; exit}'
}
H_NUCLEO="$(huella nucleo)"
for p in "${!CLAVE_DE[@]}"; do
  k="${CLAVE_DE[$p]}"; [ -n "$k" ] || continue
  f="$CLAVES_PROTOTIPO/$k.firma.properties"
  [ -f "$f" ] || { error "Falta $f"; exit 1; }
  sed "s|^archivo=.*|archivo=$CLAVES_PROTOTIPO/$k.jks|" "$f" > "$RAIZ_PROTOTIPO/$p/firma.properties"
  chmod 600 "$RAIZ_PROTOTIPO/$p/firma.properties"
done
# Las huellas deben coincidir con las publicadas (catálogo del VPS y HUELLA_NUCLEO de los servicios).
for k in biblioteca calendario alquilaya; do
  grep -q "$(huella $k)" "$RAIZ_PROTOTIPO/vps/config/catalogo.json" \
    || { error "La huella de $k no coincide con el catálogo: ¿son las claves correctas?"; exit 1; }
  grep -q "$H_NUCLEO" "$RAIZ_PROTOTIPO/servicios/$k/app/build.gradle.kts" \
    || { error "HUELLA_NUCLEO de $k no coincide con la clave del núcleo."; exit 1; }
done
ok "firma.properties copiados; las cuatro huellas coinciden con el catálogo y con HUELLA_NUCLEO"

titulo "6. Compilación de las variantes debug"
for p in nucleo-host servicios/biblioteca servicios/calendario servicios/alquilaya linea-base; do
  (cd "$RAIZ_PROTOTIPO/$p" && ./gradlew -q ${GRADLE_ARGS:-} :app:assembleDebug) && ok "$p"
done
APKSIGNER="$ANDROID_HOME/build-tools/35.0.0/apksigner"
for k in nucleo biblioteca calendario alquilaya; do
  case $k in nucleo) d=nucleo-host;; *) d=servicios/$k;; esac
  h=$(PATH="$JAVA_HOME/bin:$PATH" "$APKSIGNER" verify --print-certs "$RAIZ_PROTOTIPO/$d/app/build/outputs/apk/debug/app-debug.apk" \
      | awk -F': ' '/SHA-256 digest/{print toupper($2); exit}' | sed 's/../&:/g; s/:$//')
  [ "$h" = "$(huella $k)" ] && ok "APK de $k firmada con su clave" || { error "APK de $k con otra firma"; exit 1; }
done

titulo "7. Condiciones de la medición"
if [ -n "$(git -C "$RAIZ_REPO" status --porcelain -- 06_prototipo/nucleo-host 06_prototipo/linea-base)" ]; then
  error "nucleo-host/ o linea-base/ tienen cambios sin confirmar: las series no arrancarán."; exit 1
fi
ok "Árbol de git limpio en nucleo-host/ y linea-base/ (commit $(git -C "$RAIZ_REPO" rev-parse --short HEAD))"
URL_VPS="$(grep -h 'URL_VPS' "$RAIZ_PROTOTIPO/nucleo-host/app/build.gradle.kts" | grep -o 'https\?://[^\\"]*' | head -1)"
HOST_VPS="$(echo "$URL_VPS" | sed -E 's#https?://([^/]+).*#\1#')"
EMISOR="$(echo | openssl s_client -connect "$HOST_VPS:443" -servername "$HOST_VPS" 2>/dev/null \
  | openssl x509 -noout -issuer 2>/dev/null || true)"
if ! echo "$EMISOR" | grep -q "Let's Encrypt"; then
  error "El certificado que llega no es el de Let's Encrypt: ${EMISOR#issuer=}"
  error "Esta red intercepta el HTTPS (p. ej. un FortiGate). Las apps lo rechazarían y toda la medición"
  error "fallaría con SIN_CONEXION. Conéctese a otra red (casa, datos del celular) y repita."
  exit 1
fi
ok "Certificado de Let's Encrypt (la red no intercepta el HTTPS)"
[ "$(curl -fsS --max-time 10 "${URL_VPS%/}/salud" 2>/dev/null)" = ok ] && ok "Servidor simulado en línea" \
  || { error "El servidor simulado no responde en ${URL_VPS%/}/salud"; exit 1; }

titulo "Listo. Siguiente paso:"
echo "  pruebas/entorno/medir_todo.sh      (arranca el emulador, mide O₁ y luego O₂, y analiza)"
