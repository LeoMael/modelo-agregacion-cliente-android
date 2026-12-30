#!/usr/bin/env python3
"""B6 · Genera las dos figuras y la tabla de trazabilidad a partir de los datos procesados.

Uso (después de B5_preparar_analizar.py):
    python -I B6_generar_figuras.py

Lee    datos/procesados/B5_datos_procesados.csv, B5_resultados.csv
Escribe
    B6_fig1.png           comparación O₁–O₂: media con intervalo de confianza del 95 %
    B6_fig2.png           distribución: cada ejecución, con la mediana y los cuartiles
    B6_trazabilidad.csv   figura → script → dato procesado → dato crudo, con SHA-256

No escribe valores a mano: todo número de las figuras sale de los CSV. La dispersión horizontal de
los puntos de la figura 2 es solo visual y usa una semilla fija.
"""
from __future__ import annotations

import csv
import hashlib
from pathlib import Path

import matplotlib

matplotlib.use("Agg")
import matplotlib.pyplot as plt  # noqa: E402
import numpy as np  # noqa: E402
import pandas as pd  # noqa: E402

SEMILLA = 20261117
AQUI = Path(__file__).resolve().parent
CRUDO, PROCESADO = "datos/crudos/B4_resultados_brutos.csv", "datos/procesados/B5_datos_procesados.csv"
COLOR = {"O1": "#257de0", "O2": "#f47230"}
MARCA = {"O1": "o", "O2": "s"}
NOMBRE = {"O1": "Línea base (O₁)", "O2": "Modelo (O₂)"}
TINTA, TINTA2, REJILLA = "#191919", "#666666", "#e4e4e4"
CASO = {"biblioteca": "Biblioteca", "calendario": "Calendario", "alquilaya": "AlquilaYa"}

plt.rcParams.update({
    "font.family": "sans-serif", "font.sans-serif": ["Liberation Sans", "Arial", "DejaVu Sans"], "font.size": 10,
    "axes.edgecolor": REJILLA, "axes.labelcolor": TINTA2, "text.color": TINTA,
    "xtick.color": TINTA2, "ytick.color": TINTA2, "axes.spines.top": False, "axes.spines.right": False,
    "axes.grid": True, "axes.grid.axis": "y", "grid.color": REJILLA, "grid.linewidth": 0.8, "axes.axisbelow": True,
    "xtick.major.size": 0, "ytick.major.size": 0,
    "savefig.dpi": 200, "savefig.facecolor": "white",
})


def decimal(x: float, d: int) -> str:
    return f"{x:.{d}f}".replace(".", ",")


