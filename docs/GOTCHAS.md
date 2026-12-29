# Gotchas

> Trampas que costaron al menos una sesión, agrupadas por cuándo te las cruzás. Movido desde `CLAUDE.md` (2026-09-28), que pasó a ser sólo índice.

## Gotchas

> Cada uno de estos costó al menos una sesión. Están agrupados por **cuándo te
> los cruzás**, no por subsistema, porque la pregunta que traés no es "¿de qué
> módulo es esto?" sino "¿por qué no anda lo que acabo de tocar?".
>
> | Si estás tocando… | Andá a |
> |---|---|
> | auth, CORS, cookies, sesión, el status de una corrida | [Frontend ↔ backend](#frontend--backend-sesión-orígenes-y-status) |
> | retomar/descartar una corrida, un scrape parcial, cronjobs | [Corridas parciales y retomas](./GOTCHAS.md#corridas-parciales-y-retomas) |
> | el toolchain, un jar, el venv, la base de dev, arrancar los servicios | [Entorno y procesos](#entorno-procesos-y-config) |
> | un scraper, una page, una URL de catálogo o de imagen | [Leer un sitio](#leer-un-sitio) |
> | keywords, categorías, el guard no-textil, normalización | [Taxonomía y clasificación](#taxonomía-y-clasificación) |
> | IPC, dólar, el deflactor, la señal de compra | [Índices y señales](./GOTCHAS.md#índices-y-señales) |
> | un picker, una tarjeta que scrollea, chips animados | [Frontend: layout](#frontend-layout) |
> | `docker-compose.yml`, el Dockerfile, los orígenes | [Docker](#docker) |

### Corridas parciales y retomas

⚠️ **`POST /api/ml/renormalizar` muestra `RUNNING` sin ser un scrape.** Toma el turno de
`tomarElTurno` (para que `iniciarScraping`/`reanudar` no arranquen en medio de la escritura) y el
slot de scoring, y en un `finally` restaura el estado y el mensaje anteriores; no toca `scrape_run`.
Un lector de `ScraperStatus` que asuma que `RUNNING` es una corrida con `progreso` y `run` tiene que
tolerar que no los haya, o que sean los de la corrida anterior. `cancelar()` devuelve `false` en esa
ventana. Escribe todo en una transacción (`ProductPort.actualizarNormalizaciones`): una fila que viola
una FK deshace las demás, y un `SUCCESS_NO_INFO` del driver tira en vez de adivinar qué filas entraron.

⚠️ **El hilo de la corrida atrapaba `Exception`, y un `OutOfMemoryError` no lo es: la corrida 26
quedó RUNNING para siempre.** Los 49 sitios terminaron y el ML también (69.276
productos); después el upsert final armó el catálogo entero como un único `String` JSON
dentro de `-Xmx768m` y reventó el heap. El `Error` salió del hilo virtual sin pasar por
`cerrarRun` ni `transition`: `scrape_run` y `ScraperStatus` se quedaron en RUNNING y el
splash no salía sin reiniciar el backend. Hoy los tres hilos de corrida
(`iniciarScraping`, `reanudar`, `soloPasadaFinal`) atrapan `Throwable` y llaman a
`ScraperService.cerrarPorFallo`: cierra la corrida como ERROR y pasa el estado a ERROR
en un `finally` (el estado ES el turno de `tomarElTurno`, así que se libera), y relanza
el `VirtualMachineError` para que siga visible. Un hilo nuevo que lance una corrida
tiene que usar el mismo `catch`.

⚠️ **Las corridas 39 y 40 murieron con `OutOfMemoryError` y el pool siguió arrancando sitios.**
Tras cada sitio, `ejecutarScraping` releía los 165.585 productos con `cargarProductos()`
para rearmar `lastResult`; pgjdbc sin `fetchSize` y en autocommit trae el `ResultSet`
entero a memoria, y con `-Xmx768m` eso, más el snapshot anterior, no entra. El `Error`
salía de la fase de recolección sin tocar el pool (`exec.shutdown()` deja correr lo
encolado) ni los Playwright vivos. Hoy: (1) `cargarProductos` y
`cargarProductosPorUrl` leen talles, badges y filas en **una** transacción read-only
`REPEATABLE READ` con `fetchSize` 2000 (pgjdbc sólo streamea con autocommit apagado);
(2) el refresco por sitio es `ResultAggregator.fusionarRefrescados`: carga sólo las URLs
del sitio y las mezcla por precio con `lastResult`, que se lee **dentro** de
`catalogLock` para no pisar un parche concurrente; si la lectura falla, tira y el
snapshot queda como estaba. `catalogoEntero` conserva la recarga completa al final: es
la fuente de verdad, y el merge asume que lo que no refrescó no cambió en la base.
(3) Cualquier `Throwable` en la recolección apaga el pool, cierra los Playwright vivos y
sube el flag interno `ParadaDeCorrida` —que frena reintentos y sitios nuevos— antes de
relanzar para que `cerrarPorFallo` cierre la corrida; el flag **no** es `cancelado`,
que `ScrapeStatusView` publica como cancelación del usuario. (4) El heap lo fija el CLI
con `SCRAPER_MAX_HEAP` (default `2304m`, validado `^\d+[mMgG]$`) y la JVM deja un `.hprof`
en `scraper/logs/`: contiene lo que había en memoria, credenciales incluidas; está
ignorado por git y no se comparte. Docker fija el mismo `-Xmx2304m` en el `ENTRYPOINT`, así que
el contenedor necesita más memoria que eso. Otras lecturas de catálogo entero —`origenDeCategoriaDelSitioPorUrl`—
siguen sin cursor: devuelve un `Map` de 2 columnas, no objetos `Product`.

⚠️ **`agregar` sólo conoce los sitios que le pasaron, así que su lista de
productos ES el subconjunto — y asignarla a `lastResult` borraba el catálogo.**
Era correcto mientras toda corrida cubriera los 29 sitios y falso en cuanto
dejó de hacerlo: un cronjob de tecnología, o una retoma con un solo sitio
pendiente, dejaban en memoria únicamente esos productos. Medido contra la dev
DB (2026-09-24): la corrida 22 (5 sitios tech) cerró con **951** productos y la
retoma de la 16 con **1022**, sobre **15.907** activos que la base nunca dejó
de tener — `0 desactivados` en las dos, o sea que el borrado era **sólo en
memoria**. Y eso alcanza: `/api/grupos`, `/api/mejores`, outfits, suplementos,
PCs, recomendados, marcas y el total de `/api/status` leen el snapshot, no SQL.
Hoy `ScraperService.catalogoEntero` recarga los activos y los pasa por
`fromDBParcial` y conserva del batch sólo `erroresPorSitio` y `statsPorSitio`, que son hechos de
esa corrida y no se derivan de la base.

⚠️ **El guard de "ya hay un scrape corriendo" era check-then-set, y abrió dos
corridas en el mismo segundo.** No es teórico: el 2026-09-24 11:16:59 se
abrieron la 21 (cron: entreno, morashop) y la 22 (5 sitios tech) a la vez.
`runState` es UNA referencia, así que la segunda pisó a la primera: los sitios
de la 21 nunca se marcaron, nadie la cerró, y quedó `RUNNING` para siempre — la
corrida fantasma que después no se podía ni retomar ni descartar. `iniciarScraping`
y `reanudar()` entran ahora por `tomarElTurno()`, un `compareAndSet`.

**Descartar una corrida interrumpida es un endpoint** (`POST /api/scrape/discard`),
no un botón que esconde el cartel. Cierra como `CANCELLED` **todas** las
`INTERRUPTED`, porque `ultimaInterrumpida()` nombra sólo la más reciente y
descartar de a una destaparía la siguiente en el próximo arranque.
`POST /api/scrape/cancel` no sirve para esto: exige `RUNNING`, que es
exactamente lo que una corrida interrumpida no está.

**Una retoma que no resuelve ningún sitio se cierra sola, no revienta.**
`pendientes` trae `sitio_key` (normalizado: sin puntos, sin espacios) y
`buildSiteList` filtra por `nombre`, así que un sitio dinámico con un punto en
el nombre no matchea ninguno. Con la lista vacía,
`Executors.newFixedThreadPool(0)` tira `IllegalArgumentException`, `agregar`
nunca corre y la corrida recién adoptada queda abierta otra vez. Hoy se cierra
como `CANCELLED` sin tocar el catálogo.

⚠️ **Una ventana de tiempo no es una corrida, y el barrido final confundía las
dos.** `ProductRepository.alcanceDelRun` leía `touched_at >= started_at` a
secas, y el `started_at` de una corrida RETOMADA puede ser de hace días: todo
sitio que **otra** corrida hubiera tocado en esa ventana entraba a `p_sitios`,
aunque ésta no lo hubiera mirado nunca — y ahí "ausente" vuelve a significar
algo sobre un sitio que nadie visitó, que es justo lo que el header de
`R__sp_soft_delete_ausentes` prohíbe y lo que el 2026-08-15 desactivó 5806
productos de 19 sitios en una sentencia. Medido: la corrida 16 arrancó el 22 a
las 16:49 y se retomó el 24 a las 14:54, con cinco corridas en el medio —una
completa—, así que su ventana nombraba los 28 sitios del catálogo para una
corrida que había mirado cinco. Hoy la unión se acota además a los sitios que
la corrida tiene enrolados en `scrape_run_site`, en **la misma query** (la
invariante es que `p_urls` y `p_sitios` no puedan ensancharse por separado, así
que no pueden salir de dos lecturas).

| | |
|---|---|
| **Es un angostamiento puro** | Un sitio entra sólo si la corrida lo enroló **y** escribió filas suyas en la ventana. Un sitio enrolado cuyo scraper se rompió llega con 0 productos y sigue quedando afuera por el lado del tiempo — "se rompió" no es "se vació", y eso lo detecta `SiteYieldGuard`, no el barrido |
| **El join va por `sitio_key`, no por `sitio`** | `productos.sitio` es la forma de display (`Vcp`) y `scrape_run_site.sitio_key` es identidad (`vcp`). Compararlos directo no matchea nada y **vacía el alcance en silencio** — el mismo par de vocabularios que documenta el header de `V29` |
| **El puerto recibe la corrida, no un reloj** | `ProductPort.upsertProductos(List, CorridaEnCurso)`; `CorridaEnCurso(runId, startedAt)` vive en `scrape/`. Pasar sólo el `Instant` era la forma exacta del bug: un reloj no puede decir qué sitios miró una corrida |

⚠️ **Un sitio cortado a mitad de la paginación terminaba `DONE` y el barrido
desactivaba todo lo que no llegó a ver.** Cada loop de paginación hacía
`catch (Exception e) { log.warn; break; }` y devolvía la lista parcial como si
fuera el catálogo. Pasó el 2026-10-14 (corrida 66): `net::ERR_NETWORK_CHANGED`
en la p59 de Vaypol dejó 3480 de 9960 productos, `scrape_run_site` quedó `DONE`
sin error, y el soft-delete desactivó **6536** productos de Vaypol. En la misma
corrida Harvey se cortó en la p13. `SiteYieldGuard` lo detectó, pero corre
*después* del barrido y sólo escribe un log.

| | |
|---|---|
| **Reintento sólo de red** | `BasePage.navigateConReintentos`: 3 intentos, sólo si el mensaje trae `net::ERR_`. Un timeout ya gastó el presupuesto de la página y un target cerrado no vuelve |
| **"Parcial" = productos + `error`** | La página registra el corte (`registrarTruncamiento`) y `BaseScraper` lo devuelve como `error`. `ScraperService` ya mapeaba error con n>0 a `DONE` con `scrape_run_site.error` escrito; antes nadie producía esa combinación |
| **El barrido saltea los parciales** | `alcanceDelRun` exige `s.error IS NULL`, y el camino batch (sin corrida persistida) los saca con `sitiosParciales`. Lo visto se upsertea igual; de ese sitio no se desactiva nada |
| **Un corte en p1 es `ERROR`** | Con 0 productos no hay nada parcial: se ve como un sitio caído, no como uno cortado |
| **En Grafana se ve como "Cortado"** | `DONE` + `error` se muestra como `PARTIAL`, entra en "Fallas" y dispara la alerta de sitio caído |

### Frontend ↔ backend: sesión, orígenes y status

**El entorno de desarrollo NO tiene la forma de ninguna instalación real, y eso
esconde bugs de auth.** `vite dev` proxea `/api`, así que el frontend queda
**same-origin** con el backend. Las dos vías que se instalan de verdad son
**cross-origin**: portable/POSIX es `:5173 → :3000` y Docker es `:8080 → :3000`.
Cualquier cosa que dependa de la relación entre orígenes —`Origin`,
`Sec-Fetch-*`, `SameSite`, si el browser guarda una cookie— se comporta distinto
en dev y en producción, **y dev es la topología que nunca se instala**.

Esto ya costó dos veces. Primero se recomendó exigir `Sec-Fetch-Site:
same-origin` para el refresh de bootstrap, que habría dado 403 en las dos
instalaciones reales y sólo habría andado en dev. Después, y peor: el login se
mandaba sin `credentials: 'include'`, así que el browser descartaba la cookie de
refresh y **la recuperación de sesión al recargar nunca funcionó** en ninguna
instalación real — con 1570 tests de backend y 148 de frontend en verde encima.

Por eso `tests/e2e/run-e2e.sh` corre siempre contra `npm run preview` y **falla
ruidosamente si se descubre same-origin** en vez de pasar callado. Si tocás auth,
CORS o cookies, esa suite no es opcional: los tests unitarios no pueden ver esta
clase de bug, por construcción.

**`fetchStatus` devuelve `null` si la respuesta no es ok, pero *rechaza* si no
hay nadie escuchando:** `authedFetch` llama a `fetch` pelado, así que un backend
muerto nunca llega al `if (!st)` — la callback muere con una promesa rechazada y
el último `RUNNING` bueno queda congelado en pantalla mientras la pestaña siga
abierta. Todo lector de `api.js` tiene que cubrir **las dos formas**: `null` y
excepción. Las colapsa en "no hay status" **un solo lector**,
`frontend/src/lib/readStatus.js`, y todo call site pasa por ahí.

Vivió un tiempo adentro de `useScrapeStatusPolling.js`, y ahí estaba el
problema: había **dos pollers y tres lecturas de montaje**, y el fix sólo llegó a
uno. `AppLayout` tenía la copia idéntica del bug original —`await` sin try/catch
adentro de un `setInterval`, muriendo cada 1800 ms contra un backend caído— y
`RootGate` era peor: `.then()` sin `.catch()` en la ruta `/`, así que un backend
que no escucha dejaba `gate` en `'checking'` y **la puerta de entrada de la app
renderizaba el fallback para siempre**. Los 239 tests del frontend estaban en
verde. Los pollers ya no existen (ver "El estado llega por un stream"), pero las
lecturas de una sola vez siguen, y siguen pasando por `readStatus`.

`useScrapeStatusPolling` (el nombre quedó; ya no pollea) expone un
`backendUnreachable`: "no lo puedo contactar" y "sigue corriendo" son frases
distintas, y la pantalla tiene que decir la correcta. Ese estado **no** se mete
en `scrapeStatus`, que espeja el `ScraperStatus` del backend; lo que se apaga es
el progreso, no el campo. Hoy es `true` si la lectura de montaje falló **o** si el
stream está en `reconnecting`.

**El splash se une a una corrida en curso con una bandera de un solo tiro:**
aterrizar en `/splash` con una corrida ya `RUNNING` —lo que pasa al **retomar** y
tras un reload a mitad de corrida— dejaba la pantalla sin saber cuándo terminaba.
`runInFlightAtMount` la levanta **el primer status que el hook conoce y nadie
más**: si espejara el status vivo, el efecto que la observa volvería a armar
`watchRun` en cada render que viera una corrida en curso. El test no puede vivir
en `App.test.jsx` (la cadena de bootstrap de auth no drena bajo fake timers y la
baseline leería cero): vive en `src/SplashRoute.test.jsx`, que mockea `useAuth` y
fija la baseline en 1 antes de medir.

**El porcentaje del splash sólo se mueve cuando termina un sitio.** Un sitio largo se ve
"clavado" en el mismo `x/N sitios`: es la verdad, no un bug. El backend no expone progreso
dentro de un sitio (páginas/productos en curso), así que no hay nada real que dibujar; la
barra ya no inventa avance con un timer. El CLI (`watch`) tiene la misma limitación: el
count de un sitio aparece recién cuando termina.

**El estado llega por un stream, no por un intervalo.** La UI no pollea `/api/status`, `/api/ml/estado` ni `/api/ml/resultado`: abre UNA
conexión a `GET /api/events` (`EventStreamProvider`, montado en `App.jsx` dentro
de `AuthGate`) y todo lo que muestra estado —splash, topbar, overlay GPU, panel ML,
cronjobs— lo lee de ahí. Cuatro trampas:

1. **Es `fetch` + lector de stream, no `EventSource`.** El access token es un header
   `Authorization` en memoria y `EventSource` no puede mandar headers. Pasa por
   `authedFetch`, así que un token vencido se refresca **antes** de que el stream
   arranque (un 401 del stream es el 401 de siempre). Un 403 corta sin reintentar;
   un 401 que sobrevivió al refresh también (el logout es asunto de la capa de auth).
2. **Un proxy que bufferea convierte el push en un batch tardío.** El backend manda
   `X-Accel-Buffering: no` y un `: ping` cada 15 s; un nginx propio delante tiene que
   respetarlo (`proxy_buffering off`). Si las actualizaciones llegan de a rachas, es
   esto. El cliente aborta y reconecta si pasan 45 s sin un solo byte.
3. **Una lectura vieja no pisa un evento nuevo.** Las lecturas que quedan (montaje,
   tras lanzar un scrape, tras `resync`, al terminar una corrida para traer `total` y
   `tieneData`, que los eventos no llevan) pueden contestar después de un evento más
   reciente. `useScrapeStatusPolling` descarta la respuesta si entró un push mientras
   volaba, y el provider sólo completa los campos que faltan si la corrida sigue
   terminada. Sin eso la pantalla quedaba clavada en el mensaje viejo.
4. **El stream abierto rompe `networkidle` de Playwright**: la red nunca queda ociosa
   mientras hay sesión. `tabs.spec.js` espera la respuesta de `/api/events` de cada
   pestaña —que sólo abre cuando la sesión ya asentó— en vez de `networkidle`.
   Conectar por `[authenticated]` y **no** por el usuario: la identidad llega después
   de la sesión (`/api/auth/me`), y reconectar ahí abría dos streams por login.

Un stream que el servidor cierra (cada 10 min) reconecta **sin** mostrar
`backendUnreachable`; uno que falla reintenta con backoff de jitter completo
(1 s → 30 s, se resetea con el primer frame). Las pruebas e2e de la UI empujan
eventos con `e2e/event-stream-stub.js` (envuelve `window.fetch` sólo para
`/api/events`); el endpoint real lo cubre `e2e/event-stream.spec.js`.

**Trampas que dejó `user-accounts-and-roles` (todas cobraron al menos una vez):**

- **`PostgresTestBase.truncateAll` es una lista a mano, no un barrido del
  esquema.** Toda tabla nueva hay que agregarla ahí. Si te la olvidás no falla:
  contamina otros tests y se ve como un bug en otro lado. `rol` está excluida a
  propósito — es dato semilla de la migración, y truncarla deja el esquema sin
  vocabulario de roles.
- **Un test de esquema afirma el SQLState, no `SQLException`.** Un INSERT contra
  una tabla que todavía no existe también tira `SQLException`, así que la versión
  floja se pone verde ANTES de escribir la migración. `23514` = CHECK,
  `23505` = UNIQUE.
- **Los fixtures se escriben contra el esquema de HOY, no contra `V1`.**
  `saved_outfits.slots_json` la borró `V14`; `outfit_feedback_item.liked` es
  BOOLEAN desde `V5`. Mirar el baseline es mirar una foto vieja.
- **El placeholder `cambiame-por-una-password-real` vive en cuatro lados** y
  tienen que coincidir: `.env.example`, `AdminSeeder.PLACEHOLDER`/`Placeholders`,
  `cli/core/bootstrap.py` (`--set-admin`) y `catalog-mcp/scrappy_mcp/local.py`
  (`diagnosticar`). Si se separan, el backend deja de negarse a sembrar con la
  password de ejemplo, o el MCP da por buena una config que el backend rechaza.
- **`ADMIN_BOOTSTRAP_PASSWORD` sólo vale en el primer arranque.** El seeder hace
  `ON CONFLICT DO NOTHING`: si el usuario ya existe, cambiar `.env` no cambia la
  password y el login da 401 contra una config que se ve bien. `diagnosticar`
  (MCP) prueba el login del admin con la password de `.env` y lo dice.
- **`AUTH_JWT_SECRET` y `CLI_SERVICE_ACCOUNT_PASSWORD` son pegajosos**: el CLI
  los genera una vez y NO los rota aunque regeneres el `.env` (`GENERATED_KEYS`
  en `cli/core/env_file.py`). Rotarlos cierra todas las sesiones o rompe todos
  los cronjobs contra una config que se ve perfecta, porque el seeder nunca pisa
  un hash existente.
- **`@WebMvcTest` registra los `Filter` pero no los `@Component` comunes.** Un
  test del slice de seguridad necesita importar `SecurityConfig`, `JwtAuthFilter`
  **y** `TokenService`, o el contexto no carga.
- **Un fixture tiene que sembrar el mismo rol que pone en el contexto de
  seguridad.** El rol se lee de la BASE en cada request —el token no lo lleva—
  así que decir ADMIN en el contexto y escribir VIEWER en la tabla da un sujeto
  que la app trata como VIEWER, correctamente, y un test que falla por algo que
  no tiene que ver con lo que quería probar.
- **Los relojes fijos de los tests caen en segundos exactos.** Por eso los 1540
  tests no vieron que `iat` (segundos) y `password_changed_at` (microsegundos)
  se comparaban directo, rechazando el token del usuario que acababa de cambiar
  su contraseña. **Todo cambio de auth se verifica además contra un proceso
  real**: la verificación manual encontró tres bugs que la suite no podía ver
  —dos que impedían arrancar y este—.
- **Convención de commits de la cadena**: subject conventional (`COMMIT-1`) y
  `Fase N — ...` como primera línea del body. El formato `fase:n - "msj"` lo
  rechaza `scripts/hooks/commit-msg`, y `--no-verify` apagaría también el chequeo
  de `COMMIT-3`.

**El stream `/api/events` tiene tres trampas que sólo se ven contra un Tomcat real.**
MockMvc no las reproduce (`SseRealPortTest` sí).

1. **`DispatcherType.ASYNC` tiene que estar en el `permitAll` de `SecurityConfig`.**
   Cuando un emitter termina o vence, el contenedor re-despacha el request; la cadena
   es stateless y no tiene sujeto para reautorizarlo, así que sin esa línea tira
   `AccessDeniedException` sobre una respuesta ya enviada y el cliente ve el stream
   cortarse en seco en vez de cerrarse limpio.
2. **`onTimeout` tiene que completar el emitter sincrónicamente.** Completarlo desde
   otro hilo (probado con un virtual thread) deja una carrera: Spring ve el callback
   terminar sin resultado y despacha `AsyncRequestTimeoutException`.
3. **Un cliente que deja de leer bloquea SÓLO a su propio hilo de escritura**, nunca al
   bus ni a los demás clientes (su cola es de 64, descarta lo más viejo y deja un
   `resync`). Pero `complete()` toma el mismo monitor que `send()`, así que el callback
   de timeout de ese cliente espera hasta que Tomcat le corte la escritura
   (`server.tomcat.connection-timeout`, 20 s por defecto). Es un tope, no un cuelgue.

**El lock de refresh y el BroadcastChannel no tienen orden entre sí.** Son canales
distintos del browser: un tab puede recibir el lock antes que el mensaje `session` del
hermano que acaba de refrescar. `authSession.performRefresh` no puede decidir "ya hay
sesión" sólo por si el broadcast llegó; un tab sin token que ve el lock de sesión de un
hermano le pregunta (`probeSiblings`) antes de refrescar. Sin eso, dos tabs en cold
start hacían dos rotaciones válidas en serie: inofensivo para la sesión, pero
`tabs.spec.js` lo veía como flake (1 de ~33 corridas). El test unitario retrasa la
entrega del canal para que ese orden sea determinista.

### Entorno, procesos y config

**Toolchain de esta máquina (Linux):** el Java está partido — compila con JDK 24,
corre los tests con JRE 21. El comando completo está en
[`CONTRIBUTING.md`](../CONTRIBUTING.md). `clean` no es opcional: sin él `mvn test`
puede pasar contra clases viejas y fingir verde.

**El deadline global no es por sitio.** `timeout.global.min` (80 minutos por
default) mide desde que empieza la corrida completa; `SCRAPER_TIMEOUT_GLOBAL_MIN`
lo pisa. Al vencer, el collector drena primero los futures ya terminados: marcar
un sitio que estaba esperando el callback serial de catálogo como `Deadline global`
perdería trabajo real. Sólo los que seguían en curso o en cola quedan en `ERROR`;
`GET /api/scrape/last-run/failed` los expone para reintentar exactamente esos sitios.

**`sitio.nombre` no es el nombre que acepta `POST /api/scrape?sitios=`.** La
selección compara contra el registro (`config.properties`: `sitio.underarmour` →
`Underarmour`) y descarta en silencio lo que no matchea; la tabla `sitio` puede
decir otra cosa (`Under Armour`, sembrado por V95). La corrida abre con un sitio
menos y nada falla. Para mandar un nombre desde la base, mapealo por
`SiteClassification.sitioKey` al del registro, como hace `UltimaCorrida.conNombresDelRegistro`.

**Jar o bundle stale:** el CLI (`start`) ya recompila solo si `scraper/scraper.jar` es más
viejo que algo bajo `scraper/src/main` o `scraper/pom.xml`, o si `frontend/dist/index.html` es más
viejo que `frontend/src`, `package.json` o `index.html` (`cli/core/builder.py:is_built`, comparación
de mtime). Quedan huecos: los tests no cuentan (el jar se arma con `-DskipTests`), y un jar
armado a mano fuera del CLI sin copiarlo a `scraper/scraper.jar` sigue sin verse —copiar
`scraper/target/fashion-scraper-1.1.0.jar` → `scraper/scraper.jar`. `frontend/.env` (p. ej.
`VITE_API_BASE_URL`) tampoco cuenta: cambiarlo exige `build`.

**Bootear el jar contra la dev DB arranca un scrape real.** `CronJobService.tick`
dispara en el boot todo cronjob con `next_run_at` vencido. Antes de un boot de
verificación o de `run-e2e.sh`: `UPDATE cron_jobs SET enabled=false`, y restaurarlo
**recién cuando la JVM está muerta**, confirmado con `ps -p <pid>`. Tomá el pid con
`$!` al lanzar: `pgrep -f <jar>` también devuelve la shell que lo ejecuta, el
`kill` con dos pids falla y un `kill -0` sobre esa variable dice "muerta" con la
JVM viva. La JVM puede tardar más de 15 s en atender un SIGTERM.

**Boot 4 (Framework 7): los tests y el JSON tienen trampas propias.**
- Un test que serializa con su propio `new ObjectMapper()` (Jackson 2) **no ve** lo que escribe el
  converter HTTP de Boot (Jackson 3): la suite pasó en verde con seis endpoints devolviendo
  `{"nodeType":…}` en vez de su JSON. Un cambio de serialización se verifica con
  `HttpJsonBodyTest` (MockMvc sobre el converter real) y comparando respuestas de un jar real.
- Los slices se dividen en starters: `@WebMvcTest`/`MockMvc` viven en
  `spring-boot-starter-webmvc-test`, y sin `spring-boot-starter-security-test` un `@WebMvcTest` con
  `SecurityConfig` contesta 401 a todo (el token es válido; el filtro de test no se aplica).
- La cadena de seguridad por defecto pasó a `ServletWebSecurityAutoConfiguration`. Excluir sólo
  `SecurityAutoConfiguration` ya no la apaga: hay que excluir también esa y
  `UserDetailsServiceAutoConfiguration`.
- `@MockBean` ya no existe: es `@MockitoBean`.
- **`lombok.version` está fijado en 1.18.38 a propósito.** El 1.18.46 que maneja Boot 4.1 no copia
  `@JsonProperty` del campo a su getter, y `CatalogoDtos.Ml` serializa `zscore` junto a `zScore`.
  Lo atrapan `ApiEnvelopeSerializationTest.productRowKeepsTheHistoricalKeys` y `HttpJsonBodyTest`
  (rojos con `-Dlombok.version=1.18.46`). Subir el pin exige resolver eso primero.

**`DATABASE_URL` tiene DOS formatos según el consumidor:** Java/Spring necesita
el prefijo `jdbc:` (`jdbc:postgresql://…`); psycopg2 **no** lo entiende, solo
`postgresql://…`. `PythonRunner.toPsycopgDsn` traduce antes de pasarlo al
subproceso. Si se agrega otro consumidor de `DATABASE_URL`, revisar esto.

**Fail-fast de env vars:** el backend no tiene defaults silenciosos para
`DATABASE_URL`/`DATABASE_USERNAME`/`DATABASE_PASSWORD`/`APP_CORS_ALLOWED_ORIGINS`
en el profile default — `RequiredEnvVarsGuard` aborta el arranque nombrando cada
variable faltante. Un `DATABASE_PASSWORD` **vacío** (trust-auth local) cuenta como
presente; solo una var totalmente ausente cuenta como faltante. Fallbacks de dev
en `application-dev.properties` (`SPRING_PROFILES_ACTIVE=dev`); los tests activan
el profile `test` vía surefire, no por anotación.

**Logs de los servicios lanzados por el CLI:** backend y frontend **no** escriben
en la terminal (romperían el render de la consola). Van a
`scraper/logs/{backend,frontend}.log` y se leen con el comando `logs`. Esto es
aparte del logback del backend (`scraper.log`/`error.log`, rolling diario).

**Python embeddable:** `python311._pth` congela `sys.path` (no agrega el dir del
script ni respeta `PYTHONPATH`); `ml_pipeline.py` inserta su propio dir antes de
importar `ml_embeddings`. Esto es **solo** del embeddable de ML (`_tools/python`) —
`_tools/cli-venv` es un venv uv normal y no tiene el problema, por diseño.

**El CLI se autentica solo, y falla fuerte si no puede:** desde
`user-accounts-and-roles` fase 1, `RestClient` lee
`CLI_SERVICE_ACCOUNT_USERNAME`/`_PASSWORD` del `.env`, hace `POST /api/auth/login`
y adjunta `Authorization: Bearer`. Ante un 401 reautentica **una** vez y
reintenta; si el segundo intento también da 401, levanta `RestError` — nunca un
skip silencioso ni un loop de logins contra la cuenta que ya está fallando.
**Nunca** toca `/api/auth/refresh` ni una cookie: esa superficie es del browser.
Sin esas dos claves en el `.env` (instalación previa al cambio) el cliente se
comporta exactamente como antes: sin login y sin header.

**CLI (`_tools/cli-venv`):** si `import textual` falla, el instalador aborta con
mensaje accionable. Para reprovisionar: borrar `_tools/uv` y `_tools/cli-venv` y
re-correr el instalador. Se invoca `python -m cli` con cwd = raíz del repo —
**no** `cli/__main__.py` directo, que falla por los imports absolutos `cli.*`.

**Entrenamiento ML en POSIX (`_tools/ml-venv`):** `ml_train.py` necesita numpy,
scikit-learn y psycopg2, y el `python3` del sistema no los suele tener. El
instalador arma `_tools/ml-venv` con `scraper/ml-requirements.txt` (~257 MB) y
`PythonRunner.detectarPython` lo encuentra antes que el PATH. Si falta, el
backend no falla: saltea el entrenamiento con un WARN y deja `/api/ml/estado` en
`skipped` con el motivo. Para reprovisionar: borrar `_tools/ml-venv` y re-correr
el instalador.

**El modelo de imagen vive en otro venv, `_tools/vision-venv`, y es a mano.**
`_tools/ml-venv` no tiene torch a propósito: si lo tuviera, el stage 1b se
prendería en cada `/api/ml/aplicar` (hasta 400 descargas de imágenes por
scoring). Sin torch, el stage 1b se apaga en silencio ("Model unavailable").
Para el backfill visual:
`uv venv --python _tools/ml-venv/bin/python _tools/vision-venv`, después
`scraper/ml-requirements.txt`, `torch torchvision` desde
`https://download.pytorch.org/whl/cu124` y `open_clip_torch==2.24.0
huggingface_hub==0.24.6 transformers==4.44.2` (los pines del `Dockerfile`).
La primera carga baja 812 MB a `_models/marqo`; `ml_embeddings.py smoke` dice
`device=cuda` si la GPU quedó en uso.

**El Postgres de dev corre con `trust` — sin password — así que el bind importa
más que de costumbre.** `scripts/dev-db.sh` mapea `127.0.0.1:5432` a propósito
(`PG_BIND`): con el `-p 5432:5432` que tenía antes, Docker publicaba en
`0.0.0.0` y cualquiera en la misma red entraba a la base entera sin credencial —
usuarios y hashes incluidos. El único consumidor es el backend, que corre en el
host, así que loopback no le saca nada a nadie. **El mapeo se fija al crear el
contenedor**: cambiar la variable no alcanza, hay que recrearlo (`down` + `up`;
el volumen es nombrado y los datos sobreviven).

**`start lan` levanta todo solo**: detecta la IP de la LAN, genera el
certificado (mkcert si está, autofirmado si no), levanta el terminador TLS en un
contenedor y deriva los orígenes. `stop` lo baja. **Necesita Docker** — `local`,
que es el default, no. El backend sigue sirviendo HTTP: el TLS lo termina el
proxy, igual que en un deploy, para no agregar otra divergencia dev/prod.

**El origen del backend se elige al arrancar, no al compilar.** `start` acepta
`local` (default) o `lan`, y `cli/core/runtime_config.py` reescribe
`frontend/dist/config.js` con ese origen; `api.js` lee `window.__API_BASE__` y
cae a `VITE_API_BASE_URL` sólo si está vacío. **El mismo `dist/` sirve los dos
modos** — cambiar de modo no rebuildea. El modo **no se persiste**: `apply_mode`
muta el `.env` ya parseado, nunca el archivo. `lan` deriva el origen de la IP
de la LAN detectada cuando `SCRAPPY_*_ORIGIN` no está seteada — nunca cae a
`localhost`, que desde otro dispositivo se estaría llamando a sí mismo.
⚠️ Para pisar esa derivación, las dos variables se leen **del entorno del
proceso y de ningún otro lado**: `resolve_origins` mira `os.environ`, y el CLI
nunca carga el `.env` en su propio proceso — sólo lo escribe. Ponerlas adentro
del `.env` no tiene **ningún** efecto sobre `start lan`.

**Los orígenes del `.env` ya no están clavados en `localhost`.**
`SCRAPPY_FRONTEND_ORIGIN` y `SCRAPPY_BACKEND_ORIGIN` (leídas por
`cli/core/env_file.py` al generar) fijan `APP_CORS_ALLOWED_ORIGINS`,
`VITE_API_BASE_URL` y `APP_OPEN_URL`. La primera acepta lista separada por
comas; `APP_OPEN_URL` toma la primera. Sin ellas, todo se comporta igual que
antes. Ojo con `VITE_API_BASE_URL`: es **build-time**, así que cambiarla exige
rebuildear el frontend, y la generación del `.env` es create-if-absent — sobre
un `.env` que ya existe no pisa nada.

**Postgres portable:** vive en `_tools/pgsql` (binarios) + `_tools/pgdata`
(`initdb -A trust`, sin password local). Queda corriendo entre ejecuciones;
`pg_ctl status` chequea antes de re-arrancar. Para dev sin el instalador:
`scripts/dev-db.sh`.

**`@Transactional` no hace nada sobre un objeto construido con `new`, en una
auto-invocación ni en un método privado — y no avisa.** Sólo corre si Spring
devuelve un proxy: un test que arma el repositorio a mano escribe en autocommit, y
`this.otroMetodo()` dentro de la misma clase no pasa por el proxy. Un método con
centinela (`-1`, `false`) tiene además que llamar `Sql.marcarRollback()` en su
`catch`, o la transacción commitea igual. Los tests construyen los repositorios con
`TestDatabaseServices` / `TestRepositories` (proxy + `TransactionAwareDataSourceProxy`);
`TransactionalBeansTest` falla si una clase transaccional no es un bean, es `final`,
tiene un método no público o le falta `rollbackFor = Exception.class` (`SQLException`
es checked y por defecto no revierte). Detalle en `docs/DATABASE.md` § Transacciones.

**Una mutación nueva del catálogo en memoria tiene que llamar `publicarCambio()`,
o las caches sirven datos viejos hasta que venza el TTL (30 min).** `/api/grupos`,
`/api/marcas-browser` y `/api/mejores` se cachean por `ScraperService.snapshotVersion()`,
que sólo sube cuando `publicarCambio()` ve que cambió lo que se le sirve a un
lector. Toda asignación nueva de `lastResult`/`servedResult` va seguida de esa
llamada, fuera de `catalogLock`. No sirve `catalog_version` (es de SQL). Un
Las anotaciones de cache viven sólo en `CatalogoDerivadoCache`, y un cacheado que lea al usuario autenticado serviría la
respuesta de uno a todos. Con `sync=true` no se puede usar `unless`: el método
devuelve vacío, nunca `null`. Detalle en `docs/ARCHITECTURE.md`.

**Un método `@Cacheable` que se llama con `this` es un método sin cache.** El proxy de Spring sólo intercepta las
llamadas que llegan desde otro bean: `marcasPagina` y `picks` llamaban a `marcas(k)`/`rankingPicks(k)` dentro de
`CatalogoDerivadoCache`, así que el ranking del catálogo entero se recalculaba en cada request y las dos caches no
guardaban nada (los tests unitarios, que construyen el bean a mano, pasaban igual). Lo que consume un `@Cacheable`
va en otro bean que recibe el proxy inyectado (`CatalogoPaginas`), y su test levanta un contexto Spring real y cuenta
cuántas veces se calculó. Lo mismo vale para `@Transactional`.

**Tests contra Postgres:** `PostgresTestBase` auto-selecciona Testcontainers (si
hay Docker) o el portable local, y se skipea con mensaje si no hay ninguno —
nunca hace fallar la suite por falta de infra.

**Una migración que escribe en `productos`/`producto_talle`/`producto_badge` y
después le hace `ALTER TABLE` a esa misma tabla, en la MISMA migración, falla**
con `cannot ALTER TABLE ... because it has pending trigger events`: los
triggers de `catalog_version` (`V40`) son `DEFERRABLE INITIALLY DEFERRED`, y
Flyway corre cada `.sql` como una transacción. Arreglo: `SET CONSTRAINTS ALL
IMMEDIATE;` antes del DDL, o partir el fix de datos y el `ALTER` en dos
migraciones — detalle en `docs/DATABASE.md` § `V40`.

**Un bean que lee la base al construirse tiene que esperar a Flyway, y Boot sólo
lo garantiza para beans `JdbcTemplate`.** Uno que arma su `JdbcTemplate` con
`new` sobre el `DataSource` se construye en cualquier orden. `SiteRegistry` (vía
`JdbcSiteSource`) leyó `sitio` antes de que corriera `V43`: la primera corrida
después del deploy le dio **0 productos sin error** a Flowin y Armytech, ruteados
al default `tiendanube` (2026-10-08). Arreglo: `@DependsOnDatabaseInitialization`
en la clase; `JdbcSiteSourceBootOrderTest` lo fija.

**`PGConnection.getNotifications(0)` espera para siempre.** En pgjdbc el timeout `0` significa
"bloqueá hasta que llegue algo", no "mirá y volvé": un test que afirma que **no** llegó un
`NOTIFY` se cuelga sin error ni timeout (surefire queda mudo). Para leer lo ya entregado, hacé un
viaje de ida y vuelta en esa conexión (`SELECT 1`) y llamá a `getNotifications()` sin argumentos.
Un `NOTIFY` se entrega al commit, así que un rollback no deja nada que leer
(`SpUpsertRunNotificacionTest`).

**Un mail de más de 8 KiB tardaba ~43 ms de más.** Jakarta Mail escribe con un buffer de 8 KiB: pasado
ese tamaño el mensaje sale en dos segmentos, Nagle retiene el segundo hasta el ACK del primero y el
receptor demora ese ACK ~40 ms. Medido en loopback, 50 mails por lote: 7 KB 2 ms/mail; 9,5 KB 42,7 ms
sin `TCP_NODELAY` y 1,3 ms con él. `SmtpMailAdapter` fija `mail.smtp.socketFactory` y
`mail.smtp.ssl.socketFactory` con `SocketsTcpNoDelay`; el segundo cubre SMTPS y el upgrade STARTTLS,
y envuelve (no reemplaza) la confianza TLS. Si un cambio de plantilla "hace lento" el envío, medí el
tamaño antes de culpar al servidor (`SmtpMailAdapterTest.mensajeGrandeNoSeDemora`).

**La purga del outbox no puede compartir hilo ni lock con la entrega.** El pool de `@Scheduled` tiene
un hilo por defecto y `tick()` es `synchronized`: una purga de 1,8 M de filas (13 s) hacía esperar a
cualquier despertar por `LISTEN`. `purgar()` es su propio `@Scheduled` (cada minuto, la cadencia real
la fija `NOTIFICACIONES_PURGA_CADA_HORAS`), sólo encola el trabajo en el hilo `notificaciones-purga` y
una bandera impide dos purgas a la vez.

**`ml_historial.json` no es estado: es un input que Java reconstruye.**
`PrecioHistoricoExporter` lo escribe desde la tabla antes de cada corrida del ML y
`PythonRunner` lo borra al terminar; `ml_pipeline.py` no lo reescribe. Editarlo a mano
no sirve. Un `precio_historico.json` junto al jar es el JSON viejo del ML: la próxima
corrida lo importa a la tabla (queda como `.legacy` hasta que la importación pasa,
después `.imported`). Detalle en [`ML_PIPELINE.md`](./ML_PIPELINE.md) → Historial de precios.

**El cierre de una corrida vivía con el output del ML entero en memoria, dos veces.** Con 169.481
filas, `ml_output.json` trae ~147.000 entradas de `scores` y `PythonRunner` lo leía a un árbol
Jackson (~1 GB: ~10 millones de `LinkedHashMap$Entry`). Ese árbol seguía vivo hasta el final de
`agregar` (`lastMlOutput` lo retenía para siempre, y al arrancar `cargarMlOutput` volvía a armarlo
desde `ml_output.payload`), así que durante una corrida convivían el viejo y el nuevo. Medido con el
mismo harness sobre una copia de la base (catálogo de 169.481 filas, `-Xmx` en pasos de 64m): el
`-Xmx` mínimo con el que el cierre termina pasó de **1728m a 1088m**, y el pico de heap vivo del cierre
(histograma tras un `System.gc()` cada 250 ms) de **1521 MB a 1059 MB**. Hoy: el input del ML se
escribe a `ml_productos.json` con un `JsonGenerator` (sin `String` ni árbol), el historial lee las
URLs de ese archivo con un parser, los `scores` se sueltan apenas `MlEnricher.enriquecer` los
consume y lo que se retiene y se guarda es `MlOutputLiviano.aligerar` del output (ver
[`ML_PIPELINE.md`](./ML_PIPELINE.md)). Reglas: **no retengas el output del ML**, ni en un campo ni
en una tabla — los scores por producto son entrada de `enriquecer`, no estado; y **una referencia
local en un frame vivo es una raíz del GC** (el intérprete no hace análisis de vida), así que lo
que el cierre sólo necesita un rato se arma en un método propio (`enriquecerYPersistir`,
`normalizarYBloquear`) o se resume antes (`ScraperService` captura `rendimientos`, no la lista cruda
de `ScrapeResult`). Lo que **no** se puede soltar: el snapshot anterior (`servedResult` lo sirve a los
lectores durante toda la corrida), ni `delBatch` mientras `catalogoEntero` recarga (es el fallback si la
recarga viene vacía o falla). Para medir esto no uses un `mock()` de Mockito de un colaborador que se
llama por producto: registra cada invocación y suma ~200 MB de heap falso (`withSettings().stubOnly()`).

**Los tests que escriben `ml_productos.json`, `ml_pipeline.py` o `ml_train.py` en el cwd chocan entre forks.**
`forkCount=4` corre cuatro JVM sobre `scraper/` a la vez y `PythonRunner` resuelve esos archivos en el cwd;
`Files.copy(..., REPLACE_EXISTING)` borra y recrea, así que dos extracciones simultáneas se
pisan. En un loop de 48 corridas de `PythonRunnerProcessLaunchTest` en 4 JVM sobre un mismo cwd
falló una con `Error inesperado: …/ml_train.py` (la extracción de otro fork). Un test nuevo de
`PythonRunner` tiene que redefinir `directorioDeTrabajo()` apuntando a su `@TempDir`
(`PythonRunnerProductosStreamTest` lo hace); los viejos siguen en el cwd. El respaldo/restauración de
`ml_productos.json` que hacen no ayuda frente a otra JVM: una corrida de tests con el repo en el
medio puede dejar ese archivo con el contenido de un test (es un artefacto de runtime: la próxima
corrida del ML lo reescribe entero).

**Un boot sin salida a internet necesita proxy en la JVM _y_ en el entorno.** El stage
1b de `ml_pipeline.py` baja imágenes con `urllib`, que lee `http(s)_proxy` e ignora
`-Dhttp.proxyHost`: unas 400 descargas a tiendas de terceros por corrida de ML. Para
scrapear un solo sitio sin eso, `http(s)_proxy=http://127.0.0.1:9` más `no_proxy` con
el dominio del sitio; la prueba es `Connection refused` en el log.

**Reescribir muchas filas de `productos` lentiza `/api/data` hasta el próximo VACUUM.** `contarTotal`
(`SELECT COUNT(*) FROM productos WHERE activo`) es un index-only scan sobre `idx_prod_activo`, y eso sólo es
barato mientras el visibility map está al día. Un `UPDATE` lo borra para las páginas que toca: una
renormalización que reescribió 37.279 de ~200.000 filas bajó `relallvisible` de 20.258 a 5.255 páginas, y el
`COUNT(*)` empezó a visitar el heap (directo, p50 31 → 50 ms, p95 33 → 55–59 ms contra un presupuesto de 50).
Autovacuum no entró: su umbral es 50 + 0,2 × filas ≈ 40.000 tuplas muertas y la corrida dejó 31.669. Por eso
`ScraperService.renormalizarCatalogo` corre `VACUUM (ANALYZE) productos` (`ProductPort.compactarTrasEscrituraMasiva`)
cuando `escriturasAplicadas` > 0: dentro del turno de scrape (`RUNNING`), después de soltar el slot de scoring y de
recargar la memoria, para que ningún scrape arranque encima; fuera de toda transacción (el `VACUUM` no corre dentro
de una) y con una falla logueada como WARN, nunca como error de la request. Tras el `VACUUM`: p50 28,9 / p95 29,8 ms.
Si medís latencia después de reescribir filas por otra vía (un `UPDATE` de migración, un backfill), hacé un
`VACUUM (ANALYZE) productos` antes de comparar.

### Leer un sitio

**Un scrape Tiendanube que tarda muchísimo y trae pocos productos está yendo y
viniendo:** si el primer link del paginador es "anterior", el scraper lo tomaba como
siguiente y oscilaba entre las páginas 2 y 3 hasta `max_paginas` (Lufit: 180 de 539
productos). `TiendanubePage.retrocede` descarta un "siguiente" con número menor o igual
al actual y sigue por URL. `repiteLaAnterior` no lo ve: sólo compara con la página
inmediata anterior.

**Un sitio Shopify/Cloudflare da 403 "Quick security check" aunque FlareSolverr y un
Chrome actual lo abren:** run 47 (2026-11-30) perdió 7 sitios así. No era la IP:
Cloudflare puntúa la huella del navegador. Con Playwright 1.44 (Chromium 125) y un
UA fijo `Chrome/124` —sin `(KHTML, like Gecko)` y con `Windows` mientras los client
hints decían `Linux`— bloqueaban 4 de 7; con Playwright 1.62 (Chromium 151) pasaban
los 7. Regla: mantené Playwright al día (`playwright.version` y la imagen del
`Dockerfile` viajan juntos) y nunca hardcodees la versión de un UA:
`BaseScraper.userAgentPorDefecto` lo arma con `browser.version()` y el SO del host.
El UA del ticket de FlareSolverr sigue mandando cuando hay ticket.

**Venex: el challenge de Cloudflare es por IP, no por sesión, y no cede esperando.**
Tras una ráfaga de listados, Cloudflare desafía toda pedida de la IP (un navegador
nuevo también cae) y esperar 30 s no lo resuelve. Lo que sí pasa: el `cf_clearance`
de FlareSolverr **con el UA del ticket** (4/4 categorías con la IP caliente; con
nuestro UA, 1/4). Ojo: FlareSolverr entrega `cf_clearance` aunque responda
`Challenge not detected`. Por eso Venex va con `sitio.venex.cloudflare=true`, pide
`?limit=96` (12 por página eran ~230 cargas; con 96 el sitio entero tarda la mitad)
y un 403 con `cf-mitigated: challenge` en `navegarExigiendoOk` pide un clearance
fresco y reintenta la misma URL una vez (tope de 3 refrescos por corrida).

**FlareSolverr resuelve un challenge por vez.** Maneja un solo browser: la corrida 48
le mandó Venex y Fullh4rd en el mismo segundo y los dos pasaron los 30 s (`Timeout
after 30.0 seconds`, HTTP 500), aunque solos tardan 12–24 s. `FlareSolverrClient`
serializa los pedidos con un lock justo y `BaseScraper` le da 60 s propios, no el
timeout de página.

**Si Chromium se cae a mitad de un intento, el reintento sólo dispara por excepción.**
`BaseScraper.ejecutar` devuelve un `ScrapeResult` con el error en vez de lanzarlo,
así que un `TargetClosedError` (run 47: Maximus y Fullh4rd, `chrome trap int3` en
el kernel) nunca tuvo segundo intento. Ahora una caída del navegador se relanza
como `BrowserCrashedException` y `withRetry` abre uno nuevo; un cancel/stop cierra
el navegador con el mismo error pero `withRetry` no reintenta con la corrida
cancelada. Cualquier otro error del sitio (403, parseo) sigue sin reintentarse.

**Chromium sale por `EgressProxy`: un sitio en loopback o en la LAN no se
scrapea.** Es el guard de SSRF ([ARCHITECTURE](./ARCHITECTURE.md), "proxy de
egress"). Un test que sirve un fixture local inyecta un `DestinationResolver`
que lo permita; si no, recibe 403. Dos trampas al probarlo: `page.route` no ve
los saltos de un redirect (por eso no es la defensa), y Chrome rechaza puertos
como el 9 (`ERR_UNSAFE_PORT`) antes de llegar al proxy — usá puertos efímeros.

**En WooCommerce, que `/tienda/` muestre productos no la hace la tienda.** Puede
ser una página de WordPress con un shortcode de N productos fijos y sin
paginación (notebookspro: 8 de 117, sin error). El archivo real lleva
`body.post-type-archive-product`; `WooCommercePage.detectarShopUrl` lo prefiere.
Al sumar un sitio, compará el total del scrape con `x-wp-total` de
`/wp-json/wc/store/v1/products`.

**`page.content()` sirve el DOM re-serializado, no el HTML crudo del servidor:**
descubierto escribiendo `OsCommercePage` — un fixture construido a partir de
`curl` (comillas simples en un atributo `onclick`, JSON con comillas dobles
literales adentro) parseaba perfecto en test y rendía **0 productos en un run
real**. Chromium normaliza los atributos a comillas dobles y escapa las
comillas internas como `&quot;` al serializar `document.documentElement.outerHTML`
(que es lo que `page.content()` devuelve). Cualquier parser que lea un
atributo con JS/JSON embebido tiene que aceptar las dos formas (o normalizar
entidades antes de matchear) — no alcanza con probarlo contra un `curl`.

**En Tiendanube, "todo lo de esta página ya lo vi" es lo normal, no un loop:**
`scrollToBottom()` dispara el scroll infinito, así que el DOM de p1 ya trae
p2..pk y `?page=2` no aporta nada nuevo. Un guard que cortaba ahí dejó
foreverbstrd en 72 y Harvey en 108 (2026-09-28). Que el server ignore el
parámetro se ve de otra forma: la página es **idéntica** a la anterior
(`TiendanubePage.repiteLaAnterior`).

**En Tiendanube la URL del link no es la URL del producto:** el tema agrega
`?entry_path=category[&entry_category_id=N]` a los links de un listado, y como
`productos.url` es la identidad, el mismo producto quedaba una vez por categoría
(11.243 filas en 24 sitios, 603 productos con más de una fila activa). `TiendanubeUrl.canonica`
saca sólo esos dos parámetros (el resto, su orden y el `#` quedan) en
`TiendanubePage.producto`, la única puerta; `V136` funde lo ya guardado y no es
reversible desde los datos (ver [`DATABASE.md`](./DATABASE.md)). Cualquier página nueva de
Tiendanube que arme el `Product` sin pasar por ahí reabre el problema.

**La API Legacy de VTEX da HTTP 400 pasado `_from` ≈ 2550, por consulta:** el
header `resources` dice el total real (7151 en Sporting), pero una sola consulta
nunca pasa de ~2550. `VtexPage` parte por el árbol de categorías (`fq=C:`).
Medido: 250 → 2540 → 7134.

**VTEX lista `categories` de la hoja hacia la raíz, y nuestros fixtures al revés.**
Tomar la última entrada daba el departamento como `raw` en todos los sitios VTEX, con
la suite verde desde el commit inicial. Se notó por la cobertura de Easy: 91,53 % en la
base real contra 95,0 % en un arnés offline que armaba `raw` desde la hoja. Una
discrepancia así entre arnés y corrida real se diagnostica, no se promedia.

**Una página vacía a mitad de catálogo no es el fin:** Fullh4rd cortó en 623 de
1918 por una página sin cards. Si el listado declara un total, sólo se termina
después de pasarlo, y el orden se fija explícito (`sort=name_asc`): el default
repite cards entre requests.

**Las URLs de imagen se absolutizan en UN solo lugar (`ar.scraper.pages.ImageUrl`):**
cada reader tenía su propia junta inline y cada una se quedaba en un punto
distinto — casi todas manejaban sólo la forma protocol-relative `//host/...`, así
que un sitio que sirve `src="/img/..."` guardaba un path pelado en
`productos.imagen_url` en **todas** sus filas. Un path relativo no es una imagen
peor: no es una imagen. `ImageUrl.absolutize` devuelve `""` cuando no puede
resolver, que es lo que el pipeline ya lee como abstención (`CODE-5`).

**Una clave del feed no es una URL:** Compragamer y Maximus exponen el
identificador de la imagen, no su dirección. Los dos necesitan que se reconstruya
la ruta del bucket alrededor de ese valor. Antes de dar por sentado que un sitio
"no tiene imágenes", buscar en el payload la clave con la que el propio sitio
arma su `<img>` — en Maximus el comentario del código afirmaba que no existía y
sí existía (`item_code4web`), y eso dejó 745 productos sin imagen.

**Un índice no es un catálogo, y `/productos/` no siempre es el catálogo:**
en Tiendanube la convención es que `/productos/` liste todo, pero el tema
puede pisarla. En Morashop `/productos/` es una landing de "8 CATEGORÍAS" con
**cero** productos y `/suplementos/` es un índice de subcategorías, también
cero; el catálogo entero vive un nivel más abajo. Configurar cualquiera de las
dos rinde 0 productos sin error, sin página vacía y sin nada que un operador
pueda ver — la clase de bug que cerró `V24`. Antes de dar por buena una URL de
catálogo, contá los productos que sirve en crudo (`curl | rg -c data-product-id`),
no asumas la convención. Y cuando el catálogo se descubre en runtime, que la
falta de resultados **tire excepción**: `SiteYieldGuard` no puede cubrir el caso
porque sólo alerta cuando un sitio **cae** contra la corrida anterior, así que
un sitio que rinde cero en su primera corrida nunca lo despierta.

**El tope de páginas de Tiendanube es configurable, y tenía DOS copias:**
`MAX_PAGINAS_DEFAULT` (60) en `TiendanubePage`, con override opcional
`sitio.<n>.max_paginas`. Era 25 hardcodeado y le cortaba el catálogo a entreno
por la mitad. Lo importante para la próxima vez: el `25` estaba en **dos**
lugares —el bound del loop y el fallback que construye la URL de la página
siguiente— y tocar sólo el primero deja el arreglo a medias en silencio, porque
sin URL nueva el loop se queda sin `nextUrl` y corta igual. El tope sigue siendo
cinturón de seguridad; quien corta de verdad es el chequeo de dos páginas vacías
seguidas, que en Tiendanube funciona porque pasado el final sirve una página
vacía en vez de repetir la última como hace osCommerce.

**`includes()` sobre el `textContent` de una card matchea dentro de otras palabras.**
El DOM de Tiendanube detectaba género con `cardText.includes('men')` sobre todo el
texto de la card; en Monkyforce cada card lleva un JSON de variantes con
`price_with_payment_discount` → "men" → la tienda entera salió `hombre` (y `manga`
→ "man"). Las palabras de género matchean como palabra entera, con borde
`[^a-záéíóúñü]` (el `\b` de JS es ASCII).

### Taxonomía y clasificación

**Una sub nueva son dos cambios, como una categoría: el resolver y una migración.** Desde `V151`
`productos.sub_categoria` es FK a `sub_categoria(nombre)`. `sp_upsert_run` no pierde el lote por una sub
fuera del vocabulario: guarda `NULL` y avisa con un `WARNING` (la sub desaparece de los filtros sin ruido);
`V151SubCategoriaLookupTest.resolversVocabularyIsSeeded` es lo que la atrapa antes. Un chip nuevo de `/picks`
es una fila de `sub_categoria_chip`, no una línea de `frontend/src/lib/subcategorias.js`.

**Partir una categoría es un corte POSTERIOR a la sub, no una regla nueva del clasificador (`V161`).** `NormalizerService` calcula categoría y sub como siempre y `CorteDeCategoria.aplicar` decide el destino (`Celular` con sub distinta de `Smartphone` → `Accesorio de Celular`, etc.); el clasificador y el resolver de subs no cambian, así que sus tests siguen valiendo. Una categoría partida nueva son **tres** cambios: la regla de `CorteDeCategoria`, la migración (`categoria`, `categoria_rubro`, chips) y la entrada en `CategoriasPartidas`, que es la que impide que `MlEnricher` (`catML >= 0.80`) la deshaga con una etiqueta madre del modelo viejo. Sin ese guard la categoría nueva dura hasta el próximo `renormalizar` del ML y vuelve sola, sin ningún aviso.

**Sin árbol del sitio, la "ruta" es la categoría cruda, y al renormalizar es la categoría guardada (`V184`).**
`AmbienteDeMuebles` lee la ruta para decidir interior o exterior: una categoría canónica no es señal (la fila
guardada como `Mueble de Exterior` volvería a ser de exterior para siempre), salvo las cuatro de exterior que él
mismo produce, que sí, para que un `renormalizar` no las devuelva adentro.

**Un array de keywords va como campo público de `GarmentTaxonomy`.** `IndiceDePalabrasClave`
los registra por reflexión en el autómata de una pasada. Uno declarado en otra clase sigue
andando, porque `TextoClasificable.contiene` cae al barrido lineal: mismo resultado, sin
ningún aviso, a otro costo.

**`AccentStripper` es hot path:** lo usan 10 clases, en el path de normalización
por scrape Y en el de `/api/grupos` por request. `/api/grupos` re-agrupa todo el
catálogo filtrado en **cada** request, paginación incluida — nada se cachea entre
páginas. Ignora a propósito acentos en mayúscula y circunflejo/cedilla/tilde;
ampliarlo cambiaría la clasificación de productos, no solo la velocidad.

**El género de las pages matchea las palabras de hombre como palabra entera.**
`CatalogJson.tienePalabra` parte el texto en letras; un `contains()` leía "men" en
*femenina*/*women*, "male" en *female* y "man" en *manga*, y la ropa de mujer salía
`unisex` u `hombre`. Una palabra de hombre nueva va con su plural explícito
(`caballeros`, `masculinos`): el substring ya no los cubre. Las de mujer y unisex
siguen siendo substring.

**En la taxonomía de categorías, el ESPACIO es el word boundary — y un keyword
sin él se come palabras enteras en silencio.** `GarmentTaxonomy.anyMatch` es un
`contains()` pelado sobre un texto que `CategoryClassifier` ya padeó con
espacios. Un keyword declarado `"ram "` en vez de `" ram "` matchea adentro de
cualquier palabra terminada en ram: *D*ram, *S*ram, In*gram*, Mono*gram*. Lo
mismo `"malla"` con "Mallado", `"bra "` con "Hem*bra*" (adaptadores HDMI
archivados como corpiños), `"bano "` con "Urb*ano*", `"hat "` con "T*hat*"
(zapatillas de básquet como Gorra), `"rx "` con "Me*rx*"/"Hype*rX*", y
`"set "`/`"kit "`/`"pack "` con Sun*set*/Wind*kit*/Doy*pack*. Sin ningún espacio es peor: `"1080"` (modelo New Balance) mandaba
dashcams y TVs "1080p" a `Zapatilla Running`, y `"slide"` mandaba una billetera
"Slider" a `Ojotas`. Nada falla, nada se
loguea: el producto entra al catálogo con otra categoría **y con la distribución
de precios de otra categoría**, que es de lo que se alimenta el pipeline ML.

El barrido que los encontró es mecánico y se repite igual: buscar en los arrays
`KW_*` los keywords que terminan en espacio pero **no** empiezan con uno, y
contar los nombres reales donde el token aparece como substring pero no como
palabra. Padear es un angostamiento, así que sólo se padea lo que tiene
misclasificación **medida** — una forma padeada deja de matchear pegada a
puntuación (`"(pack de 4)"`).

**`NonTextileGuard` corre ANTES que todo y devuelve `""`, que el llamador no
distingue de "ningún keyword matcheó".** Puede vetar una clasificación correcta
sin dejar rastro. Tenía `"red "` para redes deportivas y mira los primeros 35
caracteres: "Mouse Logitech M110 Silent Red" entra entero en esa ventana, así
que un mouse **rojo** quedaba sin clasificar. En el catálogo no hay una sola red
deportiva.

Lo más caro de esa clase de bug no fue la contaminación sino la **ausencia**:
hasta `richer-category-taxonomy`, `KW_TECLADO` no tenía la palabra `teclado`
pelada —sólo `"teclado gamer"`/`"teclado mecanico"`— y 453 teclados vivían en
`Otros`. Un set demasiado angosto no se ve como un bug; se ve como un catálogo
con muchos productos raros.

**El orden del bloque tech es dato medido, no prolijidad.** El contenedor gana
sobre lo que contiene, y cada posición tiene un producto real detrás: Gabinete
antes que Fuente (23 gabinetes traen fuente), Fuente antes que Cooler (27
fuentes nombran su cooler), Gabinete antes que Cooler (268 nombran sus fans),
Cooler antes que CPU (**321 de 646 filas de `CPU` eran disipadores**), Cámara
antes que Monitor ("Camara Wifi Ezviz Baby Call *Monitor*"), Mousepad antes que
Mouse. `Cable` no se detecta por aparición sino por **sustantivo líder**: "Fuente
Segotep 500W ATX *Cables* Largos" nombra los suyos y no es un cable.

**Y el guard tampoco es el lugar para frenar lo que ya tiene categoría.**
`NonTextileGuard` listaba `"router "`, `"teclado mecanico"`, `"mouse gamer"`,
`"monitor led"` y `"fuente atx"` — los cinco productos que nombra tienen
categoría tech propia y el bloque TECH corre antes que el de ropa, así que no los
protegía de nada: les bloqueaba la clasificación correcta. El guard existe para
que un producto no-textil no entre como **ropa**, no para dejarlo sin clasificar.
Antes de agregar algo ahí, preguntarse si el producto tiene dónde ir. Si la familia que lo clasifica corre después del guard, el arreglo es
moverla antes, no tocar el guard: `CamarasClassifier` va primero en
`FAMILIAS_DE_TIEMPO_LIBRE` porque el guard vetaba "Colgante Magnético Para Cámara
Insta360" y "Baston Selfie SJCAM".

**El sustantivo líder que ya usaba `Cable` se generalizó a Cooler/CPU/PC y a
Gabinete, y las tres veces encontró plata (`pc-builder-deep-taxonomy`, fase
7).** `startsWithAny` ahora pela un `"outlet"` líder antes de comparar contra
cualquier `*_LIDER` — hacía falta para `"Outlet Procesador Intel Core i5
13600KF..."`. Con `KW_CPU_LIDER` (`procesador`/`microprocesador`/`micro
amd`/`micro intel`) corriendo antes que `KW_COOLER`: **146 de 470 filas de
`Cooler` eran CPUs** (`"Procesador AMD Ryzen 9 9950X3D ... (no incluye
cooler)"`, 85 de gama alta) — `cooler` sólo aparecía mencionado como
accesorio. Con `KW_PC_LIDER` al tope de todo `clasificarTech` (antes corría
después de `KW_GPU` y seis checks más): **67 PCs armadas enteras vivían en
`CPU`** (`"PC AMD Ryzen 3 3200G 16GB 1TB SSD WIFI"` competía por el slot cpu)
y **16 más en `GPU`** (`"PC Powered by MSI Ultimate ... RTX 5060 ..."` entraba
al slot gpu como si fuera una placa de video suelta) — 83 PCs enteras
compitiendo como componentes sueltos antes de que el líder cubriera las dos
formas de nombrarlas. Y el slot Gabinete elegía un **service**:
`"service instalación de armado de pc"` ($2.050) ganaba porque `KW_GABINETE`
matchea `"para gabinete"` sin mirar qué nombra el producto — el líder
`bracket|filtro|service|kit|fan|soporte` + `"para gabinete"` como destino, no
como categoría, lo saca.

**El líder tuvo que dejar de pedir permiso: `bracket` y `armado` (fase 8).** El
guard de fase 7 exigía `" para gabinete "` en el mismo título, así que sólo
frenaba a los accesorios que nombraban su destino. `"Bracket Disco SSD para
Xigmatek Gaming X"` ($3.300) se escapaba a `Almacenamiento` y ganaba el slot
del disco por ser lo más barato del pool; `"Bracket Cooler Master Soporte Para
Fan Cooler LGA1700"` hacía lo mismo en `Cooler`. Las **tres** filas del
catálogo que lideran con `bracket` son accesorios, así que `KW_ACCESORIO_LIDER`
abstiene incondicionalmente — los otros tres líderes de
`KW_GABINETE_ACCESORIO_LIDER` siguen condicionales, porque `"Kit de RAM"` y
`"Soporte de Monitor"` sí son productos. Y `armado` entró a
`KW_SERVICIO_LIDER`: las **10** filas que lideran con él son mano de obra
(`"ARMADO DE PC ESPECIAL (No incluye instalación de sistema operativo)"`), ocho
ya estaban en `Otros` y dos se habían ido a `GPU`, donde competían por el slot
gpu del armador. Una PC armada de verdad lidera con `PC`, que es `KW_PC_LIDER`.

**El líder también corre al revés: una prenda adelante salta TECH entero.** TECH
evalúa antes que ropa, así que un token de hardware *más atrás* en un nombre de
ropa ganaba: `"Zapatillas Salomon X Ultra 360 Mid Gtx"` (Gore-Tex) y `"Remera
Under Armour Curry Arc"` eran `GPU`, `"Mochila Reebok Portanotebook"` era
`Notebook`, `"Sweater Canguro Mother"` era `Motherboard`, `"Campera … Intel 30k"`
era `CPU`. `KW_PRENDA_LIDER` corta eso antes de `clasificarTech`. Corrido sobre
las 34.463 filas activas (2026-10-27): **37 cambios, cero en hardware real**.
Las zapatillas pasan a ser calzado, y eso también las saca de `gymrat`. Lo que
queda: `"Mochila Notebook … Triple Kit"` cae en `Conjunto` por `" kit "`, y
`"Biotin … Tablets"` en `Otros` (sacar `"tablets "` de `KW_TABLET` la sacó de
`Tablet`, pero `KW_VITAMINAS` no conoce biotina ni lisina).

⚠️ **Un arreglo de clasificación no se ve hasta el próximo scrape, y eso se
parece exactamente a que no esté arreglado.** La categoría se fija al scrapear
y vive en `productos.categoria`; el armador lee el snapshot de la base, no
reclasifica. El guard de gabinete de la fase 7 funcionaba perfecto en los tests
mientras `/pcs` seguía mostrando el bracket, porque la dev DB traía 205 filas
clasificadas con el código viejo (73 `Cooler→CPU`, 59 `CPU→PC`, 16 `GPU→PC`, 8
`Monitor→PC`, 7 de `Gabinete`). Antes de diagnosticar un bug de taxonomía,
correr el clasificador de HOY sobre los nombres de la base y comparar: si el
drift lo explica, lo que falta es un scrape.

**`Conjunto` es ropa, y corría antes que todo: se llevaba 348 filas de
tecnologia.** `KW_CONJUNTO` incluye `"combo"`, `" kit "`, `" pack "` y `" set "`,
ubicuos en SKUs de hardware, y `CategoryClassifier` lo evaluaba antes de OFICINA
y TECH (correcto *dentro* de ropa, por ADR-4: que un conjunto no quede
first-matched como Musculosa). Contra 212 filas de indumentaria legítimas había
**348 de tecnologia**: 77 bundles mother+CPU invisibles a los slots `mother` y
`cpu`, 41 PCs enteras que `KW_PC_LIDER` nunca veía —corría después—, y 17 RAM, 8
declarando el kit `NxMGB` que la preferencia `ramDual` busca. El arreglo mueve
las dos reglas después de TECH: **316 de 348 se recuperan** (84 Motherboard, 68
Teclado, 49 PC, 17 CPU, 16 GPU) y **212/212 de indumentaria siguen en
`Conjunto`**. Los 32 restantes son gaps de vocabulario aparte (kits de
ventiladores, `"Gaming Kit Tec+Mouse"` abreviado, `"Acces Point"` con el typo de
origen, sets de valijas).

⚠️ Lo encontró el **set de evaluación** ([`ml-tests/eval/`](../ml-tests/eval/README.md)),
no un test: `TechCategoryClassifierTest` **afirmaba el bug** como correcto
(`"Gabinete Gamer Kit c/Fuente 500W"` → `Conjunto`, con el comentario *«"kit "
gana, ver ADR-4»*), contradiciendo el encabezado de su propia sección. Un test
puede congelar un defecto; una segunda opinión sobre el catálogo real, no.

**Un keyword de comida sin padear vivía adentro de dos marcas, y ahí era un
acabado, no un sabor.** `"mate"` sin padear en `KW_COMIDA` matcheaba dentro de
*Xigmatek* y *Ultimate* — en 5 de 7 nombres reales es un acabado (*matte*), no
yerba mate. Se sacó de `KW_COMIDA`; `"yerba"` sigue cubriendo la yerba real.

**Un título de juego con la plataforma entre paréntesis no tenía plataforma.** El texto que lee el
clasificador conserva la puntuación, y `KW_PLATAFORMA` busca `" nintendo switch"` **con espacio antes**:
`"Brain Training (Nintendo Switch)"`, `"Call of Duty: WWII -PS4"` y `"Joy-Con (L/R)"` no matcheaban y
quedaban en `Otros` (20 juegos y 28 controles de la dev DB). `GamingReglas` lee **tokens** (cada tramo
no alfanumérico es un espacio) y `V135` repite sus regex iguales; ver [`V135`](./DATABASE.md). Dos
trampas del mismo arreglo: `nsw` **no** puede ser una palabra de plataforma (es Nike Sportswear:
22 remeras y buzos pasaban a `Videojuego`) y `genesis` tampoco (es una marca de periféricos: un
soporte para auriculares *Genesis* pasaba a `Accesorio Gaming`); un `switch` suelto exige que no
haya palabras de red o de HDMI (`AJENO`).

**Una fila guardada cuyo nombre ya no dice nada se queda en su categoría: sólo el SQL la mueve.**
`renormalizar` devuelve la categoría guardada como raw cuando el nombre no clasifica, así que el veto
de `pedalera de efectos` en `TechClassifier` arregla el scrape siguiente pero no las 2 filas de
`Joystick` de hoy; las mueve `V135`. Una prueba de acuerdo SQL↔Java tiene que comparar contra
`normalizarCategoria("", nombre)` ("qué daría un scrape nuevo") en esas filas.

**Una migración que falla hace que TODOS los tests de `PostgresTestBase` se salteen, sin rojo.** El
mensaje de la suposición dice "Docker daemon check failed (FlywayMigrateException ...)"; el resumen
sólo muestra `Skipped: N`. Después de agregar una migración, mirar que `Skipped` no suba.

**Un label visual nuevo son dos cambios, y el segundo falla en silencio.** `fit`,
`estampado`, `escote` y `color` se guardan como ids de lookups sembrados
(`V153`). Si `PROMPTS` o `COLOR_PALETTE` suman una etiqueta y ninguna migración la
inserta en su lookup, el `INSERT ... SELECT` no la resuelve y la guarda como
`NULL`: no hay error ni `WARNING`, el atributo simplemente no aparece en ningún
filtro. `test_ml_embeddings_visual_vocabulary.py` compara el seed de la
migración con los labels de Python. Y el `ml_embeddings.py` suelto junto al jar
es un artefacto runtime: tras `V153`, una copia vieja escribe en columnas de
`productos` que ya no existen (`failed processing` por cada URL y nada
persistido); copiar el de `scraper/src/main/resources/ml/` antes de correr el
backfill.

- **Una regla que mira el rubro guardado puede oscilar.** Renormalizar parte de lo que dejó la corrida anterior. `RescateDeOtros` sólo rescataba
  filas de hogar, construcción o electro; al rescatar una pizarra su rubro pasaba a `oficina`, la corrida siguiente ya no la rescataba y volvía a
  `Otros`: 47 filas iban y venían. Toda regla que lea `p.rubro()` o `p.categoria()` tiene que dar lo mismo sobre su propia salida.

### Índices y señales

**Los meses se inventaban de una CUENTA, no de una fecha.**
`SenalEnricher` calculaba `mesesAtras = historial.size()/4` y `SenalCalculator`
trataba `size()-13` como "hace 12 meses" — pero `precio_historico` registra
CAMBIOS de precio, no muestras mensuales (ver `DATABASE.md`). Un producto con 4
cambios en una semana y uno con 1 cambio en 8 meses compartían la misma cuenta.
Desde `indices-service` el "hace cuánto" se resuelve por FECHA:
`IndiceService.deflactorParaRubro(rubro, desde, hasta)` toma `desde`/`hasta`
de las fechas reales del historial, nunca de una posición en la lista.

**`rubro=tecnologia` deflacta por dólar oficial, el resto por IPC.**
`DeflactorPorRubro.resolver(rubro, categoria)` es la única regla: el `categoria.indice` de la
categoría si no es NULL (hoy sólo `TV y Audio`, USD_OFICIAL), si no el `rubro.indice`
(`tecnologia` → USD_OFICIAL), y rubro nulo o desconocido → `IPC`. Deflactar una GPU por la canasta
del IPC responde la pregunta equivocada — una GPU sube y baja con el dólar, no
con la inflación general.

**La fuente primaria de IPC (`argentinadatos.com/v1/finanzas/indices/inflacion`)
publica la TASA mensual, no un nivel.** `valor` puede ser negativo y la serie
arranca en 1943 muy por debajo de 100 — es variación porcentual, no el índice
de INDEC. `ArgentinaDatosIpcFuente.parsear` la integra a un nivel sintético
**anclado en diciembre 2016 = 100** (la base real del IPC nacional de INDEC) y
**descarta todo lo anterior**: componer los 80 años completos, con la hiper del
'89 adentro, da `1.1e10` ya en 1984 y desborda `NUMERIC(14,4)` — y como el
upsert es un solo batch, **abortaba entero y no se persistía ni un punto de
IPC**, en silencio (encontrado arrancando el backend de verdad, 2026-09-18; 2077
tests en verde con fixtures de 5 puntos no lo vieron). `Deflactor` necesita un
NIVEL para el cociente `valorEn(hasta)/valorEn(desde)`. Consecuencia para quien
lea `GET /api/indices`: el `ultimoValor` de IPC no es el número de INDEC, es una
base 100 propia — sólo las RAZONES entre dos puntos son comparables contra la
realidad, el valor absoluto no.

**El fallback de IPC (`datos.gob.ar`, series id `148.3_INIVELGENERAL_DICI_M_26`)
está muerto hoy** (`{"errors": [...]}`) — ya lo estaba en `InflacionService`,
antes de este cambio. `DatosGobIpcFuente` lo trata como una falla ordinaria de
la cadena (`FuenteIndiceException`, no una NPE), pero en la práctica la cadena
de IPC hoy tiene una sola fuente viva. Reemplazar el id es trabajo pendiente
(ver Problemas conocidos), no algo que este cambio resolviera.

**Un factor nunca viaja sin marcar.** `Confianza` (`observado` / `extrapolado`
/ `sin_datos`) sale de `IndiceService.deflactor` y llega hasta la UI por dos
caminos: `SenalCompra.confianzaDeflactor` (badge de producto) y
`GET /api/recomendacion` (campos `confianza` + `diasExtrapolados`). Serie
vacía → `Deflactor.NEUTRO` (`factor=1.0`, `SIN_DATOS`), nunca una tasa
hardcodeada — los `3.5%`/`150% interanual` de 2024 que `InflacionService`
servía indistinguibles de un dato real ya no existen en `main/`. En el
frontend, `IndicadorIndices` (montado en `Topbar`) muestra la confianza: `≈`,
"Estimada" y borde punteado para `extrapolado`; con `sin_datos` no dibuja esa parte.

`GET /api/inflacion` no existe más; es `GET /api/indices`
(`{ ipc: ResumenIndice, usd: ResumenIndice, actualizado }`) — contrato completo
en [`docs/API_REFERENCE.md`](./API_REFERENCE.md).

### Frontend: layout

**`grid` sin `grid-cols-*` sale en dos columnas, en cualquier ancho.**
`styles.css` tiene una clase global legacy `.grid` (`repeat(2, 1fr)`, con variantes
por media query) que le gana a la utilidad de Tailwind del mismo nombre. El
gráfico de rendimiento de `/pcs` salía en dos columnas a 390px y desbordaba
horizontalmente; jsdom no lo ve. O se fijan las columnas explícitas
(`grid-cols-[...]`, como la grilla de picks), o la base es `flex flex-col` y la
grilla entra con `md:grid` (la clase `md:grid` no matchea `.grid`). Los hijos de
una grilla con texto `truncate` necesitan `min-w-0`.

**Un `<fieldset>` con `display: flex` no le pasa su `height` a los hijos.** Las barras del panel de
inflación medían 0px con `height: %` adentro de un fieldset de 60px: estaban en el DOM, tomaban foco
y los tests pasaban, pero no se veían. La altura va en el hijo (`.idx-col`). Parecido:
`grid-area: x` en un grid que no define esa área inventa una columna y manda el bloque al costado.

**La escala de spacing de Tailwind está duplicada: `gap-2` son 16px, no 8px.**
`tailwind.config.js` redefine `spacing` 1–6 en pasos de 8px (`p-3` = 24px,
`h-5` = 40px); las fracciones (`1.5`, `2.5`) y los valores ≥ 7 siguen siendo los
de Tailwind. Código escrito "a ojo" con la escala estándar sale el doble de
aireado: en el `/splash` v2 un campo de 121px con `px-3 gap-2` dejaba 9px al
`<input>` de precio, que no mostraba el valor. jsdom no lo ve. Para medidas
finas, `gap-[8px]`/`px-[12px]`.

**El selector de suplementos scrollea adentro de su tarjeta, y el header fijo
depende de un `bg-s1` que no se ve.** Con 43 subtipos, dejar crecer el picker
empuja presupuesto, botón y resultados abajo de todo — en un teléfono son ~1000px
de chips que hay que recorrer de nuevo en cada "Regenerar". `SuplementosPanel` le
pasa `max-h-[min(56vh,440px)] overflow-y-auto bg-s1` y `stickySelected`.
Ese `bg-s1` **no es decorativo**: la fila "Seleccionados" usa `bg-inherit`, que
hereda el color **computado** del padre, así que sin fondo propio en esa raíz
resuelve a transparente y los chips pasan por debajo a la vista. `stickySelected`
es opt-in en `MultiSelectTags` por la misma razón: un `sticky` sin contenedor con
scroll se pega al viewport de la página, que no es lo que nadie quiere.

**El picker de categorías del outfit scrollea adentro de su tarjeta, y sus chips
tienen que ser únicos entre grupos.** `OutfitsPanel` usa el mismo
`MultiSelectTags` que el armador de suplementos, con `stickySelected` y
`max-h-[min(56vh,440px)] overflow-y-auto bg-s1`. Antes eran cuatro acordeones
colapsables, que cambiaban un problema por otro: colapsados no se veía qué estaba
seleccionado sin abrir cada grupo; expandidos, 43 chips empujaban presupuesto,
botón y outfit abajo del fold. Medido en un viewport de 430×860: 693px de
contenido dentro de 440px de picker, y la página **no** scrollea.

Dos cosas que se rompen en silencio si se tocan:

- **`bg-s1` va en el picker, no sólo en la tarjeta.** La fila "Seleccionados" usa
  `bg-inherit`, que hereda el color **computado** del padre: sin fondo propio en
  esa raíz resuelve a transparente y los chips se ven pasar por debajo. Verificado
  con `getComputedStyle`: tiene que dar un color, no `rgba(0,0,0,0)`.
- **Repetir una animación cambiando la `key` reemplaza el nodo que está bajo el mouse.** Se pierde
  `pointerleave` (el menú quedaba abierto) y vuelve a dispararse `pointerenter` (la animación se
  reiniciaba en bucle). Lo que se remonta lleva `pointer-events: none`, como `.nav-escena`. jsdom no
  lo ve: se prueba moviendo el mouse en un browser.
- **`MultiSelectTags` anima con `layoutId={tag}`**, que exige que cada tag esté
  montado en **exactamente un** lugar. `PICKER_GROUPS` se **deriva** de
  `BUILDER_GROUPS` en vez de escribirse a mano, y hoy ninguna categoría se repite
  entre grupos. Duplicar una rompe el invariante sin error: el síntoma es un chip
  que deja de animar. Los dos `OutfitPanel` (gym/casual) no colisionan porque la
  barra de tabs monta uno solo (`tab === 'outfit' && ...`).

### Docker

**Docker:**
- `VITE_API_BASE_URL` es **build-time** (Vite lo hornea en el bundle) → cambiarlo exige `docker compose up --build`.
- En `DATABASE_URL` el host es **`postgres`** (nombre del servicio), no `localhost`.
- Triángulo que tiene que cerrar: `APP_CORS_ALLOWED_ORIGINS` (`:8080`) ↔ `VITE_API_BASE_URL` (`:3000`) ↔ los port mappings.
- `pgdata`/`models`/`logs` son volúmenes nombrados → sobreviven a `docker compose down`.
- Backend y frontend corren sin root: el backend como `pwuser` (uid 1000), nginx como uid 101 escuchando en **8080** adentro del contenedor. Un volumen `models`/`logs` creado por un backend viejo (root) lo corrige solo el one-shot `volume-permissions` de compose antes de cada arranque; fuera de compose (`docker run` a mano) hay que hacer ese `chown 1000:1000` uno mismo.
- Sin Docker en el sandbox de dev: el smoke real se valida en CI (`.github/workflows/docker-smoke.yml`).

**Grafana (opcional, `scripts/observability.sh`):**
- Va en `docker-compose.observability.yml`, **no** como profile de `docker-compose.yml`: compose interpola todos los servicios del archivo, elegidos o no, así que un profile ahí exige `AUTH_JWT_SECRET` y compañía sólo para levantar Grafana.
- Sus claves van en `observability/grafana.env`, no en el `.env` raíz: el CLI regenera ese con `--force` y tira las keys que no conoce.
- En Docker Engine de Linux (sin Desktop) `host.docker.internal` es el gateway del bridge (`172.17.0.1`) y un Postgres publicado en `127.0.0.1` no se ve desde ahí. El script lo detecta y agrega `observability/compose.host-network.yml`. Síntoma si se saltea: `grafana-db-init` sale con `Postgres no responde en host.docker.internal:5432`.
- `GF_SECURITY_ADMIN_PASSWORD` se lee **sólo en el primer arranque**; después la clave vive en el volumen. Cambiarla en `grafana.env` no hace nada sin `observability.sh reset-admin`.
- Los dashboards se aprovisionan desde el repo con `allowUiUpdates: false`: lo que edites en la UI se pierde al reiniciar. Exportá el JSON y pisá `observability/grafana/dashboards/*.json`.
- **Desde `Ejecutar_instalar.sh` es opt-in por archivo, no por pregunta:** el paso `[GF]` corre sólo si existe `observability/grafana.env`, o sea después de un primer `scripts/observability.sh up` a mano. Marca `_tools/grafana.owned` y el CLI hace `down` al salir; un Grafana que no levantó el instalador no lo apaga nadie. La clave nunca la imprime el instalador (descarta el stdout de `up`): sólo el verbo `grafana`, en pantalla.
- `grafana_ro` lee una lista blanca de tablas (`observability/postgres/grafana-readonly.sql`), nunca `usuario` ni tokens. Un panel sobre una tabla nueva falla con `permission denied` hasta agregarla ahí; `tests/observability` lo atrapa.

---
