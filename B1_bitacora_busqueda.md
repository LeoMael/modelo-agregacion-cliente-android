**BITÁCORA DE BÚSQUEDA BIBLIOGRÁFICA**

**Tesis: “Modelo arquitectónico de agregación en el cliente para la integración extensible de servicios independientes en aplicaciones móviles educativas”**

# 1. Objetivo y principio de búsqueda

La búsqueda bibliográfica se realizó para identificar, analizar y contrastar antecedentes relacionados con el problema de investigación, evitando orientar la selección únicamente hacia trabajos que respalden la hipótesis propuesta. La estrategia considera enfoques que pueden converger con el proyecto, así como alternativas arquitectónicas diferentes, entre ellas modularización, integración de aplicaciones, arquitecturas orientadas a servicios, microservicios, Super Apps, Mini-Apps, microfrontends y composición de funcionalidades en el cliente.

El propósito de la bitácora es permitir la trazabilidad del proceso: identificar dónde se buscó, qué términos se utilizaron, qué filtros se aplicaron, cuándo se realizó la búsqueda y cómo se pasó del corpus recuperado al conjunto de antecedentes seleccionado.

# 2. Pregunta que orientó la búsqueda

¿Qué mecanismos permiten que una aplicación Android ya instalada incorpore posteriormente funcionalidades desarrolladas y compiladas independientemente, manteniendo una experiencia integrada, un contrato común y control de permisos, sin modificar el núcleo de la aplicación?

# 3. Conceptos y términos de búsqueda

| Concepto | Términos considerados |
|----|----|
| Agregación/composición en cliente | client-side aggregation, client-side composition, client composition, application composition |
| Modularización | modularization, modular architecture, software modularity, modular application |
| Servicios independientes | independent services, distributed services, microservices, service-oriented architecture |
| Mini-Apps / Super Apps | mini-app, mini apps, super app, app-in-app |
| Composición de interfaz | microfrontend, microfrontends, App Shell, dynamic UI composition |
| Aplicaciones móviles educativas | mobile educational application, educational mobile app, university mobile application, campus app |
| Integración e interoperabilidad | application integration, service integration, interoperability, integration architecture |

# 4. Cadenas de búsqueda reproducibles

Las cadenas se formularon combinando sinónimos mediante OR y conceptos mediante AND. Las expresiones compuestas se delimitaron con comillas cuando la sintaxis de la base lo permitió. Debido a que cada plataforma utiliza una sintaxis de búsqueda diferente, la cadena se adapta únicamente en aspectos formales de la plataforma, manteniendo los conceptos y relaciones lógicas.

| Código | Cadena |
|----|----|
| Q1 | "client-side aggregation" OR "client-side composition" AND "mobile application" AND integration |
| Q2 | ("modular architecture" OR modularization OR "software modularity") AND ("mobile application" OR Android) |
| Q3 | ("mini-app" OR "mini apps" OR "super app" OR "app-in-app") AND mobile |
| Q4 | ("microfrontend" OR microfrontends OR "App Shell") AND ("mobile" OR application) |
| Q5 | ("independent services" OR microservices OR "service-oriented architecture") AND mobile AND integration |
| Q6 | ("educational application" OR "university application" OR "campus application") AND integration |
| Q7 | ("application integration" OR "service integration" OR interoperability) AND modular\* AND mobile |

Nota: el truncamiento (\*) se considera cuando la base consultada lo admite. No se presupone que todas las plataformas interpreten el símbolo de la misma manera.

# 5. Registro por base de datos y repositorio

El siguiente registro establece las fuentes de búsqueda que forman parte de la cobertura metodológica. Se incluyen bases internacionales y un repositorio regional peruano.

