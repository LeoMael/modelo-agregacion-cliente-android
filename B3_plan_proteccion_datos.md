# B3 · Plan de protección de datos

## 1. Qué datos hay y qué riesgo tienen

| Conjunto | Contenido | ¿Datos personales? | Tratamiento |
|---|---|---|---|
| Mediciones (`B4`, `B5`, `DATOS_originales.zip`) | Tiempos, memoria, líneas y estados de un programa | No | Se comparten |
| Datos del servidor simulado | Estudiantes, cursos y tareas inventados | No: son ficticios | Se comparten con el código |
| Censo de aplicaciones de 52 universidades | Información pública de las tiendas de aplicaciones | No trata de personas | La tesis lo publica agregado y sin nombrar universidades. El registro con nombres es interno y **no se incluye aquí** |
| Claves de firma, contraseñas y configuración del servidor | Credenciales | No, pero son secretas | **No se comparten.** Están fuera del repositorio |

## 2. Consentimiento

**No aplica.** No participaron personas, no hubo encuestas ni entrevistas y no se accedió a sistemas de ninguna institución (tesis v7, sección 3.12). El consentimiento que aparece en el prototipo es una función del modelo y se probó con usuarios ficticios.

## 3. Anonimización

- Mediciones: no la necesitan.
- Censo: cada universidad se reemplazó por un código; el texto solo informa totales y porcentajes.

## 4. Comprobación antes de compartir (28 de diciembre de 2026)

| Revisión | Resultado |
|---|---|
| Claves privadas en el historial del prototipo | 0 |
| Archivos de claves (`.jks`), `.env` o `firma.properties` en el historial | 0 |
| *Tokens* o correos en los registros crudos | 0 |
| Archivos con «password» en el código | Solo nombres de variables y datos de prueba; las claves se leen de un archivo local excluido |

Los registros incluyen la dirección pública del servidor simulado. No es una credencial y solo entrega datos ficticios.

## 5. Respaldo

| Copia | Dónde |
|---|---|
| Principal | Repositorio Git privado en GitHub; este paquete, en un repositorio público |
| Segunda | Copia de trabajo en la computadora portátil |
| Tercera | Copia de trabajo en la computadora de escritorio donde se midió |
| Entrega | Carpeta de Drive del examen |

Los datos crudos no se editan. Todo cambio se hace en archivos nuevos y se controla con el SHA-256.

## 6. Acceso y conservación

- Solo el autor escribe en el repositorio. El docente y el asesor tienen acceso de lectura cuando el autor lo concede.
- Los datos se conservarán al menos hasta la sustentación de la tesis; después se propone un depósito con DOI.
- Si apareciera un dato personal o una credencial, se retira el enlace, se cambia la credencial y se publica una versión corregida.
