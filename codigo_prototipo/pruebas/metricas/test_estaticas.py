"""Pruebas de la verificación estática de RA3.   python3 -m unittest pruebas/metricas/test_estaticas.py"""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import estaticas  # noqa: E402


def escribir(raiz: Path, ruta: str, texto: str):
    p = raiz / ruta
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(texto, encoding="utf-8")


class Ra3Test(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.raiz = Path(self.tmp.name)
        self.original = estaticas.RAIZ
        estaticas.RAIZ = self.raiz

    def tearDown(self):
        estaticas.RAIZ = self.original
        self.tmp.cleanup()

    def test_modelo_detecta_referencias_en_codigo_recursos_y_manifiesto(self):
        cal = "servicios/calendario/app/src/main/"
        escribir(self.raiz, cal + "AndroidManifest.xml",
                 '<queries>\n  <package android:name="edu.ejemplo.nucleo" />\n'
                 '  <package android:name="pe.alquilaya.servicio" />\n</queries>\n')
        escribir(self.raiz, cal + "res/values/strings.xml", '<string name="x">edu.ejemplo.servicio.biblioteca</string>\n')
        escribir(self.raiz, cal + "kotlin/A.kt",
                 'import pe.alquilaya.servicio.contrato.Algo\n'
                 '// pe.alquilaya.servicio en un comentario no cuenta\n'
                 'val evento = "alquilaya.visita.agendada"   // nombre de evento del contrato: no es un paquete\n'
                 'val propio = "edu.ejemplo.servicio.calendario"\n')
        escribir(self.raiz, cal + "res/raw/manifiesto_servicio.json", '{"suscribe": ["alquilaya.visita.agendada"]}\n')
        escribir(self.raiz, "servicios/calendario/app/build/intermedio.xml", "pe.alquilaya.servicio\n")   # generado
        h = estaticas.referencias_entre_servicios_modelo()
        self.assertEqual(len(h), 3, h)
        self.assertTrue(any("AndroidManifest.xml:3" in x for x in h))

    def test_linea_base_detecta_modulos_que_se_conocen(self):
        escribir(self.raiz, "linea-base/feature/alquilaya/build.gradle.kts", 'implementation(project(":feature:calendario"))\n')
        escribir(self.raiz, "linea-base/feature/alquilaya/src/A.kt", "import edu.ejemplo.lineabase.calendario.Calendario\n"
                                                                      "import edu.ejemplo.lineabase.core.Medicion\n")
        escribir(self.raiz, "linea-base/feature/calendario/src/C.kt", "package edu.ejemplo.lineabase.calendario\n")
        self.assertEqual(len(estaticas.referencias_entre_servicios_linea_base()), 2)


if __name__ == "__main__":
    unittest.main()
