# Kit de integración (contrato v0.2)

Lo necesario para que un publicador (estudiante, unidad de la universidad o empresa) construya un
servicio **sin código del núcleo** (ADR-003, indicador I9). Corresponde al Anexo I de la tesis.

| Pieza | Qué es |
|---|---|
| `../contrato/` | Especificación (`PROTOCOLO.md`) y esquemas JSON (manifiesto, catálogo, ámbitos, eventos). |
| `plantilla-servicio/` | Proyecto Android mínimo que ya cumple el contrato: copiar y adaptar. |
| `host-pruebas/` | Aplicación que simula el lado del núcleo con datos ficticios y marca las violaciones del contrato. |
| `validar_manifiesto.py` | Validador del manifiesto contra el esquema y los ámbitos/eventos definidos. |

## Pasos

1. **Copiar la plantilla** a una carpeta propia y cambiar el paquete en `settings.gradle.kts`,
   `app/build.gradle.kts` (`namespace`, `applicationId`) y las carpetas de `app/src/*/kotlin/`.
2. **Escribir el manifiesto** en `app/src/main/res/raw/manifiesto_servicio.json` (`"id"` = paquete)
   y validarlo:

   ```bash
   pip install jsonschema
   python3 kit/validar_manifiesto.py ruta/al/manifiesto_servicio.json --paquete mi.paquete
   ```
3. **Implementar** en `contrato/ContratoService.kt` las operaciones que el núcleo puede pedir:
   `ESTADO` siempre; `OBTENER_TARJETA` si declara una tarjeta (responder en < 3 s, sin red);
   `EVENTO` si declara `eventos.suscribe`.
4. **Pedir datos del estudiante** solo por ámbitos declarados, con `ClienteNucleo` y
   `pedirConConsentimiento` (ya incluidos), y tratar `SIN_CONSENTIMIENTO`, `SIN_CONEXION` y
   `TIEMPO_AGOTADO` con un mensaje comprensible (`mensajeDeError`).
5. **Probar con el anfitrión**: instalar `host-pruebas` en un emulador **sin** la aplicación base
   (usa el mismo paquete `edu.ejemplo.nucleo`), instalar el servicio en variante debug y usar los
   botones *ESTADO*, *Tarjeta* y *Abrir*. Toda línea `✗ CONTRATO` es un error que corregir.
6. **Firmar** con la clave propia del publicador (`firma.properties`, ver `../docs/SEGURIDAD.md`) y
   entregar al aprobador el **paquete** y la **huella SHA-256** del certificado:

   ```bash
   keytool -list -v -keystore mi-clave.jks -alias mi-alias | grep SHA256
   ```
7. **Configurar la huella del núcleo** en `HUELLA_NUCLEO` (`app/build.gradle.kts`). Sin ella, la
   variante release rechaza todos los mensajes (solo la variante debug acepta a quien tenga el
   paquete del núcleo, para desarrollo).

## Reglas que el anfitrión comprueba

- Respuestas con el mismo `id_pedido`, `estado` = `OK` o `ERROR` y códigos definidos en el contrato.
- `ESTADO` informa `contract_version`; ninguna operación del núcleo tarda más de 3 s.
- Solo se piden ámbitos declarados; la pantalla de consentimiento se abre esperando resultado.
- Solo se publican o suscriben eventos declarados en el manifiesto.

## Construcción

No hay SDK ni biblioteca del núcleo: cada proyecto se abre en Android Studio (o
`./gradlew assembleDebug` con el SDK de Android instalado). Las versiones están en
`gradle/libs.versions.toml` de cada proyecto.
