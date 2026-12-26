# Sitios configurados

> Tabla de sitios, plataformas, rubros y detección de plataforma. Movido desde `CLAUDE.md` (2026-09-28), que pasó a ser sólo índice.

## Sitios configurados (`config.properties`)

**Marca propia (`sitio.monomarca`, V52).** En una tienda de marca propia la
marca *es* la tienda: `NormalizerService` le pone `marca = sitio.nombre` tal
cual (`Monkyforce`, `Mmartinez`), por encima de cualquier match de
`BrandExtractor`. Sin eso la marca queda NULL (V19 abstiene) y la tienda no
aparece en `/marcas` ni en la búsqueda. Un sitio nuevo de marca propia necesita
el flag **y** su nombre en la tabla `marca` (FK; si falta, el upsert dice
`"0 nuevos"`). Hoy: freres, fuark, mmartinez, monkyforce, harvey, bulks,
bullbenny, batuk, tussy, foreverbstrd, forever, fursten, barnes, vcp, eldon,
midway, inpro, flowin, vayzenhome, mrplacadeco, ambiancedeco, baesics, ayrun, oneplaceworld,
burtonargentina, kingofthekongo, equus, kevingston, laspepas, underarmour, nike, samsung, tazasrayuela, flint, ena, lufit. Zentra **no**:
revende el catálogo de INPRO.

