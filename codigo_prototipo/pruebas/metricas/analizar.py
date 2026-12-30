#!/usr/bin/env python3
"""Convierte los registros de los escenarios en fichas (Anexo E) y en un resumen por grupo.

Uso:
    python3 pruebas/metricas/analizar.py [carpeta_resultados] [--salida carpeta]

Entrada: resultados/<config>/<escenario>/<caso>/<NN>/{meta.json, medicion.log}
         Las de calentamiento (<NN>.calentamiento) se descartan. Las inválidas (<NN>.invalida-K, con
         invalida=true y su causa en meta.json) aparecen en fichas.csv marcadas, pero no entran en el
         resumen: resumen.csv solo informa cuántas hubo por grupo.
Salida:  fichas.csv  (una fila por ejecución)  y  resumen.csv (por configuración, escenario y caso).
Tiempos: tiempo_ms (comunicar y reposo) y tiempo_descubrimiento_ms (O₂, incorporar/retirar) usan el
reloj monotónico del dispositivo (elapsedRealtimeNanos), común a todos los procesos.
tiempo_total_host_ms (incorporar/retirar, O₁ y O₂) es el reloj de pared del host, del inicio de la
acción a la disponibilidad; en O₁ incluye parche, compilación e instalación.
"""
import argparse
import csv
import json
import math
import statistics
import sys
from pathlib import Path

PAQUETES = {
    "biblioteca": "edu.ejemplo.servicio.biblioteca",
    "calendario": "edu.ejemplo.servicio.calendario",
    "alquilaya": "pe.alquilaya.servicio",
}

# t de Student bilateral al 95 % (gl = n - 1); para gl > 30 se usa 1.96.
T95 = {1: 12.706, 2: 4.303, 3: 3.182, 4: 2.776, 5: 2.571, 6: 2.447, 7: 2.365, 8: 2.306, 9: 2.262, 10: 2.228,
       11: 2.201, 12: 2.179, 13: 2.160, 14: 2.145, 15: 2.131, 16: 2.120, 17: 2.110, 18: 2.101, 19: 2.093,
       20: 2.086, 21: 2.080, 22: 2.074, 23: 2.069, 24: 2.064, 25: 2.060, 26: 2.056, 27: 2.052, 28: 2.048,
       29: 2.045, 30: 2.042}

CAMPOS_FICHA = [
    "codigo", "fecha", "configuracion", "escenario", "caso", "repeticion", "commit_nucleo", "commit_servicio",
    "lineas_nucleo", "recompilo_nucleo", "interacciones_registradas", "interacciones_observadas",
    "nucleo_operativo", "demas_operativos", "resultado", "codigo_error", "tiempo_ms", "tiempo_total_host_ms",
    "tiempo_descubrimiento_ms", "memoria_mb", "invalida", "causa", "observaciones",
]

# Estadísticos que resume resumen.csv: (columna de la ficha, prefijo, unidad).
MEDIDAS = [("tiempo_ms", "tiempo", "ms"), ("tiempo_total_host_ms", "total_host", "ms"),
           ("tiempo_descubrimiento_ms", "descubrimiento", "ms"), ("memoria_mb", "memoria", "mb")]


def leer_eventos(ruta: Path) -> list[dict]:
    """Líneas MEDICION de `adb logcat -v epoch -s MEDICION:I` → lista de objetos JSON."""
    eventos = []
    if not ruta.exists():
        return eventos
    for linea in ruta.read_text(encoding="utf-8", errors="replace").splitlines():
        if "MEDICION" not in linea or "{" not in linea:
            continue
        try:
            eventos.append(json.loads(linea[linea.index("{"):]))
        except json.JSONDecodeError:
            continue
    return sorted(eventos, key=lambda e: e.get("t_ns", 0))


def primero(eventos, nombre, condicion=lambda e: True, despues_de=None):
    for e in eventos:
        if e.get("evento") == nombre and condicion(e) and (despues_de is None or e["t_ns"] >= despues_de):
            return e
    return None


def ms(a, b):
    return None if a is None or b is None else round((b["t_ns"] - a["t_ns"]) / 1e6, 3)


def contiene_paquete(e, paquete):
    return paquete in (e.get("paquetes") or "").split(",")


# Evidencia en MEDICION de que el fallo se aplicó en la ejecución (fallo a: am force-stop, sin gancho).
EVIDENCIA_FALLO = {"fallar-b": ("modo_de_prueba", "EXCEPCION"), "fallar-c": ("modo_de_prueba", "SIN_RESPUESTA"),
                   "fallar-d": ("fallo_red_inyectado", None)}