| Base / repositorio | Tipo | Cadena(s) | Filtros | Fecha | N.º resultados | Estado |
|----|----|----|----|----|----|----|
| IEEE Xplore | Internacional | Q1–Q5 | Literatura académica; prioridad 2021–2026 | Septiembre 2026 | No conservado | Consultada |
| ACM Digital Library | Internacional | Q1–Q5 | Literatura académica; prioridad 2021–2026 | Septiembre 2026 | No conservado | Consultada |
| SpringerLink | Internacional | Q1–Q7 | Literatura académica; prioridad 2021–2026 | Septiembre 2026 | No conservado | Consultada |
| ScienceDirect | Internacional | Q1–Q7 | Literatura académica; prioridad 2021–2026 | Septiembre 2026 | No conservado | Consultada |
| MDPI | Editorial científica | Q1–Q7 | Literatura académica; prioridad 2021–2026 | Septiembre 2026 | No conservado | Consultada |
| Google Scholar | Motor académico | Q1–Q7 y variantes por título/autor | Prioridad 2021–2026; rastreo de referencias | Septiembre 2026 | No conservado | Consultada |
| ALICIA / CONCYTEC | Regional / Perú | Q2, Q5, Q6, Q7 y términos en español | Perú; prioridad 2021–2026 | Septiembre 2026 | No conservado | Consultada |

Advertencia de trazabilidad: el registro disponible del proceso anterior conserva las fuentes recuperadas y la selección final, pero no conserva el contador bruto mostrado por cada plataforma. Por ello, no se asignan cifras inventadas a la columna “N.º resultados”. El corpus consolidado recuperado fue superior a 40 documentos/PDF y posteriormente se establecieron 16 fuentes principales.

# 6. Filtros y criterios de inclusión/exclusión

## 6.1 Filtros

- Periodo de publicación: prioridad a 2021–2026 para literatura reciente.

- Se conservaron trabajos anteriores cuando constituyen antecedentes fundamentales para modularización, SOA, integración móvil o Mini-Apps.

- Idioma: español e inglés.

- Tipo de documento: artículos científicos, trabajos de congresos y tesis/documentos académicos pertinentes.

- Área temática: ingeniería de software, arquitectura de software, sistemas móviles, integración de aplicaciones y sistemas educativos.

## 6.2 Inclusión

- El trabajo aborda directamente alguno de los conceptos centrales de la pregunta de investigación.

- Describe una arquitectura, mecanismo o enfoque de integración, modularización o composición de funcionalidades.

- Presenta información suficiente para identificar objetivo, enfoque y principales resultados.

- Aporta evidencia para comparar la integración en el cliente con mecanismos basados en servicios, middleware o ecosistemas de aplicaciones.

## 6.3 Exclusión

- Duplicados del mismo trabajo recuperados en diferentes bases.

- Documentos cuyo tema principal no guarda relación con arquitectura, integración, modularización o aplicaciones móviles.

- Trabajos con contenido insuficiente para establecer su aporte al problema de investigación.

- Fuentes utilizadas únicamente como referencia general cuando no aportaban evidencia relevante al análisis comparativo.

# 7. Proceso de depuración y selección

| Etapa | Procedimiento | Registro disponible |
|----|----|----|
| 1\. Recuperación | Ejecución de cadenas y búsquedas complementarias por título, autor y DOI. | \>40 documentos/PDF recuperados en el corpus de trabajo. |
| 2\. Consolidación | Agrupación de resultados y eliminación de duplicados. | Corpus depurado. |
| 3\. Revisión de pertinencia | Lectura de título, resumen y contenido relevante. | Fuentes pertinentes identificadas. |
| 4\. Clasificación temática | Agrupación por modularización, SOA, microservicios, Super Apps/Mini-Apps y composición en cliente. | Líneas de evidencia diferenciadas. |
| 5\. Selección | Priorización de fuentes con mayor aporte al problema y pregunta de investigación. | 16 fuentes principales. |

# 8. Control frente al sesgo de confirmación

La selección no se basó en encontrar únicamente evidencia favorable a la hipótesis. Se incluyeron antecedentes que representan enfoques distintos al modelo propuesto, especialmente arquitecturas basadas en SOA, ESB, integración de aplicaciones, microservicios, Super Apps y microfrontends. Esta comparación permite identificar qué mecanismos ya han sido estudiados, qué componentes son compartidos entre enfoques y qué aspectos presentan cobertura limitada respecto al problema específico de la investigación.

# 9. Resultado de la búsqueda (septiembre de 2026)

Esta sección describe la primera selección. La selección vigente está en la sección 12.

