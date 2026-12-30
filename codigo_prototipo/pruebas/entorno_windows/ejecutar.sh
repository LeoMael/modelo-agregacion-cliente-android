#!/usr/bin/env bash
# Ejecuta un comando con el entorno de Windows cargado (ADB, JAVA_HOME, python3 → $PYTHON, rutas).
# Sirve para correr a mano un escenario compartido o una métrica, sin cambiarlos. Ejemplos:
#   pruebas/entorno_windows/ejecutar.sh pruebas/escenarios/incorporar.sh linea-base biblioteca
#   SIN_PAUSA=1 pruebas/entorno_windows/ejecutar.sh pruebas/escenarios/todo.sh linea-base
#   pruebas/entorno_windows/ejecutar.sh python3 pruebas/metricas/analizar.py <carpeta>
set -euo pipefail
source "$(dirname "$0")/config.sh"
[ $# -gt 0 ] || { echo "Uso: ejecutar.sh <comando> [argumentos…]" >&2; exit 2; }
exec "$@"
