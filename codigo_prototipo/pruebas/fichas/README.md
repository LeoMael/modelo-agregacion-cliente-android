# Fichas de registro (Anexo E)

`ficha_plantilla.csv` tiene las columnas de la Tabla E.1 (y una prueba de `test_analizar.py` comprueba
que coinciden con las que escribe el analizador). Las fichas **no se llenan a mano**:
`metricas/analizar.py` genera `resultados/fichas.csv` a partir del registro de cada ejecución: una fila
por ejecución medida, incluidas las inválidas (marcadas). Las de calentamiento quedan registradas en
disco (`NN.calentamiento`) y se descartan. En la bitácora del experimento se anota además cualquier
incidencia observada a mano.

| Columna | Origen |
|---|---|
| codigo | `E-[config]-[escenario]-[caso]-[NN]`, p. ej. `E-O2-fallar-b-biblioteca-07` (config O1/O2; calentamiento: `C07`) |
| configuracion, escenario, caso, repeticion, fecha | `meta.json` que escribe el script del escenario |
| commit_nucleo, commit_servicio | último commit de `nucleo-host/` (o `linea-base/`) al iniciar la serie, y del servicio |
| lineas_nucleo (I1, I2) | O₂: `git diff --numstat` de `nucleo-host/` contra el commit registrado al iniciar la serie (+ archivos nuevos); O₁: líneas del parche fuera del módulo |
| recompilo_nucleo (I3) | O₂: No (se instala solo el APK del servicio); O₁: Sí. I3 combina esta columna con el resultado, solo en incorporar |
| interacciones_registradas / observadas (I6) | entregas `EVENTO` registradas por el núcleo / eventos que el servicio anotó como recibidos |
| nucleo_operativo (I7) | el PID de la app base no cambió y respondió al sondeo |
| demas_operativos (I8) | los otros dos servicios respondieron `OK` al sondeo |
| resultado, codigo_error | Éxito/Error según el escenario; código del contrato si lo hubo (vacío en las inválidas) |
| tiempo_ms | comunicar: publicación → recepción; reposo: respuesta de cada servicio al sondeo (reloj del dispositivo) |
| tiempo_total_host_ms | incorporar/retirar, O₁ y O₂: reloj del host, inicio de la acción → disponibilidad (en O₁ incluye parche, compilación e instalación) |
| tiempo_descubrimiento_ms | incorporar/retirar, solo O₂: `paquete_instalado`/`paquete_retirado` → `descubrimiento_fin` (reloj del dispositivo) |
| memoria_mb | escenario «reposo»: PSS de `dumpsys meminfo` (por servicio en O₂; total en la fila «total») |
| invalida, causa | Sí/No y causa (`adb_desconectado`, `registro_perdido`, `vps_caido`, `bufer_logcat_desbordado`); ver `../README.md` §4 |
| observaciones | notas del analizador (p. ej. resultado del servicio con fallo) |
