# B8 · Declaración de uso de inteligencia artificial

**Formato:** Anexo 01, «Declaración jurada sobre autoría, autenticidad y uso ético de herramientas de inteligencia artificial», del Reglamento del registro, presentación y dictamen de los proyectos de tesis de pregrado (Vicerrectorado de Investigación, UNAP). El texto se adaptó de «proyecto de tesis» a este trabajo y se completó con el detalle del uso de IA.

## Declaración

Yo, Leo Mael Chacca Charca, declaro de manera responsable que el presente trabajo de investigación, titulado *Modelo arquitectónico de agregación en el cliente para la integración extensible de servicios independientes en aplicaciones móviles educativas*, corresponde a mi tesis y se realizó siguiendo los principios éticos y las normas de integridad de la comunidad académica y de la Universidad Nacional del Altiplano de Puno.

En los casos en que se utilizó material de otras fuentes, se citó su procedencia. Usé una herramienta de inteligencia artificial generativa en la redacción, la programación, la bibliografía y algunas decisiones de método, con el alcance que se detalla en las secciones 1 a 3. Asumo la responsabilidad por el contenido.

Los datos provienen de mediciones propias del prototipo y son verificables con los registros y los SHA-256 de `datos/crudos/`.

**PENDIENTE (lo completa el autor):** leer y revisar estas evidencias, y confirmar esta declaración. Fecha de revisión: ____________ Firma: ____________

## Datos del uso

| Campo | Valor |
|---|---|
| Trabajo | Modelo arquitectónico de agregación en el cliente para la integración extensible de servicios independientes en aplicaciones móviles educativas |
| Autor | Leo Mael Chacca Charca |
| Herramienta | Claude, de Anthropic (asistente de inteligencia artificial generativa) |
| Periodo | Septiembre a diciembre de 2026 |

## 1. En la tesis

| Tarea | Uso de la IA |
|---|---|
| Texto | Redacción y revisión |
| Programas | Código del prototipo, guiones de medición y de análisis, y armado del documento |
| Bibliografía | Búsqueda y organización, incluida la búsqueda de las aplicaciones del censo |
| Método | Propuso varias decisiones, como la línea base y el número de repeticiones; el autor las revisó y las aceptó (Anexo G) |

## 2. En las evidencias de este examen

El 28 y el 30 de diciembre de 2026, a pedido del autor y a partir de su tesis, su repositorio y sus mediciones, el asistente:

- reescribió y amplió la matriz de antecedentes, contrastándola con los PDF;
- redactó los documentos `.md` y las tablas de los bloques B1 a B9, o los resumió de la tesis;
- escribió `B5_preparar_analizar.py`, `B6_generar_figuras.py`, `regenerar.py` y `manifest.py`, y los ejecutó;
- redactó la discusión, las conclusiones, las interpretaciones y la autoevaluación CTA;
- preparó la copia del informe que se entrega: quitó las notas internas de revisión, que pasaron a `PENDIENTES.md`, y agregó los números de página del índice;
- hizo la ejecución limpia que describe `B4_ejecucion_limpia.md`;
- armó esta copia pública del repositorio;
- tomó las capturas de `B1_verificacion.png` en los sitios oficiales de las tres fuentes.

El autor eligió la versión de la tesis (v7), dio las fuentes y las instrucciones del examen, y delegó en el asistente las decisiones de formato y de selección.

## 3. Lo que no hizo la IA

- **No generó datos.** Las mediciones provienen de ejecuciones reales del 17 de noviembre de 2026, con registros crudos y SHA-256.
- **No inventó fuentes.** Cada fila de la matriz corresponde a un documento que está en la bibliografía del autor. La tesis declara, además, que 22 de sus referencias aún no tienen PDF en el repositorio (sección 3.12): su verificación está pendiente.
- No firmó ni declaró nada en nombre del autor.

## 4. Registro VERA

Sigue el protocolo de la lectura de la Semana 2 del curso: verificar, explicar, registrar y atribuir.

| Salida de la IA | Fecha | Comprobación hecha | Lo que debe verificar el autor |
|---|---|---|---|
| Matriz y estado del arte (B1) | 28 y 30-12-2026 | Datos contrastados con los PDF; tres fuentes abiertas en su sitio oficial | Leer las fuentes que cita |
| Fichas de instrumento, datos y recolección (B2, B3) | 28 y 30-12-2026 | 2 740 SHA-256 coinciden | Respaldo y plazo de conservación (B3) |
| Ejecución limpia (B4) | 28 y 30-12-2026 | 20, 91 y 9 pruebas correctas | Poder repetirla y explicarla |
| Análisis y figuras (B5, B6) | 28 y 30-12-2026 | Regenerados en una carpeta nueva: idénticos byte a byte | Entender la prueba elegida y sus límites |
| Discusión, conclusiones y manuscrito (B7, B8) | 28 y 30-12-2026 | Cifras contrastadas con `B5_resultados.csv` y con la tesis v7 | Estar de acuerdo con cada afirmación |
| Autoevaluación, README y sustentación (B9) | 28 y 30-12-2026 | Cada evidencia citada existe en el archivo y la línea indicados | Poder defenderla sin ayuda |

Las comprobaciones de la tercera columna las hizo el propio asistente; no reemplazan la revisión del autor, que sigue pendiente. El examen y la tesis v7 fueron las instrucciones de partida. La versión del modelo y las conversaciones completas no se incluyen.

## Referencias

Anthropic. (2026). *Claude* [Modelo de lenguaje de gran tamaño]. https://claude.ai

Zanabria Gálvez, A. H. (2026). *Material de lectura y reflexión, semana 2: Integridad científica, ética y responsabilidad digital* [Material del curso SIS233]. Universidad Nacional del Altiplano.
