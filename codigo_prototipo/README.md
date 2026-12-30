# Prototipo del modelo MAC-µK

Implementación del modelo arquitectónico de agregación en el cliente (Cap. IV) y de su línea base,
para medir los indicadores I1–I9 (Cap. III). Corresponde a los objetivos específicos 3 y 4.

> **Estado (2026-11-16):** código completo y compilado (las cinco apps, con Compose, firmadas con las
> claves reales) y probado en el emulador con pilotos de las dos configuraciones; falta la medición
> definitiva (n = 30, [`../notas/medicion_en_pc.md`](../notas/medicion_en_pc.md)). El contrato v0.2 se
> aceptó con la **ADR-007** (C1–C9); C10–C12 son precisiones posteriores ([`contrato/CAMBIOS_v0.2.md`](contrato/CAMBIOS_v0.2.md)).

## Mapa

| Carpeta | Qué es | Build |
|---|---|---|
| [`contrato/`](contrato/) | Contrato v0.2: protocolo, esquemas JSON, ejemplos (solo documentos) | — |
| [`nucleo-host/`](nucleo-host/) | Aplicación base: `:app` (Android) + `:protocolo`, `:registro` (E3), `:ciclo-vida` (E4), `:broker` (E5), `:eventos` (E6), `:aula`, `:arquitectura-test` | Gradle propio |
| [`servicios/`](servicios/) | Biblioteca y Calendario académico (institucionales), AlquilaYa (terceros) | uno por servicio |
| [`kit/`](kit/) | Plantilla de servicio, anfitrión de pruebas y validador de manifiestos | uno por pieza |
| [`linea-base/`](linea-base/) | O₁: los mismos tres servicios como módulos de un único proyecto | Gradle propio |
| [`vps/`](vps/) | Servidor simulado (Ktor), Docker Compose y Caddy con TLS | Gradle propio |
| [`pruebas/`](pruebas/) | Escenarios con adb, parches de la línea base, métricas y fichas | scripts |
| [`docs/`](docs/) | [Arquitectura](docs/ARQUITECTURA.md) · [Comunicación](docs/COMUNICACION.md) · [Seguridad](docs/SEGURIDAD.md) · [Plan de trabajo](docs/PLAN_DE_TRABAJO.md) | — |

No hay un build en la raíz que los una: así se comprueba que un servicio se construye sin el código del
núcleo (I9) y que el núcleo no depende de ningún servicio (I4).

## Empezar

```bash
# Lógica del núcleo y reglas de arquitectura (sin SDK de Android)
cd nucleo-host && ./gradlew test -PsoloJvm=true

# Servidor simulado
cd vps/servidor && ./gradlew test && ./gradlew run

# Validar un manifiesto
python3 kit/validar_manifiesto.py servicios/alquilaya/app/src/main/res/raw/manifiesto_servicio.json

# Apps Android: abrir cada carpeta en Android Studio, o con el SDK instalado
cd servicios/biblioteca && ./gradlew :app:assembleDebug
```

Para poner todo en marcha y medir: [`docs/PLAN_DE_TRABAJO.md`](docs/PLAN_DE_TRABAJO.md).

## Tecnología

Kotlin 2.1.10 · Android Gradle Plugin 8.7.3 · Gradle 8.14.3 (wrapper incluido) · compileSdk/targetSdk 35,
minSdk 30 · Jetpack Compose (BOM 2024.12.01) · kotlinx.serialization 1.8.0 · coroutines 1.10.1 ·
OkHttp 4.12.0 · Ktor 3.0.3 · Nimbus JOSE + JWT 9.47 · JUnit 5 · Konsist 0.17.3 · Docker + Caddy 2.

## Qué está verificado

| Parte | Cómo | Resultado |
|---|---|---|
| Lógica del núcleo + reglas RA1 | `./gradlew test -PsoloJvm=true` | 91 pruebas ✅ (2026-11-16), con la validación de eventos contra sus esquemas y la política de reenlace |
| Servidor simulado | `./gradlew test`; imagen Docker; Compose con Caddy en local | 9 pruebas ✅; contenedor sin privilegios; HTTPS + HSTS ✅ |
| Código Android sin interfaz (52 archivos) | compilado contra la API 35 real (`android-all`) | ✅ sin errores ni advertencias |
| XML de Android | análisis de los 27 archivos | ✅ |
| Analizador de métricas / scripts | 20 pruebas (analizar + estaticas); ensayo con `adb` simulado | ✅ |
| Pantallas Compose y compilación con AGP | `pruebas/entorno_windows/preparar.sh` (Gradle + AGP 8.7.3) | ✅ las cinco apps debug, firmadas con las claves reales; huellas = catálogo y `HUELLA_NUCLEO` |
| Ejecución en dispositivo | Emulador API 35 (WHPX), pilotos de O₁ y O₂ (`pruebas/piloto/`) | ✅ 0 ejecuciones inválidas; medición definitiva pendiente |
