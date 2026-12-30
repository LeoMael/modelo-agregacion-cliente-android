#!/usr/bin/env python3
"""Valida el manifiesto de un servicio contra el contrato (kit de integración, Anexo I paso 3).

Uso:
    python3 kit/validar_manifiesto.py ruta/a/manifiesto_servicio.json [--paquete id.del.paquete]

Comprueba: el JSON Schema del contrato (contrato/manifiesto.schema.json), que los ámbitos y eventos
existan en el contrato (contrato/ambitos/, contrato/eventos/) y, si se indica, que "id" coincida con
el paquete. Requiere `pip install jsonschema`. Sale con código 1 si hay errores.
"""
import argparse
import json
import sys
from pathlib import Path

try:
    import jsonschema
except ImportError:
    sys.exit("Falta la biblioteca jsonschema: pip install jsonschema")

CONTRATO = Path(__file__).resolve().parent.parent / "contrato"


def validar(manifiesto: dict, paquete: str | None = None) -> list[str]:
    errores = []
    esquema = json.loads((CONTRATO / "manifiesto.schema.json").read_text(encoding="utf-8"))
    validador = jsonschema.Draft202012Validator(esquema, format_checker=jsonschema.FormatChecker())
    for e in sorted(validador.iter_errors(manifiesto), key=lambda e: list(e.absolute_path)):
        ruta = "/".join(str(p) for p in e.absolute_path) or "(raíz)"
        errores.append(f"{ruta}: {e.message}")

    ambitos = {p.name.removesuffix(".schema.json") for p in (CONTRATO / "ambitos").glob("*.schema.json")}
    for a in manifiesto.get("ambitos", []):
        if isinstance(a, dict) and a.get("ambito") not in ambitos:
            errores.append(f"ámbito no definido en el contrato: {a.get('ambito')}")

    eventos = {p.name.removesuffix(".schema.json") for p in (CONTRATO / "eventos").glob("*.schema.json")}
    for tipo in ("publica", "suscribe"):
        for ev in manifiesto.get("eventos", {}).get(tipo, []):
            if ev not in eventos:
                errores.append(f"evento sin esquema en el contrato ({tipo}): {ev}")

    if paquete and manifiesto.get("id") != paquete:
        errores.append(f'"id" ({manifiesto.get("id")}) no coincide con el paquete ({paquete})')
    return errores


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("manifiesto", type=Path)
    p.add_argument("--paquete")
    a = p.parse_args()
    try:
        datos = json.loads(a.manifiesto.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as e:
        print(f"✗ No se pudo leer el manifiesto: {e}")
        return 1
    errores = validar(datos, a.paquete)
    if errores:
        print(f"✗ {a.manifiesto}: {len(errores)} error(es)")
        for e in errores:
            print(f"  - {e}")
        return 1
    print(f"✓ {a.manifiesto}: válido para el contrato {datos.get('contract_version')}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
