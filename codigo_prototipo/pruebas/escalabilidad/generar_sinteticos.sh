#!/usr/bin/env bash
# Genera N_MAX servicios sintéticos (por defecto 50) a partir de un servicio existente, Calendario
# académico, sin tocar su carpeta ni el núcleo:
#   1. Clave del «publicador sintético» en $CLAVES_PROTOTIPO/sintetico.jks (FUERA de git; se crea una vez).
#   2. Copia de servicios/calendario (solo archivos registrados en git) en _generado/sinteticos/, con
#      un product flavor por servicio: applicationId edu.ejemplo.sintetico.sNN y su propio manifiesto
#      del contrato (id = paquete, nombre «Sintético NN», suscrito a alquilaya.visita.agendada).
#   3. Compila todas las variantes debug en una sola invocación de Gradle y copia los APK a
#      _generado/apk/<paquete>.apk, verificando que la firma sea la de la clave sintética.
#   4. Escribe catalogo/catalogo_escalabilidad.json = catálogo publicado hoy + una entrada por servicio
#      sintético (las tres entradas reales, sin cambios).
# El código Kotlin del servicio no cambia: cada sintético es Calendario con otro paquete y otro
# manifiesto (mismo HUELLA_NUCLEO, por lo que solo atiende al núcleo real).
# Uso: pruebas/escalabilidad/generar_sinteticos.sh      (N_MAX=… para otro número; se puede repetir)
#      SOLO_CATALOGO=1 …/generar_sinteticos.sh            (solo rehace el catálogo, sin compilar)
set -euo pipefail
source "$(dirname "$0")/config.sh"

titulo "1. Clave del publicador sintético"
KEYTOOL="$JAVA_HOME/bin/keytool"
if [ ! -f "$CLAVE_SINTETICA" ]; then
  pass="$("$PYTHON" -c 'import secrets; print(secrets.token_urlsafe(18))')"
  "$KEYTOOL" -genkeypair -keystore "$CLAVE_SINTETICA" -storetype PKCS12 -alias sintetico -keyalg RSA \
    -keysize 2048 -validity 3650 -storepass "$pass" -keypass "$pass" \
    -dname "CN=Publicador sintetico (prueba de escalabilidad), O=Ejemplo, C=PE" >/dev/null 2>&1
  printf 'archivo=%s\nclave=%s\nalias=sintetico\nclave_alias=%s\n' "$CLAVE_SINTETICA" "$pass" "$pass" > "$FIRMA_SINTETICA"
  ok "Clave nueva: $CLAVE_SINTETICA (fuera del repositorio)"
else
  ok "Clave existente: $CLAVE_SINTETICA"
fi
pass="$(grep '^clave=' "$FIRMA_SINTETICA" | cut -d= -f2- | tr -d '\r')"
HUELLA="$("$KEYTOOL" -J-Duser.language=en -list -v -keystore "$CLAVE_SINTETICA" -storepass "$pass" -alias sintetico \
  | tr -d '\r' | sed -n 's/^[[:space:]]*SHA256: *//p' | head -1)"
[ -n "$HUELLA" ] || { error "No pude leer la huella SHA-256 de la clave sintética"; exit 1; }
ok "Huella SHA-256: $HUELLA"
grep -q "^sintetico " "$CLAVES_PROTOTIPO/huellas.txt" 2>/dev/null || echo "sintetico $HUELLA" >> "$CLAVES_PROTOTIPO/huellas.txt"

if [ "${SOLO_CATALOGO:-0}" != 1 ]; then
titulo "2. Proyecto generado ($N_MAX servicios)"
PROY="$GENERADO/sinteticos"
mkdir -p "$PROY"
# Copia limpia de los archivos registrados (sin build/, firma.properties ni local.properties).
rm -rf "$PROY/app/src"
(cd "$RAIZ_PROTOTIPO" && git ls-files -z servicios/calendario) | while IFS= read -r -d '' f; do
  dest="$PROY/${f#servicios/calendario/}"; mkdir -p "$(dirname "$dest")"; cp "$RAIZ_PROTOTIPO/$f" "$dest"
