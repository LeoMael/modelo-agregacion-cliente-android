#!/usr/bin/env python3
"""Análisis de la prueba de escalabilidad (escenario «escalar»).

Lee <resultados>/<perfil>g/NNN/<ciclo>/ (meta.json, medicion.log, meminfo.txt, cpu_ini/fin.txt,
sistema.log, bateria.txt, am_start.txt) y escribe en <resultados>/:
  ciclos.csv      una fila por ciclo (los de calentamiento e inválidos marcados; no entran al resumen)
  resumen.csv     por perfil y N: n, media, desviación estándar, mín., máx. e IC 95 % (t de Student)
  saturacion.csv  por perfil: primer N que cumple cada criterio de saturación (fijados a priori)
  figuras/*.png   memoria, descubrimiento, latencia del evento y CPU frente a N, una línea por perfil

Uso: analizar_escalabilidad.py <carpeta de resultados> [--sin-figuras]
"""
import csv
import json
import math
import re
import statistics
import sys
from pathlib import Path

PREFIJO = "edu.ejemplo.sintetico."
NUCLEO = "edu.ejemplo.nucleo"
PUBLICADOR = "pe.alquilaya.servicio"
MODELO = (NUCLEO, PUBLICADOR)
LIMITE_MS = 3000  # tiempo límite local del contrato (Contrato.TIEMPO_LIMITE_LOCAL_MS)


def es_modelo(p):
    return p in MODELO or p.startswith(PREFIJO)


def leer_medicion(ruta):
    """Líneas MEDICION como dicts (con t_ns del reloj monotónico del dispositivo)."""
    ev = []
    if not ruta.exists():
        return ev
    for linea in ruta.read_text(encoding="utf-8", errors="replace").splitlines():
        i = linea.find("{")
        if "MEDICION" in linea and i >= 0:
            try:
                ev.append(json.loads(linea[i:]))
            except json.JSONDecodeError:
                pass
    return ev


def ms(ns):
    return ns / 1e6


def descubrimiento(ev, total):
    """Primer par inicio→fin cuyo fin registró a los N+1 servicios (o el primero, si ninguno)."""
    pares, inicio = [], None
    for e in ev:
        if e.get("evento") == "descubrimiento_inicio":
            inicio = e
        elif e.get("evento") == "descubrimiento_fin" and inicio is not None:
            pares.append((inicio, e))
            inicio = None
    if not pares:
        return None, None, None
    completos = [p for p in pares if p[1].get("registrados") == total]
    i, f = (completos or pares)[0]
    return ms(f["t_ns"] - i["t_ns"]), f.get("registrados"), f.get("rechazados")


def sondeo(ev, sufijo):
    filas = [e for e in ev if e.get("evento") == "sondeo_servicio" and str(e.get("id", "")).endswith(sufijo)]
    ini = next((e for e in ev if e.get("evento") == "sondeo_inicio" and str(e.get("id", "")).endswith(sufijo)), None)
    ok = sum(1 for e in filas if e.get("resultado") == "OK")
    dur_total = ms(max(e["t_ns"] for e in filas) - ini["t_ns"]) if filas and ini else None
    sint = [ms(e["duracion_ns"]) for e in filas if str(e.get("servicio", "")).startswith(PREFIJO)]
    return ok, len(filas), dur_total, (statistics.mean(sint) if sint else None), (max(sint) if sint else None)


def evento(ev):
    pub = next((e for e in ev if e.get("evento") == "evento_publicado"), None)
    rec = {}
    for e in ev:
        if e.get("evento") == "evento_recibido" and str(e.get("servicio", "")).startswith(PREFIJO):
            rec.setdefault(e["servicio"], e["t_ns"])
    prueba = next((e for e in ev if e.get("evento") == "publicacion_de_prueba"), None)
    if pub is None:
        return None, 0, None, None, None, prueba
    lat = sorted(ms(t - pub["t_ns"]) for t in rec.values())
    return pub.get("destinos"), len(rec), (statistics.mean(lat) if lat else None), \
        (statistics.median(lat) if lat else None), (lat[-1] if lat else None), prueba


def kb(texto):
    return int(texto.replace(",", "").rstrip("K"))


