#!/usr/bin/env bash
# Experimento completo de una configuración (Tabla 3.x del Cap. III): incorporar y retirar × 3 casos,
# comunicar, reposo y fallar a–d × 3 casos (sin el par calendario-d). Orden del experimento: primero
# toda la serie de O₁ (./todo.sh linea-base) y luego la de O₂ (./todo.sh modelo).
# Uso: todo.sh modelo|linea-base       (REPETICIONES y CALENTAMIENTO se pueden cambiar por entorno)
source "$(dirname "$0")/comun.sh"
cd "$(dirname "$0")"
CONFIG="${1:-}"; uso_config "$CONFIG"
comprobar_arbol_limpio      # aborta antes de empezar si nucleo-host/ o linea-base/ tienen cambios
esperar_instrumento

for caso in biblioteca calendario alquilaya; do
  ./incorporar.sh "$CONFIG" "$caso"
  ./retirar.sh "$CONFIG" "$caso"
  # retirar deja el servicio desinstalado (modelo): se reinstala para los escenarios siguientes.
  if [ "$CONFIG" = modelo ]; then
    "$ADB" install -r "$(apk_de "$caso")" >/dev/null
  fi
done
# En O₁, retirar deja instalada la app sin el último módulo: se reinstala la línea base completa.
[ "$CONFIG" = linea-base ] && construir_e_instalar_linea_base >/dev/null
# Pausa para iniciar sesión. Se lee de la terminal (/dev/tty), no de stdin, porque `adb shell`
# consume stdin; sin terminal (ejecución desatendida) se omite con SIN_PAUSA=1.
if [ "${SIN_PAUSA:-0}" != 1 ]; then
  echo "Inicie sesión en la aplicación base antes de continuar (Enter)."; read -r _ </dev/tty
fi
./comunicar.sh "$CONFIG"
./reposo.sh "$CONFIG"
for caso in biblioteca calendario alquilaya; do
  for tipo in a b c d; do
    [ "$caso-$tipo" = calendario-d ] && continue   # Calendario no usa red (ver fallar.sh)
    ./fallar.sh "$CONFIG" "$caso" "$tipo"
  done
done
python3 ../metricas/analizar.py "$RESULTADOS"
python3 ../metricas/estaticas.py >/dev/null
python3 ../metricas/graficos.py "$RESULTADOS" || echo "Aviso: no se generaron las figuras (¿falta matplotlib?)." >&2
