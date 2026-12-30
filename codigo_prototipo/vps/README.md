# Servidor simulado (VPS)

Un solo servidor Kotlin/Ktor con **datos ficticios** que simula, en rutas separadas:

- los sistemas de la institución: inicio de sesión, aula virtual, servidor de autorización
  (JWT RS256 + JWKS) y catálogo de servicios aprobados;
- el servidor propio de **Biblioteca** (`/biblioteca`) y el de **AlquilaYa** (`/alquilaya`).

Ninguna ruta reúne ni transforma respuestas de varios servicios (RA4). Las rutas y su autenticación
están en `../docs/COMUNICACION.md` §2; las amenazas y mitigaciones, en `../docs/SEGURIDAD.md`.

```
vps/
├── servidor/            código (Ktor + Nimbus JOSE), pruebas y Dockerfile
├── config/catalogo.json catálogo que se publica (se monta en el contenedor)
├── docker-compose.yml   servidor (red interna) + Caddy (TLS de Let's Encrypt)
├── Caddyfile
└── .env.ejemplo         copiar a .env (no se sube al repositorio)
```

## Desarrollo local

```bash
cd vps/servidor
./gradlew test        # 9 pruebas: login, aula, tokens, JWKS, seudónimos, AlquilaYa
./gradlew run         # http://localhost:8080/salud
```

Usuarios ficticios: `ana` / `ana1234` y `luis` / `luis1234` (`src/main/resources/datos.json`).

## Despliegue en el VPS

Requisitos: un VPS Linux con Docker y Docker Compose, y un **dominio o subdominio** con un registro
DNS tipo A que apunte a la IP del VPS (Let's Encrypt no emite certificados para una IP).

```bash
# 1. Cortafuegos: solo SSH, HTTP (para el desafío de Let's Encrypt y la redirección) y HTTPS
sudo ufw allow 22/tcp && sudo ufw allow 80/tcp && sudo ufw allow 443/tcp && sudo ufw enable

# 2. Configuración
cd 06_prototipo/vps
cp .env.ejemplo .env
#   DOMINIO=<tu dominio>
#   CLAVE_SEUDONIMOS_B64=$(openssl rand -base64 32)
#   Completar config/catalogo.json con las huellas reales (docs/SEGURIDAD.md §4)

# 3. Levantar
docker compose up -d --build
docker compose logs -f proxy      # esperar "certificate obtained successfully"

# 4. Comprobar
curl https://<tu dominio>/salud                    # ok
curl https://<tu dominio>/.well-known/jwks.json    # solo clave pública (sin "d")
```

### Variante usada en la tesis: Podman detrás de un Caddy ya existente (2026-11-13)

El VPS de las mediciones (Rocky Linux 10, 1 vCPU, 3,6 GB) ya tenía un Caddy en los puertos 80/443 y
Podman en lugar de Docker. Por eso no se levantó el Compose: la imagen se construyó fuera del VPS y se
ejecutó como servicio de un usuario sin privilegios, con un *proxy* inverso en ese Caddy. Los detalles de
administración del servidor se omiten en esta copia pública.

Luego, en las apps, reemplazar `https://vps.ejemplo.org/` por el dominio real: `URL_VPS` en
`nucleo-host/app/build.gradle.kts` y `linea-base/app/build.gradle.kts`, y `URL_SERVIDOR` en
`servicios/biblioteca` y `servicios/alquilaya`.

**Cambiar el catálogo** (aprobar, suspender o registrar una huella): editar `config/catalogo.json` y
`docker compose restart servidor`. No hace falta recompilar ninguna app: el núcleo lo descarga al
descubrir servicios.

## Variables de entorno del servidor

| Variable | Uso | Por defecto |
|---|---|---|
| `URL_PUBLICA` | emisor (`iss`) de los JWT | `https://vps.ejemplo.org/` (en Compose: `https://$DOMINIO/`) |
| `CLAVE_SEUDONIMOS_B64` | clave maestra de seudónimos (32 bytes en Base64) | una fija **solo para desarrollo** |
| `RUTA_CLAVE_JWK` | archivo de la clave de firma (se crea si no existe, permisos 600) | `/secretos/clave-firma.jwk` en el contenedor |
| `RUTA_CATALOGO` | catálogo a publicar | el de `src/main/resources` |
| `PUERTO` | puerto HTTP interno | 8080 |

## Lo verificado en el entorno de desarrollo

- `./gradlew test`: 9 pruebas pasan.
- Imagen construida y ejecutada: el proceso corre como usuario sin privilegios (UID 10001) y la clave
  privada queda con permisos 600.
- Composición completa con Caddy usando `DOMINIO=localhost` (certificado interno de Caddy): `/salud`
  responde por HTTPS con `Strict-Transport-Security` y sin cabecera `Server`. La emisión real de
  Let's Encrypt solo puede comprobarse en el VPS con el dominio.
