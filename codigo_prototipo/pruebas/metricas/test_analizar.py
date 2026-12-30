"""Pruebas del analizador con registros sintéticos.   python3 -m unittest pruebas/metricas/test_analizar.py"""
import csv
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import analizar  # noqa: E402

BIB, CAL, ALQ = analizar.PAQUETES["biblioteca"], analizar.PAQUETES["calendario"], analizar.PAQUETES["alquilaya"]


def linea(t_ms, **datos):
    datos["t_ns"] = int(t_ms * 1_000_000)
    return f"1760590000.000  1234  1250 I MEDICION: {json.dumps(datos)}"


def ejecucion(raiz, meta, lineas):
    d = raiz / meta["config"] / meta["escenario"] / meta["caso"] / f"{meta['repeticion']:02d}"
    d.mkdir(parents=True)
    (d / "meta.json").write_text(json.dumps(meta))
    (d / "medicion.log").write_text("\n".join(["--------- beginning of main"] + lineas))


class AnalizadorTest(unittest.TestCase):
    def test_incorporar_modelo(self):
        ev = analizar.leer_eventos(Path("/no/existe"))
        self.assertEqual(ev, [])
        meta = {"config": "modelo", "escenario": "incorporar", "caso": "biblioteca", "repeticion": 1,
                "lineas_nucleo": 0, "recompilo_nucleo": False, "exito": True, "tiempo_total_host_ms": 1450}
        with tempfile.TemporaryDirectory() as t:
            ejecucion(Path(t), meta, [
                linea(100, evento="paquete_instalado", paquete=BIB),
                linea(105, evento="descubrimiento_fin", paquetes=""),          # descubrimiento previo: no cuenta
                linea(180.5, evento="descubrimiento_fin", paquetes=f"{CAL},{BIB}"),
            ])
            f = analizar.analizar_uno(meta, analizar.leer_eventos(Path(t) / "modelo/incorporar/biblioteca/01/medicion.log"))
        self.assertEqual(f["tiempo_descubrimiento_ms"], 80.5)   # reloj del dispositivo
        self.assertEqual(f["tiempo_total_host_ms"], 1450)        # reloj del host
        self.assertEqual(f["tiempo_ms"], "")                     # no se mezclan relojes en una columna
        self.assertEqual(f["codigo"], "E-O2-incorporar-biblioteca-01")
        self.assertEqual(f["resultado"], "Éxito")
        self.assertEqual(f["recompilo_nucleo"], "No")

    def test_retirar_modelo_sin_descubrimiento_es_error(self):
        meta = {"config": "modelo", "escenario": "retirar", "caso": "alquilaya", "repeticion": 2, "exito": True}
        f = analizar.analizar_uno(meta, [{"t_ns": 1, "evento": "paquete_retirado", "paquete": ALQ}])
        self.assertEqual(f["resultado"], "Error")

    def test_comunicar_modelo_y_linea_base(self):
        ev = [{"t_ns": 0, "evento": "evento_publicado"},
              {"t_ns": 2_000_000, "evento": "evento_recibido", "servicio": CAL},
              {"t_ns": 3_000_000, "evento": "pedido_a_servicio", "op": "EVENTO", "estado": "OK", "servicio": CAL}]
        f = analizar.analizar_uno({"config": "modelo", "escenario": "comunicar", "caso": "alquilaya-calendario", "repeticion": 1}, ev)
        self.assertEqual((f["tiempo_ms"], f["interacciones_registradas"], f["interacciones_observadas"]), (2.0, 1, 1))
        f = analizar.analizar_uno({"config": "linea-base", "escenario": "comunicar", "caso": "alquilaya-calendario", "repeticion": 1}, ev[:2])
        self.assertEqual(f["interacciones_registradas"], 0)   # llamada directa: no pasa por el contrato
        r = analizar.resumir([f])
        self.assertEqual(r[0]["I6_por_contrato_pct"], 0.0)

    def test_fallar_modelo_aislado(self):
        meta = {"config": "modelo", "escenario": "fallar-b", "caso": "biblioteca", "repeticion": 1,
                "id": "x", "pid_antes": 4242, "pid_despues": 4242}
        ev = [{"t_ns": 0, "evento": "modo_de_prueba", "servicio": BIB, "modo": "EXCEPCION"},
              {"t_ns": 1, "evento": "sondeo_inicio", "id": "x", "pid": 4242},
              {"t_ns": 2, "evento": "sondeo_servicio", "id": "x", "servicio": CAL, "resultado": "OK"},
              {"t_ns": 3, "evento": "sondeo_servicio", "id": "x", "servicio": ALQ, "resultado": "OK"},
              {"t_ns": 4, "evento": "sondeo_servicio", "id": "x", "servicio": BIB, "resultado": "SERVICIO_NO_DISPONIBLE"}]
        f = analizar.analizar_uno(meta, ev)
        self.assertEqual((f["nucleo_operativo"], f["demas_operativos"], f["resultado"]), ("Sí", "Sí", "Éxito"))
        self.assertEqual(f["codigo_error"], "SERVICIO_NO_DISPONIBLE")

    def test_fallar_linea_base_cae_la_app(self):
        meta = {"config": "linea-base", "escenario": "fallar-b", "caso": "biblioteca", "repeticion": 1,
                "id": "y", "pid_antes": 4242, "pid_despues": ""}
        ev = [{"t_ns": 0, "evento": "modo_de_prueba", "servicio": "biblioteca", "modo": "EXCEPCION"},
              {"t_ns": 1, "evento": "sondeo_inicio", "id": "y", "pid": 4242}]
        f = analizar.analizar_uno(meta, ev)
        self.assertEqual((f["nucleo_operativo"], f["demas_operativos"], f["resultado"]), ("No", "No", "Error"))

    def test_fallar_sin_evidencia_del_fallo_es_invalida(self):
        sondeo = [{"t_ns": 1, "evento": "sondeo_inicio", "id": "z", "pid": 7},
                  {"t_ns": 2, "evento": "sondeo_servicio", "id": "z", "servicio": CAL, "resultado": "OK"}]
        meta = {"config": "modelo", "escenario": "fallar-d", "caso": "alquilaya", "repeticion": 1,
                "id": "z", "pid_antes": 7, "pid_despues": 7}
        f = analizar.analizar_uno(meta, sondeo)   # sin fallo_red_inyectado: no se contaría como éxito
        self.assertEqual((f["invalida"], f["causa"]), ("Sí", "fallo_no_aplicado"))
        self.assertEqual(analizar.resumir([f])[0]["n"], 0)
        f = analizar.analizar_uno(meta, sondeo + [{"t_ns": 0, "evento": "fallo_red_inyectado", "servicio": ALQ}])
        self.assertEqual(f["invalida"], "No")
        # b y c: el modo de prueba debe haberse fijado en el servicio del caso (no en otro)
        meta_c = {**meta, "escenario": "fallar-c", "config": "linea-base", "caso": "biblioteca"}
        otro = [{"t_ns": 0, "evento": "modo_de_prueba", "servicio": "calendario", "modo": "SIN_RESPUESTA"}]
        self.assertEqual(analizar.analizar_uno(meta_c, sondeo + otro)["invalida"], "Sí")
        # a: force-stop, sin gancho que dé evidencia
        self.assertEqual(analizar.analizar_uno({**meta, "escenario": "fallar-a"}, sondeo)["invalida"], "No")

    def test_resumen_e_intervalo(self):
        fs = [{"configuracion": "O2 modelo", "escenario": "incorporar", "caso": "biblioteca", "tiempo_total_host_ms": v,
               "tiempo_descubrimiento_ms": v / 2, "resultado": "Éxito", "lineas_nucleo": 0, "recompilo_nucleo": "No"}
              for v in (10.0, 12.0, 14.0)]
        r = analizar.resumir(fs)[0]
        self.assertEqual((r["n"], r["total_host_media_ms"], r["total_host_de_ms"]), (3, 12.0, 2.0))
        self.assertAlmostEqual(r["total_host_ic95_inf_ms"], 12 - 4.303 * 2 / 3 ** 0.5, places=2)
        self.assertEqual((r["descubrimiento_media_ms"], r["descubrimiento_de_ms"]), (6.0, 1.0))
        self.assertEqual((r["I1_max_lineas"], r["I3_operativo_sin_recompilar_pct"]), (0, 100.0))

    def test_incorporar_mide_el_descubrimiento(self):
        meta = {"config": "modelo", "escenario": "incorporar", "caso": "biblioteca", "repeticion": 1, "exito": True}
        ev = [{"t_ns": 0, "evento": "paquete_instalado", "paquete": BIB},
              {"t_ns": 10_000_000, "evento": "descubrimiento_inicio"},
              {"t_ns": 25_000_000, "evento": "descubrimiento_fin", "paquetes": BIB}]
        f = analizar.analizar_uno(meta, ev)
        self.assertEqual(f["tiempo_descubrimiento_ms"], 25.0)   # paquete_instalado → descubrimiento_fin

    def test_reposo_tiempos_y_memoria(self):
        meta = {"config": "modelo", "escenario": "reposo", "caso": "todos", "repeticion": 1, "id": "r",
                "pss_kb_edu.ejemplo.nucleo": 51200, f"pss_kb_{BIB}": 30720, f"pss_kb_{CAL}": 28672, f"pss_kb_{ALQ}": 32768}
        ev = [{"t_ns": 1, "evento": "sondeo_servicio", "id": "r", "servicio": s, "resultado": "OK", "duracion_ns": 4_000_000}
              for s in (BIB, CAL, ALQ)]
        fs = analizar.analizar(meta, ev)
        self.assertEqual([f["caso"] for f in fs], ["biblioteca", "calendario", "alquilaya", "total"])
        self.assertEqual((fs[0]["tiempo_ms"], fs[0]["memoria_mb"]), (4.0, 30.0))
        self.assertEqual(fs[3]["memoria_mb"], 140.0)
        r = {x["caso"]: x for x in analizar.resumir(fs)}
        self.assertEqual(r["total"]["memoria_media_mb"], 140.0)

    def test_toda_clave_de_ficha_es_una_columna(self):
        # El escritor CSV descarta en silencio las claves que no son columnas: no debe quedar ninguna fuera.
        metas = [({"config": "modelo", "escenario": e, "caso": "biblioteca", "repeticion": 1, "id": "x"}, [])
                 for e in ("incorporar", "retirar", "comunicar", "fallar-a")]
        metas.append(({"config": "modelo", "escenario": "reposo", "caso": "todos", "repeticion": 1, "id": "x"}, []))
        for meta, ev in metas:
            for f in analizar.analizar(meta, ev):
                self.assertEqual(set(f) - set(analizar.CAMPOS_FICHA), set())

    def test_main_descarta_calentamiento(self):
        with tempfile.TemporaryDirectory() as t:
            raiz = Path(t)
            for n in (1, 2):
                ejecucion(raiz, {"config": "modelo", "escenario": "comunicar", "caso": "alquilaya-calendario", "repeticion": n,
                                 "exito": True}, [linea(0, evento="evento_publicado"), linea(1, evento="evento_recibido")])
            cal = raiz / "modelo/comunicar/alquilaya-calendario/01.calentamiento"
            cal.mkdir()
            (cal / "meta.json").write_text(json.dumps({"config": "modelo", "escenario": "comunicar", "caso": "x", "repeticion": 1}))
            sys.argv = ["analizar.py", str(raiz)]
            self.assertEqual(analizar.main(), 0)
            filas = (raiz / "fichas.csv").read_text(encoding="utf-8").strip().splitlines()
            self.assertEqual(len(filas), 3)   # encabezado + 2 ejecuciones válidas

    def test_I3_solo_incorporar_y_solo_si_queda_operativo(self):
        def ficha(config, escenario, resultado, recompilo):
            return {"configuracion": config, "escenario": escenario, "caso": "biblioteca", "resultado": resultado,
                    "lineas_nucleo": 0, "recompilo_nucleo": recompilo}
        r = analizar.resumir([ficha("O2 modelo", "incorporar", "Éxito", "No"), ficha("O2 modelo", "incorporar", "Error", "No"),
                              ficha("O2 modelo", "retirar", "Éxito", "No"), ficha("O1 línea base", "incorporar", "Éxito", "Sí")])
        r = {(x["configuracion"], x["escenario"]): x for x in r}
        self.assertEqual(r[("O2 modelo", "incorporar")]["I3_operativo_sin_recompilar_pct"], 50.0)
        self.assertEqual(r[("O1 línea base", "incorporar")]["I3_operativo_sin_recompilar_pct"], 0.0)
        self.assertNotIn("I3_operativo_sin_recompilar_pct", r[("O2 modelo", "retirar")])
        self.assertIn("I2_max_lineas", r[("O2 modelo", "retirar")])

    def test_incorporar_modelo_sin_descubrimiento_no_es_operativo(self):
        meta = {"config": "modelo", "escenario": "incorporar", "caso": "biblioteca", "repeticion": 1, "exito": True,
                "recompilo_nucleo": False, "tiempo_total_host_ms": 20000}
        f = analizar.analizar_uno(meta, [{"t_ns": 0, "evento": "paquete_instalado", "paquete": BIB},
                                         {"t_ns": 5, "evento": "descubrimiento_fin", "paquetes": CAL}])
        self.assertEqual((f["resultado"], f["tiempo_total_host_ms"], f["tiempo_descubrimiento_ms"]), ("Error", "", ""))

    def test_tiempos_linea_base_solo_host(self):
        meta = {"config": "linea-base", "escenario": "retirar", "caso": "calendario", "repeticion": 3, "exito": True,
                "lineas_nucleo": 41, "recompilo_nucleo": True, "tiempo_total_host_ms": 41000}
        f = analizar.analizar_uno(meta, [])
        self.assertEqual((f["tiempo_total_host_ms"], f["tiempo_descubrimiento_ms"], f["tiempo_ms"]), (41000, "", ""))
        self.assertEqual(f["codigo"], "E-O1-retirar-calendario-03")
        meta_viejo = {**meta, "tiempo_externo_ms": 40000}   # registros anteriores al cambio de nombre
        del meta_viejo["tiempo_total_host_ms"]
        self.assertEqual(analizar.analizar_uno(meta_viejo, [])["tiempo_total_host_ms"], 40000)

    def test_retirar_modelo_mide_el_descubrimiento(self):
        meta = {"config": "modelo", "escenario": "retirar", "caso": "alquilaya", "repeticion": 1, "exito": True,
                "tiempo_total_host_ms": 900}
        ev = [{"t_ns": 1_000_000, "evento": "paquete_retirado", "paquete": ALQ},
              {"t_ns": 31_000_000, "evento": "descubrimiento_fin", "paquetes": f"{BIB},{CAL}"}]
        f = analizar.analizar_uno(meta, ev)
        self.assertEqual((f["resultado"], f["tiempo_descubrimiento_ms"], f["tiempo_total_host_ms"]), ("Éxito", 30.0, 900))

    def test_codigo_de_calentamiento(self):
        meta = {"config": "modelo", "escenario": "fallar-b", "caso": "biblioteca", "repeticion": 4, "calentamiento": True}
        self.assertEqual(analizar.codigo(meta), "E-O2-fallar-b-biblioteca-C04")

    def test_invalidas_se_registran_y_se_excluyen_del_resumen(self):
        with tempfile.TemporaryDirectory() as t:
            raiz = Path(t)
            base = {"config": "modelo", "escenario": "comunicar", "caso": "alquilaya-calendario", "exito": True}
            for n in (1, 2):
                ejecucion(raiz, {**base, "repeticion": n, "invalida": False},
                          [linea(0, evento="evento_publicado"), linea(1, evento="evento_recibido")])
            # La repetición 2 tuvo antes un intento inválido (registro perdido), conservado como 02.invalida-1.
            inv = raiz / "modelo/comunicar/alquilaya-calendario/02.invalida-1"
            inv.mkdir()
            (inv / "meta.json").write_text(json.dumps({**base, "repeticion": 2, "invalida": True, "causa": "registro_perdido"}))
            (inv / "medicion.log").write_text(linea(0, evento="evento_publicado"))
            # Un calentamiento inválido no aparece en ninguna salida.
            cal = raiz / "modelo/comunicar/alquilaya-calendario/01.calentamiento.invalida-1"
            cal.mkdir()
            (cal / "meta.json").write_text(json.dumps({**base, "repeticion": 1, "calentamiento": True, "invalida": True}))
            sys.argv = ["analizar.py", str(raiz)]
            self.assertEqual(analizar.main(), 0)
            fichas = list(csv.DictReader((raiz / "fichas.csv").read_text(encoding="utf-8").splitlines()))
            resumen = list(csv.DictReader((raiz / "resumen.csv").read_text(encoding="utf-8").splitlines()))
        self.assertEqual(len(fichas), 3)
        self.assertEqual([(f["invalida"], f["causa"]) for f in fichas if f["invalida"] == "Sí"], [("Sí", "registro_perdido")])
        self.assertEqual((resumen[0]["n"], resumen[0]["invalidas"], resumen[0]["exito_pct"]), ("2", "1", "100.0"))

    def test_plantilla_de_ficha_coincide_con_las_columnas(self):
        plantilla = Path(__file__).resolve().parents[1] / "fichas" / "ficha_plantilla.csv"
        self.assertEqual(plantilla.read_text(encoding="utf-8").strip().split(","), analizar.CAMPOS_FICHA)


if __name__ == "__main__":
    unittest.main()
