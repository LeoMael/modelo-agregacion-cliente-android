# B9 · Esquema de sustentación (5 minutos)

| Tiempo | Parte | Qué digo | Apoyo |
|---|---|---|---|
| 0:00 – 0:40 | **Problema** | Un estudiante usa varios sistemas separados. De 52 universidades públicas licenciadas, 41 no tienen una aplicación institucional y ninguna integra servicios de terceros. Agregar un servicio a una aplicación común exige recompilarla y publicarla de nuevo | Dato del censo |
| 0:40 – 1:20 | **Vacío y objetivo** | Las soluciones integran en el servidor o en plataformas cerradas. Diseñé un modelo abierto que agrega los servicios en el propio teléfono | `B1_estado_del_arte.md` |
| 1:20 – 2:10 | **Modelo** | Un núcleo mínimo descubre servicios que son aplicaciones independientes. Un contrato común regula cómo se declaran, qué datos piden y cómo se comunican. El sistema operativo los aísla | Esquema del modelo (tesis v7, cap. IV) |
| 2:10 – 2:50 | **Método** | Los mismos tres servicios, integrados de dos formas: como módulos (O₁) y con el modelo (O₂). 30 repeticiones por serie y 1 140 ejecuciones válidas. Un solo caso en contra rechazaba la hipótesis | `B4_diseno_experimental.md` |
| 2:50 – 4:00 | **Resultados** | 0 líneas modificadas, frente a entre 10 y 41. 30 de 30 eventos por el contrato. 0 de 330 fallos propagados; en la línea base, una excepción detuvo la aplicación 90 de 90 veces. **Con su incertidumbre:** 0 de 330 significa, al 95 %, menos de 0,9 % de fallos propagados; si cada serie cuenta como un solo ensayo, menos de 23,8 %. El costo: 1,90 ms más por evento (IC 95 %: 1,67 a 2,12) y 196 MB frente a 68 MB | `B6_fig1.png` y `B6_fig2.png` |
| 4:00 – 4:25 | **Limitación principal** | Los tres servicios los hice yo y se midieron en un emulador: aún no sé cuánto le costaría a otro desarrollador cumplir el contrato | `B7_discusion_conclusiones.md` |
| 4:25 – 5:00 | **Siguiente paso y cierre** | Lo siguiente es que otros desarrolladores construyan un servicio solo con la especificación, y repetir la medición en teléfonos. El modelo permite integrar servicios sin tocar el núcleo, a cambio de más memoria y de milisegundos de comunicación. Los datos y los programas permiten regenerar cada cifra | `README.md` |

## Tres preguntas probables

**1. ¿La línea base no está hecha para perder?**

No. Tiene la misma funcionalidad, escrita en una especificación común antes de programar, y sigue la guía oficial de modularización de Android. Parte de las líneas depende de cómo la organicé, pero dos líneas por servicio y la recompilación son inevitables en toda integración al compilar. Además, en dos de los cuatro tipos de fallo se comportó igual que el modelo, y así lo informo.

**2. ¿Por qué no hay pruebas de significancia para las hipótesis?**

Porque no estimo un parámetro de una población con una muestra aleatoria. Las hipótesis dicen que algo no ocurre, y un solo caso en contra las rechaza. Lo que sí informo es la incertidumbre: con 0 fallos en 330 ejecuciones, la cota superior al 95 % es de 0,9 %. Si cuento cada serie como un solo ensayo, sube a 23,8 %. En los tiempos y la memoria doy el intervalo de confianza y el tamaño del efecto.

**3. ¿El estudiante tendría que instalar una aplicación por servicio?**

Sí, y es el principal costo de uso frente a una *super app*. A cambio, cada servicio queda aislado, lo publica su propio dueño y se incorpora o se retira sin tocar la aplicación base. Además, cada servicio activo suma unos 42 MB de memoria.