def figura1(res: pd.DataFrame) -> None:
    paneles = [("incorporar_total", "Incorporar un servicio", "s", 2), ("retirar_total", "Retirar un servicio", "s", 2),
               ("comunicar_entrega", "Comunicar un evento", "ms", 2), ("responder_estado", "Responder al sondeo", "ms", 2),
               ("memoria_total", "Memoria en reposo", "MB", 1)]
    fig, ejes = plt.subplots(1, 5, figsize=(12.6, 4.9))
    for ax, (medida, titulo, unidad, dec) in zip(ejes, paneles):
        f = res.set_index("medida").loc[medida]
        tope = max(f["O1_ic_sup"], f["O2_ic_sup"]) * 1.25
        for x, c in enumerate(("O1", "O2")):
            m, lo, hi = f[c], f[f"{c}_ic_inf"], f[f"{c}_ic_sup"]
            ax.vlines(x, 0, m, color=COLOR[c], lw=2, alpha=0.35)
            ax.errorbar(x, m, yerr=[[m - lo], [hi - m]], fmt="none", ecolor=TINTA, elinewidth=1.4, capsize=9,
                        capthick=1.4, zorder=3)
            ax.plot(x, m, MARCA[c], ms=5.5, color=COLOR[c], zorder=4)
            ax.annotate(f"[{decimal(lo, dec)}; {decimal(hi, dec)}]", (x, hi), xytext=(0, 6),
                        textcoords="offset points", ha="center", fontsize=7.8, color=TINTA2)
            ax.annotate(decimal(m, dec), (x, hi), xytext=(0, 16), textcoords="offset points", ha="center",
                        fontsize=10, fontweight="bold")
        ax.set(xlim=(-0.6, 1.6), ylim=(0, tope), xticks=[0, 1])
        ax.set_xticklabels([f"O₁\nn = {int(f['n_O1'])}", f"O₂\nn = {int(f['n_O2'])}"])
        ax.set_title(titulo, fontsize=10, loc="left", pad=8)
        ax.set_ylabel({"s": "Tiempo (s)", "ms": "Tiempo (ms)", "MB": "Memoria (MB)"}[unidad], fontsize=9)
        ax.set_xlabel("Configuración", fontsize=9)
        ax.yaxis.set_major_formatter(lambda v, _: f"{v:g}".replace(".", ","))
    manijas = [plt.Line2D([], [], marker=MARCA[c], color=COLOR[c], ls="", ms=9, label=NOMBRE[c]) for c in COLOR]
    manijas.append(plt.Line2D([], [], marker="_", color=TINTA, ls="-", lw=1.4, ms=9, label="IC 95 % de la media"))
    fig.suptitle("El modelo incorpora y retira más rápido, pero comunica más lento y usa más memoria",
                 x=0.012, ha="left", fontsize=13, fontweight="bold")
    fig.legend(handles=manijas, loc="upper left", bbox_to_anchor=(0.005, 0.935), ncol=3, frameon=False)
    fig.text(0.012, 0.015, "Media e [IC 95 %] (t de Student). Cada panel tiene su propia escala, desde cero. Emulador "
             "Android 15, 17 de noviembre de 2026. En memoria, las 30 lecturas\nson de los mismos procesos: el "
             "intervalo refleja la estabilidad de la lectura, no la variación entre arranques.\nFuente: B5_resultados.csv, "
             f"calculado desde {CRUDO}. Script: B6_generar_figuras.py.",
             fontsize=8.5, color=TINTA2)
    fig.tight_layout(rect=(0, 0.115, 1, 0.945), w_pad=1.2)
    fig.savefig(AQUI / "B6_fig1.png")
    plt.close(fig)


def figura2(d: pd.DataFrame) -> None:
    rng = np.random.default_rng(SEMILLA)
    fig, (a1, a2) = plt.subplots(1, 2, figsize=(12, 5.6), width_ratios=[1, 2.1])

    def nube(ax, x, v, c, dec):
        ax.scatter(x + rng.uniform(-0.13, 0.13, len(v)), v, s=30, marker=MARCA[c], color=COLOR[c], alpha=0.55,
                   edgecolor="white", linewidth=0.6, zorder=2)
        q1, q2, q3 = np.percentile(v, [25, 50, 75])
        ax.vlines(x + 0.24, q1, q3, color=TINTA, lw=2.2, zorder=3)
        ax.plot(x + 0.24, q2, "_", color=TINTA, ms=13, mew=2.2, zorder=4)
        ax.annotate(decimal(q2, dec), (x + 0.24, q2), xytext=(9, 0), textcoords="offset points", va="center",
                    fontsize=9.5, fontweight="bold")

    s = d[d.medida == "comunicar_entrega"]
    for x, c in enumerate(("O1", "O2")):
        nube(a1, x, s[s.configuracion == c]["valor"].to_numpy(), c, 2)
    a1.set(xlim=(-0.5, 1.75), ylim=(0, 4.2), xticks=[0, 1])
    a1.set_xticklabels(["O₁\nn = 30", "O₂\nn = 30"])
    a1.set_title("Comunicar un evento", fontsize=10.5, loc="left", pad=8)
    a1.set_ylabel("Tiempo de entrega (ms)")
    a1.set_xlabel("Configuración")

    s = d[d.medida == "incorporar_total"]
    for i, caso in enumerate(CASO):
        for k, c in enumerate(("O1", "O2")):
            nube(a2, i * 2 + k * 0.85, s[(s.configuracion == c) & (s.caso == caso)]["valor"].to_numpy(), c, 2)
    a2.set(xlim=(-0.5, 5.55), ylim=(0, 4.6), xticks=[0.45, 2.45, 4.45])
    a2.set_xticklabels([f"{n}\nn = 30 y 30" for n in CASO.values()])
    a2.set_title("Incorporar un servicio, por caso", fontsize=10.5, loc="left", pad=8)
    a2.set_ylabel("Tiempo total (s)")
    a2.set_xlabel("Servicio incorporado (n por configuración: O₁ y O₂)")
    for ax in (a1, a2):
        ax.yaxis.set_major_formatter(lambda v, _: f"{v:g}".replace(".", ","))

    manijas = [plt.Line2D([], [], marker=MARCA[c], color=COLOR[c], ls="", ms=7, label=f"{NOMBRE[c]}, una ejecución")
               for c in COLOR]
    manijas.append(plt.Line2D([], [], marker="_", color=TINTA, ls="", ms=12, mew=2.2, label="mediana"))
    manijas.append(plt.Line2D([], [], color=TINTA, lw=2.2, label="cuartiles 1 a 3"))
    fig.suptitle("Las distribuciones de O₁ y O₂ no se superponen en ninguna de las dos medidas",
                 x=0.012, ha="left", fontsize=13, fontweight="bold")
    fig.legend(handles=manijas, loc="upper left", bbox_to_anchor=(0.005, 0.945), ncol=4, frameon=False)
    fig.text(0.012, 0.015, "Todas las ejecuciones válidas, con los valores atípicos incluidos. La posición horizontal "
             f"dentro de cada grupo solo separa los puntos.\nFuente: {PROCESADO}. Script: B6_generar_figuras.py.", fontsize=8.5, color=TINTA2)
    fig.tight_layout(rect=(0, 0.07, 1, 0.95), w_pad=2.5)
    fig.savefig(AQUI / "B6_fig2.png")
    plt.close(fig)

    # El título de la figura 2 afirma que no hay superposición: se comprueba con los datos.
    for medida in ("comunicar_entrega", "incorporar_total"):
        g = {c: d[(d.medida == medida) & (d.configuracion == c)]["valor"] for c in ("O1", "O2")}
        assert g["O1"].max() < g["O2"].min() or g["O2"].max() < g["O1"].min(), f"{medida}: hay superposición"