def memoria(ruta):
    """dumpsys meminfo global: PSS por proceso del modelo y totales del sistema (MB)."""
    r = {"pss_nucleo_mb": None, "pss_publicador_mb": None, "pss_sinteticos_mb": 0.0, "procesos_sinteticos": 0,
         "ram_libre_mb": None, "ram_usada_mb": None, "ram_perdida_mb": None}
    if not ruta.exists():
        return r
    texto = ruta.read_text(encoding="utf-8", errors="replace")
    bloque = texto.split("Total PSS by process:", 1)[-1].split("Total PSS by OOM adjustment:", 1)[0]
    for m in re.finditer(r"^\s*([\d,]+)K: (\S+) \(pid (\d+)", bloque, re.M):
        pss, nombre = kb(m[1]) / 1024, m[2]
        if nombre == NUCLEO:
            r["pss_nucleo_mb"] = pss
        elif nombre == PUBLICADOR:
            r["pss_publicador_mb"] = pss
        elif nombre.startswith(PREFIJO):
            r["pss_sinteticos_mb"] += pss
            r["procesos_sinteticos"] += 1
    for clave, et in (("ram_libre_mb", "Free RAM"), ("ram_usada_mb", "Used RAM"), ("ram_perdida_mb", "Lost RAM")):
        m = re.search(et + r":\s+([\d,]+)K", texto)
        if m:
            r[clave] = kb(m[1]) / 1024
    return r


def mem_disponible(ruta):
    if not ruta.exists():
        return None
    m = re.search(r"MemAvailable:\s+(\d+) kB", ruta.read_text(encoding="utf-8", errors="replace"))
    return int(m[1]) / 1024 if m else None


def cpu(ini, fin):
    """% de CPU (de un núcleo) en la ventana de reposo: núcleo, sintéticos (suma) y sistema (de todos)."""
    def leer(ruta):
        if not ruta.exists():
            return None
        lineas = ruta.read_text(encoding="utf-8", errors="replace").splitlines()
        if len(lineas) < 2:
            return None
        nucleos = int(lineas[0])
        tot = [int(x) for x in lineas[1].split()[1:]]
        procs = {}
        for l in lineas[2:]:
            p = l.split()
            if len(p) >= 4:
                procs[(p[0], p[1])] = (int(p[2]) + int(p[3]), int(p[4]) if len(p) > 4 and p[4].lstrip("-").isdigit() else None)
        return nucleos, tot, procs
    a, b = leer(ini), leer(fin)
    if not a or not b:
        return {}
    nucleos = a[0]
    dt = sum(b[1]) - sum(a[1])
    if dt <= 0:
        return {}
    por_nucleo = dt / nucleos
    ocioso = (b[1][3] + b[1][4]) - (a[1][3] + a[1][4])
    r = {"cpu_sistema_pct": 100 * (1 - ocioso / dt), "cpu_nucleo_pct": 0.0, "cpu_sinteticos_pct": 0.0,
         "oom_adj_sintetico_mediana": None, "sinteticos_vivos_fin": 0}
    adjs = []
    for (nombre, pid), (t, adj) in b[2].items():
        t0 = a[2].get((nombre, pid), (t, None))[0]
        pct = 100 * (t - t0) / por_nucleo
        if nombre == NUCLEO:
            r["cpu_nucleo_pct"] += pct
        elif nombre.startswith(PREFIJO):
            r["cpu_sinteticos_pct"] += pct
            r["sinteticos_vivos_fin"] += 1
            if adj is not None:
                adjs.append(adj)
    if adjs:
        r["oom_adj_sintetico_mediana"] = statistics.median(adjs)
    return r