def fallo_aplicado(escenario: str, caso: str, ev: list[dict]) -> bool:
    if escenario not in EVIDENCIA_FALLO:
        return True
    nombre, modo = EVIDENCIA_FALLO[escenario]
    return any(e.get("evento") == nombre and e.get("servicio") in (caso, PAQUETES.get(caso))
               and (modo is None or e.get("modo") == modo) for e in ev)


def analizar(meta: dict, ev: list[dict]) -> list[dict]:
    """Una ficha por ejecución; el escenario «reposo» da una por servicio y una del total."""
    if meta["escenario"] == "reposo":
        return analizar_reposo(meta, ev)
    return [analizar_uno(meta, ev)]


def codigo(meta: dict) -> str:
    """E-[config]-[escenario]-[caso]-[NN]; las de calentamiento llevan C delante del número."""
    config = "O1" if meta["config"] == "linea-base" else "O2"
    return f"E-{config}-{meta['escenario']}-{meta['caso']}-{'C' if meta.get('calentamiento') else ''}{int(meta['repeticion']):02d}"


def ficha_base(meta: dict) -> dict:
    config, escenario, caso = meta["config"], meta["escenario"], meta["caso"]
    f = {k: "" for k in CAMPOS_FICHA}
    f.update(
        codigo=codigo(meta), invalida="No",
        fecha=meta.get("fecha", ""), configuracion="O1 línea base" if config == "linea-base" else "O2 modelo",
        escenario=escenario, caso=caso, repeticion=meta["repeticion"],
        commit_nucleo=meta.get("commit_nucleo", ""), commit_servicio=meta.get("commit_servicio", ""),
    )
    return f


def analizar_reposo(meta: dict, ev: list[dict]) -> list[dict]:
    """Tiempo de respuesta de cada servicio (sondeo) y memoria PSS de cada proceso."""
    config = meta["config"]
    tiempos = {e.get("servicio"): e for e in ev if e.get("evento") == "sondeo_servicio" and e.get("id") == meta.get("id")}
    pss = {k.removeprefix("pss_kb_"): v for k, v in meta.items() if k.startswith("pss_kb_")}
    fichas = []
    for caso, paquete in PAQUETES.items():
        f = ficha_base({**meta, "caso": caso})
        e = tiempos.get(paquete if config == "modelo" else caso)
        if e and e.get("resultado") == "OK":
            if "duracion_ns" in e:
                f["tiempo_ms"] = round(e["duracion_ns"] / 1e6, 3)
            f["resultado"] = "Éxito"
        else:
            f["resultado"] = "Error"
            f["codigo_error"] = (e or {}).get("resultado", "sin respuesta")
        if config == "modelo" and pss.get(paquete):
            f["memoria_mb"] = round(pss[paquete] / 1024, 1)   # memoria del proceso propio del servicio
        fichas.append(f)
    total = ficha_base({**meta, "caso": "total"})
    total["memoria_mb"] = round(sum(int(v) for v in pss.values()) / 1024, 1) if pss else ""
    total["resultado"] = "Éxito" if pss and all(int(v) > 0 for v in pss.values()) else "Error"
    total["observaciones"] = "memoria de todos los procesos: " + ", ".join(f"{k}={v} KB" for k, v in pss.items())
    fichas.append(total)
    return fichas


