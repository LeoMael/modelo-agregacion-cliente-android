#!/usr/bin/env bash
# Prepara el PC con Windows para medir O₁ y O₂ (equivale a ../entorno/preparar.sh, que es para Linux).
# Es idempotente: se puede ejecutar varias veces. Se ejecuta en Git Bash.
# Hace: finales de línea LF en este clon, comprobación de WHPX, disco y RAM, herramientas, Android SDK
# + imagen API 35, AVD, local.properties, firma.properties (desde las claves fuera del repo, verificando
# las huellas), compilación de las 5 apps debug, árbol de git limpio, parches aplicables y VPS en línea.
# No instala programas de Windows: si falta alguno, dice cómo instalarlo (winget) y se detiene.
# Uso: pruebas/entorno_windows/preparar.sh            (POCA_RAM=1 en un equipo de 16 GB)
set -euo pipefail
source "$(dirname "$0")/config.sh"

falta() {   # falta <qué> <cómo instalarlo>
  error "Falta $1. Instálelo (PowerShell): $2"; error "Luego abra de nuevo Git Bash y repita este script."; exit 1
}

titulo "0. Finales de línea (LF)"
# Con core.autocrlf=true (lo habitual en Windows) git saca los .sh, .py, .patch y gradlew con CRLF:
# bash y patch fallan. Se fija core.autocrlf=input SOLO en este clon y se pasan a LF los archivos de
# texto de 06_prototipo/ que estén con CRLF, siempre que su contenido sea el registrado (sin perder nada).
if [ "$(git -C "$RAIZ_REPO" config core.autocrlf || true)" != input ]; then
  git -C "$RAIZ_REPO" config --local core.autocrlf input
  aviso "core.autocrlf=input fijado en este clon (antes: $(git -C "$RAIZ_REPO" config --global core.autocrlf || echo 'sin valor'))"
fi
convertidos=0; distintos=()
while IFS= read -r f; do
  [ -n "$f" ] || continue
  if [ "$(tr -d '\r' < "$RAIZ_REPO/$f" | git -C "$RAIZ_REPO" hash-object --stdin)" = "$(git -C "$RAIZ_REPO" rev-parse ":$f")" ]; then
    tr -d '\r' < "$RAIZ_REPO/$f" > "$RAIZ_REPO/$f.lf" && mv "$RAIZ_REPO/$f.lf" "$RAIZ_REPO/$f"
    convertidos=$((convertidos + 1))
  else distintos+=("$f"); fi