def sistema(ruta):
    """Muertes de procesos del modelo (LMK u otra causa que no sea force-stop), ANR y caídas."""
    r = {"muertes_lmk": 0, "muertes_otras": 0, "anr_modelo": 0, "anr_otros": 0, "caidas_modelo": 0, "lmk_sistema": 0}
    if not ruta.exists():
        return r
    vistos = set()
    for l in ruta.read_text(encoding="utf-8", errors="replace").splitlines():
        if "lowmemorykiller" in l and "Kill '" in l:
            r["lmk_sistema"] += 1
            m = re.search(r"Kill '([^']+)' \((\d+)\)", l)
            if m and es_modelo(m[1]) and m[2] not in vistos:
                vistos.add(m[2]); r["muertes_lmk"] += 1
        elif "am_kill" in l:
            m = re.search(r"am_kill\s*:\s*\[\d+,(\d+),([^,]+),-?\d+,([^,\]]*)", l)
            if m and es_modelo(m[2]) and m[1] not in vistos and not m[3].startswith("stop "):
                vistos.add(m[1])
                if "lmk" in m[3].lower() or "low mem" in m[3].lower():
                    r["muertes_lmk"] += 1
                else:
                    r["muertes_otras"] += 1
        elif "am_anr" in l:
            m = re.search(r"am_anr\s*:\s*\[\d+,\d+,([^,]+),", l)
            if m and es_modelo(m[1]):
                r["anr_modelo"] += 1
            else:
                r["anr_otros"] += 1
        elif "am_crash" in l:
            m = re.search(r"am_crash\s*:\s*\[\d+,\d+,([^,]+),", l)
            if m and es_modelo(m[1]):
                r["caidas_modelo"] += 1
    return r


def top_ajeno(ruta):
    """Segunda vuelta de `top -b -d VENTANA -n 2`: el proceso ajeno al modelo con más %CPU en la ventana."""
    if not ruta.exists():
        return {"cpu_ajena_principal": None, "cpu_ajena_principal_pct": None}
    vueltas = ruta.read_text(encoding="utf-8", errors="replace").split("Tasks:")
    mejor = (None, None)
    for l in vueltas[-1].splitlines():
        p = l.split()
        if len(p) >= 12 and p[0].isdigit():
            nombre = p[11].split("/")[-1]
            try:
                pct = float(p[8])
            except ValueError:
                continue
            if es_modelo(nombre) or nombre in ("top", "sh", "logcat"):
                continue
            if mejor[1] is None or pct > mejor[1]:
                mejor = (nombre, pct)
    return {"cpu_ajena_principal": mejor[0], "cpu_ajena_principal_pct": mejor[1]}


def bateria(ruta):
    if not ruta.exists() or not ruta.read_text(encoding="utf-8").strip():
        return {"bateria_drenaje_calculado_mah": None, "bateria_uids_con_estimacion": None}
    t = ruta.read_text(encoding="utf-8", errors="replace")
    m = re.search(r"Computed drain:\s*([\d.]+)", t)
    return {"bateria_drenaje_calculado_mah": float(m[1]) if m else None,
            "bateria_uids_con_estimacion": len(re.findall(r"^\s*UID u0a\d+:", t, re.M))}


