# API Reference

Base URL: `http://localhost:3000/api`

> The native CLI (`cli/`, `native-cli-installer` 2026-07-25) is a pure REST
> client of this API — it owns the lifecycle of the backend and the frontend
> `npm run preview` process but adds no new endpoints. `cli/core/rest.py` is
> the single source of truth for which endpoints it calls (status, scrape,
> `ml/entrenar`, `sitios` CRUD, y el stream `events` para `watch`); `tests/cli/test_rest.py` asserts no other
> endpoint is ever invoked. Supersedes the retired `menu.ps1`/`menu.sh`
> (`interactive-cli-launcher`, PR #108), which carried the same contract.

## El contrato mecánico vive en `docs/openapi.yaml`

Desde `openapi-swagger-docs`, path, método, nivel de acceso (`x-access`) y
código de status de cada endpoint están en
[`docs/openapi.yaml`](./openapi.yaml). **Ese archivo se escribe a mano** — no
hay comando que lo regenere — y lo sostiene `OpenApiRouteCoverageTest`, que lo
contrasta contra los `@*Mapping` reales en las dos direcciones
(documentado-pero-denegado, y vivo-pero-no-documentado). **Ese guard prueba
únicamente path + método + nivel de acceso — nunca la forma de la respuesta.**
Ningún test confirma que una respuesta documentada coincide con lo que el
handler realmente emite; eso se revisa a ojo. Lo que queda en este
archivo es el "por qué" que ningún contrato generado puede cargar: semántica
de auth, decisiones de diseño, y los casos borde que un test de forma no
puede expresar.

## Envelope de respuestas

Toda respuesta JSON usa el mismo envelope (`ar.scraper.api`; el mapeo de errores vive en `ar.scraper.web.api`):

```json
{ "data": { } }
{ "data": [ ], "page": { "number": 0, "size": 24, "total": 130, "totalPages": 6 } }
{ "error": { "code": "no_encontrado", "message": "El producto no existe.", "details": { } } }
```

- Éxito: `data` lleva el payload; las listas paginadas agregan `page`.
  `page.number` es **base 0** y el query param `page` también: `?page=0` es la
  primera página (`/data`, `/recomendados`, `/grupos`). Un `page` negativo se
  trata como `0`.
- Error: `error.code` es estable y es lo que el cliente ramifica; `message` es
  para mostrar; `details` es opcional (`conflicto_stale` trae `{ actual }`).
  Vale para los controllers, el 401/403 de Spring Security, los 400/404/405/413
  del framework y `/error`.
- Un catálogo vacío responde **200** con items vacíos y `page.total = 0`
  (`/data`, `/facets`, `/recomendados`), no `204`. Los demás `204` sin cuerpo
  (`/historial`, `/tendencias`, builders sin snapshot, `/pcs/preferencia`) no
  cambian.
- No van envueltos: `GET /csv` (`text/csv`) y `GET /openapi.yaml`.
- Los `Set-Cookie`, `Retry-After` y demás headers no cambian.

## Postura de seguridad, en general

**El dashboard React (`frontend/`) autentica.** `frontend/src/lib/authSession.js`
es el único módulo que sostiene el access token, el nonce CSRF y la identidad,
y `authedFetch` es el único punto por el que pasan **todas** las llamadas de
`api.js`. La sesión se recupera sola al recargar la página (bootstrap sin
nonce, ver [`FRONTEND_AUTH_CONTRACT.md`](./FRONTEND_AUTH_CONTRACT.md)), y la
UI es role-aware contra la misma tabla de política — un VIEWER nunca ve un
affordance ADMIN en el DOM (hidden, no disabled).

**Los datos personales están scopeados por dueño.** `favoritos`,
`saved_outfits`, `outfit_feedback_item` y `categoria_dismiss` se leen y
escriben con `usuario_id` como **primer parámetro obligatorio**, y **no existe
ninguna variante sin scope** — un método que no existe no se puede llamar por
error, y eso lo verifica el compilador y no un reviewer. Un ADMIN corre el
MISMO SQL que un VIEWER con otro parámetro: el rol manda sobre el sistema, no
sobre los datos personales ajenos. La única excepción deliberada es
`DELETE /api/db/productos`'s favourites guard, ver más abajo.

Una fila con `usuario_id IS NULL` queda **invisible para todos** (`NULL` no
matchea con nadie), no visible para todos. `UnownedRowsWarner` avisa al
arranque con los conteos por tabla y el SQL para adoptarlas.

## CORS e integración externa

Desde `decouple-services-postgres`, el backend es **API-only** (no sirve la SPA).
El frontend es un servicio propio que le habla por **CORS**:

- El backend acepta orígenes de la env var **`APP_CORS_ALLOWED_ORIGINS`**
  (allow-list separada por comas, sin default en el profile por defecto).
- El frontend usa **`VITE_API_BASE_URL`** como base de sus fetches (build-time).
- En Docker, el compose cablea las dos (ver `docs/DOCKER` / `docker.env.example`).
  Cualquier integración externa debe agregar su origen a `APP_CORS_ALLOWED_ORIGINS`.

## Formato de timestamps

**Desde `V8` (`normalize-db-schema-fks-1nf`, slice A.4) todos los campos de
fecha/hora que salen de la base viajan en ISO-8601 UTC al segundo:
`2026-08-11T20:15:00Z`.** Antes salían como `2026-08-11 17:15:00` — hora local,
separada por espacio, sin offset — porque las columnas eran `TEXT` y la API
devolvía el string tal cual estaba guardado.

Campos afectados:

| Endpoint | Campos |
|----------|--------|
| `GET /favoritos` | `addedAt` · `lastCheckedAt` |
| `GET /outfits/saved` | `createdAt` |
| `GET /cron` · `GET /cron/{id}` | `createdAt` · `updatedAt` · `lastRunAt` · `nextRunAt` |
| `GET /cron/{id}/executions` | `startedAt` · `finishedAt` |

Un campo nulo sigue siendo `null` (un `lastRunAt` de un job que nunca corrió, un
`finishedAt` de una ejecución en curso), nunca un string vacío ni un `—`.

**Qué NO cambió**: `training.startedAt` de `GET /ml/estado` no sale de la base
—vive en memoria en `PythonRunner`— y ya emitía este mismo formato. El cambio
alinea el resto de la API con lo que ese campo hacía desde siempre.

`POST /cron` y `PUT /cron/{id}` siguen aceptando lo de antes: el `nextRunAt` lo
calcula el backend, no lo manda el cliente.

---

## POST /auth/login

Autentica por **`username`** y devuelve un access token JWT de 15 minutos.

> 🔒 **El token que emite acá sí se exige en todos lados.** Esta advertencia
> decía lo contrario —"este endpoint no protege nada, no existe ningún
> `SecurityFilterChain`"— y era cierta cuando se escribió, dos slices antes de
> que existiera el gate. `SecurityConfig` + `JwtAuthFilter` filtran hoy toda ruta
> `/api/*` contra `ApiRoutePolicy.TABLE`, que termina en `denyAll()`: una ruta
> sin fila se rechaza, no se permite.

`email` **nunca** es identificador de login: es opcional, y ni la cuenta
bootstrap ni la de servicio del CLI tienen uno.

El token lleva `sub`, `iat`, `exp` y `jti`, y **nada más** — en particular, sin
claim de rol. Un rol dentro de un token firmado no se puede revocar antes de que
venza, así que el rol se relee de la base en cada request (fase 2).

**401** — mismo status y mismo body para credencial equivocada, usuario
inexistente, cuenta con `activo=FALSE` y body malformado:

```json
{ "error": { "code": "credenciales_invalidas", "message": "Usuario o contraseña incorrectos" } }
```

Distinguirlos convertiría al endpoint en un oráculo de qué usuarios existen. Por
la misma razón el tiempo de respuesta tampoco los distingue: cuando el usuario no
existe se verifica igual contra un hash señuelo, así que las dos ramas cuestan el
mismo Argon2id (~22 ms, re-medido 2026-09-22) en vez de diferir en algo
perfectamente medible por red.

**429** — cinco fallos sobre la misma cuenta en 15 minutos, o cien en total, con
`Retry-After` en segundos. Se cuentan **fallos, no intentos**: un login
exitoso limpia el contador de esa cuenta, así que abrir cinco pestañas no te
echa. El techo global, en cambio, no lo limpia nadie — si lo hiciera, alguien
con una credencial válida resetearía el presupuesto de todos entre tanda y tanda
de adivinanzas.

El username se cuenta **exista o no la cuenta**: si sólo se contaran las reales,
el 429 sería el oráculo de existencia que el 401 de arriba se toma tanto trabajo
en no ser.

No hay límite por IP a propósito. `getRemoteAddr()` devuelve la IP del proxy en
cuanto haya uno adelante, y ahí todos los clientes caen en el mismo balde sin que
nada falle — la clave por IP se agrega junto con la allowlist de proxies de
confianza, no antes. Los dos techos y la ventana son **propuestas, no
mediciones**.

**Cuentas iniciales.** Se siembran al arrancar desde el entorno
(`ADMIN_BOOTSTRAP_*`, `CLI_SERVICE_ACCOUNT_*`), de forma idempotente. El seeder
**nunca pisa un hash existente**: cambiar la variable y reiniciar *no* cambia la
password de una cuenta ya creada. Recuperarla es SQL directo.

### Exponerlo fuera de localhost exige TLS

El access token viaja como `Authorization: Bearer` en texto plano. Sobre HTTP sin
cifrar es legible en tránsito por cualquiera en el camino, y con él se puede
actuar como el usuario hasta que venza. Esta aplicación está pensada para correr
en `localhost`; publicarla más allá **requiere TLS por delante**, no es una
recomendación.


## POST /auth/refresh · DELETE /auth/refresh

Rotación de sesión y logout. El CLI se reautentica con sus credenciales del
`.env` y nunca sostiene un refresh token — esta superficie es exclusivamente
para un cliente de browser, y el dashboard React (`frontend/src/lib/authSession.js`)
es ese consumidor: es el único módulo del frontend donde aparece
`credentials: 'include'`.

**Cómo viaja cada cosa, y por qué**

| | Dónde viaja | Por qué |
|---|---|---|
| Access token | header `Authorization: Bearer`, en memoria | un header no se adjunta solo, así que ninguna página ajena puede hacer que el browser lo mande |
| Refresh token | cookie `refresh`, `HttpOnly; Secure; SameSite=Strict; Path=/api/auth/refresh` | es lo único que tiene que sobrevivir a un F5. En memoria muere con el reload; en `localStorage` sobrevive pero lo lee cualquier script inyectado. `HttpOnly` hace las dos |
| Nonce CSRF | body JSON al recibirlo, header `X-Refresh-CSRF` al mandarlo | el browser no adjunta headers custom por su cuenta — eso es lo que lo hace una prueba de intención |

**Por qué hace falta el nonce si ya está `SameSite=Strict`.** Porque *same-site
ignora el puerto*. Cualquier página servida desde cualquier otro puerto de
`localhost` es same-site con este backend y la cookie se le adjunta igual. En una
app pensada para localhost eso no es un caso de borde, es el escenario normal.

**El orden importa: el nonce se valida ANTES de consumir el token.** Al revés, un
pedido forjado rotaría primero y fallaría el chequeo después — dejando al cliente
real con un token ya gastado, cuyo próximo refresco dispara la detección de reuso
y lo desloguea. Sería convertir un ataque bloqueado en una denegación de servicio
exitosa.

**`POST /auth/refresh`** — cookie + `X-Refresh-CSRF`

- **200**: `{ "data": { "accessToken", "tokenType", "expiresIn", "csrfNonce" } }` + `Set-Cookie` con el token sucesor. El refresh token **nunca** aparece en el body.
- **403** `csrf_invalido`: falta o no coincide el nonce. El token presentado **queda intacto**.
- **401** `refresh_invalido`: desconocido, vencido o revocado. Limpia la cookie.
- **401** `sesion_invalidada`: el token se presentó dos veces pasada la ventana de gracia. **Toda la familia queda revocada** — no se puede saber cuál de los dos presentadores es el ladrón, así que ninguno conserva la sesión.

**Ventana de gracia de 10 s.** Un cliente que dispara varios pedidos en paralelo
recibe varios 401 y puede refrescar más de una vez con el mismo token. Sin la
ventana eso es indistinguible de un robo, y el detector desloguearía al usuario
por ser rápido. Dentro de la ventana se devuelve el mismo par sucesor, sin rotar
de nuevo. **Los 10 s son una propuesta, no una medición** — medirlos requiere un
cliente de browser, que todavía no existe.

**`DELETE /auth/refresh`** (logout) — cookie + `X-Refresh-CSRF`

Revoca la familia entera y limpia la cookie. Es `DELETE` sobre `/auth/refresh` y
no `/auth/logout` por una razón mecánica: el `Path` de la cookie es
`/api/auth/refresh`, así que el browser no la adjuntaría a otra ruta y el
servidor no sabría qué familia revocar. Deslogearse en otro path limpiaría la
copia del browser dejando la sesión viva en el servidor.

La cookie se limpia **siempre**, incluso con un token desconocido: quien la tiene
igual la quiere afuera, y no limpiarla lo deja reenviando algo que ya nunca va a
funcionar.

**Las cuentas de servicio no reciben sesión.** `POST /auth/login` con
`es_servicio = TRUE` devuelve access token y ninguna cookie: el CLI se
reautentica de su `.env`, así que una credencial de catorce días sería una
credencial tirada al pedo.

### Topología: dónde funciona y dónde no

`SameSite` usa el dominio registrable e **ignora el puerto**; el esquema sí cuenta.

| Topología | ¿Anda? |
|---|---|
| `localhost:5173` → `localhost:3000` | **Sí** |
| `app.example.com` → `api.example.com` | **Sí** |
| `app.example.com` → `api.example.net` | **No** — cross-site, se descarta la cookie |
| `http://` front → `https://` back | **No** — cross-scheme |
| Fuera de localhost por HTTP plano | **No** — `Secure` la descarta |

Frontend y backend tienen que compartir dominio registrable (o ser los dos
localhost); fuera de localhost, HTTPS en ambos. Si no, el refresco falla **en
silencio** y al usuario lo desloguean cada quince minutos sin ningún error a la
vista — parece un bug, no una mala configuración.

**CORS con credenciales está acotado a DOS rutas: `/api/auth/login` y
`/api/auth/refresh`.** Todo el resto sigue en `allowCredentials=false`, y sumar
una tercera es una decisión de seguridad, no una comodidad.

El login está en la lista porque **su respuesta es la que planta la cookie**, y
cross-origin el browser descarta el `Set-Cookie` de una respuesta cuyo pedido no
se hizo en modo credenciales. Sin eso la cookie no se guarda nunca y la sesión no
se puede recuperar al recargar. Esto no se ve bajo `vite dev`, donde el proxy
hace same-origin al login — se ve sólo en las topologías que se instalan de
verdad, y lo encontró la suite de browser (`tests/e2e/run-e2e.sh`), no un test
unitario.

Los dos mapeos se registran **antes** del `/**` porque gana el primero que
matchea; al revés nunca se consultarían y el browser descartaría la cookie. Y `APP_CORS_ALLOWED_ORIGINS=*`
**aborta el arranque** nombrando la variable: el comodín está prohibido bajo CORS
con credenciales, y dejárselo a Spring lo convierte en un 500 al hacer login.

### Admisión de arranque en frío ("bootstrap") sin nonce

Un reload no deja nonce en memoria — el cliente no tiene forma de mandar
`X-Refresh-CSRF` en el primer refresh tras recargar la página. Un `POST
/auth/refresh` que **no lleva ese header en absoluto** (bootstrap, distinto de
llevarlo y que no matchee, que sigue siendo `403` sin excepción) se admite
sólo si **las dos** condiciones valen:

| # | Condición |
|---|---|
| 1 | `Origin` presente y coincide **exactamente** (string completo, con puerto) con una entrada de `APP_CORS_ALLOWED_ORIGINS` |
| 2 | `Sec-Fetch-Site` presente y ∈ {`same-origin`, `same-site`} |

Falta cualquiera de los dos headers, o no matchea el valor → **falla cerrado**,
`403 csrf_invalido`, igual que hoy. El camino de bootstrap no relaja nada más:
token vencido, revocado o reusado se comporta exactamente igual que con nonce.

**`Sec-Fetch-Site: same-origin` solo no alcanza** — es la opción que este
documento recomendaba antes de medir las topologías reales. Ninguna instalación
que se shippea de esta app es same-origin: el SPA vive en `localhost:5173`
(portable/POSIX) o `localhost:8080` (Docker), el backend en `localhost:3000`.
Un refresh legítimo manda `Sec-Fetch-Site: same-site`, nunca `same-origin` —
eso sólo ocurre bajo `vite dev`. Exigir `same-origin` habría rechazado el
arranque en frío en las dos instalaciones que se shippean. Y como `same-site`
es también lo que manda una página servida desde otro puerto de `localhost`
—el atacante que el nonce existe para frenar—, `Sec-Fetch-Site` por sí solo no
discrimina nada acá. `Origin` sí: lleva el puerto, es un forbidden header name
que un script no puede forjar, y el backend ya valida ese allow-list al
arrancar. Por eso `Origin` es el gate primario y `Sec-Fetch-Site` un segundo
gate fail-closed, no la única señal.


## GET /auth/me

Devuelve el sujeto autenticado — `AUTHENTICATED`, no en la lista de rutas
abiertas: contestar "quién sos" a un caller anónimo es un oráculo de qué
usuarios existen, así que exige un access token válido como cualquier otra
ruta cerrada.

`roles` es un **array**, no un string: `usuario_rol` es una tabla de join que
admite más de un rol por cuenta, y la API no colapsa esa cardinalidad. El rol
se lee de la base en cada request — nunca del claim del JWT, que no lo lleva.

**401** — sin access token, o vencido/inválido. Nunca 200 con datos vacíos.

Zero queries nuevas: el filtro de seguridad ya hace la lectura por request que
esto expone (`JwtAuthFilter`), así que el endpoint sólo formatea lo que el
contexto de seguridad ya tiene.

El cliente lo llama después de login, después de recuperar la sesión al
recargar (bootstrap), y después de **cada** refresh exitoso — no sólo el de
arranque — para que un cambio de rol server-side se vea dentro de una vida de
token (15 min) en vez de recién en el próximo login.


## POST /auth/password-reset/request · POST /auth/password-reset/confirm

"Me olvidé la contraseña". Sin autenticación por diseño: quien lo usa es
exactamente quien no puede entrar.

### `/request` — siempre 202, siempre igual, siempre a la misma velocidad

Responde **202** con el mismo body para una dirección real, una inexistente, una
malformada y una de cuenta de servicio.

**La uniformidad no es cortesía.** Un formulario que contesta distinto para una
dirección conocida es la lista de usuarios de este sistema, regalada a cualquiera
con un diccionario.

Y el body igual no alcanza: si la rama de la cuenta existente hiciera una lectura
a la base, un hash y una vuelta a SMTP antes de contestar, **el reloj respondería
lo que el body se niega a decir**. Por eso el hilo del request no hace *nada* que
dependa de la cuenta: normaliza la dirección, la manda a un hilo virtual y
retorna. La búsqueda, el rate-limit y el envío pasan todos después. Efecto lateral
útil: una falla de envío es **estructuralmente incapaz** de llegar al que llamó,
porque para cuando el `send` explota el 202 ya se escribió.

**Las cuentas de servicio quedan afuera por el esquema, no por un `if`.** `V26`
trae `CHECK (NOT es_servicio OR email IS NULL)`: no tienen dirección, y un flujo
que busca *por* dirección no puede encontrarlas.

**Rate-limit silencioso**, tres ventanas de una hora: 3 por dirección, 10 por IP,
100 global. Un pedido limitado **igual devuelve 202** — un 429 sería un oráculo
por cuenta: preguntá dos veces y la segunda respuesta te dice si la dirección
existe. Los tres topes son **propuestas, no mediciones**.

### `/confirm`

- **200**: contraseña cambiada. **Todas** las sesiones del usuario quedan revocadas.
- **400** `reseteo_invalido`: token desconocido, ya usado o vencido, o contraseña de menos de 8 caracteres. No se distinguen.

Corre en **una** transacción: consumir el token, escribir el hash nuevo y
`password_changed_at`, revocar todas las familias de refresh, anular los demás
links pendientes. Que alguna de esas fallara sola dejaría un desastre con buena
cara: un token quemado con la contraseña vieja todavía puesta, o una contraseña
nueva con la sesión del intruso viva.

El consumo es **una sola sentencia** (`UPDATE … WHERE consumed_at IS NULL AND
expires_at > now() RETURNING usuario_id`). Leer-chequear-actualizar pasa todos
los tests secuenciales y falla exactamente cuando llegan dos pedidos juntos, que
es la carrera que un atacante corre y la que causa un doble click.

### El link

`{PASSWORD_RESET_LINK_BASE}/reset-password#token=…` — el token va en el
**fragmento**, no en el query string. Un fragmento nunca llega al servidor, así
que no puede terminar en un access log, y nunca viaja en `Referer`, así que no se
filtra a los recursos de terceros que cargue la página.

### Canales

| | `console` (default) | `smtp` (opt-in) |
|---|---|---|
| Configuración | ninguna | las cinco `SMTP_*`, o el arranque aborta nombrándolas |
| Entrega | escribe el link en `scraper.log` | manda el mail |

El default es `console` a propósito: exigir un servidor de mail para recuperar
una contraseña dejaría la función fuera de alcance para las instalaciones de un
solo usuario que más la necesitan. **Pone un token vivo en el log** — trade-off
real, acotado por el uso único y los 30 minutos, y por que quien lee el log ya
puede leer `.env`.

**Los rebotes son invisibles.** El log de ERROR cubre el rechazo sincrónico
únicamente; un mail aceptado por el relay y rebotado después no deja línea en
ningún lado, porque nada en este diseño recibe correo. Una dirección tipeada mal
devuelve el mismo "fijate tu mail" y después silencio permanente — consecuencia
directa de no ser un oráculo de enumeración. El diagnóstico del operador es
consultar `password_reset_token`.


## GET/PUT /notificaciones/preferencia

El opt-out de los mails de baja de precio (>5% en un favorito). **Cualquier rol**, y siempre
sobre la cuenta del token: no hay id en el request, así que no hay forma de tocar la bandera
de otro.

| | |
|---|---|
| `GET` | `data: { notificarBajasPrecio, tieneEmail }`. `tieneEmail: false` (cuentas de servicio) significa que no hay a quién avisar |
| `PUT` | Body `{ "notificarBajasPrecio": true\|false }`. Responde el estado nuevo, con la misma forma que el `GET` |
| `400 solicitud_invalida` | El campo falta o no es un booleano (`"si"` no vale) |
| `409 sin_email` | La cuenta no tiene email: no hay nada a lo que optar |

La bandera se respeta en dos lugares: `sp_upsert_run` no encola para quien la apagó, y el claim
del relay retira como `FALLIDA` lo que ya estaba encolado.


## POST /notificaciones/correo-prueba

**Sólo ADMIN.** Verifica el SMTP de punta a punta: abre la conexión (para que un fallo nombre su causa) y manda un mail fijo
a `destino` (body opcional `{ "destino": "x@y.z" }`; por defecto el email de quien llama). El botón **Enviar prueba** del panel
**Correo saliente** de `/admin/manage/users` llama a esto.

| | |
|---|---|
| `200` | `data: { ok: true, mensaje }` con la dirección enmascarada (`t**@example.com`) |
| `400 email_invalido` | `destino` no es una dirección simple (misma regla que el email de la cuenta) |
| `409 sin_destino` | Quien llama no tiene email y no mandó `destino` |
| `429 demasiados_envios` | Más de 5 mails de prueba por hora por cuenta (cuenta también los que fallan). Trae `Retry-After: 3600` |
| `409 smtp_no_configurado` | `SMTP_HOST` está vacío: el relay sólo anuncia en el log |
| `502 smtp_fallo` | El mensaje trae el motivo y la pista (contraseña de aplicación, host/puerto/TLS) |

Un ADMIN puede mandar el mail fijo a cualquier dirección; el contenido no es suyo, la ruta es sólo ADMIN, tiene tope de 5 por hora por cuenta y
cada envío deja una línea `[ADMIN]` en el log con quién lo pidió y el destino enmascarado. Al arrancar con
`SMTP_HOST` el backend hace la misma verificación de conexión en un hilo aparte y deja **una** línea `[SMTP]` en el log (OK, o
el motivo y la pista); nunca bloquea ni tumba el arranque. Ninguna línea lleva direcciones completas ni secretos.


## GET /notificaciones/smtp

**Sólo ADMIN.** La configuración del SMTP en sólo lectura, para el panel **Correo saliente** de `/admin/manage/users`.
`data: { configurado, host, puerto, remitente, starttls, usuarioConfigurado, problema }`: `configurado` es que `SMTP_HOST` esté
cargado, `remitente` va enmascarado (`a**@example.com`) y `problema` es lo primero que está mal en una configuración a medias
(o `null`). **Nunca** devuelve la contraseña ni el usuario: `usuarioConfigurado` sólo dice si hay uno. No se edita desde la web;
la configuración vive en el entorno del backend (`SMTP_*`) y en la CLI, «Configurar mail».


## GET/POST /notificaciones/baja/{token}

La baja de un clic (RFC 8058) del mail de baja de precio. **Pública**: quien hace clic no tiene
sesión; la credencial es el token firmado del último segmento (`id.firma`, HMAC-SHA256 con una
clave derivada de `AUTH_JWT_SECRET` bajo una etiqueta propia, comparación en tiempo constante).

| | |
|---|---|
| `POST` | Apaga `notificar_bajas_precio` de la cuenta del token. Idempotente. **Siempre 200 con el mismo cuerpo**, sea un token real, de una cuenta inexistente o de firma ajena: no es un oráculo de cuentas. El cuerpo se ignora (los proveedores mandan `List-Unsubscribe=One-Click`) |
| `GET` | **No cambia nada**: los escáneres de mail y las vistas previas piden todos los links. Sirve una página con un botón que hace el `POST`, igual para un token real o falso |
| `400 token_invalido` | El segmento no tiene la forma de un token que este servidor emite |
| `429 demasiados_pedidos` | Más de 60 pedidos por minuto desde la misma IP |

Cada mail lleva `List-Unsubscribe: <{NOTIFICACIONES_API_BASE_URL}/api/notificaciones/baja/{token}>`,
`List-Unsubscribe-Post: List-Unsubscribe=One-Click` y el mismo enlace en el pie. Sin
`NOTIFICACIONES_API_BASE_URL` http(s) no hay encabezados ni enlace. Tope de **60 pedidos por minuto por IP de
origen** (`GET` y `POST` juntos, contados antes de validar el token): `429 demasiados_pedidos` con `Retry-After: 60`.
El tope es holgado a propósito, porque los `POST` de un proveedor llegan desde pocas IP compartidas; y es por la IP
del socket, así que detrás de un proxy inverso todos los pedidos comparten una. La página HTML del `GET` lleva
`Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; frame-ancestors 'none'`.


## /usuarios — administración de cuentas

**Sólo ADMIN.** La pantalla es `UsuariosAdminPanel` (`/admin/manage/users`); todo también se maneja por `curl`.

`PUT /usuarios/{username}/email` — body `{ "email": "x@y.z" | null }`; `null` la quita. **Es la única
vía para cargar o cambiar un email: no hay autoservicio** (decisión de producto). Se guarda en
minúsculas.

| | |
|---|---|
| `400 faltan_campos` | Falta la clave `email`: omitirla nunca borra |
| `400 email_invalido` | No es **una** dirección simple: sin `<>`, comas, `;`, comillas, espacios ni saltos de línea, sólo ASCII, máx. 254 (parte local 64), dominio con punto. `POST /usuarios` aplica la misma regla |
| `404 no_existe` | No existe la cuenta |
| `409 email_no_disponible` | Otra cuenta ya tiene esa dirección. No dice cuál |
| `409 cuenta_de_servicio` | `chk_usuario_servicio_sin_email`: las cuentas de servicio no tienen email (quitarlo sí se puede) |

Si la dirección cambia de verdad (no si se reenvía la misma) se **anulan los links de reseteo**
emitidos a la anterior y se **revocan los refresh tokens** de la cuenta, igual que `DELETE`: la
dirección es el canal de reseteo, y quien cambia el canal suele estar recuperando una cuenta
comprometida; una sesión capturada antes no debe sobrevivirlo. Cuesta un re-login. Cambiar el rol
no revoca; esto sí porque toca la recuperación de la cuenta.

**Nacieron gateados.** La regla ADMIN para `/api/usuarios/**` estaba en
`ApiRoutePolicy.TABLE` desde el slice de enforcement, **matcheando nada**, un
slice antes de que existieran las rutas. No hubo un instante en que un endpoint
de creación de usuarios existiera sin una regla arriba — y eso importa porque un
`POST /api/usuarios` abierto deja que cualquiera se cree una cuenta ADMIN, que es
estrictamente peor que no tener la función.

**Desactivar no es borrar.** Un DELETE real se llevaría por CASCADE los roles, los
refresh tokens, los tokens de reseteo, el rastro de auditoría de lo que hizo esa
persona, y —como el ownership cascadea— sus datos personales. La desactivación
reusa el mecanismo de revocación que ya existe: el **próximo request** con su token
todavía válido se rechaza, sin reemitir nada y sin mecanismo nuevo.

**El crear es atómico**: cuenta + rol en una transacción. Las dos mitades no sirven
por separado — una cuenta sin rol no autoriza nada (la consulta por request vuelve
vacía y se lee como "desactivada"), así que media creación dejaría una cuenta que
figura en la lista y no puede entrar, sin ninguna pista de por qué.

**Y una cuenta duplicada no pisa la existente**: si el username está tomado
devuelve 409 sin tocar nada. Si no, crear un duplicado sería una forma de
resetearle la contraseña a otro.

### La última cuenta ADMIN no se puede sacar

Esto **no está en el spec** y lo agregué igual: desactivar o degradar al único
ADMIN activo deja una aplicación que nadie puede administrar, y que sólo se
recupera con SQL directo contra la base. Es un estado de un solo click,
silencioso e irrecuperable por la API. Ambas rutas devuelven `409 ultimo_admin`,
y el chequeo cuesta una consulta.


## GET /status

**`run` es aditivo y sólo aparece mientras hay una corrida abierta** (`V29`).
`status` **no** cambió y no va a cambiar: sigue siendo `IDLE | RUNNING | DONE |
ERROR`, y **una corrida cancelada reporta `DONE`**, con el motivo en `mensaje`.
Agregar `CANCELLED` al enum habría cambiado la superficie del contrato del CLI
(`cli/core/rest.py`) sin ganar nada funcional — un cliente que sólo mira
`status` ve una corrida que terminó, que es la verdad. El que quiera el detalle
tiene `run`.

---

## GET /events

Stream de eventos del servidor (`text/event-stream`) que **reemplaza el polling** de
`/status` y `/ml/estado`: la app avisa cuando algo cambia, el cliente no pregunta.
Requiere token (`AUTHENTICATED`). El token viaja en el header `Authorization`, así que
se consume con `fetch` + lector de stream, no con `EventSource` (que no puede mandar headers).

El primer evento es siempre `snapshot`; los siguientes son cambios:

| Evento | `data` | Cuándo |
|---|---|---|
| `snapshot` | `{ status, ml }`: el `data` de `GET /status` y de `GET /ml/estado` | al conectar |
| `scrape.status` | `{ status, mensaje }` | cada cambio de estado o de mensaje de la corrida |
| `scrape.progress` | `{ total, completados, productos, sitios[] }` (mismo `progreso` de `/status`) | avance por sitio; máximo 4 por segundo |
| `scrape.cloudflare` | `{ sitio, estado: "detectada"\|"resuelta"\|"bloqueada", detalle }` | un scrape se topó con un challenge de Cloudflare: se detectó, se resolvió vía FlareSolverr o quedó bloqueado |
| `ml.status` | `{ kind: "training"\|"backfill", running, phase, pct, msg, startedAt }` | entrenamiento o backfill de embeddings |
| `db.changed` | `{ table, op, id?, run?, site?, job?, status }` | la base avisó un cambio de estado en `scrape_run`, `scrape_run_site` o `cron_executions` |
| `resync` | `{}` | se pudieron perder eventos: releer el estado |

- **`resync` es la red de seguridad.** Se emite al reconectarse la app a la base, y cuando
  un cliente lento se atrasa (su cola es de 64; se descartan los más viejos). Ante un
  `resync` el cliente relee `/status`, `/ml/estado` y lo que muestre de cron.
- **`db.changed` de `cron_execution` sólo le llega a un ADMIN**, igual que `/cron`.
- **Latido**: un comentario `: ping` cada 15 s mantiene viva la conexión tras un proxy. El
  header `X-Accel-Buffering: no` evita que nginx la bufferee.
- **Dura 10 minutos** y se cierra, antes de que venza el access token (15 min). El cliente
  reconecta por su fetch autenticado, que renueva el token si hace falta, y recibe otro `snapshot`.
- Un 401 antes de empezar el stream tiene el envelope de siempre (`no_autenticado`).
- **Segundo consumidor: el CLI nativo.** `watch` / `scrape --watch` (`cli/core/sse.py`) lee este
  mismo stream con `urllib` y el Bearer del `RestClient`; ante un `resync` o una reconexión relee
  `/status`. No hay endpoint ni evento propio del CLI.

---

## GET /scrape/interrupted

**ADMIN.** Qué dejó abierto el proceso anterior. **Sólo informa.**

**Detectar no reanuda.** La detección corre en `cargarDesdeBD()`
(`@PostConstruct`) y lo único que hace es levantar esta bandera. Un reinicio que
retomara trabajo por su cuenta sería una falla peor que la caída que está
atendiendo: nadie pidió ese scrape, y el servidor puede haberse reiniciado
justo para dejar de hacerlo.

Cómo se reparten los sitios:

| Grupo | Qué es | Por qué |
|---|---|---|
| `atendidos` | `DONE` o `ERROR` | Ya tuvieron su turno. Un `ERROR` además reintentó tres veces adentro de la corrida, así que ofrecerlo de nuevo es ofrecer repetir un fallo |
| `pendientes` | `PENDING` o `RUNNING` | Nunca arrancaron, o los agarró la caída a mitad — su resultado parcial murió con el proceso, así que se les debe lo mismo |
| `salteados` | `SKIPPED` | Salieron del registro entre la caída y el reinicio. **Se nombran a propósito**: que desaparezcan en silencio de una corrida que los debía es peor que no retomarlos |

`soloFaltaLaPasadaFinal` es el caso que se olvida: todos los sitios terminaron y
la caída pegó durante la pasada de ML/agregación. Ahí re-scrapear es trabajo
puro perdido.

---

## GET /scrape/last-run/failed

**ADMIN.** Devuelve los sitios que terminaron en `ERROR` en la corrida
`COMPLETED` más reciente. Es sólo una lectura: no retoma ni modifica la corrida.

`data: { hayCorrida, uuid?, finishedAt?, fallidos? }`. Si nunca terminó una
corrida, `hayCorrida` es `false`; una corrida limpia devuelve `true` con
`fallidos: []`. Cada fallo es `{ sitio, error, porDeadline }`; los cortes por
deadline global aparecen primero. `sitio` es el nombre del registro de scrape
(`config.properties`), no el de la tabla `sitio`: se puede reenviar sin
transformar como `POST /scrape?sitios=...`. Los dos difieren en algún sitio
(`Under Armour` en la tabla, `Underarmour` en el registro) y la selección
ignora en silencio un nombre que no matchea.

La UI ADMIN usa esa lista para ofrecer **Reintentar N**. No relanza
los sitios que sí terminaron ni cambia los límites de precio configurados.
Un `error` con `HTTP 403` o `HTTP 429` (el backend lo escribe como `bloqueado
por la tienda (HTTP 403)`) es un bloqueo anti-bot: la UI lo lista aparte
(*Bloqueado · En unas horas*) y **no** lo incluye en el
reintento; si todos los fallos son bloqueos no ofrece reintentar. *Ocultar*
recuerda el `uuid` de la corrida en `localStorage`: la oferta vuelve con una
corrida fallida nueva. La alerta `[SALUD]` de un sitio bloqueado dice que fue
bloqueado, no "Probable scraper roto".

---

## POST /scrape/discard

**ADMIN.** Descarta la oferta: cierra como `CANCELLED` toda corrida
`INTERRUPTED` y **no scrapea nada**. Responde `data: { descartadas: N, mensaje }`.

Es la contraparte de `/scrape/resume`, y no existía: la única forma de sacar
una corrida interrumpida del camino era retomarla — correr un scrape que nadie
pidió. `/scrape/cancel` no aplica, porque exige una corrida `RUNNING` y el
proceso de una interrumpida está muerto.

Cierra **todas**, no sólo la ofrecida: `GET /scrape/interrupted` nombra la más
reciente, así que descartar de a una destapa la siguiente en el próximo
arranque.

No toca el catálogo. Una corrida interrumpida ya renunció a su barrido final;
descartarla formaliza esa renuncia, no deshace lo que la corrida escribió.

---

## POST /scrape/resume

**ADMIN.** Retoma la corrida interrumpida. Sólo los sitios que faltan.

**Reusa la fila de corrida original, no abre una nueva**, y eso es lo que
sostiene todo lo demás. `started_at` es a la vez la cota de aislamiento del
lector y el alcance del barrido final. Con una fila nueva las dos nombrarían
**sólo la mitad retomada**, y el barrido leería los productos de la primera
mitad como ausentes y los desactivaría — estrictamente peor que la interrupción
que venía a reparar. Preservarla también evita una columna `resumed_from` que no
haría falta.

Tres caídas, tres comportamientos:

1. **A mitad de un sitio** → ese sitio vuelve a `PENDING` y se re-scrapea.
2. **Después de varios** → sólo los que faltan.
3. **Después de que todos terminaron** → **no se re-scrapea nada**: corre sólo
   el barrido final, con el alcance derivado de `touched_at >= started_at`
   **acotado a los sitios que la corrida tiene enrolados** — la ventana sola
   adopta sitios que otras corridas tocaron entre la caída y la retoma (ver
   [`docs/DATABASE.md`](./DATABASE.md)).

⚠️ El caso 3 **no vuelve a correr el pipeline de ML**. Esa mitad se recupera
sola en la próxima corrida normal. Lo que no se puede postergar es el barrido:
sin él los productos ausentes quedan activos para siempre.

---

## POST /scrape/cancel

**ADMIN.** Pide que la corrida en curso se detenga. Idempotente.

Qué hace, exactamente:

- Deja de esperar sitios dentro de los **~5 s** del pedido. Antes de esto el
  loop se bloqueaba hasta 600 s en un solo `poll`, así que una cancelación
  podía tardar diez minutos en notarse.
- **No corre la agregación**, y eso es el punto. Adentro vive la pasada de
  soft-delete, que da por ausente todo lo que no vino en *esta* tanda de
  resultados — y una corrida cancelada tiene, por definición, sitios que nunca
  llegaron a hablar. Cancelar deja el catálogo **exactamente como estaba**.
- Cierra los browsers que sobrevivieron. Medido contra proceso real: 24
  chromium + 4 node durante una corrida de 4 sitios, **0 a los 10 s** del
  cancel. Sin ese cierre sobreviven al `shutdownNow()` y quedan colgados del
  JVM, que en un server no reinicia nunca.
- Marca la corrida `CANCELLED` en `scrape_run`, con su `finished_at`.

---

## GET /data

`precioOrig` es `number | null` (`close-1nf-and-3nf-foundation`, D1) — antes
era `string`. Un valor no parseable es `null`, nunca un string vacío ni `"0"`.
`marca` es un nombre de tienda **sólo** en una tienda de marca propia
(`sitio.monomarca`, V52): ahí la marca *es* la tienda (`Monkyforce`, `Fuark`…).
En una multimarca nunca (V19, D3): `?marca=<tienda>` devuelve un result set
vacío, sin el viejo fallback marca→sitio. `q` busca en `nombre` **y** en
`marca`.

`categoria` (lista) deja sólo los productos de esas categorías, con match exacto
sin distinguir mayúsculas: cada una trae la cantidad que muestra `/api/facets`.
`Zapatilla` no incluye `Zapatilla urbana` ni `Zapatilla running`; para verlas
juntas se repite el parámetro.

`excluirCategoria` (lista) es el inverso de `categoria`: saca esas categorías
(match exacto, sin distinguir mayúsculas). Las filas **sin** categoría se
quedan: `NULL <> ALL(...)` es `NULL` y descartaría justo a las que no se
pueden clasificar. Ausente o vacío no excluye nada.

`deporte` (un código) deja sólo los productos de ese deporte: `futbol`, `natacion`,
`hockey`, `rugby`, `tenis` (incluye pádel), `basquet`, `voley`, `ciclismo`, `golf`, `combate`, `running`, `handball` o `escalada`
(sin distinguir mayúsculas). Ausente o vacío no filtra; un código desconocido es un
400 `solicitud_invalida`, no el catálogo entero. Cada
fila trae `deporte` (`""` si no tiene): el catálogo lista por defecto las filas con
deporte; sólo los armadores y los feeds (`/mejores`, `/recomendados`, outfits) las
dejan afuera, igual que a las `infantil`. `GET /api/facets` (y `meta.facets` de
`/api/data`) trae `deportes`: `{codigo: conteo}` sobre filas activas, sin las que no
tienen deporte; es lo que alimenta los chips del catálogo.

`segmento` (un slug) deja sólo los productos de ese nodo del árbol de segmentos y de todos sus descendientes
(`almacenamiento` trae todo almacenamiento, `almacenamiento/nvme` los NVMe, `almacenamiento/nvme/1tb` sólo esa hoja).
Los descendientes salen de `segmento.padre_id`; el slug se recorta y no distingue mayúsculas. Ausente o vacío no filtra;
un slug que no es un segmento da una página vacía con `total` 0, no un 400.

**Árbol de segmentos (`GET /api/facets` → `segmentos`).** `[{ slug, etiqueta, padre, n }]`: cada nodo del árbol con al menos un
producto activo en su subárbol, padres antes que hijos y, entre hermanos, el de más productos primero. `padre` es el slug del
padre (`null` en las categorías, que son la raíz) y `n` cuenta los productos activos del nodo **y de todos sus descendientes**, el
mismo conjunto que devuelve `?segmento=<slug>` de `/data` y `/grupos`; así un cliente descubre qué slugs existen y cuántos
resultados da cada uno. Sólo viene en `/api/facets`: el `meta.facets` de `/api/data` no lo trae, para no sumar el árbol entero
a cada página. Sale del mismo barrido de `productos` que el resto de las facetas y se cachea con ellas (misma versión del catálogo).

**Árbol de categorías (`GET /api/facets` → `arbolCategorias`).** `[{ categoria, rubro, n, subs: [{ valor, n }] }]`: una entrada por
par (rubro, categoría) sobre las mismas filas activas que el resto de las facetas, así que una categoría presente en varios
rubros aparece una vez por cada uno. `categoria` viene escrita igual que en `categorias` (sirve como valor del parámetro
`categorias`), `rubro` en minúsculas y sin espacios (`indumentaria` si está vacío). Entradas y `subs` van por `n`
descendente y después por nombre; las categorías y subs vacías no aparecen (el `n` de la categoría sí cuenta sus productos
sin sub).

**Histograma de precios (`GET /api/facets` → `precios`).** `[{ desde, hasta, n }]`: 22 franjas contiguas en escala
logarítmica de 1000 a 5000000 ARS, cada una `[desde, hasta)`, sobre el precio unitario (`precio / cantidadUnidades`, el
mismo que filtran `precioMin`/`precioMax`). Lo que queda fuera del rango cuenta en la primera o la última franja, los
precios 0 o negativos no cuentan, las franjas vacías traen `n` 0 y con el catálogo vacío la lista es `[]`.

`arbolCategorias` y `precios` sólo vienen en `/api/facets`, no en `meta.facets`. `marcas` trae todas las marcas, la de más
productos primero (en los dos endpoints).

**Búsqueda por palabras (`q` de `/api/data` y `/api/grupos`).** `q` son palabras sueltas (hasta 20), en cualquier orden, sin
distinguir mayúsculas ni acentos, y todas tienen que estar en `nombre` o `marca` del mismo producto. En `/api/grupos` un grupo
aparece, entero, si **una** de sus ofertas tiene todas las palabras en `nombre` o `marca`: así también se ven las tiendas cuyo
nombre omite alguna. Valen palabras parciales (`king`); una que empieza con dígito no coincide dentro de un número más largo
(`1tb` no es `11tb` ni `1.1tb`) y `1 tb` equivale a `1tb`.

**Segmento en `/api/grupos`.** `segmento` (un slug, mismo criterio que en `/data`: subárbol, recortado, sin distinguir mayúsculas)
reconstruye cada grupo con las ofertas cuyo segmento cae en ese nodo, y un grupo que queda con menos sitios que `minSitios`
desaparece (igual que `stock=excluir_sin_stock`); un slug desconocido da una página vacía, no un 400. Como el agrupado no
mira la capacidad, un grupo puede juntar hojas distintas (1 TB con 2 TB): filtrar por la hoja deja sólo las ofertas
comparables. Cada oferta de `precios[]` trae `segmento` `{ slug, etiqueta }` (ausente si el producto no tiene) y cada grupo trae
`segmento` con el nodo más profundo que comparten todas sus ofertas (la hoja si coinciden, el padre si no; ausente si no
comparten ninguno).

**Segmento de la fila (`segmento`, `ml.segmento`, `meta.segmentosStats`).** Cada fila trae `segmento`
`{ slug, etiqueta, ruta: [{ slug, etiqueta }] }`: el segmento guardado del producto (`productos.segmento_id`, ver
[`DATABASE.md`](./DATABASE.md)) y su camino de la raíz a la hoja, ambos inclusive (`Almacenamiento`,
`Almacenamiento · NVMe`, `Almacenamiento · NVMe · 1 TB`); ausente si el producto no tiene categoría. `ml.segmento` es el
slug del segmento contra el que el ML puntuó el precio (`productos.ml_segmento_id`), que puede ser un ancestro de
`segmento` cuando la hoja tiene menos de 10 productos; ausente si todavía no se puntuó. `meta.segmentosStats` es
`{slug: { etiqueta, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high }}` sólo para los segmentos
puntuados de las filas de esa página (acotado, no el mapa entero); ausente si ninguna fila tiene uno.

**Stock (`stock`).** Cada fila (y cada oferta de `/grupos`, pick de `/mejores`, fila de `/recomendados`,
`/favoritos` y `/producto/{key}`) trae `stock` — `en_stock` | `sin_stock` | `desconocido` —, `vistoEnStockAt`
(la última corrida que lo vio en stock) y `stockChequeadoAt` (la última que supo su stock, sea cual sea), ambos
UTC ISO-8601 o `null`. `stock` se **deriva al leer** (`PoliticaStock`): un chequeo más viejo que
`STOCK_VIGENCIA_DIAS` (7 por defecto) es `desconocido` aunque lo guardado diga `true`, nunca `en_stock`; no
hay barredor. `/producto/{key}`, `/recomendados` y `/favoritos` conservan además `enStock` crudo (`true` | `false` |
`null`). El parámetro `stock` de `/data` y `/grupos` vale `todos` (por defecto: se marca, no se oculta) o
`excluir_sin_stock`, que saca **sólo** las filas con un `sin_stock` fresco: `desconocido` se queda (CODE-5), y
otro valor es 400 `solicitud_invalida`. Va en el `WHERE` de `/data` (también en modo cursor) y en `/grupos`
reconstruye cada grupo sin las ofertas agotadas, de modo que `precioMin` y `ahorroPct` describen ofertas
comprables y un grupo que queda con menos sitios que `minSitios` desaparece. Los armadores excluyen por defecto
los `sin_stock` y aceptan `incluirSinStock=true`. `/mejores` y `/mejores/picks` los excluyen siempre, sin
parámetro: un `sin_stock` fresco no es pick ni suma al `count` de su categoría; `desconocido` se queda.

**Sin stock al final.** Con cualquier `orden`, `/data` (la grilla y el buscador) pone primero los productos con stock
o `desconocido` y al final los `sin_stock` vigentes (`en_stock = false` con `stock_chequeado_at` dentro de la vigencia de
`STOCK_VIGENCIA_DIAS`); el `orden` pedido ordena dentro de cada grupo. Los `sin_stock` siguen en la respuesta y en `total`.

`orden` acepta además `mercado_asc` (el más barato contra su mercado primero: `ml_score`
ascendente, donde 0 es el más barato). `composite`/`ml_score` ordenan el mismo score DESC, o sea
el menos barato primero; no son lo mismo que `mercado_asc`.
`baja_historica` ordena por la caída relativa contra el máximo histórico propio del producto
(`precio_historico`): un producto de $100 que cayó 90% va antes que uno de $900 que cayó 10%. Sin
historial va al final. Sólo ese orden toca `precio_historico`; el total no cambia. El máximo se calcula en
una sola pasada sobre los productos filtrados, no con una subconsulta por fila: en un disco mecánico y con la
caché fría, esa subconsulta pasaba el minuto.

**Promos de pago (`medios`, `mejorPromo`).** Cada fila trae `medios`: los medios de pago canónicos que aceptan las
promos vigentes de la fila (las suyas más las de su sitio), con Mercado Pago, Transferencia y Santander primero y el resto
en orden alfabético (`[]` si no tiene; sólo nombres de medio, no las redes que exige cada promo), y, sólo si hay una, `mejorPromo` `{ medio, red, tipo, cuotas, pct }`. La mejor es
la primera del orden de utilidad de `ResumenDePromos` (único dueño): descuento por `pct` mayor, después cuotas sin interés
por `cuotas` mayor, desempate por medio prioritario, nombre del medio y nombre de la red (alfabético: `American Express` antes que `Visa`); un recargo nunca es la mejor. Una página lee todas sus promos
en dos consultas (por sitio y por URL), sin consulta por fila. Detalle del modelo: [`DATABASE.md`](./DATABASE.md) § `V101`/`V102`.

**Modo cursor (`cursor`).** `page` + `size` pagina con `LIMIT/OFFSET`: bien para el catálogo, pero cada página profunda
vuelve a recorrer todo lo anterior. Con el parámetro `cursor` (vacío = desde el principio) el endpoint pagina por
claves: `WHERE <filtros> AND (rank > ? OR (rank = ? AND (precio, url) > (?, ?))) ORDER BY rank, precio, url LIMIT size` (`<` y `DESC` en precio y url para `precio_desc`; `rank` es 0 para los que tienen stock o `desconocido` y 1 para los `sin_stock`, siempre ascendente), sin
`OFFSET` ni `COUNT`, así que la página N cuesta lo mismo que la 1 y `page.total` vale `-1`. La respuesta trae
`data.nextCursor` (opaco: base64url de `rank|precio|url`; uno viejo de `precio|url` se lee como `rank` 0), ausente en la última página. Sólo `precio_asc` y `precio_desc` tienen
clave; cualquier otro `orden`, o un cursor que `nextCursor` no produjo, es 400 `solicitud_invalida`. En modo página la
respuesta ya trae `nextCursor` para esos dos órdenes, de modo que el cliente pasa a cursores sin una llamada extra
(`MarcasPanel` lo usa para listar TODOS los productos de una marca). Una sola marca se filtra con igualdad simple y el
índice `idx_productos_marca_precio` (`V89`) entrega las filas ya ordenadas: 0,17 ms por página medidos en una copia de
la base de dev, la primera igual que la profunda.

---

## GET /mejores

Mejores picks por categoría, calculados sobre el snapshot en memoria.
Parámetros: `rubro` (opcional; vocabulario cerrado de rubros) y `gymrat`
(opcional, booleano). `gymrat=true` reduce el universo a los productos con
`gymrat = true` **de las marcas gym de `/picks`**: los sitios de `GYM_SITIOS`
(Bulks, Fuark, Fursten, Baesics, Monkyforce) más Under Armour donde se venda
(`SiteClassification.esMarcaGymPicks`). `count` y los picks sólo cuentan esos.
Es más angosto que el tag a propósito: Nike o adidas siguen siendo `gymrat` para
el armador de outfits, pero no aparecen en esta sección. Combinado con `rubro`
es la intersección. Ausente o `false` es el comportamiento
de siempre. `gymrat` es un filtro ortogonal, no un rubro: `rubro=gymrat` no
existe. Cada combinación `(rubro, gymrat, genero)` es una entrada propia de la cache.

`genero` (opcional, `hombre` o `mujer`; cualquier otro valor se ignora) deja los productos de ese
género más los `unisex` y los que no tienen género, que aparecen en los dos. `infantil` queda
afuera siempre. Ausente, no filtra por género. Con `gymrat=true` la sección además no muestra
`Otros` y las remeras con `sub_categoria` `compresión` forman su propia tarjeta,
`Remera de compresión`, en vez de contar dentro de `Remera`.

En los rubros `hogar`, `construccion` y `electrodomesticos` los productos en `Otros` no forman tarjeta ni
cuentan, acá y en `/mejores/picks`; el catálogo, la búsqueda y los filtros los conservan. En esos tres rubros los picks
de una categoría traen además **uno por modelo** (mismo sitio y marca, mismo nombre sin acentos, colores ni terminaciones;
un código final distinto sólo se iguala si el precio coincide; medidas y capacidades distinguen modelos). Se queda el
mejor posicionado y no se rellena con variantes. `count`, la mediana y `/mejores/picks` siguen con todos los productos.

Cada categoría trae los destacados curados y hasta **20** picks (`MAX_PICKS_POR_CATEGORIA`); no se descarta ninguna
categoría. Para ver el resto, `GET /mejores/picks`.

Cada categoría trae además `subCategorias`: `[{ valor, etiqueta, count }]`, los chips de subcategoría de `/picks`. `valor` es el `sub_categoria` guardado (el que se manda como `subCategoria` a `/mejores/picks`), `etiqueta` es cómo se muestra y `count` cuenta los productos del contexto de la respuesta (mismo `rubro`/`gymrat`/`genero`, con stock) que la llevan. Salen de `sub_categoria_chip` (V151) en su orden curado, una sub sin productos en el contexto no tiene chip y el campo se omite si la categoría no tiene ninguno. Trae también `deportes`: `[{ valor, count }]`, los deportes (`productos.deporte`, los mismos códigos de `/api/facets`) que tienen los productos de la categoría en ese contexto, el de más productos primero. A diferencia de `subCategorias`, el `count` incluye los productos que la lista por defecto deja afuera (ver `deporte` en `/mejores/picks`), y el campo se omite si ningún producto de la categoría tiene deporte. `sub_categoria` es `NULL` en la base cuando no hay valor; la API sigue mostrando `""` y omitiendo `subCategoria` del pick.

Cada pick trae `subCategoria` (`sub_categoria` del producto: `Eau de Parfum`, `compresión`...) y la omite cuando está vacía; `/picks`
la usa para filtrar las fragancias por chip en `belleza`. También trae `key` (`ProductKey.of(url)`): el panel de
detalle hidrata el pick por `/api/producto/{key}` y enlaza `/historial/{key}`.

---

## Picks de suplementos (`/suplementos/builder`, `/outfits`)

`GET /suplementos/tipos` devuelve `tipos: [{ tipo, grupo, cantidad }]`. `cantidad` es cuántos productos puede elegir el
armador para ese tipo con los parámetros por defecto (mismo filtro de stock y mismos candidatos que el builder, sin
`presupuesto` ni `excluir`); 0 si no hay ninguno y `null` si no hay catálogo cargado.

Cada pick trae `tipo`, `sitio`, `nombre`, `precio`, `url`, `img`, `marca` y, `null` si el tamaño no se conoce:

```json
"tamanio": { "valor": 907.0, "unidad": "g" },
"precioUnitario": { "valor": 22545.0, "cada": 100, "unidad": "g" }
```

`g` y `ml` van `cada` 100. Un conteo va `cada` 1 y su unidad es `cápsula`, `comprimido`, `tableta`, `softgel`,
`perla`, `sobre`, `barra`, `gomita`, `porción` o `unidad`. Cómo se mide: [`SUPPLEMENTS.md`](./SUPPLEMENTS.md).

## GET /mejores/picks

Todos los productos elegibles de **una** categoría, mejores primero, paginados por cursor. Parámetros: `categoria`
(obligatorio, la etiqueta tal cual la devuelve `/mejores`), `rubro`, `gymrat` y `genero` (los mismos de `/mejores`: para que
las páginas describan el mismo conjunto que el resumen hay que mandar los mismos), `cursor` (el `nextCursor` de la página
anterior), `limit` (24 por defecto, entre 1 y 100) y `subCategoria` (opcional: el valor guardado en `sub_categoria`, exacto
con trim, minúsculas y acentos tal cual: `inalámbrico`, `80 plus`). La sub filtra el ranking **antes** de paginar, así que
`total`, `nextCursor` y las páginas son los de la lista filtrada; vacía o ausente no filtra y una sub desconocida es una página
vacía con `total` 0, no un 400. `deporte` (opcional) es un código de `/api/facets` (`futbol`, `running`, `tenis`..., sin distinguir mayúsculas; uno desconocido es 400 `solicitud_invalida`, como en `/data`) y se aplica junto con la sub, también antes de paginar. Sin `deporte` la lista es la de siempre: los productos con un deporte que el veto de armadores y feeds saca (`EligibilityPolicy`: todos menos `running`, `handball` y `escalada`) quedan afuera, igual que en `/mejores`; con `deporte=futbol` vuelven, vetados o no. El ranking cacheado es el mismo para todos los deportes (la clave sigue siendo `rubro`/`gymrat`/`genero`): el deporte es un filtro de lectura, no una entrada de cache nueva. `capacidad` (opcional) es un slug de `capacidades` (`1tb`, `500gb`, `16gb`...) y se aplica justo después de la sub, también antes de paginar; la capacidad es la hoja de segmento persistida del producto (`productos.segmento_id`, la misma que expone `segmento.slug`; no se vuelve a calcular desde el nombre ni desde los atributos), y un producto sin hoja de capacidad nunca coincide. Sólo `Almacenamiento`, `RAM`, `GPU`, `Fuente` y `Cooler` tienen cubetas (`pcs.capacidad.NivelCapacidad`, una clase por categoría; una categoría nueva es una clase nueva, y cada nivel declara qué número lee: GB, o vatios en `Fuente`: `500w`, `650w`, `850w`, `1000w`; milímetros de radiador en `Cooler`: `120mm`, `240mm`, `280mm`, `360mm`): un slug desconocido, o una categoría sin cubetas, es una página vacía con `total` 0. La respuesta suma `capacidades[]` (`{ slug, label, count }`, de menor a mayor): las cubetas con al menos un producto de la lista ya filtrada por sub, **antes** del filtro de capacidad, contadas sobre la misma lista de la que sale la página (mismo snapshot, nada de queries aparte); lo que no tiene capacidad no se cuenta. El filtro es un pase O(n) sobre una sola categoría por request (no se memoiza; ver `MarcasPicksSubFiltroCostoTest`). El orden es el de `/mejores` (`scoreP`, 999 si no tiene) con `url`
de desempate, o sea un orden total y estable. `data` es `{ picks[], nextCursor, total, capacidades[], capacidadTitulo }` (`capacidadTitulo`: cómo se llama la fila de cubetas, `Capacidad`, `Potencia` o `Radiador`; vacío sin cubetas); `nextCursor` es `null` en la
última página. El cursor es base64url de `clave|url` y la página siguiente arranca estrictamente después de él con una
búsqueda binaria sobre el ranking, cacheado por snapshot con la misma clave que `mejores`: una página cuesta
O(log n + limit), no un re-sort ni un salto de N filas (5,3 µs la primera y 8,4 µs la página 4900 sobre 120 mil productos,
`MarcasPicksPaginadoPerfTest`). Un cursor mal formado es 400 `solicitud_invalida`; una categoría desconocida es una página
vacía. Los productos sin url no se pueden direccionar y quedan afuera.

---

## GET /marcas-browser

Todas las marcas con al menos 2 productos (ya no hay tope de 100), paginadas por cursor. Parámetros: `rubro`, `q`
(subcadena de la marca), `marca` (nombre exacto sin distinguir mayúsculas, `?marca=adidas`; si no existe, lista vacía), `sort`, `cursor` (el `nextCursor` de la página anterior) y `limit` (48 por defecto, entre 1 y
100). `sort` es `nombre` (por defecto: A–Z, colación en español sin distinguir acentos ni mayúsculas), `count` (más
productos primero), `precio_asc` o `precio_desc` (precio medio). Todo orden es total: el nombre de la marca desempata.
`data` es `{ marcas[], nextCursor, total }`; `nextCursor` es `null` en la última página y `total` es la cantidad de marcas
del filtro. El cursor es base64url de `sort|count|precioMedio|marca`: la página siguiente arranca estrictamente después
de esa clave con una búsqueda binaria sobre la lista completa, cacheada por snapshot, `rubro`, `q` y `sort` (cache
`marcas`): una página cuesta O(log n + limit), no un re-sort ni un salto de N filas. Un cursor mal formado, uno emitido
bajo otro `sort` o un `sort` desconocido es 400 `solicitud_invalida`. Sin catálogo cargado responde 204.

---

## GET /tendencias

Cuando hay `categoria_stats` persistidas, la response de este endpoint incluye
además `distribucionCategorias.<categoria>` con 12 campos (`n, mean, median,
mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high`; `cv` a 1 decimal, el
resto enteros). La clave es la categoria **canónica** (`"Medias"`, Title Case),
`close-1nf-and-3nf-foundation` V16 — no la salida de `norm_cat`. Ausente
(no la clave `{}`) hasta el próximo run de ML tras la migración, que
regenera la tabla entera.

---

## GET /mercado?dias=7|30

Foto del mercado: cuánto cambiaron los precios de los productos activos en los
últimos `dias` (7 o 30; por defecto 30). **Nunca se calcula por request**: la
arma `MercadoService` en un hilo virtual al arrancar y, después, cuando el
catálogo cambia (`CatalogoActualizado`, con 30 s de silencio para que una
corrida no dispare decenas de cálculos de ~7 s). Mientras se arma una nueva se
sirve la anterior; si un cálculo falla se conserva la anterior. Sin foto todavía
responde **204**; un `dias` distinto de 7 o 30 es 400 `solicitud_invalida`.
Sólo mira filas con `activo IS NOT FALSE` y `precio > 0`.

`precio_historico` guarda cambios de precio, no avistamientos: el precio en el
día D es la última fila con `fecha <= D`. "Hoy" (`precios`) es la última `fecha`
de la tabla. Todos los `*Pct` están en **porcentaje** (3.9 es 3,9%), sin
redondear: el cliente formatea.

`data`:

| Campo | Tipo | |
|---|---|---|
| `dias` | `7 \| 30` | |
| `generado` | `string` | UTC ISO-8601 del cálculo |
| `precios` | `string` | `YYYY-MM-DD`, la fecha "hoy" de los precios |
| `historialSuficiente` | `boolean` | `false` si la tabla no cubre `dias` días: las vistas vienen vacías (`comparables: 0`, números `null`), no en cero |
| `dolar` | `{actual, anterior, variacionPct, fecha, fechaAnterior} \| null` | `USD_OFICIAL` último valor `<=` `precios` contra el último `<=` `precios - dias`; `null` si falta alguno |
| `inflacion` | `{mensualPct, fecha} \| null` | última variación mensual observada de `IPC` (`IndiceService.resumen`). `null` en la vista de 7 días y si no hay IPC |
| `rangos` | `{categoria, rubro, productos, tiendas, precios}[]` | `precios = {p10,p25,p50,p75,p90}`; categorías con >= 100 productos activos, sin "Otros", por `productos` descendente. Cada categoría sale una vez con `rubro: null` (todo el catálogo) y una vez por rubro donde tiene >= 100 productos: el cliente filtra por `rubro === X` (o `null` para el total) |
| `rubrosSinHistorial` | `string[]` | rubros con productos activos que no llegan a la vista elegible (la nota bajo el gráfico, nunca dibujados) |
| `total` | `Vista` | |
| `rubros` | `{ [rubro]: Vista }` | los 12 rubros con al menos un producto activo, estén o no en `rubrosSinHistorial` |

`Vista`:

| Campo | Tipo | |
|---|---|---|
| `historialSuficiente` | `boolean` | en un rubro: `false` si no tiene >= 500 productos comparables **y** >= 25% de sus activos (en el total: `false` sólo con historial corto) |
| `comparables` | `number` | productos con precio hoy y hace `dias` días, con la razón entre 0,2 y 5 |
| `cambioPct` | `number \| null` | media geométrica `exp(avg(ln(1+r))) - 1`, `r = precio / precio_hace_N - 1` |
| `subenPct` / `bajanPct` / `igualPct` | `number \| null` | `r > 0,5%` / `r < -0,5%` / el resto; suman 100 |
| `subaTipicaPct` / `bajaTipicaPct` | `number \| null` | mediana de `r` entre los que subieron (positiva) / bajaron (**negativa**) |
| `semanas` | `{fin, comparables, subenPct, bajanPct}[]` | las últimas 8 semanas de esa vista, orden ascendente por `fin` (`precios - 7k`); cada semana compara el precio en `fin` con el de 7 días antes. Son las mismas semanas para 7 y 30 días. Un rubro conserva las semanas que realmente tiene aunque su `historialSuficiente` sea `false`, pero **omite** la semana con menos de 100 `comparables` (un porcentaje sobre un puñado de productos es ruido); por eso puede traer menos de 8. El total las trae siempre |
| `filas` | `{clave, cambioPct, subenPct, comparables, tiendas}[]` | en el total: los rubros elegibles, por `cambioPct` descendente. En un rubro: sus categorías (por rubro Y categoría), sin "Otros", >= 300 comparables y >= 7 tiendas, o >= 100 y >= 3 si así quedan menos de 3 |
| `masSuben` / `masBajan` | `{clave, cambioPct, subenPct, comparables, tiendas}[]` | hasta 6 categorías con >= 300 comparables y >= 7 tiendas (sin reducción), sin "Otros"; `masSuben` sólo con `cambioPct > 0` (mayor primero), `masBajan` sólo con `< 0` (más negativa primero). En el total la categoría se agrupa sola; en un rubro, por rubro y categoría |
| `descuentos` | `{tachados, confirmados, dudosos, sinConfirmar, enMinimo, tiendas}` | tachado = `precio_orig > precio * 1,005`; confirmado = badge `verified_deal`; dudoso = `fake_discount` sin `verified_deal`; `enMinimo` = filas activas con badge `all_time_low`. `tiendas`: `{sitio, tachados, confirmados, confirmadosPct}`, hasta 6, por `confirmadosPct` descendente, con >= 500 tachados en el total y >= 100 en un rubro |

Tamaño medido (2026-12-17, 174.671 filas activas): ~102 KB a 30 días y ~113 KB a
7 días sin comprimir, ~18 KB y ~20 KB con la compresión de Spring
(`server.compression.enabled`). No usa `RespuestaGzip`: eso es para listas del
catálogo cacheadas por vista.

---

## GET /mercado/precio?categoria=C&precio=P

"¿Está caro?": de los productos activos con `precio > 0` de la categoría exacta
`categoria`, qué porcentaje cuesta **estrictamente más** que `precio`. Consulta
directa (~40 ms), no sale de la foto.

`data`: `{ categoria, precio, productos, tiendas, masCarosPct, precios: {p10,p25,p50,p75,p90} }`.

400 `solicitud_invalida` si `precio` no es un número finito y positivo, o si la
categoría no tiene productos activos.

---

## GET /historial?url=URL

**`204 No Content`** cuando el producto no tiene puntos registrados: un
sparkline sin nada que dibujar no dibuja nada. Una página que igual tiene que
renderizar el producto **no puede usar este endpoint** — para eso está
`GET /producto`.

`min`/`max`/`avg`/`deltaPct` aparecen **sólo desde dos puntos**. Una sola
observación no tiene mínimo, máximo ni variación: tiene un precio. El cuerpo lo
arma `HistorialJson`, compartido con `GET /producto` para que las dos rutas no
puedan divergir.

---

## GET /producto/{key}

Un producto y su historial en una sola respuesta. Es la lectura detrás de la
vista dedicada de historial de precios (`/historial?url=` en el frontend).

**Path params:** `key` — el handle corto del producto: 16 hex de
`productos.producto_key`, la columna generada de `V25`. Viene ya calculado en
el campo `key` de cada fila de `GET /data`, así que el frontend nunca tiene que
derivarlo ni ir a buscarlo.

No entra por la URL entera porque como query param era ilegible, había que
encodearla en cada borde y metía el dominio scrapeado adentro de nuestra ruta.
Tampoco por un id sustituto: `productos.url` **es** la clave primaria (clave
natural, igual que `categoria`, `marca` y `sitio_key`), y un id no habría
cambiado ninguna forma normal — ver [`DATABASE.md`](./DATABASE.md) § `V25`.

Se lee de la **base**, no del snapshot en memoria: la página es deep-linkeable y
un producto soft-deleted tiene que seguir siendo inspeccionable, que es justo
cuando su historial es interesante.

**`data.promos`.** Las promos de pago vigentes del producto: las propias (`alcance: producto`) más las de su sitio
(`alcance: sitio`), de la más útil a la menos (descuentos por `pct`, cuotas sin interés por `cuotas`, recargos al final),
con la forma de [`GET /promos`](#get-promos). `[]` si no tiene.

**`data.segmentoStats`.** Las stats del segmento contra el que el ML puntuó al producto (`productos.ml_segmento_id`, ver
[`ML_PIPELINE.md`](./ML_PIPELINE.md)): `{ etiqueta, n, mean, median, mode, std, cv, q1, q3, iqr, mad, fence_low,
fence_high }`, con la `etiqueta` del segmento (`Almacenamiento · NVMe`). Ausente cuando el producto todavía no se puntuó
contra un segmento. `data.producto.segmento` es el segmento del producto con su ruta y `data.producto.ml.segmento` el
slug del segmento puntuado.

- **`404`** — el producto no existe.
- **`200` con `puntos: []`** — el producto existe pero todavía no tiene serie.
  Deliberadamente **no** es un `204`: la página tiene que renderizar el producto
  igual y decir que la serie no está.

---

## GET /producto/{key}/comparado

Las **otras** publicaciones del mismo producto en otras tiendas, cada una con su historial. Es
la lectura detrás de las líneas extra del gráfico de `/historial/:key`.

```json
{"data":[{"sitio":"B","url":"https://b.com/x","key":"<16hex>","precio":90.0,"img":"…",
  "stock":"en_stock","historial":{"puntos":[{"fecha":"2026-11-01","precio":95.0}],…}}]}
```

- "Mismo producto" es el grupo multi-sitio del agrupado de `/grupos`
  ([`GROUPING.md`](./GROUPING.md)), leído de la entrada cacheada en `CatalogoDerivadoCache`
  (sin filtros): no reagrupa por request.
- El historial de todos los hermanos sale de **una** consulta (`url = ANY(?)`), con la forma
  de `historial` de [`/producto/{key}`](#get-productokey); `puntos: []` si un hermano no tiene serie.
- Las tiendas sin stock vienen marcadas (`stock`), no se descartan.
- **`200` con `[]`** — el producto está solo en su grupo, o no está en el snapshot en memoria
  (soft-deleted: `/producto/{key}` sí lo lee de la base, pero no tiene hermanos).
- **`404`** — la key no existe, igual que `/producto/{key}`.

---

## GET /producto/{key}/financiacion

Las cuotas de **un** producto, leídas en vivo de su página de detalle. Sólo **Fullh4rd** por ahora: ahí las cuotas
existen únicamente en la página del producto (el listado no las trae) y detrás de Cloudflare, así que se baja vía
FlareSolverr. No toca la base ni el scrape.

```json
{"data":{"key":"<16hex>","url":"https://fullh4rd.com.ar/prod/18981/…","sitio":"Fullh4rd",
  "consultadoAt":"2026-11-21T12:00:00Z","precioContado":2126050.0,"precioLista":2232353.0,
  "stockWeb":"Stock alto en la web","stockLocal":"Sin stock en el local",
  "planes":[{"cuotas":6,"montoCuota":428754.0,"total":2572524.0,"aproximado":true,
    "medio":"Mercado Pago","sinInteres":false}]}}
```

- `precioContado` es el "Precio especial" (débito, transferencia o efectivo); `precioLista` es la base de las cuotas.
- `aproximado` es el `≈` del sitio: el monto es una estimación, no el cobro final. `medio` es `null` si la página no nombra uno.
- `sinInteres` es `total <= precioContado`, con medio peso de holgura por cuota (cada cuota viene redondeada al peso).
- La página **no publica CFT ni TEA**: el costo del financiamiento se deduce de `total` contra `precioContado`.
- Resultado cacheado **10 min por producto**, y los pedidos concurrentes de una misma key comparten **un** solo fetch
  (cada llamada a FlareSolverr levanta un Chromium). La primera llamada tarda; `consultadoAt` dice cuándo se leyó.
- La URL del producto viene de datos scrapeados: su host debe ser el de `sitio.<nombre>.url`; si no, no se baja nada.
- **`404`** `no_encontrado` · **`422`** `sitio_sin_financiacion` (la tienda no tiene lector) o `url_fuera_del_sitio` ·
  **`502`** `pagina_ilegible` (sin precio ni cuotas reconocibles) · **`503`** `financiacion_no_disponible`
  (FlareSolverr sin configurar o sin respuesta). Las fallas no se cachean ni se devuelven como un `200` vacío.

---

## GET /promos

Las promos de pago vigentes de las tiendas (cuotas sin interés, descuentos y recargos por medio de pago), leídas de
`promo_financiacion`. Requiere sesión (`AUTHENTICATED`), como `/data`.

**Query params:** `sitio` (nombre del sitio, como el `sitio` de una fila), `medio` (nombre canónico, sin distinguir
mayúsculas; coincide con el medio **o** con la red de tarjeta que exige la promo, así `Visa` encuentra "12 sin interés con
Macro (Visa)"), `page` (base 0, por defecto 0) y `size` (por defecto 50, acotado a 1..200). Ausente o vacío no filtra.

**Respuesta:** `data` es un array de `{ sitio, medio: {nombre, tipo}, red: {nombre} | null, tipo, cuotas, pct, alcance,
vigenciaDesde, vigenciaHasta, textoFuente, vistoAt }` más el `page` habitual (`total` real, `OFFSET`: son cientos de filas,
no el catálogo).

- `tipo` es `cuotas_sin_interes` (`cuotas` con valor, `pct` `null`) o `descuento` / `recargo` (`pct` con valor, `cuotas` `null`).
- `medio.tipo`: `banco | billetera | tarjeta | pasarela | medio`. `red` es la red de tarjeta exigida además del medio
  (`null` = cualquier tarjeta del medio).
- `alcance`: `sitio` o `producto` (las de producto se ven en el detalle del producto).
- `vigenciaDesde` / `vigenciaHasta`: `YYYY-MM-DD` o `null`. `vistoAt`: UTC ISO-8601, la última corrida que vio la promo.
- Vigente = `activo` y hoy (hora de Buenos Aires) dentro de la ventana de vigencia; una promo sin fechas siempre lo está.
  Una promo vencida pero todavía `activo` (la corrida no la desactivó aún) no se lista.
- Orden: sitio, descuentos, cuotas sin interés, recargos (dentro de cada grupo, mayor `pct` / `cuotas` primero, también en los recargos). `data.promos` del
  detalle usa el orden de `ResumenDePromos`, que en los recargos pone el **menor** `pct` primero: los dos órdenes sólo difieren ahí.

---

## GET /recomendados (ranking personalizado)

El orden parte del puntaje base de siempre y lo multiplica por `1 + 0,75 × afinidad` (de 0,25 a 1,75), con la `afinidad` del perfil de gusto del usuario: se arma en cada request con sus últimos 500 eventos de `recomendacion_evento` y sus favoritos actuales de `favoritos` (ver [`ML_PIPELINE.md`](./ML_PIPELINE.md#perfil-de-gusto-del-feed-recomendados)). Sin eventos ni favoritos el multiplicador es 1. Los favoritos del usuario no se vuelven a recomendar y los juguetes (`rubro=juguetes`, sin deporte) no se descartan por ser `infantil`. En indumentaria, si hay embeddings de imagen cargados, la afinidad suma además la similitud visual con lo que el usuario tocó. El boost por cantidad de likes ya no se aplica acá (sigue en los outfits).

- **Dislike** (`POST /recomendados/feedback` con `liked: false`): excluye **sólo esa URL**. Su marca+categoría ya no queda vetada: la aversión es la penalidad que el perfil acumula con los dislikes y que decae (vida media de 14 días).
- **Descartar categoría** (`POST /recomendados/dismiss-categoria`): sigue siendo permanente.

Ese puntaje ya no ordena el catálogo entero: decide el top de la fuente `perfil`. La página sale de un pool de candidatos (perfil, vecinos visuales en indumentaria y tendencia) reordenado con topes por ventana de 24 (4 por categoría, salvo que se pida `categoria`; 3 por marca; 6 por sitio) con 1 de cada 8 lugares para exploración de categorías que el usuario no tocó y, si el perfil tiene al menos un rubro con señal explícita positiva (la suma de la masa positiva de sus hojas `categoria|sub`), con 4 de cada 24 lugares (posiciones 3, 9, 15 y 21) reservados a esos rubros (hasta 4), repartidos por déficit (y, dentro de cada rubro, intercalados entre las categorías que el usuario tocó) respecto de su masa de señales explícitas (`like`, `dislike`, `favorito`, `ver`, `detalle` y favoritos; las impresiones no cuentan), para que uno que el puntaje de precio no favorece no quede fuera de la primera página. El orden es estable durante el día UTC y mientras no se recargue el catálogo, así que las páginas no repiten URL. Hay una cuarta fuente de candidatos por similitud de texto con lo que el usuario tocó (nombre, marca, categoría, subcategoría, deporte y, en almacenamiento, RAM, GPU, fuente y cooler, la capacidad); además, una vez construido el índice, esa similitud firmada (los dislikes restan) entra en la afinidad del puntaje de cada producto; se activa cuando su índice termina de construirse en segundo plano (el primer request tras un arranque o una recarga del catálogo no la tiene). El feed ya calculado se guarda por usuario, día UTC, catálogo y filtros hasta 240 posiciones: las páginas siguientes salen de esa copia y devuelven exactamente lo mismo que un cálculo nuevo. `like`, `dislike`, `favorito` y `ver` en `POST /recomendados/eventos`, `POST /recomendados/feedback`, `POST`/`DELETE /recomendados/dismiss-categoria` y `POST`/`DELETE /favoritos` la descartan, así que el feed reacciona en el siguiente request; `impresion` y `detalle` no. `total` sigue siendo la cantidad de productos elegibles. Detalle en [`ML_PIPELINE.md`](./ML_PIPELINE.md#candidatos-diversidad-y-exploración-del-feed-recomendados).
- La forma de la respuesta no cambió.

---

## POST /recomendados/eventos

Captura señales implícitas del feed `/recomendados`; alimentan el perfil de gusto que ordena ese mismo feed. Requiere sesión; las filas son del usuario del token, nunca de un campo del request.

```json
{ "eventos": [ { "url": "https://...", "tipo": "impresion", "dwellMs": 1200, "posicion": 3 } ] }
```

| Campo | Regla |
|---|---|
| `eventos` | Obligatorio, de 1 a 200 elementos |
| `url` | Obligatorio, no vacío, hasta 2048 caracteres |
| `tipo` | `impresion`, `detalle`, `ver`, `favorito`, `like` o `dislike` |
| `dwellMs`, `posicion` | Opcionales; enteros `>= 0` |

Responde `200` con `{ ok: true }`. Cualquier violación responde `400 solicitud_invalida` y **no escribe nada** (el lote entero se valida antes). El frontend lo manda en lotes (a los 20 eventos, cada 10 s y al ocultar la página con `keepalive`) y descarta el lote si falla. Hoy manda `impresion`, `ver`, `like` y `dislike`: `detalle` y `favorito` se aceptan, pero en `/recomendados` esos dos botones todavía no hacen nada, y registrarlos guardaría acciones que no pasaron.

---

## GET /recomendacion?url=URL

Señal de compra puntual para un producto —"¿conviene comprarlo ahora?"—,
recalculada on-demand para una sola URL (no lee el snapshot en memoria, a
diferencia de `Product.senal` del catálogo). Sin historial suficiente
responde `{ senal: "sin_datos", mensaje }` sin el resto de los campos.

Campos nuevos desde `indices-service` (antes el ajuste usaba una inflación
hardcodeada de 2024):

| Campo | Tipo | |
|---|---|---|
| `indice` | `"IPC" \| "USD_OFICIAL"` | El índice que efectivamente deflactó, resuelto por `DeflactorPorRubro.resolver(producto.rubro, producto.categoria)`: el índice de la categoría si tiene (`categoria.indice`, hoy `TV y Audio` con el dólar oficial), si no el del rubro (`rubro.indice`: `tecnologia` usa el dólar oficial, el resto IPC) |
| `confianza` | `"observado" \| "extrapolado" \| "sin_datos"` | minúscula; `extrapolado` cuando el rango pedido excede el último punto de la serie |
| `diasExtrapolados` | `number` | `0` si `confianza="observado"` |

El precio antiguo del historial se restata al presente con
`IndiceService.deflactor(indice, desde, hasta)`, donde `desde`/`hasta` son las
FECHAS reales del historial de precios usado por el cálculo — no una cantidad
de puntos. Ver [`GOTCHAS.md` → Índices y señales](./GOTCHAS.md#índices-y-señales).

---

## GET /indices

Serie de IPC (INDEC) y dólar oficial (BNA), con la confianza del deflactor.
**Reemplaza a `GET /inflacion`**, retirado junto con `InflacionService`.

```
{
  ipc: ResumenIndice,
  usd: ResumenIndice,
  actualizado: string   // fecha ISO de la última corrida OK de refrescar(), o "sin datos"
}
```

`ResumenIndice`:

| Campo | Tipo | |
|---|---|---|
| `indice` | `"IPC" \| "USD_OFICIAL"` | |
| `ultimoValor` | `number` | Para IPC es un NIVEL sintético (diciembre 2016 = 100, la base del IPC nacional; lo anterior se descarta), no el número de INDEC — la fuente HTTP publica la variación mensual porcentual, no un nivel, así que el adaptador la integra antes de guardarla. Sólo las RAZONES entre dos `valor` son comparables contra la realidad; el valor absoluto de IPC no |
| `ultimaFecha` | `string \| null` | fecha ISO del último punto observado |
| `variacionMensual` / `variacionInteranual` / `variacion3m` | `number \| null` | % contra 1/12/3 meses atrás por fecha calendario; `null` si la serie no llega tan atrás |
| `confianza` | `"observado" \| "extrapolado" \| "sin_datos"` | minúscula |
| `ultimos` | `{fecha, valor}[]` | hasta 13 puntos, orden ascendente por fecha (el más reciente al final) |

Serie vacía (falla la fuente HTTP y no hay nada persistido todavía) no es un
error: todos los campos numéricos salen `null`, `confianza: "sin_datos"`.

---

## GET /ml/recomendados/evaluacion?k=24

Evalúa offline el feed `/recomendados` sobre los eventos de `recomendacion_evento`. Sólo ADMIN (entra por `/api/ml/**`). **No cambia el ranking.** `k` va de 1 a 200 (default 24); fuera de rango responde `400 solicitud_invalida`, y sin catálogo en memoria `409 catalogo_no_disponible`. Lee hasta el 1.000.000 de eventos más recientes y evalúa sobre el catálogo en memoria; es síncrono. El protocolo y las métricas están en [`ML_PIPELINE.md`](./ML_PIPELINE.md#evaluación-offline-de-recomendados).

```json
{ "data": { "k": 24, "usuariosEvaluados": 3, "usuariosOmitidos": 1, "holdoutFueraDeCatalogo": 0,
            "rankers": { "actual": { "hitAtK": 0.33, "recallAtK": 0.33, "mrr": 0.05, "categoriasDistintas": 3.0, "marcasDistintas": 4.5 },
                         "texto":  { "hitAtK": 0.67, "recallAtK": 0.5,  "mrr": 0.25, "categoriasDistintas": 5.0, "marcasDistintas": 7.5 } } } }
```

Cada ranker (`actual`, `texto`, `perfil`, `multifuente`) reporta además `categoriasDistintas` y `marcasDistintas`: el promedio, sobre los usuarios evaluados, de categorías y marcas distintas (no vacías, sin distinguir mayúsculas) dentro de su top-k. `multifuente` es el feed de `/recomendados` (candidatos de perfil, vecinos visuales, texto y tendencia, con topes de diversidad y exploración).

Sin eventos todo sale en cero con `usuariosEvaluados: 0`.

---

## GET /ml/estado

`embeddingsCount` / `totalProductos` / `coveragePct` reportan la cobertura del
índice visual (tabla `image_embeddings` vs catálogo en memoria). Son campos
aditivos: clientes anteriores pueden ignorarlos.

---

## POST /ml/entrenar

Lanza en background (un solo thread, secuencial): re-entrenamiento del
clasificador de texto y luego backfill del índice visual (embeddings).
Retorna inmediatamente.

- `400` — pre-check: ya hay un entrenamiento corriendo.
- `409` — carrera entre dos POST simultáneos: este request perdió el CAS y NO
  inició nada. Son el mismo hecho ("ya hay un entrenamiento corriendo")
  detectado en dos momentos distintos: el `400` es el chequeo previo, el `409`
  es la carrera que ese chequeo no puede cerrar por sí solo.

El progreso llega como eventos `ml.status` de `GET /events` (la UI ya no pollea); `GET /ml/estado`
devuelve el mismo estado para quien lo pide una vez (`training.phase` pasa por
`training` → `embedding` → `idle`/`error`).

---

## POST /ml/renormalizar

Re-aplica las reglas actuales de `NormalizerService` sobre el catálogo ya
persistido en la DB (sin re-scrapear). Síncrono — corre antes de cada
entrenamiento de imagen (ver `docs/ML_PIPELINE.md`).

**Atómico.** Todo lo que cambia (`categoria`, `marca`, `genero`, talles, `sub_categoria` y
`rubro`) se escribe en UNA transacción: entra entero o no entra nada. Una falla de la escritura
responde `500` y no deja nada a medias. Las filas bloqueadas (`bloqueado_por`) no se tocan, ni
sus talles. Cuando termina, el catálogo en memoria se recarga desde la base, salvo que no haya escrito ninguna fila
(`escriturasAplicadas` = 0) y ya haya un catálogo servido: la base y la memoria son entonces la misma.

**Toma el turno de scrape y el slot de scoring**, como `POST /ml/aplicar`: mientras corre,
`GET /status` dice `RUNNING` (con el mensaje `Re-normalizando el catálogo...`) y ningún scrape ni
retoma puede arrancar; al terminar, con éxito o con error, vuelven el estado y el mensaje
anteriores. Si ya hay un scrape o una renormalización (`scrape_en_curso`) o una corrida de scoring
(`ml_en_curso`), responde **409** y no cambia nada.

`totalRevisados`/`categoriaCambiada`/`marcaCambiada`/`rubroCambiado` describen el diff
detectado por `NormalizerService`. `escrituras*` describen el resultado **real** de la
escritura: `escriturasIntentadas` = filas con algún campo cambiado y sin bloqueo,
`escriturasAplicadas` = filas realmente actualizadas, `escriturasFallidas` = filas que ni se
actualizaron ni están bloqueadas (la fila desapareció), `escriturasOmitidasPorBloqueo` = filas
bloqueadas. Una segunda llamada seguida da `escriturasIntentadas` = 0.

`atributosEscritos` = filas de `producto_attr_<familia>` que se re-extrajeron y cambiaron (sólo se escribe lo que cambió). Si es distinto de 0 el catálogo en memoria también se recarga.

**`VACUUM (ANALYZE) productos` al final.** Si `escriturasAplicadas` > 0, el endpoint corre ese `VACUUM` antes de responder, todavía con el turno de scrape tomado (suma unos segundos a la respuesta con ~200.000 filas). Con 0 escrituras no corre. Si falla se loguea un WARN y la respuesta sigue siendo `200`: las escrituras ya están commiteadas. El porqué está en [`GOTCHAS.md`](./GOTCHAS.md) → Entorno.

---

## DELETE /db/productos

Vacía `productos` (cascadea `precio_historico`/`precios_externos` por FK, ver
`docs/ARCHITECTURE.md`) y `categoria_stats`. `agent_reclassify_audit`
sobrevive siempre — es un audit trail sin FK a `productos`, por diseño.

`normalize-db-schema-fks-1nf`: `favoritos.url` tiene una FK `RESTRICT` contra
`productos(url)`. Si algún favorito referencia un producto vivo, el endpoint
devuelve **409** con la cantidad bloqueante y **no borra nada** (chequeo y
DELETE comparten transacción, sin condición de carrera entre el conteo y el
borrado). **No existe** un `?force=` — el usuario tiene que desmarcar los
favoritos primero.

**El guard cuenta los favoritos de TODOS los usuarios, no los del que llama —
a propósito.** Scopearlo haría que un admin sin favoritos propios pasara el
chequeo justo cuando es más engañoso: vaciaría el catálogo entero llevándose
por delante los favoritos ajenos, sin ver ninguna advertencia. Es la única
excepción deliberada a la regla de que todo dato personal se lee y escribe
scopeado por dueño.

**Response (409, favoritos bloqueantes):**
```json
{ "error": { "code": "conflicto", "message": "No se puede vaciar el catálogo: 3 producto(s) favorito(s) todavía existen." } }
```

En éxito responde `{ "data": { "mensaje": "..." } }` (antes `text/plain`).

Gateado por scraping igual que el resto de `/db/*`: **409** mientras
`GET /status` está `RUNNING` (`scrape_en_curso`).

---

## LLM Catalog Agent (llm-catalog-nlp)

Agente de chat con tool-use, provider-pluggable (env `LLM_PROVIDER`/`LLM_MODEL`/
`LLM_BASE_URL`/`LLM_API_KEY`, ver `.env.example` — todas opcionales, con
defaults locales para Ollama). El agente SOLO tiene herramientas de lectura
(`search_products`, `view_product`, `propose_reclassify`, `propose_pc`);
`propose_reclassify` NUNCA escribe — valida y devuelve un diff. El único endpoint que escribe es
`POST /agent/apply`, fuera del loop del agente y solo tras confirmación
explícita del usuario en la UI.

`POST /agent/chat` y `POST /agent/apply` están gateados por scraping (igual
que `DELETE /db/productos`): devuelven **409** mientras `GET /status` está
`RUNNING` (evita contención de VRAM entre el LLM local y el modelo visual
Marqo-FashionSigLIP). `GET /agent/models` NO está gateado (metadata de solo
lectura, no toca VRAM).

### POST /agent/chat

`model` es opcional — presente y disponible → se usa para ese request; ausente
→ default de `LLM_MODEL`; presente pero desconocido → `400` (nunca fallback
silencioso).

**`trace` (agent-chat-continuity).** Es la actividad de herramientas de un
turno `assistant` anterior — la lista de *steps* del loop, cada uno con las
llamadas que el modelo emitió en ese step. Devuelto por este mismo endpoint
(campo `trace` de la respuesta) y reenviado tal cual por el cliente en el
siguiente turno.

Contrato explícito: **el cliente manda solo lo que el modelo PIDIÓ (`name` +
`arguments`), nunca lo que el catálogo RESPONDIÓ.** El servidor re-ejecuta cada
llamada contra el snapshot vivo antes de contactar al proveedor, así que:

- ningún resultado de herramienta llega desde el browser (un `trace`
  manipulado no puede inyectarle un "dato del catálogo" al modelo);
- la evidencia replayada está **al día** — después de un `/agent/apply`
  confirmado, un `view_product` replayado devuelve la categoría NUEVA.

Reglas del parseo (todo se descarta por campo, nunca se rechaza el request):
`role` solo puede ser `user` o `assistant` (cualquier otro valor, incluidos
`system` y `tool`, degrada a `user`); `trace` se ignora en turnos `user`; un
nombre de herramienta desconocido se descarta antes de ejecutarse; máximo 8
steps × 6 llamadas por step de transporte, y el servicio aplica encima su
presupuesto `MAX_REPLAY_CALLS = 12`, quedándose con la **cola** más reciente de
la conversación.

Sin `trace`, el historial que vuelve al modelo son respuestas en prosa pelada
sin rastro de que alguna vez se usó una herramienta — el modelo imita ese
transcript, deja de llamar herramientas y el guard de grounding lo rechaza. Ese
era el bug de "funciona una vez y después dice que no puede".

**Grounding (sigue siendo por turno).** El replay reconstruye el contexto pero
**no** otorga grounding: para que la prosa del modelo se entregue, el modelo
tiene que ejecutar una herramienta con resultado válido *en ese turno*. Si
responde sin herramientas, recibe **un** empujón correctivo pidiéndole que la
use y, si insiste, el turno se rechaza (`outcome: ungrounded`) y su texto se
descarta.

**Qué texto llega en `assistantText`.**

| Caso | `outcome` | Texto |
|---|---|---|
| El pedido toca usuarios, roles, permisos o cron | `capability` | Negativa fija; el modelo no se llama |
| Turno solo de búsqueda con resultados | `complete` | Lista armada por el servidor desde las filas, con los filtros aplicados |
| Turno con `propose_reclassify` o `propose_pc` | `complete` | Prosa del modelo + `proposals` |
| Búsqueda vacía tras un reintento relajado | `complete` | "No encontré productos…" fijo |

`trace` en la respuesta solo viene poblado en `outcome: complete` — las demás
outcomes no dejan mensaje durable en la conversación, así que no exportan traza.

### POST /agent/apply

Confirma (fuera del loop del agente) una propuesta de reclasificación devuelta
por `/agent/chat`. Body tipado — acepta el mismo `ReclassifyProposal` que
`/agent/chat` devuelve y `frontend/src/api.js`'s `applyProposal` postea tal
cual (agent-chat-finetune; antes leía un shape de Map distinto y todo click
de confirmación devolvía `400`). Re-valida server-side en 3 pasos
independientes — el cliente nunca se asume validado, ni siquiera con un body
tipado:

1. `url`/`categoriaPropuesta` presentes.
2. `categoriaPropuesta` ∈ taxonomía canónica (`CategoryGroups.canonicalCategories()`).
3. **Staleness guard**: `categoriaActual` del body vs. la categoría real leída
   de la DB (`DatabaseService.obtenerProducto`, no el snapshot en memoria) —
   detecta que el producto cambió entre que se generó la propuesta y que se
   confirmó. Falla cerrado: una lectura vacía (no existe, o error de DB)
   cuenta como conflicto, nunca como "seguro escribir".

Persiste vía `DatabaseService.aplicarReclasificacionAuditada`: UPDATE +
INSERT de auditoría (tabla `agent_reclassify_audit`) en una sola transacción
— si el INSERT de auditoría falla, el UPDATE también se revierte (nunca una
reclasificación sin fila de auditoría, ni una fila de auditoría de algo que
no pasó).

(`subCategoriaPropuesta`/`marcaPropuesta`/`generoPropuesto` opcionales — si se
omiten o vienen en blanco se preservan los valores actuales del producto.
Claves desconocidas se ignoran — `@JsonIgnoreProperties(ignoreUnknown = true)`
— así una propuesta reintentada puede seguir cargando las claves de UI
`_applied`/`_mensaje` sin romper el binding.)

**`422` `conflicto_stale`** — staleness guard: el producto cambió desde que se
generó la propuesta; la respuesta trae los valores reales (`actual`) para que
el cliente los muestre sin un segundo round-trip. Viajan en
`error.details.actual`.

**`500`** — el write falló (0 filas afectadas o excepción); nunca se reporta
como aplicado.

### GET /agent/models

Descubre dinámicamente los modelos disponibles del proveedor activo (ej. los
modelos pulleados en la instancia local de Ollama) — no es una lista
hardcodeada.

## GET /openapi.yaml

Added by `swagger-ui-admin-gated`. `Access.ADMIN` in `ApiRoutePolicy.TABLE`.
Streams `docs/openapi.yaml` from a classpath resource
(`OpenApiDocumentController`), never a filesystem path relative to `docs/`,
which doesn't exist in Docker. Backs the ADMIN-only console at `/apidocs`
(`interactive-api-console`), which fetches it via `authedFetch` and renders
it with `swagger-ui-react`. Documents itself in `docs/openapi.yaml`
(`x-access: ADMIN`), closing the self-referential gap
`OpenApiRouteCoverageTest` direction 2 would otherwise open.
