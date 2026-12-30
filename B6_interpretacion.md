# B6 · Interpretación de las figuras

## Figura 1. Comparación principal con su incertidumbre (`B6_fig1.png`)

**Observado.** Incorporar un servicio tomó 1,20 s con el modelo y 3,72 s sin él (diferencia: −2,53 s; IC 95 %: −2,57 a −2,48); retirarlo, 0,54 s y 3,66 s.
En cambio, comunicar un evento tardó 1,90 ms más (IC 95 %: 1,67 a 2,12) y la memoria subió de 68,5 a 196,4 MB.
**Inferido.** El modelo ahorra tiempo porque no recompila el núcleo, y paga ese aislamiento con un proceso por servicio y mensajes entre procesos.
La recompilación medida es de un proyecto pequeño: la ventaja en segundos no se puede trasladar a otra aplicación ni a un teléfono.

## Figura 2. Distribución de los datos (`B6_fig2.png`)

**Observado.** Los valores de O₁ y O₂ no se superponen en ninguna de las dos medidas, y el orden es el mismo en los tres servicios.
Al comunicar, el modelo varía más: su desviación estándar es de 0,58 ms, frente a 0,15 ms. Hay valores atípicos, marcados y conservados.
**Inferido.** La diferencia no depende de unas pocas ejecuciones extremas ni de un solo servicio; sin los atípicos, la de incorporar cambia 1 %.
La mayor variación al comunicar es compatible con el paso de los mensajes entre procesos, pero el experimento no aisló esa causa.

## Alcance y trazabilidad

Estas medidas describen el costo del modelo y no deciden las hipótesis. Los números están en `B5_resultados.csv`, y la cadena figura → script → dato procesado → dato crudo, con sus SHA-256, en `B6_trazabilidad.csv`.