def ciclo(d):
    meta = json.loads((d / "meta.json").read_text(encoding="utf-8"))
    n = meta["n_sinteticos"]
    ev = leer_medicion(d / "medicion.log")
    fila = {"id": meta["id"], "perfil_gb": float(meta["perfil_gb"]), "n": n, "repeticion": meta["repeticion"],
            "calentamiento": meta["calentamiento"], "invalida": meta.get("invalida", False), "causa": meta.get("causa", ""),
            "catalogo": meta.get("catalogo"), "sesion": meta.get("sesion")}
    fila["descubrimiento_ms"], fila["registrados"], fila["rechazados"] = descubrimiento(ev, n + 1)
    am = (d / "am_start.txt").read_text(encoding="utf-8") if (d / "am_start.txt").exists() else ""
    m = re.search(r"TotalTime:\s*(\d+)", am)
    fila["arranque_nucleo_ms"] = int(m[1]) if m else None
    (fila["activacion_ok"], fila["activacion_respuestas"], fila["activacion_total_ms"],
     fila["estado_sintetico_media_ms"], fila["estado_sintetico_max_ms"]) = sondeo(ev, "-s1")
    fila["recuperacion_ok"], fila["recuperacion_respuestas"], fila["recuperacion_total_ms"], _, _ = sondeo(ev, "-s2")
    destinos, recibidos, lat_media, lat_mediana, lat_max, prueba = evento(ev)
    fila.update(evento_destinos=destinos, evento_recibidos=recibidos, evento_latencia_media_ms=lat_media,
                evento_latencia_mediana_ms=lat_mediana, evento_latencia_max_ms=lat_max,
                publicacion_ok=(prueba or {}).get("ok"),
                publicacion_ms=ms(prueba["duracion_ns"]) if prueba and "duracion_ns" in prueba else None)
    fila["reenlaces"] = sum(1 for e in ev if e.get("evento") == "reenlace")
    fila["no_disponible"] = sum(1 for e in ev if e.get("evento") == "servicio_no_disponible")
    fila["tiempo_agotado"] = sum(1 for e in ev if e.get("evento") == "pedido_a_servicio" and e.get("codigo") == "TIEMPO_AGOTADO")
    mem = memoria(d / "meminfo.txt")
    fila.update(mem)
    partes = [mem["pss_nucleo_mb"], mem["pss_publicador_mb"], mem["pss_sinteticos_mb"]]
    fila["pss_modelo_mb"] = sum(p for p in partes if p is not None)
    fila["pss_por_sintetico_mb"] = mem["pss_sinteticos_mb"] / mem["procesos_sinteticos"] if mem["procesos_sinteticos"] else None
    fila["mem_disponible_mb"] = mem_disponible(d / "proc_meminfo.txt")
    fila.update(cpu(d / "cpu_ini.txt", d / "cpu_fin.txt"))
    fila.update(top_ajeno(d / "top.txt"))
    fila.update(sistema(d / "sistema.log"))
    fila.update(bateria(d / "bateria.txt"))
    total = n + 1
    # S1: la función se pierde (registro, entrega del evento o segundo sondeo incompletos).
    fila["fallo_funcional"] = bool(
        (fila["registrados"] or 0) < total or recibidos < n or fila["recuperacion_ok"] < total
        or any(meta.get(k) for k in ("espera_agotada_descubrimiento", "espera_agotada_evento", "espera_agotada_recuperacion")))
    # S4 (en parte): en el sondeo en frío algún servicio no respondió dentro del límite del contrato.
    fila["activacion_incompleta"] = bool(fila["activacion_ok"] < total or meta.get("espera_agotada_activacion"))
    return fila


MEDIDAS = ["descubrimiento_ms", "arranque_nucleo_ms", "activacion_total_ms", "estado_sintetico_media_ms",
           "estado_sintetico_max_ms", "evento_latencia_media_ms", "evento_latencia_max_ms", "publicacion_ms",
           "recuperacion_total_ms", "pss_modelo_mb", "pss_nucleo_mb", "pss_publicador_mb", "pss_sinteticos_mb",
           "pss_por_sintetico_mb", "procesos_sinteticos", "ram_libre_mb", "ram_usada_mb", "mem_disponible_mb",
           "cpu_sistema_pct", "cpu_nucleo_pct", "cpu_sinteticos_pct", "sinteticos_vivos_fin"]
CONTEOS = ["muertes_lmk", "muertes_otras", "reenlaces", "no_disponible", "tiempo_agotado", "anr_modelo",
           "caidas_modelo", "lmk_sistema"]
T95 = {1: 12.706, 2: 4.303, 3: 3.182, 4: 2.776, 5: 2.571, 6: 2.447, 7: 2.365, 8: 2.306, 9: 2.262, 10: 2.228,
       14: 2.145, 19: 2.093, 29: 2.045}


def t95(gl):
    return T95.get(gl) or T95[min(T95, key=lambda k: abs(k - gl))]


def resumir(filas):
    grupos = {}
    for f in filas:
        if not f["calentamiento"] and not f["invalida"]:
            grupos.setdefault((f["perfil_gb"], f["n"]), []).append(f)
    salida = []
    for (gb, n), fs in sorted(grupos.items()):
        r = {"perfil_gb": gb, "n": n, "servicios_registrados_esperados": n + 1, "ciclos": len(fs),
             "ciclos_con_fallo_funcional": sum(f["fallo_funcional"] for f in fs),
             "ciclos_con_activacion_incompleta": sum(f["activacion_incompleta"] for f in fs),
             "entrega_completa_pct": 100 * sum(f["evento_recibidos"] >= n for f in fs) / len(fs),
             "bateria_medible": any((f.get("bateria_drenaje_calculado_mah") or 0) > 0 or (f.get("bateria_uids_con_estimacion") or 0) > 0 for f in fs)}
        for k in MEDIDAS:
            v = [f[k] for f in fs if f.get(k) is not None]
            if not v:
                continue
            r[f"{k}_media"] = statistics.mean(v)
            r[f"{k}_de"] = statistics.stdev(v) if len(v) > 1 else 0.0
            r[f"{k}_min"], r[f"{k}_max"] = min(v), max(v)
            r[f"{k}_ic95"] = t95(len(v) - 1) * r[f"{k}_de"] / math.sqrt(len(v)) if len(v) > 1 else None
        for k in CONTEOS:
            r[f"{k}_total"] = sum(f.get(k) or 0 for f in fs)
        salida.append(r)
    return salida


