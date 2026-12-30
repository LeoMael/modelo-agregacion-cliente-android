# B3 · Ficha de recolección

**Cómo se recolectó.** Son datos primarios: Leo Mael Chacca Charca los midió el 17 de noviembre de 2026, de 07:01 a 12:26, en su computadora.
**Fuente.** Las ejecuciones del prototipo de la tesis en un emulador de Android 15, registradas por guiones automáticos.
**Versión.** 1.0, sin ediciones posteriores: commit `953937a`, con el SHA-256 de cada archivo en `B3_hashes_crudos.txt`.

## Detalle

| Campo | Registro |
|---|---|
| Origen | Datos primarios, generados por la ejecución del prototipo de la tesis |
| Responsable | Leo Mael Chacca Charca |
| Fecha | 17 de noviembre de 2026. O₁: 07:01 a 09:13. O₂: 09:14 a 12:26 (UTC−5) |
| Lugar | Computadora de escritorio del autor (AMD Ryzen 7 5700G, 32 GB de RAM, Windows 11) |
| Dispositivo | Emulador de Android 37.2.13, Android 15 (API 35), perfil Pixel 6, 4 núcleos y 3 GB de RAM |
| Servidor | Servidor simulado del autor (Rocky Linux 10.2, 1 vCPU), por HTTPS, con datos ficticios |
| Técnica | Observación sistemática de la ejecución y análisis estático del código |
| Instrumentos | Guiones de `adb` (`pruebas/escenarios/`), registro con la etiqueta `MEDICION`, `git diff --numstat`, `dumpsys meminfo` |
| Participantes | Ninguno |

## Versiones

| Elemento | Commit |
|---|---|
| Línea base (O₁) | `82e19e49b591be7c58d1b2ebdee8e7bec867ec65` |
| Núcleo del modelo (O₂) | `482728314f12a7601b11ef6c2db9ac61d5a6ec69` |
| Datos incorporados al repositorio | `953937a` (2026-11-17) |

Cada fila del CSV lleva el commit del núcleo con el que se midió.

## Qué se recogió

| Escenario | Series por configuración | Ejecuciones por configuración |
|---|---|---|
| Incorporar | 3 | 90 |
| Retirar | 3 | 90 |
| Comunicar | 1 | 30 |
| Fallar (a, b, c, d) | 11 | 330 |
| Reposo | 1 | 30 |
| **Total** | **19** | **570** |

En total son 1 140 ejecuciones válidas. El CSV tiene 1 321 filas porque cada ejecución de reposo ocupa cuatro (tres servicios y el total) y porque conserva la inválida: 1 140 + 180 + 1. No se combinó *fallar-d* con Calendario, porque ese servicio no usa la red.

## De la ejecución al archivo

1. El guion verifica que no haya cambios sin confirmar y anota el commit en `serie.json`.
2. Ejecuta 5 repeticiones de calentamiento, que se registran y se descartan.
3. Ejecuta 30 repeticiones; cada una deja `meta.json` y `medicion.log`.
4. `analizar.py` consolida todo en `fichas.csv`, que aquí se entrega sin cambios como `B4_resultados_brutos.csv`.

## Incidencias

| Hecho | Qué se hizo |
|---|---|
| `E-O2-fallar-b-alquilaya-20` perdió parte del registro | Se marcó como inválida, se conservó y se repitió con el mismo número |
| La medición de O₂ se interrumpió durante *incorporar Calendario* y se reanudó a las 10:41 | La serie incompleta se apartó en `_incompletas/` y se repitió entera |
| `adb` informó «device offline» en O₂, durante la serie *fallar-a* con Calendario | El guion esperó la reconexión; ninguna ejecución quedó inválida |

## Integridad

- Los crudos están en `datos/crudos/`: `B4_resultados_brutos.csv` y `DATOS_originales.zip`, con los 2 738 archivos del registro primario.
- `B3_hashes_crudos.txt` tiene el SHA-256 de cada uno: 2 740 en total. El 30 de diciembre de 2026 coincidieron todos.
- Se comprueba con `cd datos/crudos && unzip -q DATOS_originales.zip && sha256sum -c ../../B3_hashes_crudos.txt`.
