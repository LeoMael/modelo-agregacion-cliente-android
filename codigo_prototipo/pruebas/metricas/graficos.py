#!/usr/bin/env python3
"""Diagramas de caja de tiempos y memoria, O₁ frente a O₂, a partir de fichas.csv (analizar.py).

Uso:
    python3 pruebas/metricas/graficos.py [carpeta_resultados] [--salida carpeta]

Lee <carpeta_resultados>/fichas.csv (por omisión pruebas/resultados), descarta las ejecuciones
inválidas y escribe en <carpeta_resultados>/figuras/:
  g1_tiempo_total_host.png      incorporar y retirar: reloj del host, O₁ vs O₂ (escala log.)
  g2_tiempo_descubrimiento.png  incorporar y retirar: reloj del dispositivo, solo O₂
  g3_tiempo_comunicar_reposo.png  comunicar y respuesta en reposo (tiempo_ms), O₁ vs O₂ (escala log.)
  g4_memoria_reposo.png         memoria PSS en reposo: total O₁ vs O₂ y cada servicio en O₂
Cada caja: mediana, cuartiles, bigotes a 1,5 RIC y valores atípicos; bajo cada grupo, n.
Paleta de la tesis: azul = línea base (O₁, con trama para escala de grises), naranja = modelo (O₂).
"""
import argparse
import csv
import sys
from collections import defaultdict
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
from matplotlib.patches import Patch  # noqa: E402

O1, O2 = "O1 línea base", "O2 modelo"
COLOR = {O1: "#2a78d6", O2: "#eb6834"}
TRAMA = {O1: "///", O2: ""}
ETIQ = {O1: "Línea base (O₁)", O2: "Modelo (O₂)"}
TINTA, TINTA2, REJILLA = "#0b0b0b", "#52514e", "#dcdad5"
CASOS = ["biblioteca", "calendario", "alquilaya"]
NOMBRE = {"biblioteca": "Biblioteca", "calendario": "Calendario", "alquilaya": "AlquilaYa", "total": "Total",
          "alquilaya-calendario": "AlquilaYa → Calendario"}

plt.rcParams.update({
    "font.family": "serif", "font.serif": ["Liberation Serif", "Times New Roman", "DejaVu Serif"], "font.size": 10.5,
    "axes.edgecolor": TINTA2, "axes.labelcolor": TINTA, "xtick.color": TINTA2, "ytick.color": TINTA2,
    "axes.spines.top": False, "axes.spines.right": False,
    "savefig.dpi": 200, "savefig.bbox": "tight", "savefig.facecolor": "white",
})


def leer(fichas: Path) -> dict:
    """{(configuración, escenario, caso, columna): [valores]} de las ejecuciones válidas."""
    datos = defaultdict(list)
    with fichas.open(encoding="utf-8") as fh:
        for f in csv.DictReader(fh):
            if f.get("invalida") == "Sí":
                continue
            for clave in ("tiempo_ms", "tiempo_total_host_ms", "tiempo_descubrimiento_ms", "memoria_mb"):
                if f.get(clave):
                    datos[(f["configuracion"], f["escenario"], f["caso"], clave)].append(float(f[clave]))
    return datos