def saturacion(resumen):
    """Criterios fijados a priori (propuesta_tesis.md): primer N de cada perfil que cumple cada uno."""
    crit = {
        "S1_fallo_funcional": lambda r: r["ciclos_con_fallo_funcional"] > 0,
        "S2_muertes_lmk": lambda r: r["muertes_lmk_total"] > 0,
        "S3_anr_o_caida": lambda r: r["anr_modelo_total"] + r["caidas_modelo_total"] > 0,
        # S4: algún pedido del sondeo en frío no se respondió dentro del límite del contrato (3 s), o el
        # descubrimiento o la entrega al último suscriptor lo superan en promedio.
        "S4_lentitud": lambda r: r["ciclos_con_activacion_incompleta"] > 0 or r["tiempo_agotado_total"] > 0
                                 or max(r.get("descubrimiento_ms_media", 0), r.get("evento_latencia_max_ms_media", 0)) > LIMITE_MS,
    }
    salida = []
    for gb in sorted({r["perfil_gb"] for r in resumen}):
        rs = sorted((r for r in resumen if r["perfil_gb"] == gb), key=lambda r: r["n"])
        fila = {"perfil_gb": gb, "n_max_medido": rs[-1]["n"]}
        for nombre, f in crit.items():
            fila[nombre] = next((r["n"] for r in rs if f(r)), "")
        primeros = [fila[c] for c in crit if fila[c] != ""]
        fila["punto_de_saturacion"] = min(primeros) if primeros else f"> {rs[-1]['n']}"
        salida.append(fila)
    return salida