done < <(git -C "$RAIZ_REPO" ls-files --eol -- 06_prototipo | awk -F'\t' '$1 ~ /^i\/lf +w\/crlf/ {print $2}')
git -C "$RAIZ_REPO" update-index -q --refresh >/dev/null || true
[ ${#distintos[@]} -eq 0 ] || { error "Con CRLF y además con cambios (no los toco): ${distintos[*]}"; exit 1; }
ok "Archivos de texto de 06_prototipo/ en LF ($convertidos convertidos)"

titulo "1. Sistema"
ok "$(powershell.exe -NoProfile -Command '$o = Get-CimInstance Win32_OperatingSystem; $o.Caption + [char]32 + $o.Version' 2>/dev/null | tr -d '\r') ($(uname -s))"
libre_gb=$(df -BG --output=avail "$(cygpath -u "$RAIZ_REPO")" | tail -1 | tr -dc 0-9)
[ "$libre_gb" -ge 10 ] && ok "Disco: ${libre_gb} GB libres" || aviso "Disco: solo ${libre_gb} GB libres (se recomiendan 10 GB o más)"
ram_gb=$(powershell.exe -NoProfile -Command '[math]::Round((Get-CimInstance Win32_ComputerSystem).TotalPhysicalMemory/1GB)' | tr -dc 0-9)
if [ "$ram_gb" -lt 20 ] && [ "${POCA_RAM:-0}" != 1 ]; then
  aviso "RAM de ${ram_gb} GB: conviene POCA_RAM=1 (emulador con 2 GB y Gradle limitado)."
else ok "RAM: ${ram_gb} GB"; fi

titulo "2. Herramientas"
for h in git curl unzip patch openssl cygpath; do
  command -v $h >/dev/null || falta "$h (viene con Git para Windows)" "winget install Git.Git"
done
ok "git, curl, unzip, patch y openssl (Git Bash)"
[ -n "${JAVA_HOME:-}" ] || falta "el JDK 21" "winget install EclipseAdoptium.Temurin.21.JDK   (o fije JAVA_HOME=<carpeta del JDK 21>)"
ok "JDK 21: $JAVA_HOME"
[ -n "$PYTHON" ] || falta "Python 3 (el python3 de la Tienda no sirve)" "winget install Python.Python.3.13"
if ! "$PYTHON" -c 'import matplotlib' 2>/dev/null; then
  aviso "Falta matplotlib: lo instalo con pip (para el usuario)."
  "$PYTHON" -m pip install --user matplotlib
fi
ok "Python $("$PYTHON" -c 'import sys;print(sys.version.split()[0])' | tr -d '\r') con matplotlib ($PYTHON)"

titulo "3. Android SDK ($ANDROID_HOME)"
if [ ! -f "$SDKMANAGER" ]; then
  aviso "Faltan las command-line tools: las descargo."
  tmp="$(mktemp -d)"
  curl -fL -o "$tmp/clt.zip" https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  unzip -q "$tmp/clt.zip" -d "$tmp" && rm -rf "$ANDROID_HOME/cmdline-tools/latest"
  mv "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"; rm -rf "$tmp"
fi
yes | "$SDKMANAGER" --licenses >/dev/null 2>&1 || true
"$SDKMANAGER" --install "${PAQUETES_SDK[@]}" >/dev/null 2>&1 || { error "sdkmanager no pudo instalar: ${PAQUETES_SDK[*]}"; exit 1; }
[ -d "$ANDROID_HOME/system-images/android-$API/google_apis/x86_64" ] || { error "No se instaló $IMAGEN"; exit 1; }
ok "Paquetes: ${PAQUETES_SDK[*]}"
ok "Emulador: $("$EMULADOR" -version 2>/dev/null | head -1 | tr -d '\r')"
# En Windows la aceleración es WHPX (Plataforma del hipervisor de Windows), el equivalente de KVM.
acel="$("$EMULADOR" -accel-check 2>&1 | tr -d '\r')"
if echo "$acel" | grep -qiE 'is installed and usable'; then ok "Aceleración: $(echo "$acel" | grep -iE 'installed and usable' | head -1)"
else
  error "El emulador no tiene aceleración por hardware:"; echo "$acel" | sed 's/^/      /' >&2
  error "Active la virtualización (SVM/VT-x) en la BIOS y la «Plataforma del hipervisor de Windows»:"
  error "  PowerShell como administrador: Enable-WindowsOptionalFeature -Online -FeatureName HypervisorPlatform  (y reinicie)"
  exit 1
fi

titulo "4. Dispositivo virtual ($AVD)"
if ! "$EMULADOR" -list-avds 2>/dev/null | tr -d '\r' | grep -qx "$AVD"; then
  echo no | "$AVDMANAGER" create avd -n "$AVD" -k "$IMAGEN" -d "$AVD_PERFIL" >/dev/null
fi
CFG="$AVD_HOME/$AVD.avd/config.ini"
[ -f "$CFG" ] || { error "No encuentro $CFG (¿ANDROID_AVD_HOME distinto?)"; exit 1; }
fijar() { grep -q "^$1" "$CFG" && sed -i "s|^$1 *=.*|$1=$2|" "$CFG" || echo "$1=$2" >> "$CFG"; }
fijar hw.cpu.ncore "$AVD_NUCLEOS"; fijar hw.ramSize "$AVD_RAM"; fijar hw.keyboard yes
ok "$AVD: $AVD_PERFIL, $AVD_NUCLEOS núcleos, $AVD_RAM MB, imagen API $API x86_64"

titulo "5. Proyectos: local.properties y firma.properties"
for p in nucleo-host servicios/biblioteca servicios/calendario servicios/alquilaya linea-base kit/plantilla-servicio kit/host-pruebas; do
  [ -d "$RAIZ_PROTOTIPO/$p" ] && echo "sdk.dir=$ANDROID_HOME" > "$RAIZ_PROTOTIPO/$p/local.properties"
done
ok "local.properties (ignorados por git)"
huella() {  # huella <clave>
  local pass; pass=$(grep '^clave=' "$CLAVES_PROTOTIPO/$1.firma.properties" | cut -d= -f2- | tr -d '\r')
  "$JAVA_HOME/bin/keytool" -J-Duser.language=en -list -v -keystore "$CLAVES_PROTOTIPO/$1.jks" \
    -storepass "$pass" -alias "$1" 2>/dev/null | tr -d '\r' | awk '/SHA256:/{print $2; exit}'
}
[ -d "$CLAVES_PROTOTIPO" ] || { error "No encuentro las claves en $CLAVES_PROTOTIPO. Cópielas por USB desde la laptop o fije CLAVES_PROTOTIPO=<carpeta>."; exit 1; }
H_NUCLEO="$(huella nucleo)"
for p in "${!CLAVE_DE[@]}"; do
  k="${CLAVE_DE[$p]}"; [ -n "$k" ] || continue
  f="$CLAVES_PROTOTIPO/$k.firma.properties"
  [ -f "$f" ] || { error "Falta $f"; exit 1; }
  tr -d '\r' < "$f" | sed "s|^archivo=.*|archivo=$CLAVES_PROTOTIPO/$k.jks|" > "$RAIZ_PROTOTIPO/$p/firma.properties"
done
# Las huellas deben coincidir con las publicadas (catálogo del VPS y HUELLA_NUCLEO de los servicios).
for k in biblioteca calendario alquilaya; do
  h="$(huella $k)"
  [ -n "$h" ] && grep -q "$h" "$RAIZ_PROTOTIPO/vps/config/catalogo.json" \
    || { error "La huella de $k no coincide con el catálogo: ¿son las claves correctas?"; exit 1; }
  [ -n "$H_NUCLEO" ] && grep -q "$H_NUCLEO" "$RAIZ_PROTOTIPO/servicios/$k/app/build.gradle.kts" \
    || { error "HUELLA_NUCLEO de $k no coincide con la clave del núcleo."; exit 1; }
done
ok "firma.properties copiados; las cuatro huellas coinciden con el catálogo y con HUELLA_NUCLEO"

titulo "6. Compilación de las variantes debug"
for p in nucleo-host servicios/biblioteca servicios/calendario servicios/alquilaya linea-base; do
  (cd "$RAIZ_PROTOTIPO/$p" && ./gradlew -q ${GRADLE_ARGS:-} :app:assembleDebug) && ok "$p"
done
for k in nucleo biblioteca calendario alquilaya; do
  case $k in nucleo) d=nucleo-host;; *) d=servicios/$k;; esac
  h=$("$APKSIGNER" verify --print-certs "$RAIZ_PROTOTIPO/$d/app/build/outputs/apk/debug/app-debug.apk" | tr -d '\r' \
      | awk -F': ' '/SHA-256 digest/{print toupper($2); exit}' | sed 's/../&:/g; s/:$//')
  [ -n "$h" ] && [ "$h" = "$(huella $k)" ] && ok "APK de $k firmada con su clave" || { error "APK de $k con otra firma"; exit 1; }
