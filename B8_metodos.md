# B8 · Métodos

La investigación fue aplicada, cuantitativa e hipotético-deductiva, con un diseño preexperimental de preprueba y posprueba en un solo grupo (Campbell & Stanley, 1963, p. 7). El grupo lo formaron tres casos de integración elegidos de forma intencional: Biblioteca, Calendario académico y AlquilaYa, este último como servicio de terceros simulado. En la preprueba (O₁), los servicios se integraron como módulos compilados en una sola aplicación Android; en la posprueba (O₂), como aplicaciones independientes, mediante el modelo. Ambas configuraciones compartieron funcionalidad, servidor, datos ficticios y emulador (Android 15, 4 núcleos y 3 GB de RAM).

La extensibilidad se midió con las líneas modificadas en el núcleo (I1, I2) y las incorporaciones sin recompilarlo (I3); el acoplamiento, con las dependencias del núcleo (I4) y las interacciones que pasan por el contrato (I6); y la independencia, con el estado del núcleo (I7) y de los demás servicios (I8) tras cada fallo, y con la compilación sin código del núcleo (I9).

El 17 de noviembre de 2026, guiones automáticos ejecutaron cinco escenarios: incorporar, retirar, comunicar, fallar y reposo. Cada serie tuvo 30 repeticiones, precedidas de cinco de calentamiento descartadas: 570 ejecuciones válidas por configuración. Los criterios de invalidez se fijaron antes de medir; una ejecución inválida se repitió.

Las hipótesis se contrastaron por refutación con los valores de O₂: un solo caso en contra bastaba para rechazarlas. Los tiempos y la memoria, complementarios, se resumieron con la media, el intervalo de confianza del 95 % (t de Student y Welch), el tamaño del efecto (g de Hedges y delta de Cliff) y análisis de sensibilidad. No participaron personas ni se usaron datos personales.

## Referencia

Campbell, D. T., & Stanley, J. C. (1963). *Experimental and quasi-experimental designs for research*. Houghton Mifflin.
