#!/usr/bin/env python3
"""B5 · Preparación y análisis de las mediciones del prototipo (O₁ línea base, O₂ modelo).

Uso (desde cualquier carpeta):
    python -I B5_preparar_analizar.py

Lee    datos/crudos/B4_resultados_brutos.csv     (crudo: no se modifica)
Escribe en datos/procesados/ los dos primeros, y los cuatro junto a este script (nombres del examen)
    B5_datos_procesados.csv         formato tidy: una fila = una medida de una ejecución
    B5_bitacora.csv                 cada paso, con las filas que entran y salen y su motivo
    B5_resultados.csv               descriptivos, supuestos, diferencia, IC 95 % y tamaño del efecto
    B5_sensibilidad.csv             la misma estimación con otras decisiones de análisis

Dependencias: requirements.txt (numpy, pandas, scipy). Semilla fija: SEMILLA.

Alcance. Las hipótesis se deciden por refutación con los valores de O₂ (tesis v7, sección 3.10).
Los tiempos y la memoria son complementarios: aquí se estima la magnitud del costo, no se prueba
una hipótesis; el valor p de Welch se da solo como referencia. Las repeticiones son del
mismo guion sobre el mismo emulador: los intervalos describen la estabilidad de la medición en ese
entorno y no se generalizan a otros teléfonos.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
import pandas as pd
from scipy import stats

SEMILLA = 20261117      # fecha de la medición
REMUESTRAS = 5000
AQUI = Path(__file__).resolve().parent
CRUDO = AQUI / "datos" / "crudos" / "B4_resultados_brutos.csv"
PROCESADOS = AQUI / "datos" / "procesados"

# medida → (escenario, columna del crudo, casos, unidad, factor de conversión)
SERVICIOS = ["biblioteca", "calendario", "alquilaya"]
CONTINUAS = {
    "incorporar_total": ("incorporar", "tiempo_total_host_ms", SERVICIOS, "s", 1e-3),
    "retirar_total": ("retirar", "tiempo_total_host_ms", SERVICIOS, "s", 1e-3),
    "comunicar_entrega": ("comunicar", "tiempo_ms", ["alquilaya-calendario"], "ms", 1.0),
    "responder_estado": ("reposo", "tiempo_ms", SERVICIOS, "ms", 1.0),
    "memoria_total": ("reposo", "memoria_mb", ["total"], "MB", 1.0),
}

bitacora: list[dict] = []


def anotar(paso: str, accion: str, entran: int, salen: int, motivo: str, excluidas: int = 0, marcadas: int = 0) -> None:
    bitacora.append({"orden": len(bitacora) + 1, "paso": paso, "accion": accion, "filas_entrada": entran,
                     "filas_salida": salen, "excluidas": excluidas, "marcadas": marcadas, "motivo": motivo})


# ───────────────────────────── Preparación ─────────────────────────────
def preparar() -> tuple[pd.DataFrame, pd.DataFrame]:
    crudo = pd.read_csv(CRUDO, encoding="utf-8")
    n = len(crudo)
    anotar("1. Lectura", "leer datos/crudos/B4_resultados_brutos.csv sin modificarlo", n, n,
           "Una fila por ejecución; en reposo, una por servicio y otra con el total")
    assert crudo["codigo"].is_unique or crudo.duplicated("codigo").sum() == 1, "códigos repetidos inesperados"

    d = crudo.copy()
    d["configuracion"] = d["configuracion"].str[:2]          # «O1 línea base» → O1; «O2 modelo» → O2
    d["tipo_fallo"] = d["escenario"].str.extract(r"^fallar-([a-d])$")[0].fillna("")
    d["escenario"] = d["escenario"].str.replace(r"-[a-d]$", "", regex=True)
    d["valida"] = d["invalida"].eq("No")
    anotar("2. Recodificación", "configuracion → O1/O2; fallar-a…d → escenario + tipo_fallo", n, n,
           "Una variable por columna (tidy)")

    invalidas = d[~d["valida"]]
    validas = d[d["valida"]].copy()
    anotar("3. Exclusión", "quitar las ejecuciones inválidas", n, len(validas),
           "; ".join(f"{f.codigo}: {f.causa}" for f in invalidas.itertuples())
           + ". Criterio fijado antes de medir (v7, 3.10): falló el instrumento, no el sistema. Se repitió con el "
             "mismo número y la repetición sí se analiza", excluidas=len(invalidas))

    filas = []
    comunes = ["codigo", "fecha", "configuracion", "escenario", "tipo_fallo", "caso", "repeticion"]

    def agregar(sub: pd.DataFrame, medida: str, valor: pd.Series, unidad: str) -> None:
        t = sub[comunes].copy()
        t["medida"], t["valor"], t["unidad"] = medida, valor.astype(float), unidad
        filas.append(t)

    for medida, (esc, col, casos, unidad, k) in CONTINUAS.items():
        s = validas[(validas.escenario == esc) & validas.caso.isin(casos)]
        agregar(s, medida, s[col] * k, unidad)
    s = validas[(validas.escenario == "reposo") & (validas.configuracion == "O2") & validas.caso.isin(SERVICIOS)]
    agregar(s, "memoria_servicio", s["memoria_mb"], "MB")
    s = validas[validas.escenario.isin(["incorporar", "retirar"]) & (validas.configuracion == "O2")]
    for esc in ("incorporar", "retirar"):
        e = s[s.escenario == esc]
        agregar(e, f"{esc}_descubrimiento", e["tiempo_descubrimiento_ms"], "ms")
    for esc, ind in (("incorporar", "I1_lineas_nucleo"), ("retirar", "I2_lineas_nucleo")):
        e = validas[validas.escenario == esc]
        agregar(e, ind, e["lineas_nucleo"], "líneas")
    e = validas[validas.escenario == "incorporar"]
    agregar(e, "I3_sin_recompilar", (e["recompilo_nucleo"].eq("No") & e["resultado"].eq("Éxito")), "0/1")
    e = validas[validas.escenario == "comunicar"]
    agregar(e, "I6_por_contrato", e["interacciones_registradas"].eq(e["interacciones_observadas"])
            & e["interacciones_observadas"].gt(0), "0/1")
    e = validas[validas.escenario == "fallar"]
    agregar(e, "I7_nucleo_operativo", e["nucleo_operativo"].eq("Sí"), "0/1")
    agregar(e, "I8_demas_operativos", e["demas_operativos"].eq("Sí"), "0/1")

    t = pd.concat(filas, ignore_index=True)
    assert t["valor"].notna().all(), "hay medidas vacías en ejecuciones válidas"
    anotar("4. Formato largo", "una fila por medida de cada ejecución válida", len(validas), len(t),
           "Las celdas vacías del crudo son «no aplica» (cada escenario mide solo lo suyo), no datos perdidos: "
           "0 faltantes en las medidas que sí corresponden")

    # Anomalías: regla de Tukey dentro de cada grupo. Se marcan; no se eliminan.
    t["atipico"] = "No"
    continuas = t["unidad"].isin(["s", "ms", "MB"])
    for _, idx in t[continuas].groupby(["medida", "configuracion", "caso"]).groups.items():
        x = t.loc[idx, "valor"]
        q1, q3 = np.percentile(x, [25, 75])
        fuera = (x < q1 - 1.5 * (q3 - q1)) | (x > q3 + 1.5 * (q3 - q1))
        t.loc[fuera[fuera].index, "atipico"] = "Sí"
    for medida, g in t[continuas].groupby("medida", sort=False):
        k = int(g["atipico"].eq("Sí").sum())
        anotar("5. Anomalías", f"marcar atípicos en {medida}", len(g), len(g),
               f"{k} de {len(g)} valores fuera de 1,5 RIC en su grupo; se conservan (son ejecuciones válidas)", marcadas=k)
    anotar("6. Total de exclusiones", "resumen", n, len(validas),
           f"{n - len(validas)} de {n} filas excluidas, solo por fallo del instrumento; ningún valor imputado, "
           "recortado ni transformado", excluidas=len(invalidas))
    return crudo, t


# ───────────────────────────── Estimación ─────────────────────────────
def ic_media(x: np.ndarray) -> tuple[float, float]:
    e = stats.sem(x) * stats.t.ppf(0.975, len(x) - 1)
    return x.mean() - e, x.mean() + e


def welch(a: np.ndarray, b: np.ndarray) -> tuple[float, float, float]:
    """Diferencia b − a con su intervalo de Welch."""
    va, vb = a.var(ddof=1) / len(a), b.var(ddof=1) / len(b)
    gl = (va + vb) ** 2 / (va ** 2 / (len(a) - 1) + vb ** 2 / (len(b) - 1))
    d, e = b.mean() - a.mean(), stats.t.ppf(0.975, gl) * np.sqrt(va + vb)
    return d, d - e, d + e


def hedges_g(a: np.ndarray, b: np.ndarray) -> float:
    gl = len(a) + len(b) - 2
    sp = np.sqrt(((len(a) - 1) * a.var(ddof=1) + (len(b) - 1) * b.var(ddof=1)) / gl)
    return (b.mean() - a.mean()) / sp * (1 - 3 / (4 * gl - 1))


def delta_cliff(a: np.ndarray, b: np.ndarray) -> float:
    return float(np.sign(b[:, None] - a[None, :]).mean())


def remuestrear(grupos: list[np.ndarray], rng, bloque: int = 1) -> np.ndarray:
    """Matriz REMUESTRAS × n, estratificada por caso; con bloque > 1, por bloques circulares."""
    partes = []
    for x in grupos:
        n, k = len(x), int(np.ceil(len(x) / bloque))
        ini = rng.integers(0, n, size=(REMUESTRAS, k))
        idx = ((ini[:, :, None] + np.arange(bloque)) % n).reshape(REMUESTRAS, -1)[:, :n]
        partes.append(x[idx])
    return np.concatenate(partes, axis=1)


def ic(v: np.ndarray) -> tuple[float, float]:
    return tuple(np.percentile(v, [2.5, 97.5]))


def grupos(t: pd.DataFrame, medida: str, conf: str) -> list[np.ndarray]:
    s = t[(t.medida == medida) & (t.configuracion == conf)].sort_values("repeticion")
    return [g["valor"].to_numpy() for _, g in s.groupby("caso")]


def autocorrelacion(gs: list[np.ndarray]) -> float:
    r = [np.corrcoef(x[:-1], x[1:])[0, 1] for x in gs if x[:-1].std() > 0 and x[1:].std() > 0]
    return float(np.mean(r)) if r else float("nan")


def clopper_pearson(k: int, n: int) -> tuple[float, float]:
    r = stats.binomtest(k, n).proportion_ci(0.95, method="exact")
    return r.low, r.high


def newcombe(k1: int, n1: int, k2: int, n2: int) -> tuple[float, float, float]:
    """Diferencia de proporciones p2 − p1 con el intervalo de Newcombe (Wilson)."""
    p1, p2 = k1 / n1, k2 / n2
    w1 = stats.binomtest(k1, n1).proportion_ci(0.95, method="wilson")
    w2 = stats.binomtest(k2, n2).proportion_ci(0.95, method="wilson")
    d = p2 - p1
    return d, d - np.hypot(p2 - w2.low, w1.high - p1), d + np.hypot(w2.high - p2, p1 - w1.low)


def analizar(t: pd.DataFrame, rng) -> pd.DataFrame:
    filas = []
    for medida, (_, _, _, unidad, _) in CONTINUAS.items():
        ga, gb = grupos(t, medida, "O1"), grupos(t, medida, "O2")
        a, b = np.concatenate(ga), np.concatenate(gb)
        ra, rb = remuestrear(ga, rng), remuestrear(gb, rng)
        d, dl, dh = welch(a, b)
        rl, rh = ic(rb.mean(1) / ra.mean(1))
        # Supuestos: normalidad de los residuos respecto de la media de cada caso, varianzas e independencia
        res_a = np.concatenate([x - x.mean() for x in ga])
        res_b = np.concatenate([x - x.mean() for x in gb])
        pn = min(stats.shapiro(res_a).pvalue, stats.shapiro(res_b).pvalue)
        pv = stats.levene(a, b, center="median").pvalue
        ac = max(autocorrelacion(ga), autocorrelacion(gb), key=abs)
        nota = []
        nota.append("normalidad no rechazada" if pn >= 0.05 else "no normal: ver mediana y bootstrap")
        nota.append("varianzas similares" if pv >= 0.05 else "varianzas distintas: se usa Welch")
        if abs(ac) > 0.5:
            nota.append("lecturas sucesivas muy autocorrelacionadas: el IC es solo estabilidad de la lectura")
        filas.append({
            "medida": medida, "tipo": "continua", "unidad": unidad, "n_O1": len(a), "n_O2": len(b),
            "O1": a.mean(), "O1_ic_inf": ic_media(a)[0], "O1_ic_sup": ic_media(a)[1], "O1_de": a.std(ddof=1),
            "O1_mediana": np.median(a),
            "O2": b.mean(), "O2_ic_inf": ic_media(b)[0], "O2_ic_sup": ic_media(b)[1], "O2_de": b.std(ddof=1),
            "O2_mediana": np.median(b),
            "diferencia_O2_O1": d, "dif_ic_inf": dl, "dif_ic_sup": dh, "metodo_ic": "t de Welch",
            "p_welch": stats.ttest_ind(b, a, equal_var=False).pvalue,
            "razon_O2_O1": b.mean() / a.mean(), "razon_ic_inf": rl, "razon_ic_sup": rh,
            "hedges_g": hedges_g(a, b), "delta_cliff": delta_cliff(a, b),
            "p_shapiro_min": pn, "p_levene": pv, "autocorr_lag1": ac, "nota_supuestos": "; ".join(nota)})

    for medida, filtro in [("I1_lineas_nucleo", None), ("I2_lineas_nucleo", None)]:
        s = t[t.medida == medida]
        a, b = (s[s.configuracion == c]["valor"] for c in ("O1", "O2"))
        filas.append({"medida": medida, "tipo": "estructural", "unidad": "líneas", "n_O1": len(a), "n_O2": len(b),
                      "O1": a.mean(), "O2": b.mean(), "O1_mediana": a.median(), "O2_mediana": b.median(),
                      "diferencia_O2_O1": b.mean() - a.mean(), "metodo_ic": "no aplica (determinista)",
                      "delta_cliff": delta_cliff(a.to_numpy(), b.to_numpy()),
                      "nota_supuestos": f"O1 entre {a.min():.0f} y {a.max():.0f} líneas según el caso; O2 = "
                                        f"{b.max():.0f} en todas. Valor fijo por caso: sin error de muestreo"})

    binarias = [("I3_sin_recompilar", None), ("I6_por_contrato", None)]
    binarias += [(i, f) for i in ("I7_nucleo_operativo", "I8_demas_operativos") for f in ("a", "b", "c", "d", None)]
    for medida, fallo in binarias:
        s = t[t.medida == medida]
        if fallo:
            s = s[s.tipo_fallo == fallo]
        k = {c: int(s[s.configuracion == c]["valor"].sum()) for c in ("O1", "O2")}
        n = {c: int((s.configuracion == c).sum()) for c in ("O1", "O2")}
        c1, c2 = clopper_pearson(k["O1"], n["O1"]), clopper_pearson(k["O2"], n["O2"])
        d, dl, dh = newcombe(k["O1"], n["O1"], k["O2"], n["O2"])
        etiqueta = medida + (f"_fallo_{fallo}" if fallo else "_todos" if medida[:2] in ("I7", "I8") else "")
        nota = "ejecuciones repetidas, no ensayos independientes: IC de referencia"
        if k["O2"] == n["O2"]:
            nota += f"; cota superior unilateral 95 % de fallos en O2 = {(1 - 0.05 ** (1 / n['O2'])) * 100:.1f} %"
        if etiqueta.endswith("_todos"):
            nota += "; en O1 mezcla fallos que terminan el proceso (a, b) y que no (c, d): leer por tipo"
        if medida in ("I3_sin_recompilar", "I6_por_contrato") or fallo == "a":
            nota += "; el 0 de O1 se sigue de su forma de integración"
        filas.append({"medida": etiqueta, "tipo": "proporción", "unidad": "proporción", "n_O1": n["O1"],
                      "n_O2": n["O2"], "O1": k["O1"] / n["O1"], "O1_ic_inf": c1[0], "O1_ic_sup": c1[1],
                      "O2": k["O2"] / n["O2"], "O2_ic_inf": c2[0], "O2_ic_sup": c2[1],
                      "diferencia_O2_O1": d, "dif_ic_inf": dl, "dif_ic_sup": dh,
                      "metodo_ic": "Clopper-Pearson; diferencia: Newcombe", "delta_cliff": d,
                      "nota_supuestos": nota})
    return pd.DataFrame(filas)


# ───────────────────────────── Sensibilidad ─────────────────────────────
def sensibilidad(t: pd.DataFrame, rng) -> pd.DataFrame:
    filas = []

    def fila(medida, unidad, analisis, est, lo, hi, base, detalle):
        conserva = "—" if base is None else ("Sí" if np.sign(lo) == np.sign(hi) == np.sign(base) else "No")
        cambia = "—" if analisis.startswith("A0") else ("No" if conserva == "Sí" else "Sí")
        filas.append({"medida": medida, "unidad": unidad, "analisis": analisis, "diferencia_O2_O1": est,
                      "ic_inf": lo, "ic_sup": hi, "conserva_signo": conserva, "cambia_la_conclusion": cambia,
                      "cambio_vs_principal_pct": None if base in (None, 0) else round((est - base) / abs(base) * 100, 2) + 0.0,
                      "detalle": detalle})

    for medida, (_, _, casos, unidad, _) in CONTINUAS.items():
        ga, gb = grupos(t, medida, "O1"), grupos(t, medida, "O2")
        a, b = np.concatenate(ga), np.concatenate(gb)
        base, lo, hi = welch(a, b)
        fila(medida, unidad, "A0 principal", base, lo, hi, base, "Diferencia de medias, Welch, todas las válidas")

        s = t[(t.medida == medida) & (t.atipico == "No")]
        x, y = (s[s.configuracion == c]["valor"].to_numpy() for c in ("O1", "O2"))
        fila(medida, unidad, "A1 sin atípicos", *welch(x, y), base,
             f"Quita {len(a) - len(x)} valores de O1 y {len(b) - len(y)} de O2 (Tukey)")

        s = t[(t.medida == medida) & (t.repeticion > 5)]
        x, y = (s[s.configuracion == c]["valor"].to_numpy() for c in ("O1", "O2"))
        fila(medida, unidad, "A2 sin las 5 primeras repeticiones", *welch(x, y), base,
             "Comprueba un arranque en frío que el calentamiento no hubiera absorbido")

        ra, rb = remuestrear(ga, rng), remuestrear(gb, rng)
        fila(medida, unidad, "A3 medianas", np.median(b) - np.median(a),
             *ic(np.median(rb, 1) - np.median(ra, 1)), base, "Bootstrap percentil, estratificado por caso")

        ra, rb = remuestrear(ga, rng, 5), remuestrear(gb, rng, 5)
        fila(medida, unidad, "A4 bootstrap por bloques de 5", base, *ic(rb.mean(1) - ra.mean(1)), base,
             "Admite dependencia entre repeticiones consecutivas")

        if len(casos) == 3:      # unidad = caso de integración (n = 3), pareado
            dif = np.array([y.mean() - x.mean() for x, y in zip(ga, gb)])
            e = stats.sem(dif) * stats.t.ppf(0.975, 2)
            fila(medida, unidad, "A5 unidad = caso (n = 3, pareado)", dif.mean(), dif.mean() - e, dif.mean() + e,
                 base, "Evita la pseudorreplicación: 3 casos y no 90 ejecuciones")
            for nombre, x, y in zip(sorted(casos), ga, gb):
                fila(medida, unidad, f"A6 solo {nombre}", *welch(x, y), base, "Un caso a la vez")

    # Independencia (I7, I8 en O2): qué tan fuerte es «0 propagaciones» según lo que se cuente como ensayo
    for ind in ("I7_nucleo_operativo", "I8_demas_operativos"):
        s = t[(t.medida == ind) & (t.configuracion == "O2")]
        n, k = len(s), int((s.valor == 0).sum())
        series = s.groupby(["tipo_fallo", "caso"])["valor"].min()
        casos_a = [("B0 principal: ejecuciones", k, n, "Cada ejecución como ensayo independiente", "—"),
                   ("B1 unidad = serie", int((series == 0).sum()), len(series),
                    "Una serie de 30 repeticiones cuenta como un solo ensayo: cota mucho más ancha",
                    "No: sigue sin haber fallos propagados, pero con mucha menos precisión"),
                   ("B2 peor caso: la inválida como fallo", k + 1, n + 1,
                    "Supone que la ejecución excluida habría propagado el fallo (hipotético). Lo que se conserva de su registro "
                    "indica lo contrario: mismo pid del núcleo antes y después (2781), y Biblioteca y Calendario en OK",
                    "Sí, solo bajo ese supuesto: un fallo propagado basta para rechazar HE3"),
                   ("B3 solo fallos que terminan el proceso (a, b)", int((s[s.tipo_fallo.isin(["a", "b"])].valor == 0).sum()),
                    int(s.tipo_fallo.isin(["a", "b"]).sum()), "Los únicos en que O1 y O2 difieren", "No")]
        for nombre, f, m, det, cambia in casos_a:
            sup = stats.beta.ppf(0.95, f + 1, m - f)
            filas.append({"medida": ind, "unidad": "proporción de fallos propagados en O2", "analisis": nombre,
                          "diferencia_O2_O1": None, "ic_inf": f / m, "ic_sup": sup,
                          "conserva_signo": "—", "cambia_la_conclusion": cambia, "cambio_vs_principal_pct": None,
                          "detalle": f"{f} de {m}; ic_inf = proporción observada, ic_sup = cota superior unilateral "
                                     f"95 %. {det}"})
    return pd.DataFrame(filas)


def main() -> None:
    rng = np.random.default_rng(SEMILLA)
    _, t = preparar()
    r = analizar(t, rng)
    s = sensibilidad(t, rng)
    anotar("7. Análisis", "B5_resultados.csv y B5_sensibilidad.csv", len(t), len(r) + len(s),
           f"numpy default_rng({SEMILLA}), {REMUESTRAS} remuestras; {len(r)} estimaciones y {len(s)} análisis de "
           "sensibilidad")
    opciones = dict(index=False, encoding="utf-8", lineterminator="\n")
    PROCESADOS.mkdir(parents=True, exist_ok=True)
    for carpeta in (PROCESADOS, AQUI):
        t.round(6).to_csv(carpeta / "B5_datos_procesados.csv", **opciones)
        pd.DataFrame(bitacora).to_csv(carpeta / "B5_bitacora.csv", **opciones)
    r.to_csv(AQUI / "B5_resultados.csv", float_format="%.4g", **opciones)
    s.to_csv(AQUI / "B5_sensibilidad.csv", float_format="%.4g", **opciones)
    print(f"{len(t)} medidas tidy, {len(r)} resultados, {len(s)} análisis de sensibilidad")


if __name__ == "__main__":
    main()