done

titulo "7. Condiciones de la medición"
if [ -n "$(git -C "$RAIZ_REPO" status --porcelain -- 06_prototipo/nucleo-host 06_prototipo/linea-base)" ]; then
  error "nucleo-host/ o linea-base/ tienen cambios sin confirmar: las series no arrancarán."; exit 1
fi
ok "Árbol de git limpio en nucleo-host/ y linea-base/ (commit $(git -C "$RAIZ_REPO" rev-parse --short HEAD))"
for pa in "$RAIZ_PROTOTIPO"/pruebas/linea-base/*.patch; do
  patch --dry-run -s -p1 -d "$RAIZ_PROTOTIPO/linea-base" < "$pa" >/dev/null \
    || { error "El parche $(basename "$pa") no se aplica sobre linea-base/ (¿finales de línea?)"; exit 1; }
done
ok "Los parches de la línea base se aplican"
URL_VPS="$(grep -h 'URL_VPS' "$RAIZ_PROTOTIPO/nucleo-host/app/build.gradle.kts" | grep -o 'https\?://[^\\"]*' | head -1)"
HOST_VPS="$(echo "$URL_VPS" | sed -E 's#https?://([^/]+).*#\1#')"
EMISOR="$(echo | openssl s_client -connect "$HOST_VPS:443" -servername "$HOST_VPS" 2>/dev/null \
  | openssl x509 -noout -issuer 2>/dev/null | tr -d '\r' || true)"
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
echo "  pruebas/entorno_windows/medir_todo.sh      (arranca el emulador, mide O₁ y luego O₂, y analiza)"
