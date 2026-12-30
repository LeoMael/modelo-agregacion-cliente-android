# B7 · Discusión, conclusiones y trabajo futuro

## Discusión

En el prototipo y en los escenarios evaluados, los servicios se incorporaron y se retiraron sin modificar el núcleo: 0 líneas en 180 ejecuciones, frente a entre 10 y 41 en la línea base. Capdepon et al. (2024) concluyen que, en el móvil nativo, los microfrontends solo pueden componerse antes de compilar. La línea base coincide con ellos, porque cada cambio exigió recompilar. El modelo matiza esa conclusión para Android: su unidad de despliegue es una aplicación independiente, no un fragmento de interfaz.

De la Cruz et al. (2019) desacoplan los servicios universitarios en el servidor y mantienen un cliente móvil único. El modelo lleva ese desacoplamiento al cliente: el núcleo no tuvo dependencias hacia los servicios, frente a tres en la línea base, y los 30 eventos pasaron por el contrato. No reemplaza al servidor, del que cada servicio sigue dependiendo.

Arias-Orezano et al. (2021) también miden el código de una aplicación Android frente a una referencia, pero comparan dos aplicaciones distintas. Aquí ambas configuraciones implementan los mismos tres casos, lo que acota mejor la diferencia.

El aislamiento contuvo los 330 fallos provocados. La ventaja se concentra en los que terminan el proceso: una excepción no controlada detuvo la línea base en 90 de 90 ejecuciones y al modelo en ninguna. Ante la falta de respuesta o de red, ambos se comportaron igual. El costo fue mayor memoria (196,4 MB frente a 68,5 MB) y una comunicación 1,90 ms más lenta (IC 95 %: 1,67 a 2,12). El signo de las diferencias se mantuvo en todos los análisis de sensibilidad.

El estudio tiene tres limitaciones. Primera, se midió en un emulador, en una sola computadora y solo en Android, por lo que los tiempos y la memoria pueden diferir en teléfonos. Segunda, los tres servicios son simulados y los construyó el autor: no se probó que otro publicador pueda implementar el contrato. Tercera, el diseño es preexperimental, sin grupo de control, y sus repeticiones no son independientes: 0 fallos en 330 ejecuciones acotan la propagación al 0,9 %, pero la cota sube al 23,8 % si cada una de las 11 series cuenta como un solo ensayo.

## Conclusiones por objetivo

1. **OE1, diseñar.** Se diseñó un modelo de micronúcleo con sus elementos, sus reglas y un contrato abierto. Su aporte es articular, en el cliente móvil, mecanismos que existían por separado, de modo que cualquier publicador pueda integrar un servicio sin depender del código del núcleo.
2. **OE2, implementar.** El modelo es realizable: se construyó un prototipo en el que servicios institucionales y de terceros, simulados y compilados aparte, se integran en la aplicación base y se comunican a través de ella respetando todas las reglas definidas.
3. **OE3, caracterizar.** La mayoría de las universidades públicas licenciadas no ofrece una aplicación institucional y ninguna integra servicios de terceros. Todos los tipos de servicio identificados pueden integrarse mediante el modelo, algunos con condiciones; fuera de los casos probados, esto se sostiene en un análisis y no en una medición.
4. **OE4, evaluar.** En el prototipo y en los escenarios evaluados, el modelo permitió incorporar, retirar y comunicar servicios sin modificar el núcleo, y contuvo los fallos de cada uno. Se aceptan las hipótesis específicas y, con ellas, la general. El costo es un mayor consumo de memoria y una comunicación más lenta.

## Líneas futuras

1. **Probar el contrato con otros desarrolladores.** Medir cuánto les cuesta construir un servicio solo con la especificación. Responde a la segunda limitación.
2. **Repetir la medición en teléfonos físicos de distintas gamas**, con batería incluida, y con el enlace de servicios bajo demanda. Responde a la primera limitación.

## Referencias

Arias-Orezano, J. F., Reyna-Barreto, B. D., & Mamani-Apaza, G. (2021). Repercusión de arquitectura limpia y la norma ISO/IEC 25010 en la mantenibilidad de aplicativos Android. *TecnoLógicas, 24*(52), Artículo e2104. https://doi.org/10.22430/22565337.2104

Capdepon, Q., Hlad, N., Verhaeghe, B., & Seriai, A.-D. (2024). Assessing the feasibility of micro frontend architecture in native mobile app development. En *Proceedings of the 39th IEEE/ACM International Conference on Automated Software Engineering (ASE '24)* (pp. 2309–2313). ACM. https://doi.org/10.1145/3691620.3695313

De la Cruz, P., Espinoza, M., & Cuba, O. (2019). Propuesta de arquitectura de microservicios, metodología Scrum para una aplicación móvil de control académico: Caso Escuela Profesional de Obstetricia de la Universidad Nacional Mayor de San Marcos. *Hamut'ay, 6*(2), 141–158. https://doi.org/10.21503/hamu.v6i2.1781
