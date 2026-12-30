#!/usr/bin/env python3
"""Indicadores estáticos (deterministas; se miden una vez por cambio): I4, I9 y RA3, en O₁ y O₂.

Uso:
    python3 pruebas/metricas/estaticas.py            # imprime JSON y escribe resultados/estaticas.json
    python3 pruebas/metricas/estaticas.py --lineas COMMIT_A COMMIT_B   # I1/I2 del núcleo entre dos commits

I4 (Ce): dependencias del núcleo hacia servicios, en la configuración de compilación y en el código.
I9: ¿cada servicio se construye sin depender del código del núcleo? (configuración + imports).
RA3 (referencias_entre_servicios): cuántas veces un servicio nombra el paquete de OTRO servicio en su
código Kotlin, cadenas y recursos, <queries>/AndroidManifest, manifiesto JSON o configuración de build
(O₂); en O₁, cuántas veces un módulo feature nombra el paquete o el proyecto Gradle de otro. Debe ser
0: los servicios solo se comunican por los eventos del núcleo (O₂) o por el cableado de :app (O₁).
Complementa a la prueba automática nucleo-host/arquitectura-test (Konsist), que verifica lo mismo.
"""
import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
CONFIG = ("settings.gradle.kts", "build.gradle.kts", "libs.versions.toml")
SERVICIOS = {"biblioteca": "edu.ejemplo.servicio.biblioteca", "calendario": "edu.ejemplo.servicio.calendario",
             "alquilaya": "pe.alquilaya.servicio"}
# Archivos revisados para RA3: código, recursos y manifiestos (XML), manifiesto del servicio (JSON),
# configuración de build y propiedades. No se revisan build/ ni .gradle/ (salidas generadas).
SUFIJOS_RA3 = {".kt", ".kts", ".java", ".xml", ".json", ".toml", ".properties", ".pro"}
COMENTARIO = re.compile(r"^\s*(//|/\*|\*|<!--|#)")


def archivos(carpeta: Path, nombres=None, sufijo=None):
    for p in carpeta.rglob("*"):
        if "/build/" in p.as_posix() or "/.gradle/" in p.as_posix() or not p.is_file():
            continue
        if (nombres and p.name in nombres) or (sufijo and p.suffix == sufijo):
            yield p


def lineas_sin_comentarios(p: Path):
    """(n.º de línea real, texto) de las líneas que no son comentario."""
    return [(i, l) for i, l in enumerate(p.read_text(encoding="utf-8", errors="replace").splitlines(), 1)
            if not COMENTARIO.match(l)]


def coincidencias(carpeta: Path, patron: re.Pattern, nombres=None, sufijo=None):
    hallazgos = []
    for p in archivos(carpeta, nombres, sufijo):
        for i, l in lineas_sin_comentarios(p):
            if patron.search(l):
                hallazgos.append(f"{p.relative_to(RAIZ)}:{i}: {l.strip()}")
    return hallazgos


def patron_de(textos) -> re.Pattern:
    return re.compile("|".join(rf"(?<![\w.]){re.escape(t)}(?![\w])" for t in textos))


def referencias_entre_servicios_modelo():
    """RA3 en O₂: un servicio no nombra el paquete de otro en ningún archivo fuente ni recurso."""
    hallazgos = []
    for caso in SERVICIOS:
        otros = [p for c, p in SERVICIOS.items() if c != caso]
        hallazgos += [h for p in archivos_ra3(RAIZ / "servicios" / caso) for h in buscar(p, patron_de(otros))]
    return hallazgos


def referencias_entre_servicios_linea_base():
    """RA3 en O₁: un módulo feature no nombra el paquete Kotlin ni el proyecto Gradle de otro."""
    hallazgos = []
    for caso in SERVICIOS:
        otros = [c for c in SERVICIOS if c != caso]
        patron = patron_de([f"edu.ejemplo.lineabase.{c}" for c in otros] + [f":feature:{c}" for c in otros])
        hallazgos += [h for p in archivos_ra3(RAIZ / "linea-base" / "feature" / caso) for h in buscar(p, patron)]
    return hallazgos


