# B4 · Diseño experimental

## Pregunta e hipótesis

¿En qué medida el modelo logra extensibilidad, bajo acoplamiento e independencia de los servicios?

| Hipótesis | Se acepta si, en O₂ | Se rechaza si |
|---|---|---|
| **HE1.** Se incorporan y se retiran servicios sin modificar el núcleo | I1 = I2 = 0 líneas e I3 = 100 % en todas las ejecuciones | Una sola ejecución exige modificar o recompilar el núcleo |
| **HE2.** El núcleo no depende de los servicios y estos se comunican por el contrato | I4 = 0, I6 = 100 % y 0 referencias entre servicios | Existe una dependencia o una interacción fuera del contrato |
| **HE3.** El fallo de un servicio no afecta al núcleo ni a los demás | I7 = I8 = 100 % e I9 = Sí en los tres casos | Un solo fallo se propaga |
| **HG.** El modelo permite incorporar, retirar y comunicar servicios sin modificar el núcleo | Se aceptan HE1, HE2 y HE3 | Se rechaza alguna |

La decisión es **por refutación**: basta un caso en contra. Los tiempos y la memoria son complementarios y no deciden ninguna hipótesis.

## Diseño

Preexperimental, con preprueba y posprueba en un solo grupo: **G: O₁ → X → O₂** (Campbell y Stanley, 1963, p. 7).

- **G:** tres casos de integración: Biblioteca, Calendario académico y AlquilaYa (este último, de terceros simulado).
- **Variable independiente (X):** el modelo de agregación en el cliente.
- **Variable dependiente:** la integración extensible, con los indicadores I1 a I4 y I6 a I9.

## Condiciones

| | O₁ línea base | O₂ modelo |
|---|---|---|
| Integración | Módulos compilados en una sola aplicación | Aplicaciones independientes que el núcleo descubre en ejecución |
| Incorporar | Aplicar el parche, recompilar e instalar | Instalar el servicio |
| Todo lo demás | Igual | Igual |

## Repeticiones

- 30 ejecuciones medidas por serie, precedidas de 5 de calentamiento que se descartan.
- **Por qué 30.** Es la convención habitual para que la media y la desviación estándar de los tiempos sean estables; se fijó antes de medir (ADR-006, Anexo G). Además, 30 ejecuciones sin fallos acotan la proporción de fallos al 9,5 % por serie. No se calculó una potencia estadística, porque las hipótesis se deciden por refutación.
- 19 series por configuración: 570 ejecuciones válidas en cada una y 1 140 en total.
- Orden fijo: primero O₁ y después O₂, con los casos en el mismo orden. No hubo aleatorización.

**Semilla.** La medición no usa números aleatorios. El remuestreo y las figuras usan la semilla `20261117`.

## Amenazas a la validez

| # | Tipo | Amenaza | Qué se hizo | Qué queda |
|---|---|---|---|---|
| 1 | Interna | Sin grupo de control y con O₁ siempre antes que O₂, otro factor podría explicar las diferencias | Mismo equipo, emulador, servidor, datos y jornada; la decisión se toma solo con O₂ | Los tiempos y la memoria podrían incluir un efecto del orden |
| 2 | De constructo | Los ceros de O₂ podrían deberse al procedimiento | O₁ como prueba de sensibilidad: los mismos instrumentos sí detectan líneas, dependencias y caídas | I6 se probó con un solo par de servicios |
| 3 | Externa | Un emulador y tres servicios simulados, hechos por el autor, podrían no representar el uso real | Casos elegidos para cubrir los elementos del contrato | Falta probar con teléfonos y con otros desarrolladores |
| 4 | De conclusión | Pocas ejecuciones sin fallos no prueban que la probabilidad sea nula | Se informa la cota superior al 95 %: 0,9 % (0 de 330) | Las repeticiones no son independientes: si cada serie cuenta como un ensayo, la cota sube a 23,8 % (0 de 11) |

La tesis v7 (sección 3.11) detalla las demás amenazas.

## Dónde están los resultados

`B4_resultados_brutos.csv` (copia idéntica en `datos/crudos/`): una fila por ejecución, con su fecha y el commit del núcleo.