El proceso produjo un corpus superior a 40 documentos/PDF. Después de la depuración y análisis temático, se seleccionaron 16 fuentes principales para el estado del arte. El conjunto final combina antecedentes seminales y literatura reciente.

Fuentes representativas incluidas en el conjunto final:

- Parnas (1972), sobre criterios de descomposición de sistemas en módulos.

- Kiy et al. (2015), sobre un marco híbrido y modular para aplicaciones móviles de campus.

- Yilmazel y Ekin (2015), sobre aplicaciones móviles en una universidad de gran escala.

- Hao et al. (2018), sobre el desarrollo de WeChat Mini Program.

- Dragoni et al. (2017), sobre microservicios.

- Yang et al. (2020), sobre arquitectura de integración de aplicaciones para el sector educativo.

- Zhang et al. (2021), sobre medición de WeChat Mini-Apps.

- Trinidad Malpartida (2023), sobre transformación digital y arquitectura empresarial en universidad pública peruana.

- Nikulina y Khatsko (2023), sobre transformación de arquitectura frontend monolítica a microfrontends.

- Schreieck et al. (2023), sobre ecosistemas de Mini-Apps.

- Wang et al. (2023), sobre APIs y arquitectura de Super Apps.

- Yang et al. (2023), sobre mecanismos de seguridad y características de Super Apps.

- Zein (2024), sobre SOA en aplicaciones móviles.

- Cheripurathu y Kulkarni (2024), sobre integración de microservicios y microfrontends.

- Davis (2025), sobre microfrontends y Module Federation.

- Ndahindurwa et al. (2025), sobre arquitectura de aplicaciones móviles y servicios.

# 10. Limitaciones del registro

La bitácora reconstruida permite documentar la estrategia, las bases consideradas, los conceptos, las cadenas representativas, los criterios y el resultado consolidado. Sin embargo, el registro previo no conservó los números brutos de resultados devueltos por cada plataforma ni una captura de cada consulta ejecutada. En consecuencia, esos valores se mantienen como “No conservado” y no se sustituyen por estimaciones. Para una auditoría que exija reproducir exactamente el número de resultados por base, debe realizarse una nueva ejecución de las cadenas y registrar el contador mostrado por cada plataforma.

# 11. Indicadores de cumplimiento de la bitácora

| Criterio de evaluación | Evidencia documentada | Situación |
|----|----|----|
| Cobertura de bases (≥3, con una regional) | IEEE Xplore, ACM DL, SpringerLink, ScienceDirect, MDPI, Google Scholar y ALICIA/CONCYTEC. | Cumple |
| Reproducibilidad de la búsqueda | Conceptos, términos, cadenas Q1–Q7, filtros, fecha, criterios de inclusión/exclusión y proceso de depuración. | Documentada; conteos brutos no conservados |
| N.º y actualidad de fuentes | Corpus \>40 documentos/PDF; 16 fuentes principales en septiembre y 34 en la matriz vigente (sección 12); prioridad a literatura 2021–2026, complementada con trabajos fundamentales. | Cumple en corpus y criterio de actualidad |

# 12. Actualización de la búsqueda (octubre a diciembre de 2026)

Después de la primera selección se hicieron búsquedas complementarias para cubrir vacíos detectados al revisar el borrador de la tesis.