def analizar_uno(meta: dict, ev: list[dict]) -> dict:
    config, escenario, caso = meta["config"], meta["escenario"], meta["caso"]
    f = ficha_base(meta)
    exito = bool(meta.get("exito", True))
    paquete = PAQUETES.get(caso)

    if escenario in ("incorporar", "retirar"):
        f["lineas_nucleo"] = meta.get("lineas_nucleo", "")
        f["recompilo_nucleo"] = "Sí" if meta.get("recompilo_nucleo") else "No"
        if config == "modelo":
            # Disponibilidad en el dispositivo: el descubrimiento que sigue al aviso del sistema
            # incluye (incorporar) o ya no incluye (retirar) al servicio.
            if escenario == "incorporar":
                ini = primero(ev, "paquete_instalado", lambda e: e.get("paquete") == paquete)
                fin = ini and primero(ev, "descubrimiento_fin", lambda e: contiene_paquete(e, paquete), ini["t_ns"])
            else:
                ini = primero(ev, "paquete_retirado", lambda e: e.get("paquete") == paquete)
                fin = ini and primero(ev, "descubrimiento_fin", lambda e: not contiene_paquete(e, paquete), ini["t_ns"])
            f["tiempo_descubrimiento_ms"] = ms(ini, fin) if fin else ""
            exito = exito and bool(fin)
        if exito:   # reloj del host (en O₁ incluye parche + compilación + instalación)
            f["tiempo_total_host_ms"] = meta.get("tiempo_total_host_ms", meta.get("tiempo_externo_ms", ""))

    elif escenario == "comunicar":
        pub = primero(ev, "evento_publicado")
        rec = primero(ev, "evento_recibido")
        f["tiempo_ms"] = ms(pub, rec) if pub and rec else ""
        registradas = sum(1 for e in ev if e.get("evento") == "pedido_a_servicio" and e.get("op") == "EVENTO" and e.get("estado") == "OK")
        observadas = sum(1 for e in ev if e.get("evento") == "evento_recibido")
        f["interacciones_registradas"], f["interacciones_observadas"] = registradas, observadas
        p = primero(ev, "publicacion_de_prueba")
        if p and not p.get("ok", False):
            f["codigo_error"] = p.get("codigo", "")
        exito = exito and observadas > 0

    elif escenario.startswith("fallar"):
        if not fallo_aplicado(escenario, caso, ev):
            # Sin evidencia de que el fallo se aplicó, la ejecución no prueba la condición: falla del
            # instrumento (la repite fallar.sh; aquí solo se evita contarla si llegara al análisis).
            f.update(invalida="Sí", causa="fallo_no_aplicado", resultado="Error",
                     observaciones="sin evidencia del fallo en MEDICION")
            return f
        pid_a, pid_d = str(meta.get("pid_antes", "")), str(meta.get("pid_despues", ""))
        inicio = primero(ev, "sondeo_inicio", lambda e: e.get("id") == meta.get("id"))
        nucleo_ok = bool(pid_a) and pid_a == pid_d and inicio is not None
        otros = [c for c in PAQUETES if c != caso]
        nombres = {c: (PAQUETES[c] if config == "modelo" else c) for c in otros}
        resultados = {e.get("servicio"): e.get("resultado") for e in ev
                      if e.get("evento") == "sondeo_servicio" and e.get("id") == meta.get("id")}
        demas_ok = nucleo_ok and all(resultados.get(nombres[c]) == "OK" for c in otros)
        f["nucleo_operativo"] = "Sí" if nucleo_ok else "No"
        f["demas_operativos"] = "Sí" if demas_ok else "No"
        propio = resultados.get(paquete if config == "modelo" else caso)
        f["observaciones"] = f"resultado del servicio con fallo: {propio or 'sin respuesta'}"
        if propio and propio != "OK":
            f["codigo_error"] = propio
        exito = nucleo_ok and demas_ok

    f["resultado"] = "Éxito" if exito else "Error"
    return f


def resumir(fichas: list[dict]) -> list[dict]:
    grupos: dict[tuple, list[dict]] = {}
    for f in fichas:
        grupos.setdefault((f["configuracion"], f["escenario"], f["caso"]), []).append(f)
    filas = []
    for (config, escenario, caso), todas in sorted(grupos.items()):
        fs = [f for f in todas if f.get("invalida") != "Sí"]
        n = len(fs)
        fila = {"configuracion": config, "escenario": escenario, "caso": caso, "n": n,
                "invalidas": len(todas) - n,
                "exito_pct": round(100 * sum(f["resultado"] == "Éxito" for f in fs) / n, 1) if n else ""}
        for clave, prefijo, unidad in MEDIDAS:
            fila.update(estadisticos([float(f[clave]) for f in fs if f.get(clave) not in ("", None)], prefijo, unidad))
        lineas = [int(f["lineas_nucleo"]) for f in fs if str(f["lineas_nucleo"]).strip() != ""]
        if lineas:
            fila["I1_max_lineas" if escenario == "incorporar" else "I2_max_lineas"] = max(lineas)
        if escenario == "incorporar" and n:
            # I3: % de incorporaciones en que el servicio quedó operativo (Éxito: en O₂, aparece en
            # descubrimiento_fin.paquetes) sin recompilar el núcleo.
            fila["I3_operativo_sin_recompilar_pct"] = round(
                100 * sum(f["resultado"] == "Éxito" and f["recompilo_nucleo"] == "No" for f in fs) / n, 1)
        if escenario == "comunicar":
            reg = sum(int(f["interacciones_registradas"] or 0) for f in fs)
            obs = sum(int(f["interacciones_observadas"] or 0) for f in fs)
            fila["I6_por_contrato_pct"] = round(100 * reg / obs, 1) if obs else ""
        if escenario.startswith("fallar") and n:
            fila["I7_nucleo_operativo_pct"] = round(100 * sum(f["nucleo_operativo"] == "Sí" for f in fs) / n, 1)
            fila["I8_demas_operativos_pct"] = round(100 * sum(f["demas_operativos"] == "Sí" for f in fs) / n, 1)
        filas.append(fila)
    return filas


