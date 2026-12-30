# Modelo arquitectónico de agregación en el cliente: datos, análisis y evidencias

Paquete reproducible de la tesis «Modelo arquitectónico de agregación en el cliente para la integración extensible de servicios independientes en aplicaciones móviles educativas».

**Autor:** Leo Mael Chacca Charca · Escuela Profesional de Ingeniería de Sistemas, Universidad Nacional del Altiplano, Puno · **Curso:** SIS233, 2026-II

**Objetivo.** Diseñar y evaluar un modelo que permita incorporar, retirar y comunicar servicios independientes en una aplicación móvil educativa sin modificar su núcleo.

## Qué tipo de datos usa

**Esta tesis no es de aprendizaje automático (*machine learning*).** No hay modelo entrenado, conjunto de entrenamiento ni métricas de predicción. «Modelo» significa aquí *modelo arquitectónico*: una forma de organizar el software.

Los datos son **mediciones de un experimento de software**: tiempos, memoria, líneas de código modificadas, dependencias y fallos de una aplicación Android, tomadas por guiones en 1 140 ejecuciones válidas el 17 de noviembre de 2026. La semilla solo se usa en el remuestreo estadístico y en la posición de los puntos de una figura.

## Qué se compara

El estudio compara dos formas de integrar los mismos tres servicios en una aplicación Android: como módulos compilados (O₁, línea base) y como aplicaciones independientes que un núcleo descubre en ejecución (O₂, modelo).

## Resultado en una tabla

| Indicador | O₁ | O₂ |
|---|---|---|
| Líneas modificadas en el núcleo al incorporar un servicio | 10, 20 y 41 | 0 |
| Dependencias del núcleo hacia los servicios | 3 | 0 |
| Eventos que pasan por el contrato | 0 de 30 | 30 de 30 |
| Excepciones que detienen la aplicación | 90 de 90 | 0 de 90 |
| Comunicar un evento (media) | 0,49 ms | 2,39 ms |
| Memoria en reposo | 68,5 MB | 196,4 MB |

## Regenerar los resultados y las figuras

```bash
git clone https://github.com/LeoMael/modelo-agregacion-cliente-android.git
cd modelo-agregacion-cliente-android
```

Requiere Python 3.15. Tarda menos de un minuto.

```bash
python -m venv venv
venv/bin/pip install -r requirements.txt      # en Windows: venv\Scripts\pip
venv/bin/python -I regenerar.py               # un solo comando: resultados y figuras
```

`regenerar.py` lee `datos/crudos/`, escribe en `datos/procesados/` y junto a los programas, y ejecuta en orden `B5_preparar_analizar.py` y `B6_generar_figuras.py`. Semilla: `20261117`. Con las versiones de `requirements.txt`, los CSV y las figuras salen idénticos.

**Comprobar los datos crudos**

```bash
cd datos/crudos && unzip -q DATOS_originales.zip
sha256sum -c ../../B3_hashes_crudos.txt
```

**Recalcular el CSV desde los registros de cada ejecución**

```bash
python codigo_prototipo/pruebas/metricas/analizar.py datos/crudos/datos_originales --salida recalculado
```

**Probar el núcleo y el servidor** (requiere JDK 21: con el JDK 25, Gradle 8.14.3 falla; no requiere Android)

```bash
cd codigo_prototipo/nucleo-host && ./gradlew test -PsoloJvm=true
cd ../vps/servidor && ./gradlew test
```

Repetir la medición completa necesita el SDK de Android, un emulador y claves de firma propias. Los pasos están en `codigo_prototipo/pruebas/README.md`.

## Contenido

| Bloque | Archivos |
|---|---|
| 1. Literatura | `B1_matriz_antecedentes.xlsx` y `.csv`, `B1_bitacora_busqueda.md`, `B1_estado_del_arte.md`, `B1_verificacion.png` |
| 2. Instrumento y datos | `B2_diccionario_datos.csv`, `B2_validez_confiabilidad.md`, `B2_ficha_FAIR.md` |
| 3. Recolección y ética | `B3_hashes_crudos.txt`, `B3_ficha_recoleccion.md`, `B3_plan_proteccion_datos.md` |
| 4. Experimento | `B4_ejecucion_limpia.md`, `B4_diseno_experimental.md`, `B4_resultados_brutos.csv` |
| 5. Análisis | `regenerar.py`, `B5_preparar_analizar.py`, `B5_datos_procesados.csv`, `B5_bitacora.csv`, `B5_resultados.csv`, `B5_sensibilidad.csv` |
| 6. Figuras | `B6_fig1.png`, `B6_fig2.png`, `B6_generar_figuras.py`, `B6_interpretacion.md`, `B6_trazabilidad.csv` |
| 7. Discusión | `B7_matriz_objetivo_hallazgo.csv`, `B7_discusion_conclusiones.md` |
| 8. Manuscrito | `B8_resumen_abstract.md`, `B8_revista_objetivo.md`, `B8_metodos.md`, `B8_declaracion_IA.md` |
| 9. Integración | `B9_autoevaluacion_CTA.csv`, `B9_sustentacion.md`, `README.md` |
| Datos crudos (no se editan) | `datos/crudos/B4_resultados_brutos.csv`, `datos/crudos/DATOS_originales.zip` |
| Datos procesados | `datos/procesados/` (los mismos dos archivos `B5_` de arriba) |
| Código | `codigo_prototipo/`: núcleo, servicios, línea base, contrato, servidor simulado y guiones de medición |
| Pendientes | `PENDIENTES.md` |

## Versiones

| Elemento | Commit del repositorio privado de la tesis |
|---|---|
| Código entregado | `e57b6e4ace4a94c86a0679908713c717eeccc1a8` |
| Línea base medida | `82e19e49b591be7c58d1b2ebdee8e7bec867ec65` |
| Núcleo medido | `482728314f12a7601b11ef6c2db9ac61d5a6ec69` |

`codigo_prototipo/` es una copia de `06_prototipo/` en el commit del código entregado, con tres diferencias: no incluye `pruebas/escalabilidad/catalogo/vps_catalogo.sh`, que administraba el servidor del autor, ni `pruebas/escalabilidad/propuesta_tesis.md`, una nota interna; y `vps/README.md` omite los detalles de ese servidor. Algunos enlaces de sus documentos apuntan a notas del repositorio privado y no se abren aquí.

## Límites

Emulador en una sola computadora, solo Android, y servicios simulados construidos por el autor. Los tiempos y la memoria no representan a un teléfono. No hay datos personales: los datos de estudiantes son ficticios.

## Licencia

- **Código:** MIT (`LICENSE`).
- **Datos, tablas, figuras y documentos `.md`:** Creative Commons Atribución 4.0 (CC BY 4.0), https://creativecommons.org/licenses/by/4.0/deed.es
- Las capturas de `B1_verificacion.png` pertenecen a sus sitios; se incluyen solo como comprobación.
- El informe de tesis no está en este repositorio: es un borrador sin la validación del asesor y se entrega aparte.

## Uso de inteligencia artificial

Está declarado en `B8_declaracion_IA.md`.