done
echo "sdk.dir=$ANDROID_HOME" > "$PROY/local.properties"
sed "s|^archivo=.*|archivo=$CLAVE_SINTETICA|" "$FIRMA_SINTETICA" | tr -d '\r' > "$PROY/firma.properties"
"$PYTHON" - "$PROY" "$N_MAX" "$PREFIJO_SINTETICO" <<'PY'
import json, pathlib, re, sys
proy, n, prefijo = pathlib.Path(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
(proy / "settings.gradle.kts").write_text(
    (proy / "settings.gradle.kts").read_text(encoding="utf-8").replace('rootProject.name = "calendario"', 'rootProject.name = "sinteticos"'),
    encoding="utf-8")
gradle = proy / "app" / "build.gradle.kts"
texto = gradle.read_text(encoding="utf-8")
sabores = "\n".join(
    f'        create("s{i:02d}") {{ dimension = "sintetico"; applicationId = "{prefijo}.s{i:02d}" }}' for i in range(1, n + 1))
bloque = ("    // Generado por pruebas/escalabilidad/generar_sinteticos.sh: un servicio sintético por sabor.\n"
          '    flavorDimensions += "sintetico"\n    productFlavors {\n' + sabores + "\n    }\n\n    signingConfigs {")
texto, k = re.subn(r"    signingConfigs \{", bloque, texto, count=1)
assert k == 1, "no encontré signingConfigs en app/build.gradle.kts"
gradle.write_text(texto, encoding="utf-8")
for i in range(1, n + 1):
    paq = f"{prefijo}.s{i:02d}"
    base = proy / "app" / "src" / f"s{i:02d}" / "res"
    (base / "raw").mkdir(parents=True, exist_ok=True)
    (base / "values").mkdir(parents=True, exist_ok=True)
    manifiesto = {
        "contract_version": "0.2", "id": paq, "nombre": f"Sintético {i:02d}", "version": "1.0.0",
        "publicador": {"nombre": "Publicador sintético (prueba de escalabilidad)", "tipo": "entidad_externa"},
        "puntos_de_extension": [{"tipo": "menu", "titulo": f"Sintético {i:02d}", "activity": ".MainActivity"}],
        "eventos": {"suscribe": ["alquilaya.visita.agendada"]},
        "red": {"requiere_internet": False},
    }
    (base / "raw" / "manifiesto_servicio.json").write_text(json.dumps(manifiesto, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    (base / "values" / "strings.xml").write_text(
        f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <string name="app_name">Sintético {i:02d}</string>\n</resources>\n',
        encoding="utf-8")
print(f"  {n} sabores y manifiestos escritos")
PY
if "$PYTHON" -c 'import jsonschema' 2>/dev/null; then
  "$PYTHON" "$RAIZ_PROTOTIPO/kit/validar_manifiesto.py" "$PROY/app/src/s01/res/raw/manifiesto_servicio.json" \
    --paquete "$(paquete_sintetico 1)" >/dev/null && ok "Manifiesto de s01 válido según el esquema del contrato"
else
  aviso "Sin jsonschema: no se validó el manifiesto con kit/validar_manifiesto.py"
fi

titulo "3. Compilación (todas las variantes debug)"
t0=$(date +%s)
(cd "$PROY" && ./gradlew -q ${GRADLE_ARGS:-} assembleDebug)
ok "Compilado en $(( $(date +%s) - t0 )) s"
mkdir -p "$APK_SINTETICOS"
for i in $(seq 1 "$N_MAX"); do
  s=$(printf 's%02d' "$i")
  cp "$PROY/app/build/outputs/apk/$s/debug/app-$s-debug.apk" "$APK_SINTETICOS/$(paquete_sintetico "$i").apk"
done
h="$("$APKSIGNER" verify --print-certs "$APK_SINTETICOS/$(paquete_sintetico 1).apk" | tr -d '\r' | sed -n 's/.*SHA-256 digest: //p' | head -1)"
[ "$(echo "$h" | tr -d ':' | tr a-f A-F)" = "$(echo "$HUELLA" | tr -d ':')" ] || { error "La firma del APK ($h) no es la de la clave sintética"; exit 1; }
ok "$N_MAX APK en ${APK_SINTETICOS#$RAIZ_PROTOTIPO/}, firmados con la clave sintética"
fi

titulo "4. Catálogo con las entradas sintéticas"
mkdir -p "$(dirname "$CATALOGO_ESC")"
VIGENTE="$GENERADO/catalogo_vigente.json"
curl -fsS --max-time 10 "${URL_VPS%/}/catalogo.json" -o "$VIGENTE" 2>/dev/null || cp "$RAIZ_PROTOTIPO/vps/config/catalogo.json" "$VIGENTE"
"$PYTHON" - "$CATALOGO_ESC" "$N_MAX" "$PREFIJO_SINTETICO" "$HUELLA" "$VIGENTE" <<'PY'
import json, sys
from datetime import datetime, timezone
salida, n, prefijo, huella = sys.argv[1], int(sys.argv[2]), sys.argv[3], sys.argv[4]
c = json.load(open(sys.argv[5], encoding="utf-8"))
reales = [s for s in c["servicios"] if not s["paquete"].startswith(prefijo + ".")]
c["servicios"] = reales + [
    {"paquete": f"{prefijo}.s{i:02d}", "huellas_sha256": [huella], "estado": "aprobado",
     "publicador": "Publicador sintético (prueba de escalabilidad)", "nivel_identidad": "L0"}
    for i in range(1, n + 1)]
c["actualizado"] = datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
json.dump(c, open(salida, "w", encoding="utf-8"), ensure_ascii=False, indent=2)
print(f"  {len(reales)} entradas reales sin cambios + {n} sintéticas")
PY
if "$PYTHON" -c 'import jsonschema' 2>/dev/null; then
  "$PYTHON" -c 'import json,sys,jsonschema; jsonschema.validate(json.load(open(sys.argv[1],encoding="utf-8")), json.load(open(sys.argv[2],encoding="utf-8")))' \
    "$CATALOGO_ESC" "$RAIZ_PROTOTIPO/contrato/catalogo.schema.json" && ok "Catálogo válido según contrato/catalogo.schema.json"
fi
ok "Listo: ${CATALOGO_ESC#$RAIZ_PROTOTIPO/}"
