# B4 · Registro de ejecución limpia

| Campo | Valor |
|---|---|
| Fecha | 30 de diciembre de 2026, de 11:42 a 11:45 (UTC−5). Repite la del 28 de diciembre, con el mismo resultado |
| Commit | `e57b6e4ace4a94c86a0679908713c717eeccc1a8` |
| Equipo | Computadora portátil, Fedora Linux 45, 12 hilos y 16 GB de RAM |
| Software | Git 2.56.1, Python 3.15.3, Temurin JDK 21.0.13.1, Gradle 8.14.3 (descargado por el *wrapper*) |
| Punto de partida | Carpeta nueva, entorno de Python creado con `requirements.txt` y caché de Gradle vacía |
| Semilla | `20261117` en B5 y B6. La medición y sus analizadores no usan números aleatorios |

## Resumen

| Qué corrió | Resultado |
|---|---|
| Clonación y recálculo de los datos desde los registros | Correcto: 1 321 fichas con el mismo contenido que las entregadas |
| Pruebas de los analizadores | 20 de 20 |
| Pruebas del núcleo y del servidor | 91 de 91 y 9 de 9 |
| Análisis y figuras (`regenerar.py`) | Correcto: archivos idénticos byte a byte a los entregados |

| Qué falló o salió distinto | Cómo se resolvió |
|---|---|
| Las pruebas del núcleo no compilaron con el JDK 25 del sistema: Gradle 8.14.3 se detuvo con el mensaje `25.0.5.1` (admite hasta Java 24) | Se usó Temurin JDK 21 con `JAVA_HOME`. El README indica esa versión |
| `fichas.csv` y `resumen.csv` recalculados no eran idénticos byte a byte | Solo cambian los finales de línea (se midió en Windows y se recalculó en Linux). Sin ellos, son iguales |
| No se compilaron las aplicaciones Android ni se repitió la medición | Sin resolver: ver la sección 5 |

## 1. Clonación

```bash
git clone --no-hardlinks <repositorio> repo && cd repo
git rev-parse HEAD        # e57b6e4ace4a94c86a0679908713c717eeccc1a8
git status --porcelain    # sin salida: árbol limpio
```

Se clonó desde la copia local del repositorio, no desde GitHub.

## 2. Recalcular los datos desde los registros crudos

```bash
cd 06_prototipo
python pruebas/metricas/analizar.py --salida /tmp/regen
python pruebas/metricas/estaticas.py
python -m unittest discover -s pruebas/metricas -p 'test_*.py'
```

`analizar.py` terminó con el código 0 y excluyó 1 ejecución inválida. `estaticas.py` terminó con el código 0: I4 = 0 en O₂ y 3 en O₁.

## 3. Pruebas del prototipo

```bash
export JAVA_HOME=/ruta/al/jdk-21
(cd nucleo-host && ./gradlew test -PsoloJvm=true --no-daemon)
(cd vps/servidor && ./gradlew test --no-daemon)
```

| Proyecto | Resultado | Tiempo |
|---|---|---|
| Núcleo, con las reglas de arquitectura | `BUILD SUCCESSFUL`; 91 pruebas, 0 fallos, 0 omitidas | 1 min 27 s |
| Servidor simulado | `BUILD SUCCESSFUL`; 9 pruebas, 0 fallos, 0 omitidas | 1 min 50 s |

## 4. Análisis y figuras de este paquete

En otra carpeta nueva, con solo `datos/crudos/`, los programas y `requirements.txt`:

```bash
python -I regenerar.py    # 2850 medidas tidy, 19 resultados, 45 análisis de sensibilidad
```

Los CSV de B5, las dos figuras y la tabla de trazabilidad salieron idénticos byte a byte a los entregados.

## 5. Lo que no se repitió

| Pendiente | Motivo |
|---|---|
| Clonar desde GitHub | El repositorio es privado y sus últimos commits no estaban publicados ese día |
| Compilar las aplicaciones Android | Necesita el SDK de Android y las claves de firma, que no se comparten |
| Repetir las 1 140 mediciones | Necesita el emulador, unas cinco horas y media y el servidor simulado. Los resultados provienen de la medición del 17 de noviembre de 2026 |

Se comprobó, por tanto, el paso de los registros crudos a los resultados y las pruebas del código. No es una segunda medición.