| Sitio | Plataforma | Rubro | Notas |
|-------|-----------|-------|-------|
| freres, vcp, forever | Shopify | moda | `forever` está en el name-set SHOPIFY desde 2026-07-14 (antes caía a TN y daba 0 productos) |
| foreverbstrd | Tiendanube | moda | `/collections/all` (URL estilo Shopify) pasó a dar 404; catálogo real en `/productos/`. Es TN real — **NO** agregarlo al name-set |
| harvey | Tiendanube | moda | Única con `urls_extra` (outlet `otras-temporadas1`, pagina con `?page=N`; `?mpage=N` no pagina — el server ignora el parámetro y sirve siempre la misma página) |
| midway, batuk, tussy, bulks, bullbenny, barnes, eldon | Tiendanube | moda | Batuk+Huoky misma tienda (huoky comentado) |
| fuark | Tiendanube | gym | `gymrat` sale de `SiteClassification.GYM_SITIOS` (Java), no de una columna de `sitio` |
| fursten | Shopify (desde `V137`, 2026-11-24) | gym | Antes Tiendanube: `www.fursten.com.ar/productos/` redirige (301, `canonical_host_redirection`) a `fursten.com.ar`, que es Shopify (`cdn.shopify.com`, `Shopify.theme`). URL de config `https://fursten.com.ar/`, sin `urls_extra`. Las filas viejas de Tiendanube **no** se mapean a los handles nuevos (los slugs traen sufijos al azar: sería adivinar): las retira el barrido de la primera corrida Shopify exitosa y su historial de precios queda en ellas. `/products.json` contestó `429` (`Retry-After: 60`) a curl pelado el 2026-11-24, así que el parseo contra la tienda real **no se verificó en vivo**. `gymrat` y monomarca salen de `SiteClassification` y de `sitio.monomarca`, no de la plataforma |
| baesics | Shopify | gym | Marca propia. **56 productos**, todos en la página 1 de `/products.json` (medido 2026-10-27). Sólo fila de seed (`V54`) + `GYM_SITIOS`. curl pelado recibe `429 local_rate_limited`; Playwright no |
| ayrun | Tiendanube | gym | Marca propia, toda de mujer. **151 productos** en 13 páginas de 12 de `/productos/?page=N` (medido 2026-11-12). Seed `V98` + `GYM_SITIOS` + `GENERO_FIJO_POR_SITIO` (`mujer`): los nombres no dicen género. "Total look …" es `Conjunto` y "Biker …" es `Calza` por keyword; "IMPULSE Force" queda en `Otros` (el nombre no nombra la prenda) |
| lufit | Tiendanube | gym | Marca propia, toda de mujer. **532 productos** (539 publicados menos 7 gift cards) en 9 páginas de 60 de `/productos/` (medido 2026-12-26), 2:49 con la máquina cargada: cada página pesa ~4 MB. La API de TN da 404 y entra el extractor DOM, sin talles ni stock. Seed `V181` + `GYM_SITIOS` + `GENERO_FIJO_POR_SITIO` (`mujer`). "Catsuit" es `Traje Deportivo` y "Set seamless" es `Conjunto` |
| hadriatica | Tiendanube (page propia, `HadriaticaPage`, plataforma `hadriatica` desde `V76`) | juguetes (`rubro_por_defecto` = juguetes) | Videojuegos, consolas, figuras, peluches y TCG. La API pública de TN da 404, así que `TiendanubePage` corre su extractor JS; `/productos/?page=N` pagina de a 12 (~486 páginas, **~5.830 productos**, el sitemap dice 5.823; medido 2026-11-09). **`max_paginas=520`**: el default de `TiendanubePage` (60) dejaría afuera ~88 % del catálogo. El listado llega renderizado del server, así que la page se saltea el scroll + 1 s de espera de la base: medido 2026-11-09, ~4,6 s/página (2090 s la corrida) → ~1,8 s/página. ~50 % de lo listado está sin stock (`"available":false`): el extractor JS no lee ese dato (ver [Señal de stock por sitio](#señal-de-stock-por-sitio)), así que esas filas quedan en `desconocido`, no `sin_stock`. Sin `rubro_forzado`: `Consola`/`Videojuego` salen `tecnologia`, `Figura Coleccionable`/`Peluche`/`Juego de Mesa` `juguetes`, `Libro` (sub-categoría `Manga`) `libros`, y lo que ninguna keyword nombra (merch) cae en `Otros` → `juguetes` por el default. Seed en `V74`. Fuera de alcance: una page propia que use la categoría del sitio como `raw` (rescataría el manga sin editorial ni serie conocida), leer el stock del listado |
| blinktrash | Tiendanube | juguetes (`rubro_por_defecto` = juguetes) | Figuras, model kits, Playmobil, autos a escala y TCG. El dominio lleva doble `h` (`blinktrashh.com.ar`). **896 productos** en 19 páginas de 48 de `/productos/?page=N` (medido 2026-12-26). La API de TN da 404 y entra el extractor DOM, sin stock. Seed `V182`. La categoría sale de la línea o de franquicia + fabricante (`LineasDeJuguetesClassifier`) |
| monkyforce | Monkyforce (propio) | gym | Su API de Tiendanube contesta HTML → siempre cae al DOM. Los nombres no dicen la prenda ni el género ("Never Give Up", "Soft Gear"), pero las colecciones sí: `MonkyforcePage` scrapea primero 12 colecciones `/indumentaria/…` (hombre) e `/indumentaria-mujer/…` (mujer) y manda genero + categoria crudos como pista, y después `/productos/` para lo que falte (dedup por url, gana la copia con pista). La pista sólo cuenta cuando el nombre calla: `GenderResolver` y `CategoryClassifier` la usan de fallback |
| entreno | Tiendanube | suplementos | **~636 productos**: 53 páginas de 12, la 54 devuelve 0 (medido 2026-08-20). Hasta el tope configurable rendía ~313 — el techo de 25 páginas cortaba a la mitad, en silencio. El scroll infinito corre **sólo** en `/productos/` pelado y se **apaga** con `?page=N` en la URL, así que lo que pagina de verdad es `?page=N`; `?mpage=N` es marcador client-side y no pagina nada en el HTML crudo. No tiene links de pager en el DOM: llega a la página 2 por el fallback que construye la URL |
| morashop | Morashop (Tiendanube, page propia) | suplementos | Competidor directo de entreno, ~510 productos crudos en 12 categorías hoja. **NO es plataforma `tiendanube`** aunque la tienda lo sea: el extractor compartido le sirve tal cual, pero necesita page propia porque **no tiene URL de catálogo**. `/productos/` es una landing del tema con CERO productos y `/suplementos/` es un índice, también cero — apuntar a cualquiera de las dos da 0 en silencio (la clase de bug que cerró `V24`). `MorashopPage` descubre las hojas del landing en runtime y **tira `MorashopDiscoveryException`** si no encuentra ninguna. La API REST de TN da 404 acá, pero además está **apagada a propósito** (`usaApi()=false`): devuelve la tienda entera sin filtro por sección, y morashop además vende supermercado, electro-hogar y bodega, rubros que no tienen valor en el dominio. Sólo se crawlea `/suplementos/` |
| sporting | VTEX | deportes | ~7150 productos (2026-09-28); la API Legacy corta en ~2550 por consulta, se parte por categoría (ver `ADD_SCRAPER.md` → Caso 3) |
| easy | VTEX | mixto (`rubro_por_defecto` = construccion) | Home center entero: **26.363 productos activos** en 14:28 (2026-11-05), de 26.769 en el header `resources` el día anterior, menos 377 de 12 nodos de servicios, que no se scrapean. 606 nodos en `sitio_categoria`, 323 con categoría curada. Cobertura `categoria != Otros`: 94,93 %. Sin `rubro_forzado`: el rubro sale de la categoría |
| vaypol, city | Vaypol (Rails SSR custom) | deportes | |
| dcshoes | WooCommerce | moda | |
| notebookspro | WooCommerce (tema Flatsome) | tecnologia | Notebooks, monitores y mini PC. **117 productos** en 7 páginas de 18 del archivo `/productos/` (medido 2026-11-03; la Store API dice 133, el resto está oculto del catálogo). `/tienda/` **no** es la tienda: es una página de WordPress (`page-id-5137`) con un shortcode de 8 productos fijos y sin paginación, y era la primera candidata de `detectarShopUrl` — rendía 8 en silencio. Ahora gana la candidata con `body.post-type-archive-product`, y la primera con tarjetas queda de respaldo. Flatsome arma las tarjetas como `div.type-product`, no `li.product`. Los nombres no dicen "notebook" ("HP VICTUS 15-FA2013DX – i5 – SSD 512 GB – 15.6″"): `CategoryClassifier.esFormaDeNotebook` los reconoce por diagonal de 10–18.x pulgadas + almacenamiento. Sólo fila de seed (`V61`) |
| fullh4rd | Scraper propio (`FullH4rdPage`) | tecnologia | Hardware/PC. Rediseño del sitio (2026-09-28): `/productos?page=N` lista el catálogo ENTERO como `article.results-card` — **1918 productos**, 12/página, p160 trae 10, p161 trae 0. `price-current` es el precio, `price-list` el de lista (precioOriginal sólo si es mayor). `meta` es la categoría. `curl` da 403 acá y **desde 2026-10-08 el dominio entero responde 403 con challenge de Cloudflare** (`cf-mitigated: challenge`; marcadores `challenge-platform`, `__cf_chl`, `<title>Just a moment...</title>`), así que Playwright pelado tampoco entra: el sitio está marcado `sitio.fullh4rd.cloudflare=true` y `BaseScraper` resuelve **un** clearance por run vía FlareSolverr (`scraper.flaresolverr.url`, o `SCRAPER_FLARESOLVERR_URL` en Docker; en la instalación POSIX lo levanta `Ejecutar_instalar.sh` como el contenedor `fashion-scraper-flaresolverr`, salir del CLI lo apaga y `start` lo vuelve a levantar, salvo uno que ya respondía en 8191 antes del instalador) y replica la cookie `cf_clearance` + el UA que la ganó en su propio contexto de Playwright — mismo NAT saliente, la atadura por IP se mantiene. Medido 2026-10-12: **1869 de 1890** productos en un run real con el bypass. Sin solver (o con el challenge sin resolver) el run corta con `CloudflareBlockedException` y un mensaje explícito, nunca con un "0 productos" silencioso. Flujo completo en [Sitios detrás de Cloudflare](#sitios-detrás-de-cloudflare). Sirve el `src` del listado **root-relative** (`/img/productos/{cat}/{slug}-0.jpg`) — se absolutiza con `ImageUrl` como cualquier otro. Reemplaza el viejo árbol `/cat/supra/{id}/{name}/{page}` con `FH_CATS` hardcodeado (perdía CPUs, motherboards, fuentes) que ya no matcheaba el markup en vivo. Las cuotas por producto no están en el listado: se leen en vivo de la página de detalle (`FullH4rdFinanciacion`, `GET /api/producto/{key}/financiacion`) |
| maximus | Scraper propio (API session-gated) | tecnologia | URL: `/Productos/{Slug}/maximus.aspx?/CAT={id}/SCAT=-1/M=-1/OR=1/PAGE={p}/` (el `{Slug}` es cosmético, sólo `CAT=` rutea — confirmado en vivo). Productos vía `POST /wfmWebSite2.aspx/wsNRW_Script` **desde adentro de la página ya navegada** — un cookie-less call responde HTTP 200 con `{"d":"-2, Módulo GlobalBluePoint© GBPScripts NO ADQUIRIDO."}` (el gate no se detecta por status code). `parseMaximusPayload` **lanza** `MaximusPayloadException` ante esa forma en vez de devolver una categoría vacía silenciosa — se propaga sin atrapar hasta `BaseScraper.ejecutar`. La API no trae un campo de imagen, pero sí `item_code4web`: la imagen es `{base}/Temp/App_WebSite/App_PictureFiles/Items/{item_code4web}_600.jpg` (HEAD 200 en 121/121, CAT 48/56/68/3/10, 2026-08-15). Sin código → abstención. **745 productos** en un run real de sitio completo (2026-08-13): 73 categorías descubiertas del nav, 1122 únicos, 745 dentro de `precio.maximo` |
| compragamer | Scraper propio (feed JSON) | tecnologia | Lee `static.compragamer.com/productos` directo (1389 items, sin auth, sin paginar) — no scrapea el DOM de la SPA Angular. **650 productos** en un run real tras filtrar por bandas de precio (2026-08-13; entonces también se descartaba lo sin stock, hoy se guarda marcado `sin_stock`, así que el conteo sube). Dos claves del feed hay que reconstruirlas, no usarlas crudas: la imagen es `imagenes.compragamer.com/productos/compragamer_Imganen_general_{imagenes[].nombre}.jpg` (el typo `Imganen` es de ellos; sin el prefijo, el bucket S3 da `403 AccessDenied`), y la URL de producto es `/producto/{slug}_{id}` — el router de la SPA rutea por el sufijo `_{id}` y manda `/producto/{id}` pelado al home |
| rockethard | Qloud (propio, multi-tienda) | tecnologia | Server-rendered, `?page=N`. **503 productos** en un run real de sitio completo con las bandas de precio de producción (2026-08-13) tras registrarlo — nunca había tenido fila en `sitio` ni entrada en `config.properties`. `/productos` es 404 confirmado, nunca usar esa ruta |
| venex | osCommerce (propio) | tecnologia | Descubrimiento en dos niveles: categoría top → sub-categorías leaf en su landing (la landing muestra 12 productos no representativos, nunca se cuentan). `?page=N`, se detiene en página vacía **o** repetida — pasado el final real, Venex repite la última página en vez de devolver vacío. `page.content()` sirve el DOM re-serializado por Chromium (comillas dobles + entidad `&quot;`), no el HTML crudo del servidor (comillas simples) — el parser normaliza antes de matchear. El argumento de `enhancedClick` se lee **con Jackson**, no campo por campo con regex: los nombres traen la pulgada escapada (`15.6\"`) y un `"name":"([^"]*)"` se corta ahí y tira la card entera en silencio — medido en `/notebooks/`, eso costaba 20 de 47 productos únicos (2026-08-15). **1294 productos** en un run real de sitio completo (las 19 categorías top, 2026-08-13), sub-contado por esa pérdida. Una card con `label-no-stock` **y** precio 999999 se descarta: es el placeholder de Venex para algunos sin stock (bajas falsas de -99% en el historial, 2026-08); con stock, 999999 es un precio real (combos) y se guarda |
| inpro | Inpro (Tiendanube headless) | oficina | Sillas ergonómicas, standing desks, brazos de monitor, iluminación. **NO es plataforma `tiendanube`**: sirve los objetos crudos de la API de Tiendanube pero la vidriera es un Next.js propio en Vercel, y el storefront clásico no es alcanzable (`inpro.mitiendanube.com` redirige a *otra* tienda, `inproindumentaria.com.ar`; los slugs candidatos dan 410). El catálogo se lee del payload RSC (`self.__next_f`), no del DOM. Enumera por `/server-sitemap.xml` (106 productos, 16 categorías) → páginas de categoría (100 productos en 16 fetches) → los 6 handles que ninguna categoría mostró, de a uno. **101 productos** en una corrida real (2026-08-20); los 5 `pod-*` restantes son cabinas con `price: null`, se venden a consultar. El orden de las claves del JSON **no** es estable: en categoría el objeto abre con `id`, en producto con `name` — anclar en `{"id":` da 0 en la mitad de las superficies, en silencio |
| zentra | Tiendanube | oficina | Sillas ergonómicas y standing desks — mismo catálogo que INPRO, pero Tiendanube **clásico**, no headless: `[data-product-id]` en el DOM y el extractor compartido lo lee sin tocar nada. **44 productos, todos en UNA página** (medido 2026-08-26): `?page=2` sirve una página vacía, así que corta el chequeo de dos vacías seguidas. La imagen viene SÓLO en `data-srcset` — el `src` es un GIF base64 de lazy-load en 44/44 cards; el extractor ya prueba `data-srcset` primero y descarta base64/placeholder |
| mmartinez | Tiendanube | moda | Calzado. **37 productos de a 12 por página** (medido 2026-08-26); pagina con `?page=N` y `?mpage=N` devuelve la página 1 (marcador client-side, igual que entreno). Sus cards traen **seis** elementos de precio: el real, dos de descuento por transferencia, uno de cuota, un contenedor con todo concatenado y un `js-compare-price-display` **oculto que dice `$0`**. El extractor toma la primera HOJA que parsea a > 0, así que saltea el `$0` y agarra bien (12/12); ese `$0` además llega a `compare`, pero `PrecioParser` excluye el cero y devuelve `empty`, así que `precioOriginal` queda NULL y no fabrica un descuento contra cero |
| flowin | Shopify | oficina | Escritorios regulables y sillas ergonómicas. **8 productos**, todos en la página 1 de `/products.json` (medido 2026-10-08, 8/8 con foto). Sólo fila de seed (`V43`), sin código. Los dos combos escritorio + silla se clasifican `Silla` |
| armytech | PrestaShop (`PrestashopPage`) | tecnologia | Hardware/PC. `/2-productos` es la categoría raíz: pedida con `Accept: application/json` + `X-Requested-With: XMLHttpRequest` devuelve el JSON de listado de PrestaShop 1.7 (`products[]` + `pagination.pages_count`, 48 por página). **546 productos** en una corrida real (2026-10-08): 549 `total_items` menos 3 filas "Marca - X" con precio 0, que se descartan explícitamente porque `precio.minimo` es 0. 529/546 con foto: el resto trae `cover: false`, no `null`. Listado vacío → `PrestashopPayloadException` |
| gamerfactory | `GamerFactoryPage` | tecnologia | Hardware/PC y periféricos (SPA React propia, sin plataforma conocida detrás). El catálogo sale de la API pública `core.gamerfactory.com.ar/products/search`: **una sola petición** con `perPage=1000` devuelve los 828 productos (`{total, data[]}`); la page pagina sólo si llegan menos que `total` y **lanza** si al final faltan. `precio` = `price.special.ARS` (el precio de transferencia, ~12 % bajo `price.list.ARS`, que es el de tarjeta en 1 pago); `precioOriginal` sólo si `special.strikethrough > special.ARS` (171 de 828 en la captura 2026-10-10) — lista vs. especial es un medio de pago, no un descuento. URL `/producto/<slug>`, foto `images[0].url`, marca de `brand`. No filtra por `type`: clasifica `CategoryClassifier`. Payload vacío o malformado → `GamerFactoryPayloadException`, nunca 0 en silencio |
| mrplacadeco, vayzenhome | Tiendanube | construccion | Revestimientos autoadhesivos (placas, vinilos, pisos, plantas artificiales). ~23 y ~42 productos (2026-10-13). Sólo fila de seed (`V45`) |
| ambiancedeco | Tiendanube (page propia, `AmbiancedecoPage`) | hogar | Se scrapea entero: ~108 productos, ~90 textiles de hogar y ~17 revestimientos. El rubro forzado es `hogar`, pero `RubroResolver` manda cada revestimiento a `construccion` por su categoría (`V45`). La page propia existe porque en `?page=2` el primer `a[href*='page=']` es el link de la página actual y el genérico navegaba a p3 como p2 (perdía 8 productos); sobreescribe `nextPageUrl` (`V46`) |
| tazasrayuela | `EmpretiendaPage` (plataforma `empretienda`, `V177`) | hogar (`rubro_forzado`, `monomarca`) | Mates, tazas, cerámica y accesorios materos de marca propia. `/v4/product` entrega 12 por página con sesión y CSRF; se combinan `categorias_flatten[].c_link_full` y `p_link` para las URLs (el slug solo da 404). Scrape real (2026-12-17): **161 productos**, 161 con foto, **98 con stock y 63 sin stock**, sin desconocidos ni truncamiento. Precio promocional y original por producto/variante; entre las variantes con stock gana la más barata. Los nombres no dicen qué es ("Criollo - Purma") y por nombre solo 120 de 161 caían en `Otros`, así que la hoja curada gana (`SITIOS_DONDE_LA_HOJA_GANA`, 16 hojas): **131 en `Bazar / Mate y Accesorios`**, 19 en el resto de `Bazar`, 6 en `Termo y Botella` y 5 en `Otros` (las escarapelas, hoja sin mapear a propósito). Seed, vocabulario y marca en `V177` |
| dellorean | Tiendanube | mixto (`rubro_por_defecto = tecnologia`) | De todo un poco: escritorios eléctricos y sillas, cámaras de acción, cargadores, auriculares, cafeteras, gazebos, estatuas Iron Studios. Sólo fila de seed (`V75`), sin código. `/productos/` dice 244 productos de a 12 y `?page=N` pagina de verdad (la 22 viene vacía); la API REST de TN da 404 y entra el extractor DOM. Corrida real 2026-11-09: **287 cards → 239 productos únicos**, 287/287 con foto, ~5 min. Sin `rubro_forzado`: `RubroResolver` manda escritorios y sillas a `oficina`, electrodomésticos y gazebos a `hogar`; el 54 % (130/239) cae en categoría `Otros` |
| elmundodeljuguete | VTEX | mixto (`rubro_por_defecto = juguetes`) | Juguetes (~8.275 productos con stock según el header `resources`, 2026-11-09) más una cola no juguete: blanquería, calzado, marroquinería, bazar. Ninguna categoría de primer nivel supera la ventana Legacy (la mayor, Figuras de Acción y Muñecos, ~1.000), así que no hay que partir. Sin código propio: seed `V77` y mapeo curado de 66 de las 99 hojas en `V78` y de las 30 restantes en `V79` (sin categorías nuevas; sólo quedan afuera las gift cards y `Bolsas`). Fuera del scrape: las gift cards (`Gift Card`, `giftcards` y su hijo, en cualquier sitio VTEX) y el nodo `Bolsas` (shopping bags de la tienda; sólo en este sitio). Precedencia propia: si la hoja mapea a una categoría de juguetes (`Juguete`, `Peluche`, `Juego de Mesa`, `Figura Coleccionable`, `Cama Elástica`) gana sobre el nombre (que leía "Set de bloques" como `Conjunto`, "con vestido" como `Vestido`); hojas no-juguete o sin mapear, nombre primero (`NormalizerService`). Todo producto del sitio es `genero = 'infantil'` (`NormalizerService`, filas viejas en `V80`): así queda fuera de armadores, feed y de los picks de los demás rubros; en picks, el rubro `juguetes` está exento del veto `infantil` (`MarcasPicksView`). El nombre de sitio es `Elmundodeljuguete` |
| oneplaceworld | Tiendanube | moda | Indumentaria y accesorios de viaje, marca propia. `/productos/` lista **71, de a 12** (6 páginas, medido 2026-11-10). Sin tope extra: el default de 60 páginas alcanza. Hamacas y "COMBO …" (kits de prendas) se clasifican `Otros` por sitio (`NormalizerService.PALABRAS_OTROS_POR_SITIO`, palabra completa): una hamaca en general es `Reposera y Hamaca`, válida en sitios de hogar. Seed `V86` |
| burtonargentina | Tiendanube | moda | Indumentaria y equipo de snowboard (tablas, fijaciones, botas, cascos, antiparras `Anon`), marca propia. `/productos/` lista **291, de a 50** (6 páginas); el sitemap nombra 559 URLs de producto (el resto no aparece en el listado, medido 2026-11-10). El género sale de las secciones `/hombre/` `/mujer/` y del nombre. Todo lo de nieve lleva `deporte = 'snowboard'` (`V85`). Seed `V86` |
| kingofthekongo | Tiendanube | moda | Indumentaria, marca propia; tienda multipaís, la raíz es AR. `/productos/` lista **345, de a 12** (29 páginas). Las **gift cards** (`GIFT CARD 50K`…) no se scrapean: `TiendanubePage.esGiftCard` (dos palabras, así "Polo Gift Off White" sigue siendo una remera). Las tote bags se clasifican `Otros` por sitio (`PALABRAS_OTROS_POR_SITIO`, palabra `tote`); en otras tiendas un tote es un `Bolso` legítimo. Seed `V86` |
| equus | VTEX | moda | Indumentaria de hombre, marca propia: **todo el sitio es `genero = 'hombre'`** (`NormalizerService.GENERO_FIJO_POR_SITIO`). La API Legacy reporta 2187; `Outlet` (1281) repite las categorías de `CATEGORÍAS` (904) y `VtexPage` deduplica por URL. El nodo `prueba` (y su hijo `testingids`) es un tag de prueba pegado a 152 productos que también viven en categorías reales: va en `ServicioPorNombreDeCategoria.NODOS_EXCLUIDOS_POR_SITIO`. Seed `V86` |
| underarmour | VTEX | moda (gym) | Tienda oficial, marca propia (`marca = 'Under Armour'`, `GYM_PICKS_MARCAS`). **394 productos** (header `resources`, 2026-11-12); `tree/3` = Indumentaria (12), Calzado (6), Accesorios (8) bajo una raíz `UnderArmour`. Entra sin ventana: 394 < `VENTANA_LEGACY`. Seed `V95` |
| nike | VTEX | moda (deportes) | Tienda oficial, marca propia (`marca = 'Nike'`). **2804 productos** (2026-11-12), más que `VENTANA_LEGACY` (~2500): se parte por el árbol. Cloudflare WAF: `page.request()` y curl reciben **403 "Attention Required"** (un bloqueo, sin `cf-mitigated`: no es el Caso 9), pero el `fetch` dentro de la página ya cargada da 206. `VtexPage` cae a ese `fetch` en el primer 403 y sigue así toda la corrida (sin flag por sitio); 403 también por `fetch` corta la corrida con error. Ráfagas seguidas dan 429 (se reintenta). Seed `V95` |
| arredo | VTEX | hogar (`rubro_por_defecto`) | Ropa de cama, baño, cocina y decoración. **589 productos** (header `resources` y scrape real, 2026-11-19, 50 s). Las hojas con productos se curan en `sitio_categoria` (36, `V104`); `NormalizerService.SITIOS_SOLO_HOGAR` hace que un nombre que no da una categoría de hogar (`Set x4 Individuales` → `Conjunto`, `Tejido` → `Sweater`) ceda ante la hoja. `categoria != Otros` 89,0 % → 97,6 %; `Batas` queda en `Otros` (sin categoría de hogar canónica). Seed `V104` |
| sportline | VTEX | deportes / moda (sin forzar) | Retail multimarca: calzado, indumentaria y accesorios deportivos. **6918 productos** en un scrape real (2026-11-19, 11,5 min; 6915 en el header). `tree/3` repite cada hoja bajo MUJER / HOMBRE / NIÑOS / UNISEX. Rubro por categoría: 6662 `indumentaria`, 235 `deporte`. Las 90 hojas `ACCESORIOS` (protectores, palos de hockey, raquetas, sogas, tapis) se curan en `V105`: `Otros` 110 → 8; las 8 de `ROPA INTERIOR` salen `Calzoncillos` (nombre al frente + género, y la hoja en `V111`) → 0. Fugas del clasificador compartido, sin tocar: `Kit` en el nombre (`Pantalón adidas Kit`) da `Conjunto` (~40 filas), `Knit` da `Sweater`, `Lamp` da `Iluminación`, `Cookie`/`Maple` dan `Alimentos` (2 filas en rubro `suplementos`). Seed `V105` |
| dexter | `SfccPage` (plataforma `sfcc`, `V121`) | deportes / moda (sin forzar) | Retail deportivo multimarca (adidas, Puma, Nike, Topper, Lotto, Atomik...): calzado, indumentaria y accesorios de fútbol, running, training, natación, pádel, hockey. **9.941 productos** en un scrape real (2026-11-20, 77 s), los que anuncia `Search-Show`. Sin API ni JSON: el controlador `Search-UpdateGrid` sirve tarjetas, 100 por pedido, ordenadas por precio. Hoja = id de taxonomía del payload de tracking (93 % de las tarjetas); las 115 hojas de accesorios se curan en `V122`: `Otros` 307 → 21, `Conjunto` 397 → 99 (packs de medias). Rubros: 9.227 `indumentaria`, 599 `deporte`, 110 `hogar` (botellas, toallas). Fugas del clasificador compartido: `Zapatillas Asics Gel` (6 filas) y `Ciclista`/`Body`/`Tapabocas` quedan en `Otros`. Seed `V122` |
| moov | `SfccPage` (plataforma `sfcc`, `V121`) | moda urbana (sin forzar) | Mismo grupo y misma tienda SFCC que Dexter, más urbana: zapatillas, indumentaria, mochilas, gorras y medias de Nike, adidas, Puma, Converse, Fila. **3.614 productos** en un scrape real (2026-11-20, 39 s). 27 hojas de accesorios curadas en `V123`: `Otros` 50 → 6, `Conjunto` 111 → 19. Rubros: 3.597 `indumentaria`. Seed `V123` |
| macstation | `OdooPage` (plataforma `odoo`, `V124`) | tecnología (`rubro_por_defecto`; el iPhone y sus accesorios son `celulares`, `V140`) | Revendedor Apple (Mac, iPad, iPhone, Watch, AirPods) con accesorios de terceros (fundas, cables, mochilas), sobre **Odoo `website_sale`**. `/shop/page/N`, 20 tarjetas por página, 47 páginas, HTTP plano sin Cloudflare. Scrape real (2026-11-20, 67 s) **932 tarjetas, 930 productos**: `10% / 20% de descuento tarjeta de crédito` son dos "productos" de $1,21 que se descartan. El listado no trae categoría: decide el nombre (`EcosistemaAppleClassifier`: los equipos por su modelo, `iPad` Tablet, `AirPods` Auricular, `Apple Watch` Reloj, `iMac` PC, `Mac mini` Mini PC; `AccesorioSueltoClassifier`: fundas de iPhone sin la palabra). **Lo que se vende para un equipo de Apple es `Accesorio Apple`** (`V127`): 238 filas, sub `iPad` 98 (también el Apple Pencil), `Apple Watch` 81 (las correas y fundas "para caja de 44 mm"), `MacBook` 41, `AirPods` 14, 4 de AirTag sin sub; los accesorios de iPhone siguen en `Celular`. **`categoria != Otros` 57,6 % → 73,4 % → 91,5 %**; rubros 920 `tecnologia`, 9 `indumentaria` (8 mochilas de notebook: `Mochila` es categoría de moda en todas las tiendas tech; 1 mochila Targus leída como `Zapatilla Running`), 1 `hogar`; antes 35 `indumentaria` (`Jean`/`Botas`/`Calza` salían de colores como "azul denim" en fundas de iPad y correas). Los 79 `Otros` que quedan: 45 cargadores/baterías/bases (sin categoría de cargador), 12 cables y adaptadores con la marca adelante, 22 sueltos (parlantes Marshall, maletines Thule, correas cruzadas de iPhone, Stylus). El sitio sí tiene árbol (`/shop/category/accesorios-accesorios-ipad-180`...), pero la tarjeta no dice a cuál pertenece: leerlo cuesta ~30 pedidos de categoría y las keywords ya resuelven lo que el árbol resolvería. Logo blanco (`LOGOS_SOBRE_OSCURO`). Seed `V125` |
| gentech | `OdooPage` (plataforma `odoo`, `V124`) | suplementos (`rubro_por_defecto`, `monomarca`) | Marca propia de suplementos (GenTech / AFA) sobre **Odoo `website_sale`**, otro tema que Macstation. `/shop/page/N`, 21 tarjetas por página, 3 páginas (21 + 21 + 3): scrape real (2026-11-20, 3 s) **45 productos**. Sin `Accept-Language` el sitio redirige a `/en/shop` y formatea `43,900.00` (con es-AR: `105.900,00`); `OdooPage` lee los dos y quita el prefijo de idioma de la URL. `monomarca`: `marca = Gentech` en los 45 (los nombres dicen `Whey Protein AFA 1kg`). El nombre decide: keywords nuevas para lo que no dice el sustantivo (`Iron Gel`/`Energy Gel`, `Snack Bar`/`Iron Bar`, `Amino`, `Maxi Gain`, `Óxido Nítrico`, `ZMA`, `Ripped Max`, `Black Cuts`, `Crackers`). **`categoria != Otros` 60,0 % → 97,8 %** (queda `Low Carb`); rubros 44 `suplementos`, 1 `indumentaria` (el `Shaker`: `Accesorio Deportivo` es categoría de moda en todo el catálogo, 27 shakers más en otras tiendas). El sitio tiene árbol (`/shop/category/proteinas-188`, `aminoacidos-190`, `barras-y-snacks-193`...) pero las keywords ya cubren 44 de 45. Seed `V126` |
| flint | Tiendanube (page propia, `FlintPage`, plataforma `flint` desde `V179`) | suplementos (`rubro_por_defecto`, `monomarca`) | Marca propia. **16 productos** en 2 páginas de `/productos/` (medido 2026-12-26). La API de TN da 404 y entra el extractor DOM. Un script del tema acorta el nombre visible ("Proteína", sin sabor ni tamaño) y cambia las fotos por URLs `blob:`, que sólo existen en esa pestaña: `FlintPage` lee el nombre del `title` del link y la foto del JSON-LD de la tarjeta (el script también inyecta fotos de un host ajeno). `Flint` como marca sólo se reconoce en rubro `suplementos`: también es un router (GL.iNet Flint 2) y un color |
| ena | Shopify | suplementos (`rubro_por_defecto`, `monomarca`) | Marca propia (ENA Sport). **75 productos**, todos en la página 1 de `/products.json` (medido 2026-12-26), 13 s, con foto. Sólo fila de seed (`V180`). curl pelado recibe `429 local_rate_limited`; Playwright no. La ropa va a `indumentaria` por su categoría; las cajas y los combos sin sustantivo ("Combo Elite") quedan en `Otros` |
| samsung | VTEX | tecnología (`rubro_por_defecto`; los repuestos de electrodoméstico son `electrodomesticos`, `V139`; los celulares y sus accesorios son `celulares`, `V140`) | Tienda oficial, marca propia (`marca = 'Samsung'`, `monomarca`): celulares, tablets, relojes, TVs, monitores y electrodomésticos. El header dice 759 productos; un scrape real (2026-11-19, 30-46 s) trae **622**, de los que se descartan **169** de `Samsung Care` (garantías y planes, nodo excluido en `ServicioPorNombreDeCategoria`): **453 productos**. Va por `shop.samsung.com.ar`: `shop.samsung.com/ar/api` da la misma API, pero `VtexPage` arma las URLs con esquema y host y perdería el `/ar`. `Servicios DA` no se excluye (es un tag sobre electrodomésticos reales, pero ya cae en la regla compartida de servicios sólo si es la hoja). El árbol está curado (87 hojas, `V107`) y **la hoja gana sobre el nombre** (`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`), salvo que el nombre diga otro equipo (un `Galaxy Tab` en una serie de teléfonos sigue `Tablet`). Los accesorios de teléfono son `Celular` con sub (`Funda`, `Cargador`, `Cable`, `Repuesto`...). `categoria != Otros`: 33,0 % (702 filas, antes de `Celular` y la hoja) → 91,4 % (453 filas); 38 filas en `indumentaria` y 16 en `suplementos` → 0. Las correas de reloj quedan en `Reloj` (no hay categoría de accesorio de reloj). Logo: sólo hay un favicon de 32 px. Desde `V139` las 14 hojas de repuestos (`Accesorios` bajo Linea Hogar, `Repuesto de heladera`, `de aspiradora` y `de microondas`; 37 filas) van a `Pequeño Electrodoméstico` y su rubro es `electrodomesticos`; fundas de Tab, controles remotos, accesorios de The Freestyle y sensores siguen `Otros` en `tecnologia`. Seed `V107` |
| prestigio | VTEX | construcción (`rubro_por_defecto`, mixto) | Pinturas, pisos, griferías, herramientas, muebles, bazar y electrodomésticos, con algo de celulares, TVs y pádel. Header **2660**; un scrape real (2026-11-19, 90 s) trae 2662, de los que se descartan **175** del nodo `Colores` (muestras de color de pintura vendidas como producto: `Blancos Naturales - Shiitake`, `Pauline - Bryant`; `ServicioPorNombreDeCategoria`): **2487 productos**. El árbol está curado (97 hojas, `V108`) y la hoja gana sobre el nombre (`SITIOS_DONDE_LA_HOJA_GANA`): un `Procesador 400 W` de licuadora ya no es `CPU`. `categoria != Otros` 75,5 % (2662 filas) → 99,6 % (2487); 67 filas de pintura en `suplementos` (`Alimentos` por litros, arreglado en el clasificador) → 0, `indumentaria` 18 → 10 (bolsos y mochilas de pádel, `Paletas y Accesorios` queda sin mapear). Seed `V108` |
| naldo | VTEX | hogar (`rubro_por_defecto`, mixto) | Tienda por departamentos: electro y tecnología, pero también aberturas, colchones, muebles, neumáticos, motos, alimento de mascotas y cochecitos. Header **4328**; scrape real (2026-11-19, 187 s) **4307 productos**. Árbol curado (133 hojas, `V109`) y la hoja gana sobre el nombre; cada hoja toma la categoría que la domina salvo las curadas a mano (celulares y accesorios `Celular`, neumáticos `Accesorio de Auto`, alimento `Alimento para Mascota`, valijas `Bolso`). Cochecitos, cunas, butacas y motos van a `Otros` explícito (sin categoría canónica). `categoria != Otros` 78,8 % (clasificador previo) → 90,3 %; `indumentaria` 97 → 70 filas (valijas, mochilas y lentes). **Pregunta abierta**: el rubro por defecto es `hogar` y no `tecnologia` porque las 419 filas que ninguna categoría decide son neumáticos, motos, cochecitos y similares. Seed `V109` |
| cetrogar | VTEX | electrodomésticos (`rubro_por_defecto`, mixto; era `tecnologia` hasta `V139`) | Electrodomésticos, electrónica, muebles, colchones y blanquería (incluye productos Arredo). Header **6270**; scrape real (2026-11-19, 158 s) **6029 productos** (un producto de prueba, `GEO SIMULATION PRODUCT`, cuelga de `Garantias`: nodo excluido). Árbol curado (125 hojas, `V110`) y la hoja gana sobre el nombre. Rubro por categoría (antes de `V139`): 4314 `hogar` (electro y muebles), 1368 `tecnologia`; desde `V139` el electro es `electrodomesticos`, y lo que ninguna categoría decide también. `categoria != Otros` 89,2 % (654 `Otros`) → 97,1 % (177: cascos, internet satelital, nebulizadores, tensiómetros); `indumentaria` 122 → 61 (50 son merchandising Honda de la hoja `Indumentaria`). Seed `V110` |
| oncity | VTEX | hogar (`rubro_por_defecto`, mixto) | Tienda por departamentos: tecnología, electro, herramientas y pinturería, bazar y muebles, belleza (~7,4 mil filas), juguetes, mascotas, deportes, librería y bebés. Header **~50 mil**; scrape real (2026-11-19, 1.278 s = 21 min, el más largo) **49.854 productos**, de los que se descartan **2.149** del nodo `Supermercado` (espera al rubro `supermercado`, `ServicioPorNombreDeCategoria`): **47.705**. Árbol curado (325 hojas, `V114`) y la hoja gana sobre el nombre. `categoria != Otros` 67,6 % (clasificador previo, sin curar) → 91,9 %. **Huecos que siguen en `Otros`** (sin categoría canónica, preguntas abiertas): librería/arte (600 de 846), bebés (361 de 659), salud y equipamiento médico (346 de 605), higiene personal de belleza (bucal, femenina, afeitado: ~450). Seed `V114` |
| kevingston | `KevingstonPage` | moda | Indumentaria, marca propia. PHP propio, **no VTEX**: `POST /api/v1/products` (form, `X-Requested-With: XMLHttpRequest`), 36 por página, **1577 productos en 44 páginas** (medido 2026-11-10) con `category` vacío. Cada fila trae `idcategory` (1 hombre, 2 mujer, 7 outlet): 1 y 2 son el hint de género, el outlet queda a cargo del nombre. `image` es `null` en algunas filas: la foto sale del `data-src` del `html` de la tarjeta. Sólo `stock` explícito en 0 es `sin_stock` (la fila se guarda, ya no se descarta). Payload vacío o incompleto lanza `KevingstonPayloadException`. Plataforma nueva `kevingston` (`V87`) |
| laspepas | `MagentoPage` | moda (+ belleza) | Moda de mujer y marca propia, sobre **Magento 2** (primera tienda de esa plataforma). Listado renderizado en el server: `li.product-item-info`, 12 por página, `?p=N`; una página pasada el final no trae tarjetas. `/graphql` da 403 y `/rest/V1` 401: se lee el HTML. Siete catálogos (`ss27/ver-todo` ≈ 451, accesorios, carteras, cuero, jeans, zapatos y `ss27/pepas-mini`) con **≈ 840 productos distintos** (medido 2026-11-11): **el mismo producto sale bajo varias rutas**, así que `MagentoPage` deduplica por slug (último segmento de la URL) y se queda con la primera. Precio = `data-price-amount` del `finalPrice`; el `oldPrice` es `precioOriginal` sólo si es mayor. Género fijo `mujer` (`NormalizerService.GENERO_FIJO_POR_SITIO`), salvo la línea infantil (`/pepas-mini/` en la URL, o `para niñas/niños` en el nombre) que la página marca `infantil` y gana. No usa `mini` del nombre: hay `CARTERA … MINI` y `MINI FALDA` de adulto. Se excluye `/shop/pets` y los ítems con `GUAU` / `para perro(s)` en el nombre (se filtran 5 al listado general). Cero tarjetas en la primera página de un catálogo lanza `MagentoPayloadException`. Primer scrape real (2026-11-11): **836 productos**, 836 con foto, 26 con precio anterior, 350 s; género 802 mujer / 34 infantil; con `V92`, `Otros` baja de 144 a 15 (bijouterie 68, campera 19, camisa 18, bufanda 10, zapato 10) y las 3 fragancias son `Perfume` sin subcategoría. Plataforma nueva `magento` (`V91`) |
| somosrex | `MagentoPage` | construcción (`rubro_por_defecto`, mixto) | Ferretería, pinturería, electro, jardín e iluminación sobre **Magento 2**. 13 listados de departamento, 24 por página con `?p=N` y `max_paginas = 200` (pinturas pasa de 130 páginas); el precio sale de `data-price-type="defaultPromoPrice"` si no hay `finalPrice`. Scrape real (2026-11-20, 1.720 s) **4.584 productos**. Sin árbol curable (el listado no trae id de categoría): `SITIOS_SOLO_HOGAR_Y_OBRA` + keywords de pintura. `categoria != Otros` 75,3 % → 77,0 % → 87,9 % tras la pasada de taxonomía (`V115` documenta los grupos); sin `suplementos` espurio. Género vacío. Seed `V115` |
| sommiercenter | `MagentoPage` | hogar (`rubro_por_defecto`) | Colchones, sommiers, camas, almohadas y sábanas sobre **Magento 2**. 10 listados que se solapan (deduplica por slug), 25 por página. Scrape real (2026-11-20, 193 s) **448 productos**. `SITIOS_SOLO_HOGAR` manda a `Otros` lo que el nombre lee como ropa (`Sommier 1 Plaza y Media` → `Medias`): 95,3 % → 90,0 % → 97,3 % `!= Otros` tras la pasada de taxonomía, todo `hogar`; sólo los combos quedan en `Otros`. Género vacío. Seed `V116` |
| vans | — | — | Comentado: plataforma Grimoldi custom, sin scraper |

### Señal de stock por sitio

Cada page deja `Product.enStock` en `true` / `false` / `null` (`null` = la fuente no dice: se guarda como desconocido, nunca como "hay
stock", CODE-5). Una fila agotada **se guarda** (`activo = true`); sólo se descarta una fila sin precio real. Esquema y semántica en
[`docs/DATABASE.md`](./DATABASE.md) (`V99`); cómo se expone en [`docs/API_REFERENCE.md`](./API_REFERENCE.md).

| Plataforma / sitio | Señal que se lee | Regla |
|---|---|---|
| VTEX | `commertialOffer.AvailableQuantity` (primero) o `IsAvailable` si falta la cantidad | Alguna oferta en stock: `true`. Todas explícitamente agotadas: `false`. Si no, `null`. El precio sale de la primera oferta **en stock** con precio; una oferta agotada con `Price` 0 se sigue descartando (sin precio real no hay fila) |
| Shopify | `variants[].available` | Alguna variante disponible: `true`; todas `false`: `false`; si alguna variante no trae el booleano y ninguna está disponible: `null`. El precio sale de la variante **disponible** más barata (antes, de `variants[0]` aunque estuviera agotada) |
| Tiendanube (API de productos) | `variants[].stock` | Variante con `stock > 0`, o `stock` nulo con `stock_management = false` (stock infinito): `true`. Todas con stock numérico 0: `false`. Si no, `null`. Mismo criterio de precio que Shopify |
| Tiendanube, ruta JS/DOM (`fromJs`, la API da 404 o HTML) | — | Sin señal: `null`. Alcanza a `hadriatica`, `monkyforce`, `morashop`, `flint` y a cualquier sitio cuya API no responde |
| WooCommerce | clase de la tarjeta `instock` / `outofstock` | `instock`: `true`; `outofstock`: `false`; `onbackorder` (se compra, pero no hay stock) o sin clase: `null` |
| Empretienda (`tazasrayuela`) | `stock[].s_cantidad` y `stock[].s_ilimitado` | Alguna variante con cantidad positiva o stock ilimitado: `true`; todas agotadas con ambos campos informados: `false`; sin variantes o con campos incompletos: `null`. El precio sale de la variante disponible más barata |
| Magento (`laspepas`) | marcador core `class="… stock unavailable …"` de la tarjeta | Marcador presente: `false`; ausente: `null` (su ausencia no prueba stock) |
| Vaypol (`vaypol`, `city`) | `sizes_on_stock` | `> 0`: `true`; `0`: `false`; no numérico: `null` |
| Kevingston | `stock` | `> 0`: `true`; `0`: `false`; `null`/ausente (34 de 1548 filas): `null` |
| CompraGamer (feed JSON) | `vendible` y `stock` | `vendible = 0` o `stock <= 0`: `false`; los dos presentes y positivos: `true`; si no, `null` |
| Inpro | `variants[].stock` | Alguna variante con `stock > 0`: `true`; todas informadas y en 0: `false`; ninguna informada: `null`. El precio prefiere la variante con stock |
| Venex (osCommerce) | clase `label-no-stock` de la tarjeta | Presente: `false` (la fila se guarda, salvo el placeholder `$999.999`, que sigue descartándose: no es un precio real); ausente: `null` |
| GamerFactory | `stock` numérico de la API | `> 0`: `true`; `<= 0`: `false`; ausente o no numérico: `null` |
| Prestashop (`armytech`), Qloud (`rockethard`), FullH4rd | — | El payload que se baja no trae stock (pedirlo exigiría un request por producto): siempre `null` |

Los sitios sin señal no se ven afectados por el filtro `stock=excluir_sin_stock` ni por los armadores: `desconocido` es elegible.

### Señal de promos de pago por sitio

Cada sitio guarda las promos de pago que publica (cuotas sin interés, descuentos, recargos por medio): tablas y semántica en
[`docs/DATABASE.md`](./DATABASE.md) (`V101`/`V102`), cómo se exponen en [`docs/API_REFERENCE.md`](./API_REFERENCE.md) (`GET /promos`, `promos` del
producto, `mejorPromo`/`medios` de las filas). Hay **dos fuentes**, y se suman:

- **Por producto** (`ProductPromoExtractor`, sin request extra: sale del mismo payload que el precio). Alcance `producto`.
- **Del sitio** (`SitePromoSource`, **un request extra por sitio por corrida**, después de los productos). Alcance `sitio`. `ScraperFactory.fuenteDePromos`
  elige la fuente por plataforma; `PROMOS_SITIO_HABILITADO=false` (default `true`) apaga las dos fuentes de sitio.

Un medio que el vocabulario (`MediosDePago`) no reconoce no se inventa (CODE-5): cae al genérico (`Tarjeta de crédito`, `Transferencia`) o, si hay
una red conocida pero un banco que no, se descarta la línea.

#### Por producto

| Plataforma / sitio | Señal que se lee | Regla |
|---|---|---|
| VTEX | `commertialOffer` del que salió el precio: `Installments` por `PaymentSystemName` (sólo `InterestRate` 0), más `PromotionTeasers` y `DiscountHighLight` | Por medio que el vocabulario resuelve, el máximo de cuotas sin interés (2 o más; 1 cuota no es promo). Los nombres de teaser/highlight pasan por `PromoTextParser`, que se abstiene con las banderas internas de campaña |
| Vaypol (`vaypol`, `city`) | `all_prices.installments` `{quantity, value}` | No dice "sin interés" ni el medio: cuenta como sin interés sólo si `quantity × value` reproduce el precio (±$1 por cuota). Medio: `Tarjeta de crédito` |
| Kevingston | `cuotas` ("6 cuotas de $32.666,67*") | Mismo criterio que Vaypol (`n × monto ≈ precio`). `porcentaje` es el descuento ya dentro de `precio`, no una promo de pago. Medio: `Tarjeta de crédito` |
| GamerFactory | `price.special` vs `price.list` de la API | El propio texto de la tienda dice que `special` es sólo por transferencia o depósito: `special < list` es un descuento por `Transferencia` del porcentaje sobre `list` |
| Inpro | descripción SEO del producto Tiendanube ("… 20% de descuento con transferencia.") | Lo lee `PromoTextParser` |
| CompraGamer | — | **Se abstiene**: no hay fuente que diga qué significa `precioLista` |

#### Del sitio

| Fuente | Sitios | Qué lee |
|---|---|---|
| `TiendanubeSitePromoSource` | plataformas `tiendanube`, `hadriatica`, `monkyforce` y `flint` | **Sólo la home** (sin páginas de pagos). Por producto de la vidriera, el `data-variants`: `installments_data` por pasarela (el máximo de cuotas con `without_interests`, 2 o más) y el precio con el descuento de pago (un porcentaje sólo si todas las variantes planas coinciden, atribuido a los métodos que la config de la tienda dice que lo muestran; un método que el vocabulario no conoce es abstención). Además la barra de anuncios y los bloques de servicio, por `PromoTextParser`. Lo estructurado va primero: ante una clave natural repetida gana lo demostrado |
| `BannerSitePromoSource` | **todas las demás** plataformas (Shopify, VTEX, WooCommerce, Magento, Vaypol, Prestashop, `morashop`, `ambiancedeco`…) | La home y, si ésta enlaza alguna, hasta **2** páginas del mismo host de "medios de pago" / promociones / bancos / cuotas (las de "medios de pago" primero), sin crawl. Los nombres de banco suelen estar sólo en el `alt` de una imagen. En una página de pagos, una línea que no nombra medio se descarta (un "3 y 6 cuotas sin interés" bajo un título de banco se archivaría como tarjeta genérica) |

**Cuándo un sitio no lee nada.** Ninguno queda fuera por plataforma: todos tienen fuente de sitio. Una lectura que falla (error de red, página de
bloqueo de Cloudflare o título "Just a moment", un CAPTCHA con menos de 300 caracteres visibles, página con menos de 40 caracteres y sin `data-variants`)
devuelve `NO_LEIDO`: ese sitio **queda fuera de `p_sitios`** y sus promos guardadas se conservan, no se borran. `leidas` con lista vacía, en cambio, sí es una
respuesta y desactiva las promos viejas. Qué sitios caen en `NO_LEIDO` en una corrida real no está medido sitio por sitio (ver
[`KNOWN_ISSUES.md`](./KNOWN_ISSUES.md)).

### Detección de plataforma (`ScraperFactory.crear`, en orden)

Desde `V20` esto lee `sitio.plataforma` vía `SiteRegistry`, no name-sets en
código (ver [`docs/ADD_SCRAPER.md`](./ADD_SCRAPER.md)). La lista de abajo
es qué sitio hoy tiene sembrado cada valor, no un `Set.of(...)` a editar:

```
WOOCOMMERCE → dcshoes, notebookspro
MAXIMUS → maximus   FULLH4RD → fullh4rd   COMPRAGAMER → compragamer
VAYPOL  → vaypol, city
QLOUD   → rockethard
OSCOMMERCE → venex
INPRO   → inpro
VTEX    → sporting, easy, underarmour, nike, arredo, sportline, samsung, prestigio, naldo, cetrogar, oncity, o url contiene vtexcommercestable.com.br / vteximg.com.br
SHOPIFY → freres, vcp, forever, flowin, baesics, ena, o url contiene myshopify.com
MONKYFORCE → monkyforce
MORASHOP → morashop
PRESTASHOP → armytech
GAMERFACTORY → gamerfactory
SFCC → dexter, moov
ODOO → macstation, gentech
AMBIANCEDECO → ambiancedeco
HADRIATICA → hadriatica
FLINT   → flint
default → TiendanubePage (JS heurístico)
```

`plataformaDeFavorito`/`crearParaFavorito` resuelven favoritos solo a SHOPIFY/VTEX.

---


## Sitios detrás de Cloudflare

### La idea en 30 segundos

Algunas tiendas (hoy sólo **fullh4rd**) ponen delante a **Cloudflare**: antes
de mostrar la página aparece una "sala de espera" (`Just a moment...`) que
comprueba que sos un navegador de verdad. Nuestro scraper no la pasa solo.

**FlareSolverr** es un navegador aparte, en un contenedor Docker, que sí la
pasa. Cuando la pasa, Cloudflare le da un **pase**: la cookie `cf_clearance`.
El pase sólo vale para el mismo navegador (el *user-agent*) y la misma
conexión (la IP). Por eso el scraper copia las dos cosas, la cookie y el
user-agent, y entra a la tienda como si fuera ese navegador.

En cada paso el backend avisa, y la consola del CLI lo muestra solo:

```text
[Cloudflare] Fullh4rd: detectada — resolviendo via FlareSolverr
[Cloudflare] Fullh4rd: resuelta — clearance obtenido
```

### Las piezas

```mermaid
flowchart LR
    U["👤 Usuario"]
    subgraph APP["Scrappy"]
        UC1(["Arrancar la app"])
        UC3(["Scrapear un sitio<br/>con Cloudflare"])
        UC6(["Ver el aviso<br/>en la consola"])
        UC7(["Salir del CLI"])
        UC2(["Levantar FlareSolverr"])
        UC4(["Conseguir el pase"])
        UC5(["Renovar el pase<br/>a mitad de camino"])
        UC8(["Apagar FlareSolverr"])
    end
    FS["⚙️ FlareSolverr<br/>Docker :8191"]
    T["🏬 Tienda<br/>con Cloudflare"]

    U --- UC1
    U --- UC3
    U --- UC6
    U --- UC7
    UC1 -. incluye .-> UC2
    UC3 -. incluye .-> UC4
    UC3 -. a veces .-> UC5
    UC7 -. incluye .-> UC8
    UC2 --- FS
    UC4 --- FS
    UC5 --- FS
    UC8 --- FS
    FS --- T
```

| Pieza | Qué hace | Cuándo vive |
|---|---|---|
| `Ejecutar_instalar.sh` | Levanta el contenedor `fashion-scraper-flaresolverr` y deja la marca `_tools/flaresolverr.owned` ("este lo levanté yo") | Al instalar o arrancar la app |
| FlareSolverr | Pasa la sala de espera y devuelve el pase | Mientras la app está abierta |
| Backend | Pide **un** pase por corrida, lo usa y avisa cada paso | Mientras la app está abierta |
| CLI | Escucha los avisos y los imprime. Al salir apaga FlareSolverr, pero sólo si existe la marca. `start` lo vuelve a levantar si el contenedor existe y está parado, y deja la marca: sin eso, relanzar `python -m cli` sin el instalador scrapeaba fullh4rd sin solver | Mientras la app está abierta |

Si ya tenías otro FlareSolverr en el puerto 8191, el instalador lo usa y no
deja marca, así que al salir el CLI no lo toca.

### Una corrida, paso a paso

```mermaid
sequenceDiagram
    participant CLI
    participant Backend
    participant FS as FlareSolverr
    participant Tienda
    Backend->>CLI: detectada
    Backend->>FS: pasame la sala de espera de la tienda
    FS->>Tienda: entra con su navegador
    Tienda-->>FS: pase cf_clearance
    FS-->>Backend: pase + user-agent
    Backend->>CLI: resuelta
    loop cada página del catálogo
        Backend->>Tienda: pide la página con el pase
        Tienda-->>Backend: productos
    end
```

El pase se pide **antes** de abrir el navegador del scraper. Así el navegador
nace con el user-agent correcto, que después no se puede cambiar.

### Qué puede salir mal

```mermaid
flowchart TD
    A["Arranca el scrape del sitio"] --> B{"¿El sitio tiene<br/>la marca cloudflare?"}
    B -- "no" --> N["Scrape normal,<br/>sin avisos"]
    B -- "sí" --> U{"¿Hay URL de<br/>FlareSolverr?"}
    U -- "no" --> X1["bloqueada:<br/>sin URL configurada"]
    U -- "sí" --> D["detectada"] --> P{"¿FlareSolverr<br/>devolvió el pase?"}
    P -- "no" --> X2["bloqueada:<br/>no se pudo resolver"]
    P -- "sí" --> R["resuelta"] --> S["Scrapea página por página"]
    S --> W{"¿Volvió la sala<br/>de espera?"}
    W -- "no" --> S
    W -- "sí" --> Q{"¿Quedan refrescos?<br/>máximo 3 por corrida"}
    Q -- "sí y salió bien" --> RR["resuelta:<br/>clearance refrescado n/3"] --> S
    Q -- "no, o falló" --> X3["bloqueada x2:<br/>el motivo + la página"]
    classDef ok fill:#d4edda,stroke:#2e7d32,color:#1b3d1f
    classDef bad fill:#f8d7da,stroke:#c62828,color:#4a1212
    class R,RR,N ok
    class X1,X2,X3 bad
```

Cualquier `bloqueada` termina igual: ese sitio queda con 0 productos y en
`ERROR` en esa corrida. Los productos que ya estaban en la base no se tocan.
Se verificó el 2026-10-14 con FlareSolverr apagado: fullh4rd siguió con sus
1862 productos activos.

### Qué ves en la consola

| Línea | Qué significa | Qué hacer |
|---|---|---|
| `detectada — resolviendo via FlareSolverr` | El sitio necesita pase y se le pidió a FlareSolverr | Nada |
| `resuelta — clearance obtenido` | Hay pase: el scrape sigue normal | Nada |
| `resuelta — clearance refrescado (n/3)` | El pase venció a mitad de camino y se pidió otro | Nada, salvo que llegue a 3/3 seguido |
| `bloqueada — FlareSolverr no disponible: sin URL configurada` | Falta `scraper.flaresolverr.url` | Configurarla (en Docker: `SCRAPER_FLARESOLVERR_URL`) |
| `bloqueada — no se pudo resolver el challenge` | FlareSolverr está apagado, falló o no consiguió el pase | Ver "Dónde mirar" |
| `bloqueada — no se pudo refrescar el clearance` | Falló el pase nuevo a mitad de camino | Ídem |
| `bloqueada — el UA del clearance nuevo no coincide` | El pase nuevo vino para otro user-agent, y el navegador ya abierto no lo puede cambiar | Reintentar la corrida |
| `bloqueada — tope de 3 refrescos alcanzado` | La sala de espera vuelve una y otra vez | Probar más tarde |
| `bloqueada — [Fullh4rd] pN: challenge de Cloudflare sin resolver…` | La página N mostró la sala de espera y no se pudo seguir | Suele llegar junto con el motivo, una línea antes. Si el corte fue en el último reintento de la página, llega sola |

Cuando el corte pasa a mitad de camino salen **dos** líneas `bloqueada`: una
con el motivo y otra con la página donde se cortó. El formato exacto del aviso
está en [`API_REFERENCE.md`](./API_REFERENCE.md) (`scrape.cloudflare`).

### Dónde mirar cuando falla

1. **¿FlareSolverr está vivo?** `curl http://localhost:8191/` tiene que
   responder `FlareSolverr is ready!`. Si no responde, volvé a correr
   `./Ejecutar_instalar.sh` o mirá `docker logs fashion-scraper-flaresolverr`.
2. **El log del backend**, en `scraper/logs/`: buscá
   `resolviendo challenge de Cloudflare`, `FlareSolverr no disponible`,
   `FlareSolverr HTTP` o `respondió sin cf_clearance`.
3. **Sin Docker** el instalador avisa y sigue. En ese caso sólo fallan los
   sitios con Cloudflare, y hay que levantar FlareSolverr a mano en el 8191.

### Para el que va a tocar código

El backend, de arriba hacia abajo: quién crea a quién y a quién le pide el pase.

```mermaid
classDiagram
    direction TB
    class ScraperService {
        +correr un sitio: ScraperFactory.crear(config, site, siteRegistry, bus::publish)
    }
    class ScraperFactory {
        +crear(ScraperConfig, SiteConfig, SiteRegistry, CloudflareListener)$ BaseScraper
    }
    class BaseScraper {
        +ejecutar(Playwright) ScrapeResult
        -resolverCloudflareSiHaceFalta(boolean requiere) Ticket
        ~refrescarCloudflare(BrowserContext, String uaArmado) boolean
        -aplicarCookiesCloudflare(BrowserContext, Ticket)
        -avisar(Estado, String detalle)
    }
    class ScraperConfig {
        +requiereBypassCloudflare(String nombreSitio) boolean
        +getFlareSolverrUrl() String
    }
    class FlareSolverrClient {
        +resolver(String url, int maxTimeoutMs) Optional~Ticket~
    }
    class FullH4rdPage {
        -fetchHtml(String url, int pagina, OptionalInt total) String
    }
    class CloudflareListener {
        <<interface>>
        +reportar(ScrapeCloudflare evento)
    }
    ScraperService --> ScraperFactory : 1 crea el scraper
    ScraperFactory --> BaseScraper : 2 construye
    BaseScraper --> ScraperConfig : 3 ¿necesita pase?
    BaseScraper --> FlareSolverrClient : 4 pide el pase
    BaseScraper --> FullH4rdPage : 5 recorre las páginas
    BaseScraper --> CloudflareListener : 6 avisa cada paso
```

`FullH4rdPage` no conoce a `BaseScraper`: recibe un `CloudflareSolver` (que es
`BaseScraper::refrescar`) y lo llama cuando `BasePage.esBloqueoCloudflare(html)`
ve la sala de espera.

El aviso, del backend a la consola:

```mermaid
classDiagram
    direction TB
    class CloudflareListener {
        <<interface>>
        +reportar(ScrapeCloudflare evento)
    }
    class StatusEventJson {
        case ScrapeCloudflare → "scrape.cloudflare"
    }
    class EventsController {
        +GET /api/events  SSE
    }
    class EventFollower {
        _FOLLOWED incluye "scrape.cloudflare"
        +events() Iterator~StreamEvent~
        +close()
    }
    class CloudflareNotices {
        +start()
        +stop()
        -_run(stop)
    }
    class progress {
        <<module>>
        +cloudflare_line(payload) str
    }
    CloudflareListener --> StatusEventJson : 1 bus publish
    StatusEventJson --> EventsController : 2 sale por SSE
    EventsController --> EventFollower : 3 lo recibe el CLI
    EventFollower --> CloudflareNotices : 4 filtra scrape.cloudflare
    CloudflareNotices --> progress : 5 arma la línea
```

| Archivo | Rol |
|---|---|
| `scraper/.../scrapers/BaseScraper.java` | Pide el pase antes de abrir Chromium, lo aplica (cookies + user-agent), refresca a mitad de camino y emite los avisos |
| `scraper/.../scrapers/FlareSolverrClient.java` | Habla con FlareSolverr (`POST /v1`, `request.get`); sin `cf_clearance` en la respuesta no hay pase |
| `scraper/.../pages/FullH4rdPage.java` | Detecta la sala de espera (`BasePage.esBloqueoCloudflare`), pide refresco y reintenta la misma página; si no puede, lanza `CloudflareBlockedException` |
| `scraper/.../scrape/CloudflareListener.java`, `StatusEvent.ScrapeCloudflare` | El aviso: `sitio`, `estado` (`DETECTADA` / `RESUELTA` / `BLOQUEADA`) y `detalle` |
| `scraper/.../web/ScraperService.java` | Le pasa `bus::publish` a cada scraper; `StatusEventJson` lo publica como `scrape.cloudflare` |
| `cli/core/notices.py` | `CloudflareNotices`: hilo que escucha desde `start` hasta `stop`/salir y escribe la línea (`progress.cloudflare_line`) |
| `cli/core/flaresolverr.py` | `FlareSolverrService`: al salir hace `docker stop`, pero sólo si existe la marca |
| `Ejecutar_instalar.sh` | Paso `[CF]`: levanta el contenedor y deja la marca |

### Agregar otro sitio detrás de Cloudflare

1. Agregá el sitio como siempre ([`ADD_SCRAPER.md`](./ADD_SCRAPER.md)).
2. Sumá `sitio.<nombre>.cloudflare=true` en `config.properties`. Con eso ya
   pide el pase, lo usa y avisa.
3. **El refresco a mitad de camino no viene gratis.** La página del sitio
   tiene que detectar la sala de espera y pedir el refresco, como hace
   `FullH4rdPage.fetchHtml`. Sin eso, una sala de espera a mitad del crawl
   se confunde con una página vacía, o sea con el fin del catálogo, y el
   sitio termina antes de tiempo sin ningún aviso.
