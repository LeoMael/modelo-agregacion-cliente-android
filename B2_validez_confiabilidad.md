# B2 · Validez, confiabilidad y control experimental

El estudio no usa cuestionarios ni participantes: mide propiedades del código y de la ejecución de un prototipo. Por eso no corresponde un alfa de Cronbach ni un juicio de expertos; la validez y la confiabilidad se sustentan en el instrumento y en el control experimental (tesis v7, secciones 3.3, 3.8 y 3.11).

## 1. Validez: ¿cada instrumento mide lo que dice medir?

| Indicador | Instrumento | Por qué es válido | Comprobación |
|---|---|---|---|
| I1, I2. Líneas modificadas en el núcleo | `git diff --numstat` (O₂) y `git apply --numstat` (O₁) | Cuenta exactamente las líneas que definen al indicador | En O₁ detectó 10, 20 y 41 líneas según el caso; en O₂, 0 |
| I3. Incorporación sin recompilar | Registro de medición | El núcleo registra el servicio sin compilarse de nuevo | 90 de 90 en O₂; 0 de 90 en O₁ |
| I4, I9. Dependencias | Análisis estático (`estaticas.py`) y prueba de arquitectura (Konsist) | Una dependencia es una referencia en la compilación o en las importaciones | Detectó 3 dependencias en O₁ y 0 en O₂ |
| I6. Interacciones por el contrato | Registro de medición y análisis estático de RA3 | El registro solo ve lo que pasa por el contrato; RA3 busca además referencias directas entre servicios | 30 de 30 y 0 referencias directas |
| I7, I8. Operación tras un fallo | Sondeo después de cada fallo | Exige el mismo proceso y una respuesta correcta | En O₁ detectó la caída en 90 de 90 excepciones |

**La línea base es la prueba de sensibilidad.** Los mismos instrumentos sí encuentran líneas, dependencias y caídas en O₁. Por eso los ceros de O₂ no se deben a un instrumento incapaz de detectarlos.

## 2. Confiabilidad: ¿se obtiene lo mismo al repetir?

| Prueba | Resultado |
|---|---|
| Repetición de cada serie | 30 ejecuciones medidas y 5 de calentamiento descartadas, con el mismo guion de `adb` |
| Indicadores I1 a I3 e I6 a I8 | Sin ninguna variación entre las repeticiones de una misma serie |
| Pruebas automáticas de los analizadores | 20 de 20 correctas (2026-12-28) |
| Recálculo desde los registros crudos | `fichas.csv` y `resumen.csv` idénticos en contenido (2026-12-28; ver `B4_ejecucion_limpia.md`) |
| Reloj | Monotónico del dispositivo, no afectado por cambios de hora |

Los tiempos sí varían. Coeficiente de variación en O₂: incorporar 7 %, retirar 6 %, responder 19 %, comunicar 24 %. Se informan con su intervalo de confianza (`B5_resultados.csv`).

## 3. Control experimental

Diseño preexperimental O₁ → X → O₂ sobre tres casos de integración.

| Se mantiene igual | Cambia |
|---|---|
| Los tres servicios y su funcionalidad (especificación común, Anexo H) | La forma de integrar los servicios: módulos compilados (O₁) o el modelo (O₂) |
| Emulador Android 15 (API 35), 4 núcleos y 3 GB de RAM | |
| Servidor simulado, datos ficticios y red | |
| Guiones, analizadores y versiones de las herramientas | |
| Jornada de medición: 17 de noviembre de 2026 | |

**Reglas fijadas antes de medir**

- Una ejecución es inválida solo si falla el instrumento: se desconecta `adb`, se pierde el registro, cae el servidor, se desborda el búfer o no consta que el fallo se aplicó.
- La inválida se conserva marcada y se repite. Hubo una entre 1 141.
- Un error con el instrumento sano es evidencia y no se repite.
- Los guiones no inician una serie si el núcleo tiene cambios sin confirmar en Git.

## 4. Límites declarados

- Sin grupo de control ni contrabalanceo: O₁ se midió siempre antes que O₂. Solo afecta a los tiempos y a la memoria, que no deciden las hipótesis.
- Las repeticiones no son ensayos independientes (`B5_sensibilidad.csv`, análisis A4, A5 y B1).
- I8 se comprueba con la operación de estado, que no ejercita toda la funcionalidad de cada servicio.
- I6 se evaluó con un par de servicios y un tipo de evento.