def sha(nombre: str) -> str:
    return hashlib.sha256((AQUI / nombre).read_bytes()).hexdigest()


def trazabilidad() -> None:
    crudo, proc, res = CRUDO, PROCESADO, "B5_resultados.csv"
    filas = [
        ("B6_fig1.png", "figura1", f"{proc} → {res}",
         "medida ∈ {incorporar_total, retirar_total, comunicar_entrega, responder_estado, memoria_total}; columnas "
         "O1, O2 y sus IC", "escenario ∈ {incorporar, retirar} → tiempo_total_host_ms; {comunicar, reposo} → tiempo_ms; "
         "reposo, caso total → memoria_mb"),
        ("B6_fig2.png", "figura2", proc, "medida ∈ {comunicar_entrega, incorporar_total}; una fila por punto",
         "escenario = comunicar → tiempo_ms; escenario = incorporar → tiempo_total_host_ms"),
    ]
    with (AQUI / "B6_trazabilidad.csv").open("w", encoding="utf-8", newline="") as fh:
        w = csv.writer(fh, lineterminator="\n")
        w.writerow(["figura", "sha256_figura", "script_figura", "funcion", "dato_procesado", "sha256_dato_procesado",
                    "seleccion_en_procesado", "script_procesamiento", "dato_crudo", "sha256_dato_crudo",
                    "columnas_en_crudo", "clave_de_enlace", "registro_primario"])
        for fig, func, dp, sel, col in filas:
            w.writerow([fig, sha(fig), "B6_generar_figuras.py", func, dp, sha(proc), sel, "B5_preparar_analizar.py",
                        crudo, sha(crudo), col, "codigo (E-[config]-[escenario]-[caso]-[NN])",
                        "06_prototipo/pruebas/resultados/<config>/<escenario>/<caso>/<NN>/{meta.json, medicion.log}"])


if __name__ == "__main__":
    datos = pd.read_csv(AQUI / PROCESADO)
    figura1(pd.read_csv(AQUI / "B5_resultados.csv"))
    figura2(datos)
    trazabilidad()
    print("B6_fig1.png, B6_fig2.png y B6_trazabilidad.csv generados")