| Fecha | Dónde se buscó | Cadenas o términos | N.º de resultados | Qué se obtuvo |
|----|----|----|----|----|
| 14 de octubre de 2026 | Búsqueda web, orientada a repositorios peruanos | `repositorio.unap.edu.pe tesis aplicación móvil servicios universitarios`; `"Universidad Nacional del Altiplano" tesis aplicativo móvil / microservicios / servicios web`; `tesis Puno OR Juliaca aplicación móvil Android universidad`; `tesis Perú aplicación móvil integración servicios académicos arquitectura de software`; `tesis Perú microfrontends OR "super app" OR "arquitectura modular"`; `tesis Perú "arquitectura orientada a servicios" universidad`; `tesis Perú "arquitectura limpia" OR modularización Android Kotlin` | No conservado | Candidatos nacionales y locales. También se identificaron Capdepon et al. (2024) y M. Zhang et al. (2025), y se localizó la versión abierta de C. Wang et al. (2023) |
| 17 de noviembre de 2026 | ALICIA, con filtro de institución o de años 2021–2026 según la consulta | `"consulta de notas académicas" android`; `aplicación móvil…`; `aplicativo móvil`; `microservicios`; `arquitectura servicios web`; `"micro frontends"`; `microfrontends arquitectura`; `"arquitectura limpia" android aplicación móvil`; `"super app"`; `aplicación móvil universidad información académica estudiantes` | No conservado | Siete PDF descargados y leídos entre todos los repositorios de esta fecha: tres nacionales y cuatro locales |
| 17 de noviembre de 2026 | Repositorios de la UNAP y de la UANCV, Cybertesis y repositorio de la UCSM | En los repositorios de la región: `aplicación móvil`; `aplicativo móvil`; `android`; `flutter`; `información académica`; `notas académicas`; `microservicios`; `arquitectura de software`; `servicios web` | No conservado | Incluido en la fila anterior |
| 17 de noviembre de 2026 | Fuentes internacionales sobre extensión en Android, estándares abiertos e integración de campus | No conservado | No conservado | Capdepon et al. (2023), Mayrhofer et al. (2021), Chin et al. (2011), Dai et al. (2020), Martins et al. (2021), Ruano et al. (2023), Rellermeyer et al. (2007), LTI 1.3 y OSGi Core 8 |

## 12.1 De la primera selección a la matriz vigente

| Paso | Fuentes |
|----|----|
| Lista de la sección 9 | 16 |
| Retirada: Hao et al. (2018), porque no se consiguió el documento | −1 |
| No incluida en la matriz: Ndahindurwa et al. (2025), que la tesis sí cita como antecedente | −1 |
| Agregada: Y. Wang et al. (2023), que ya estaba en la matriz de septiembre pero no en la lista de la sección 9 | +1 |
| Agregadas en noviembre: Capdepon et al. (2023), Capdepon et al. (2024), Mayrhofer et al. (2021), Chin et al. (2011), Dai et al. (2020), M. Zhang et al. (2025), Martins et al. (2021), Ruano et al. (2023), Rellermeyer et al. (2007), LTI 1.3 y OSGi Core 8 | +11 |
| Agregadas de la búsqueda nacional (14 de octubre y 17 de noviembre): De la Cruz et al. (2019), Arias-Orezano et al. (2021), Garcia Chihuanhuaylla (2022) y Herrera Alvarez (2025) | +4 |
| Agregadas de la búsqueda local, región Puno (17 de noviembre): Escalante Maron (2024), Cosme Escalera y Quispe Cansaya (2024), Acero Estaña (2025) y Chambilla Vilca (2025) | +4 |
| **Matriz vigente** | **34** |

La tesis citaba estos ocho antecedentes desde noviembre; se incorporaron a la matriz el 28 de diciembre de 2026, después de comprobar sus datos en los documentos. Seis son tesis o trabajos de suficiencia profesional: los evaluó un jurado, pero no pasaron por revisión por pares. La matriz lo indica en cada fila y no dependen de ellos las ocho fuentes mínimas exigidas.

Criterio adicional: una fuente entra en la matriz solo si se dispone de su documento y los datos se comprobaron en él.

## 12.2 Verificación en vivo

El 28 de diciembre de 2026 se abrieron las páginas oficiales de A10 y A09 (arXiv) y el índice del volumen de A02 (CEUR-WS); el 30 de diciembre, el PDF oficial de A02. Las tres resuelven y respaldan lo citado. La fecha y el detalle están en la matriz; las capturas, en `B1_verificacion.png`. Las otras 31 fuentes se contrastaron con su documento, pero sus enlaces no se abrieron en esta verificación.

## 12.3 Limitaciones de la actualización

- No se conservó el número de resultados de cada consulta.
- No se conservaron las cadenas usadas para las fuentes internacionales agregadas el 17 de noviembre.

## 12.4 Herramientas

En la búsqueda y la organización de la bibliografía se usó un asistente de inteligencia artificial generativa (Claude, de Anthropic).
