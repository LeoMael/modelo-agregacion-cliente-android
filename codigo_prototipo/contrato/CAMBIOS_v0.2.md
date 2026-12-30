# Cambios de la versión 0.2 respecto de la 0.1

Todos son precisiones necesarias para programar; ninguno cambia los elementos (E1–E6) ni las reglas (RA1–RA6). C1–C9 se aceptaron con la **ADR-007**; C10–C12 son precisiones posteriores que la ADR todavía no enumera.

| # | Cambio | Motivo |
|---|---|---|
| C1 | Se fijan las claves del `Bundle` (`op`, `id_pedido`, `estado`, `codigo`, `reintentable`, `datos`, …) | Sin nombres exactos, núcleo y servicios no se entienden |
| C2 | **Consentimiento iniciado por el servicio**: `SIN_CONSENTIMIENTO` con `pedir_consentimiento = true`, y el servicio abre la actividad `edu.ejemplo.nucleo.CONSENTIMIENTO` | Android restringe que una app en segundo plano abra actividades; el que está en primer plano es el servicio |
| C3 | La entrega de eventos usa las suscripciones **declaradas en el manifiesto**; `SUSCRIBIR` solo confirma | Un servicio suscrito puede no estar en ejecución cuando ocurre el evento |
| C4 | Nuevo código `EVENTO_NO_DECLARADO` | Publicar o suscribir un evento no declarado debe rechazarse (RA3, RA5) |
| C5 | Formato del catálogo (`catalogo.schema.json`): paquete, huellas, estado y nivel de identidad | El catálogo es la base de la aprobación |
| C6 | Formatos de los datos de cada ámbito y de cada evento | Validación automática (T5 de ADR-006) |
| C7 | Clave de seudónimos entregada por el servidor de autorización al iniciar sesión | El seudónimo debe ser estable entre dispositivos |
| C8 | El servicio verifica al núcleo por su paquete y huella publicados | Evita que otra app se haga pasar por el núcleo |
| C9 | Versión del contrato 0.2 | Regla de versionado: un cambio menor solo agrega |
| C10 | Sin huella del núcleo configurada, solo la variante *debug* del servicio acepta mensajes del paquete del núcleo | Que una app que use ese paquete no pueda hacerse pasar por el núcleo ante un servicio publicado |
| C11 | Nuevo código `DATOS_INVALIDOS` (no reintentable): `PUBLICAR_EVENTO` con datos que no cumplen `eventos/<evento>.schema.json` | La validación de C6 necesita un error propio: `ERROR_INTERNO` indicaría una falla del núcleo, no del pedido. Solo agrega un código; los servicios tratan los códigos como texto |
| C12 | Se precisa qué se reintenta: el núcleo vuelve a **enlazarse** en segundo plano (1 s, 2 s, 4 s; máximo 3) tras perder el enlace con un servicio; **no** repite pedidos (`PROTOCOLO.md` §5) | La política de E4 no decía si aplicaba a enlaces o a pedidos; repetir pedidos podría duplicar eventos entregados |