def cajas(ax, grupos, datos, clave, configs=(O1, O2), log=True):
    """grupos: [(etiqueta, escenario, caso)]; una caja por configuración, lado a lado. Devuelve n.º de cajas."""
    pos, ticks, dibujadas = 0.0, [], 0
    for etiqueta, escenario, caso in grupos:
        ns, xs = [], []
        for k, config in enumerate(configs):
            v = datos.get((config, escenario, caso, clave))
            if not v:
                continue
            b = ax.boxplot([v], positions=[pos + k * 0.9], widths=0.7, patch_artist=True,
                           medianprops={"color": TINTA, "linewidth": 1.5},
                           whiskerprops={"color": TINTA2, "linewidth": 1}, capprops={"color": TINTA2, "linewidth": 1},
                           flierprops={"marker": "o", "markersize": 4, "markerfacecolor": "white",
                                       "markeredgecolor": COLOR[config], "markeredgewidth": 1.2})
            for caja in b["boxes"]:
                caja.set(facecolor=COLOR[config], edgecolor="white", linewidth=1.5, hatch=TRAMA[config])
            xs.append(pos + k * 0.9)
            ns.append(f"{'O₁' if config == O1 else 'O₂'} n={len(v)}" if len(configs) > 1 else f"n={len(v)}")
            dibujadas += 1
        if ns:
            ticks.append((sum(xs) / len(xs), f"{etiqueta}\n{' · '.join(ns)}"))
            pos += 1.0 + 0.9 * len(configs)
    ax.set_xticks([t for t, _ in ticks], [e for _, e in ticks], fontsize=9)
    if log:
        ax.set_yscale("log")
    ax.yaxis.grid(True, color=REJILLA, linewidth=0.8)
    ax.set_axisbelow(True)
    if len(configs) > 1:
        ax.legend(handles=[Patch(facecolor=COLOR[c], hatch=TRAMA[c], edgecolor="white", label=ETIQ[c]) for c in configs],
                  frameon=False, loc="upper center", bbox_to_anchor=(0.5, 1.12), ncol=len(configs))
    return dibujadas


def figura(salida: Path, nombre: str, titulo: str, eje_y: str, dibujar) -> Path | None:
    fig, ax = plt.subplots(figsize=(8.4, 4.4))
    if not dibujar(ax):
        plt.close(fig)
        print(f"  (sin datos para {nombre})", file=sys.stderr)
        return None
    ax.set_title(titulo, loc="left", fontsize=11, color=TINTA, pad=26)
    ax.set_ylabel(eje_y)
    ruta = salida / nombre
    fig.savefig(ruta)
    plt.close(fig)
    return ruta


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("resultados", nargs="?", type=Path, default=Path(__file__).resolve().parent.parent / "resultados")
    p.add_argument("--salida", type=Path)
    a = p.parse_args()
    fichas = a.resultados / "fichas.csv"
    if not fichas.exists():
        print(f"No existe {fichas}: ejecute antes analizar.py", file=sys.stderr)
        return 1
    salida = a.salida or a.resultados / "figuras"
    salida.mkdir(parents=True, exist_ok=True)
    datos = leer(fichas)
    inc_ret = [(f"{NOMBRE[c]}\n{e}", e, c) for e in ("incorporar", "retirar") for c in CASOS]
    hechas = [
        figura(salida, "g1_tiempo_total_host.png", "Incorporar y retirar: tiempo total medido en el host",
               "Tiempo (ms, escala log.)", lambda ax: cajas(ax, inc_ret, datos, "tiempo_total_host_ms")),
        figura(salida, "g2_tiempo_descubrimiento.png", "Modelo (O₂): aviso del sistema → descubrimiento (dispositivo)",
               "Tiempo (ms)", lambda ax: cajas(ax, inc_ret, datos, "tiempo_descubrimiento_ms", configs=(O2,), log=False)),
        figura(salida, "g3_tiempo_comunicar_reposo.png", "Comunicar y respuesta en reposo (reloj del dispositivo)",
               "Tiempo (ms, escala log.)",
               lambda ax: cajas(ax, [("Comunicar\nAlquilaYa → Calendario", "comunicar", "alquilaya-calendario")]
                                + [(f"Responder\n{NOMBRE[c]}", "reposo", c) for c in CASOS], datos, "tiempo_ms")),
        figura(salida, "g4_memoria_reposo.png", "Memoria PSS en reposo (en O₁ los módulos comparten un proceso)",
               "Memoria (MB)",
               lambda ax: cajas(ax, [("Total", "reposo", "total")] + [(NOMBRE[c], "reposo", c) for c in CASOS],
                                datos, "memoria_mb", log=False)),
    ]
    hechas = [h for h in hechas if h]
    print(f"{len(hechas)} figuras en {salida}")
    return 0 if hechas else 1


if __name__ == "__main__":
    sys.exit(main())
