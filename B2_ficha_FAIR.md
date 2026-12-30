# B2 · Ficha FAIR del conjunto de datos

| Campo | Valor |
|---|---|
| Título | Mediciones de la integración de servicios en una aplicación móvil: línea base modular (O₁) y modelo de agregación en el cliente (O₂) |
| Autor | Leo Mael Chacca Charca |
| Fecha de medición | 17 de noviembre de 2026, de 07:01 a 12:26 (UTC−5) |
| Versión | 1.0 (commit de los datos: `953937a`) |
| Tamaño | 1 321 filas y 23 columnas (crudo); 2 850 filas y 11 columnas (procesado); 2 738 archivos de registro primario |
| Idioma | Español |
| Palabras clave | arquitectura de software; Android; extensibilidad; acoplamiento; aislamiento de fallos |

## F · Localizable

| Criterio | Estado | Evidencia |
|---|---|---|
| Identificador único de cada registro | Cumple | Columna `codigo`, única por ejecución |
| Identificador del conjunto | Parcial | Commit y SHA-256 (`B3_hashes_crudos.txt`). **Pendiente: DOI**; se propone depositarlo en Zenodo |
| Metadatos | Cumple | Esta ficha y `B2_diccionario_datos.csv` |

## A · Accesible

| Criterio | Estado | Evidencia |
|---|---|---|
| Protocolo abierto | Cumple al publicar el enlace | Descarga por HTTPS, sin programas de pago |
| Condiciones de acceso | Cumple | Sin restricciones: no hay datos personales reales |
| Permanencia | Parcial | Depende de Drive y GitHub hasta que haya un depósito con DOI |

## I · Interoperable

| Criterio | Estado | Evidencia |
|---|---|---|
| Formato abierto | Cumple | CSV en UTF-8 separado por comas; JSON y texto en el registro primario |
| Convenciones estándar | Cumple | Fechas ISO 8601 con zona horaria; punto decimal; unidades en el diccionario |
| Estructura ordenada (*tidy*) | Cumple | `B5_datos_procesados.csv`: una fila por medida |
| Vocabulario controlado | Parcial | Categorías cerradas y documentadas, pero propias del estudio |

## R · Reutilizable

| Criterio | Estado | Evidencia |
|---|---|---|
| Licencia | Cumple | Datos: CC BY 4.0. Código: MIT (`LICENSE`) |
| Procedencia | Cumple | `B3_ficha_recoleccion.md`; commit del núcleo en cada fila |
| Diccionario y significado de los vacíos | Cumple | `B2_diccionario_datos.csv`: 0 faltantes reales |
| Reproducción | Cumple | `regenerar.py`, que ejecuta `B5_preparar_analizar.py` y `B6_generar_figuras.py`, y `requirements.txt` |

**Límite de reutilización.** Los tiempos y la memoria corresponden a un emulador en una sola computadora y a la variante de depuración. No deben usarse como valores de referencia para teléfonos.
