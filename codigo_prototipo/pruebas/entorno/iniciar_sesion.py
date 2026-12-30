#!/usr/bin/env python3
"""Inicia sesión con el usuario ficticio en la aplicación base (núcleo o línea base) mediante
uiautomator, para que la medición sea desatendida. No toca el código de las apps.

Uso: iniciar_sesion.py nucleo|linea-base [usuario] [clave]     (por defecto ana / ana1234)
Variables: ADB (ruta de adb).
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = os.environ.get("ADB", "adb")
APPS = {
    "nucleo": "edu.ejemplo.nucleo/.ui.MainActivity",
    "linea-base": "edu.ejemplo.lineabase/.MainActivity",
}


def adb(*args, salida=True):
    r = subprocess.run([ADB, *args], capture_output=True, text=True, timeout=60)
    return r.stdout if salida else r.returncode


def pantalla():
    """Árbol de la pantalla actual (uiautomator dump)."""
    for _ in range(5):
        xml = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        xml = xml[xml.find("<?xml"):xml.rfind("</hierarchy>") + len("</hierarchy>")]
        if xml:
            try:
                return ET.fromstring(xml)
            except ET.ParseError:
                pass
        time.sleep(1)
    raise RuntimeError("no se pudo leer la pantalla con uiautomator")


def centro(nodo):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", nodo.get("bounds")))
    return str((x1 + x2) // 2), str((y1 + y2) // 2)


def textos(raiz):
    return [n.get("text", "") for n in raiz.iter("node")]


def con_sesion(raiz):
    return any(t.startswith("Hola,") for t in textos(raiz))


def main():
    if len(sys.argv) < 2 or sys.argv[1] not in APPS:
        sys.exit(__doc__)
    app, usuario, clave = sys.argv[1], *(sys.argv[2:4] or ["ana", "ana1234"])
    adb("shell", "am", "start", "-W", "-n", APPS[app])
    time.sleep(3)
    raiz = pantalla()
    if con_sesion(raiz):
        print(f"{app}: la sesión ya estaba iniciada")
        return
    campos = [n for n in raiz.iter("node") if n.get("class") == "android.widget.EditText"]
    boton = next((n for n in raiz.iter("node") if n.get("text") == "Ingresar"), None)
    if len(campos) < 2 or boton is None:
        sys.exit(f"{app}: no encuentro la pantalla de inicio de sesión (textos: {textos(raiz)[:12]})")
    for campo, valor in ((campos[0], usuario), (campos[1], clave)):
        adb("shell", "input", "tap", *centro(campo))
        time.sleep(0.5)
        adb("shell", "input", "text", valor)
        time.sleep(0.5)
    adb("shell", "input", "keyevent", "111")  # ESC: cierra el teclado sin enviar
    time.sleep(0.5)
    raiz = pantalla()
    boton = next((n for n in raiz.iter("node") if n.get("text") == "Ingresar"), boton)
    adb("shell", "input", "tap", *centro(boton))
    for _ in range(20):
        time.sleep(1.5)
        raiz = pantalla()
        if con_sesion(raiz):
            print(f"{app}: sesión iniciada como {usuario}")
            return
    sys.exit(f"{app}: no se pudo iniciar sesión (textos: {textos(raiz)[:12]})")


if __name__ == "__main__":
    main()
