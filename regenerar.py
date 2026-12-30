#!/usr/bin/env python3
"""Regenera todos los resultados y las figuras desde datos/crudos/ con un solo comando:

    python -I regenerar.py
"""
import subprocess
import sys
from pathlib import Path

AQUI = Path(__file__).resolve().parent
for script in ("B5_preparar_analizar.py", "B6_generar_figuras.py"):
    subprocess.run([sys.executable, "-I", str(AQUI / script)], check=True)
