# Contrato común · versión 0.2 (para el prototipo)

Esta carpeta es **lo único compartido** entre el núcleo y los servicios: documentos y esquemas, **no código**.
La especificación conceptual (v0.1) está en `04_arquitectura/contrato/K1_especificacion_contrato_v0.1.md` y en el Anexo C del borrador.
La versión 0.2 **solo agrega precisión** para poder programar; los cambios respecto de 0.1 están en `CAMBIOS_v0.2.md` y se proponen en la ADR-007.

| Archivo | Contenido |
|---|---|
| `PROTOCOLO.md` | Acciones, claves del `Bundle`, operaciones, errores, consentimiento y eventos (lo que hay que programar) |
| `manifiesto.schema.json` | Esquema del manifiesto del servicio (igual que K2) |
| `catalogo.schema.json` | Esquema del catálogo de servicios aprobados |
| `ambitos/*.schema.json` | Formato de los datos de cada ámbito |
| `eventos/*.schema.json` | Formato de los datos de cada evento |
| `ejemplos/` | Manifiestos de los tres servicios y un catálogo de ejemplo |