def escribir_csv(ruta, filas):
    if not filas:
        return
    campos = []
    for f in filas:
        campos += [k for k in f if k not in campos]
    with open(ruta, "w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=campos)
        w.writeheader()
        for f in filas:
            w.writerow({k: (round(v, 3) if isinstance(v, float) else v) for k, v in f.items()})


# Rampa ordinal de un solo tono (validada con validate_palette.js --ordinal): más RAM = más oscuro.
COLORES = ["#5598e7", "#2a78d6", "#1c5cab", "#0d366b"]
MARCAS = ["o", "s", "^", "D"]
ORDEN_PERFILES = [2.5, 3.0, 4.0, 8.0]   # el color y el marcador siguen al perfil, no a su posición en la figura


def gb_texto(gb):
    return f"{gb:g}".replace(".", ",") + " GB"


def figuras(resumen, carpeta):
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    carpeta.mkdir(exist_ok=True)
    perfiles = sorted({r["perfil_gb"] for r in resumen})
    paneles = [("pss_modelo_mb", "Memoria PSS del modelo en reposo (MB)", "memoria_pss"),
               ("descubrimiento_ms", "Tiempo de descubrimiento (ms)", "descubrimiento"),
               ("evento_latencia_max_ms", "Latencia del evento al último suscriptor (ms)", "latencia_evento"),
               ("activacion_total_ms", "Activación de los N + 1 servicios (ms)", "activacion"),
               ("cpu_sistema_pct", "CPU del sistema en reposo (%)", "cpu_reposo")]
    plt.rcParams.update({"font.size": 10, "axes.edgecolor": "#52514e", "axes.labelcolor": "#0b0b0b",
                         "xtick.color": "#52514e", "ytick.color": "#52514e"})
    for clave, etiqueta, nombre in paneles:
        fig, ax = plt.subplots(figsize=(6.4, 4.0), dpi=200)
        fig.patch.set_facecolor("#fcfcfb"); ax.set_facecolor("#fcfcfb")
        finales = []   # (y del último punto, texto): se rotulan al final, separados para que no se encimen
        for i, gb in enumerate(perfiles):
            rs = sorted((r for r in resumen if r["perfil_gb"] == gb and f"{clave}_media" in r), key=lambda r: r["n"])
            if not rs:
                continue
            x = [r["n"] for r in rs]; y = [r[f"{clave}_media"] for r in rs]
            e = [r.get(f"{clave}_ic95") or 0 for r in rs]
            k = ORDEN_PERFILES.index(gb) if gb in ORDEN_PERFILES else i
            c = COLORES[k % len(COLORES)]
            ax.errorbar(x, y, yerr=e, color=c, marker=MARCAS[k % len(MARCAS)], markersize=6, linewidth=2,
                        capsize=3, elinewidth=1, markeredgecolor="#fcfcfb", markeredgewidth=1.5, label=gb_texto(gb))
            finales.append((x[-1], y[-1], gb_texto(gb)))
        if clave in ("descubrimiento_ms", "evento_latencia_max_ms", "activacion_total_ms"):
            ymax = ax.get_ylim()[1]
            if ymax > 0.5 * LIMITE_MS:
                ax.axhline(LIMITE_MS, color="#52514e", linewidth=1, linestyle="--")
                ax.annotate("límite del contrato (3 s)", (ax.get_xlim()[0], LIMITE_MS), xytext=(4, 4),
                            textcoords="offset points", fontsize=8, color="#52514e")
        ax.set_xlabel("N (servicios sintéticos instalados)"); ax.set_ylabel(etiqueta)
        ax.grid(True, color="#e4e3de", linewidth=0.6); ax.set_axisbelow(True)
        for s in ("top", "right"):
            ax.spines[s].set_visible(False)
        ax.set_ylim(bottom=0)
        # Rótulos al final de cada curva, separados al menos 11 pt en vertical (en orden de altura).
        a_pt = 72 / fig.dpi
        pos = sorted(((ax.transData.transform((xf, yf))[1] * a_pt, xf, yf, t) for xf, yf, t in finales))
        ult = None
        for y_pt, xf, yf, t in pos:
            y_dib = y_pt if ult is None else max(y_pt, ult + 11)
            ult = y_dib
            ax.annotate(t, (xf, yf), xytext=(6, y_dib - y_pt), textcoords="offset points", va="center",
                        fontsize=9, color="#52514e")
        if len(perfiles) > 1:
            ax.legend(title="RAM", frameon=False, fontsize=9)
        fig.tight_layout()
        fig.savefig(carpeta / f"{nombre}.png", facecolor=fig.get_facecolor())
        plt.close(fig)


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    raiz = Path(sys.argv[1])
    dirs = sorted(p.parent for p in raiz.glob("*g/N*/*/meta.json") if "_incompletas" not in p.parts)
    filas = [ciclo(d) for d in dirs]
    escribir_csv(raiz / "ciclos.csv", filas)
    res = resumir(filas)
    escribir_csv(raiz / "resumen.csv", res)
    sat = saturacion(res)
    escribir_csv(raiz / "saturacion.csv", sat)
    if "--sin-figuras" not in sys.argv and res:
        figuras(res, raiz / "figuras")
    print(f"  {len(filas)} ciclos ({sum(not f['calentamiento'] and not f['invalida'] for f in filas)} válidos medidos) · "
          f"{len(res)} grupos perfil × N")
    for r in res:
        print(f"  {gb_texto(r['perfil_gb'])} · N = {r['n']:2d}: descubr. {r.get('descubrimiento_ms_media', float('nan')):7.1f} ms · "
              f"PSS modelo {r.get('pss_modelo_mb_media', float('nan')):7.1f} MB · evento máx. "
              f"{r.get('evento_latencia_max_ms_media', float('nan')):6.1f} ms · LMK {r['muertes_lmk_total']} · "
              f"fallos {r['ciclos_con_fallo_funcional']}/{r['ciclos']} · activación incompleta {r['ciclos_con_activacion_incompleta']}")
    for s in sat:
        print(f"  Saturación {gb_texto(s['perfil_gb'])}: {s['punto_de_saturacion']}")


if __name__ == "__main__":
    main()