def estadisticos(valores: list[float], prefijo: str, unidad: str) -> dict:
    """Media, mediana, DE, mínimo, máximo e IC 95 % (t de Student) de una medida."""
    if not valores:
        return {}
    n, media = len(valores), statistics.fmean(valores)
    de = statistics.stdev(valores) if n > 1 else 0.0
    margen = T95.get(n - 1, 1.96) * de / math.sqrt(n)
    r = {"media": media, "mediana": statistics.median(valores), "de": de, "min": min(valores), "max": max(valores),
         "ic95_inf": media - margen, "ic95_sup": media + margen}
    return {f"{prefijo}_{k}_{unidad}": round(v, 2) for k, v in r.items()}


def ficha_invalida(meta: dict) -> dict:
    """Ejecución invalidada por el instrumento: se registra con su causa y no se analiza."""
    f = ficha_base(meta)
    f.update(invalida="Sí", causa=meta.get("causa", ""), observaciones="ejecución inválida: se repitió")
    return f


def escribir_csv(ruta: Path, filas: list[dict], campos: list[str] | None = None):
    campos = campos or sorted({k for f in filas for k in f}, key=lambda k: list(filas[0]).index(k) if k in filas[0] else 99)
    with ruta.open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=campos, extrasaction="ignore")
        w.writeheader()
        w.writerows(filas)


def main() -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("resultados", nargs="?", type=Path, default=Path(__file__).resolve().parent.parent / "resultados")
    p.add_argument("--salida", type=Path)
    a = p.parse_args()
    salida = a.salida or a.resultados
    fichas = []
    for meta_ruta in sorted(a.resultados.glob("*/*/*/*/meta.json")):
        meta = json.loads(meta_ruta.read_text(encoding="utf-8"))
        if ".calentamiento" in meta_ruta.parent.name or meta.get("calentamiento"):
            continue   # calentamiento: queda registrado en disco y se descarta
        if meta.get("invalida") or ".invalida" in meta_ruta.parent.name:
            fichas.append(ficha_invalida(meta))
            continue
        fichas.extend(analizar(meta, leer_eventos(meta_ruta.parent / "medicion.log")))
    if not fichas:
        print(f"No hay ejecuciones en {a.resultados}", file=sys.stderr)
        return 1
    salida.mkdir(parents=True, exist_ok=True)
    escribir_csv(salida / "fichas.csv", fichas, CAMPOS_FICHA)
    resumen = resumir(fichas)
    # Orden fijo: grupo, validez, estadísticos de cada medida e indicadores.
    orden = ["configuracion", "escenario", "caso", "n", "invalidas", "exito_pct"]
    orden += [f"{prefijo}_{k}_{u}" for _, prefijo, u in MEDIDAS
              for k in ("media", "mediana", "de", "min", "max", "ic95_inf", "ic95_sup")]
    orden += ["I1_max_lineas", "I2_max_lineas", "I3_operativo_sin_recompilar_pct", "I6_por_contrato_pct",
              "I7_nucleo_operativo_pct", "I8_demas_operativos_pct"]
    presentes = {k for f in resumen for k in f}
    campos = [k for k in orden if k in presentes] + sorted(presentes - set(orden))
    escribir_csv(salida / "resumen.csv", resumen, campos)
    invalidas: dict[str, int] = {}
    for f in fichas:
        if f["invalida"] == "Sí":
            clave = f"{f['configuracion']} · {f['escenario']}"
            invalidas[clave] = invalidas.get(clave, 0) + 1
    print(f"{len(fichas)} fichas → {salida / 'fichas.csv'} y {salida / 'resumen.csv'}")
    for clave, k in sorted(invalidas.items()):
        print(f"  inválidas (excluidas del resumen) en {clave}: {k}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