def archivos_ra3(carpeta: Path):
    for p in sorted(carpeta.rglob("*")):
        rel = p.relative_to(carpeta).parts
        if p.is_file() and p.suffix in SUFIJOS_RA3 and not {"build", ".gradle", ".kotlin"} & set(rel) \
                and p.name != "local.properties":
            yield p


def buscar(p: Path, patron: re.Pattern):
    return [f"{p.relative_to(RAIZ)}:{i}: {l.strip()}" for i, l in lineas_sin_comentarios(p) if patron.search(l)]


def modelo():
    nucleo = RAIZ / "nucleo-host"
    paquetes = "|".join(re.escape(v) for v in SERVICIOS.values())
    i4 = coincidencias(nucleo, re.compile(rf"servicios/|includeBuild|edu\.ejemplo\.servicio|pe\.alquilaya|:feature:"), nombres=CONFIG)
    i4 += coincidencias(nucleo, re.compile(rf"^\s*import\s+({paquetes})\b"), sufijo=".kt")
    i9 = {}
    for caso in SERVICIOS:
        d = RAIZ / "servicios" / caso
        h = coincidencias(d, re.compile(r"nucleo-host|includeBuild|project\(\"?:?nucleo|edu\.ejemplo\.nucleo:"), nombres=CONFIG)
        h += coincidencias(d, re.compile(r"^\s*import\s+edu\.ejemplo\.nucleo\."), sufijo=".kt")
        i9[caso] = {"independiente": not h, "hallazgos": h}
    ra3 = referencias_entre_servicios_modelo()
    return {"I4_dependencias_nucleo_a_servicios": len(i4), "I4_detalle": i4, "I9": i9,
            "referencias_entre_servicios": len(ra3), "referencias_entre_servicios_detalle": ra3,
            "mecanismo_entre_servicios": "eventos publicados al núcleo y entregados por él a los suscriptores (contrato)"}


def linea_base():
    lb = RAIZ / "linea-base"
    deps = coincidencias(lb / "app", re.compile(r'project\(":feature:'), nombres=CONFIG)
    i9 = {}
    for caso in SERVICIOS:
        h = coincidencias(lb / "feature" / caso, re.compile(r'project\(":(core|app)"\)'), nombres=CONFIG)
        i9[caso] = {"independiente": not h, "hallazgos": h}
    ra3 = referencias_entre_servicios_linea_base()
    return {"I4_dependencias_nucleo_a_servicios": len(deps), "I4_detalle": deps, "I9": i9,
            "referencias_entre_servicios": len(ra3), "referencias_entre_servicios_detalle": ra3,
            "mecanismo_entre_servicios": "cableado en :app (Modulos: alquilaYa.alAgendar → calendario.agregarVisita); "
                                         "los módulos no se conocen entre sí, pero :app conoce a todos (I4)"}


def lineas(a: str, b: str):
    salida = subprocess.run(["git", "-C", str(RAIZ), "diff", "--numstat", a, b, "--", "nucleo-host/"],
                            capture_output=True, text=True, check=True).stdout
    total = sum(int(x) for l in salida.splitlines() for x in l.split()[:2] if x.isdigit())
    return {"desde": a, "hasta": b, "lineas_nucleo": total, "detalle": salida.splitlines()}


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--lineas", nargs=2, metavar=("COMMIT_A", "COMMIT_B"))
    a = p.parse_args()
    if a.lineas:
        print(json.dumps(lineas(*a.lineas), ensure_ascii=False, indent=2))
        return 0
    r = {"O2_modelo": modelo(), "O1_linea_base": linea_base()}
    destino = RAIZ / "pruebas" / "resultados"
    destino.mkdir(parents=True, exist_ok=True)
    (destino / "estaticas.json").write_text(json.dumps(r, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps(r, ensure_ascii=False, indent=2))
    return 0


if __name__ == "__main__":
    sys.exit(main())
