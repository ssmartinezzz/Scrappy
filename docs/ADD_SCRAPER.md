# Cómo agregar un sitio nuevo

## Flujo de decisión

Antes de codear, determinar la plataforma del sitio:

```
¿Tiene /products.json?          → Shopify
¿Tiene /api/catalog_system/pub? → VTEX Legacy
¿Es WooCommerce (wp-json/wc)?   → WooCommerce  {dcshoes, notebookspro}
¿URL termina en /productos/p/N? → Vaypol/City platform
¿Es tiendanube.com?             → Tiendanube (JS heurístico)
¿`prestashop = {` en el HTML?   → PrestaShop 1.7  {armytech}
¿Es un SPA/SSR propio sobre     → HEADLESS: ver abajo, NO es la plataforma
  otra plataforma?                 de atrás  {inpro}
¿SPA con `<div id="root">`      → API JSON propia: buscar `API_URL` en el bundle  {gamerfactory}
  vacío y sin plataforma?
¿Devuelve 403 con `cf-mitigated`  → Challenge de Cloudflare: ver Caso 9  {fullh4rd}
  o `<title>Just a moment...`?
¿403 "Attention Required" sólo   → WAF por huella HTTP: VtexPage cae solo a fetch en la
  en page.request(), sin           página, ver Caso 3  {nike}
  `cf-mitigated`, y el navegador carga?
¿`demandware` en el HTML y rutas   → Salesforce Commerce Cloud: ver Caso 11  {dexter, moov}
  `/on/demandware.store/Sites-`?
¿`/shop`, `/shop/page/N` y             → Odoo website_sale: ver Caso 12  {macstation, gentech}
  `oe_product_cart` en el HTML?
¿Cookie `EMPRETIENDA_SESSION` y     → Empretienda: ver Caso 13  {tazasrayuela}
  endpoint `/v4/product`?
¿Otro?                          → Necesita Page custom
```

> ⚠️ **El paso del headless es nuevo y es el que más fácil se saltea.** Antes de
> concluir "es Tiendanube/Shopify" por lo que hay en el payload, mirá qué sirve
> la **vidriera**. Ver [Caso 6](#caso-6--headless-la-plataforma-de-atrás-no-es-la-plataforma) más abajo.

> **Detección real** (`ScraperFactory.crear`): `siteRegistry.plataforma(sitioKey)`
> elige la page en el mapa `PAGINAS`. Las plataformas de `GANAN_A_LA_URL`
> (WooCommerce, Maximus, FullH4rd, CompraGamer, Vaypol, Qloud, osCommerce, INPRO,
> VTEX) ganan siempre; para el resto mandan antes los fallbacks por URL
> (`vtexcommercestable.com.br`/`vteximg.com.br` → VTEX, `myshopify.com` → Shopify);
> lo que no está en el mapa cae a Tiendanube. Desde `V20` esto **no** se resuelve
> con name-sets en Java: la columna sale de la tabla `sitio` (sembrada por migración). Los 8 `Set.of(...)` que existían
> antes fueron **borrados**, no reemplazados por otra copia — agregar un sitio a
> una plataforma ya soportada es una fila de seed, no una edición de código.
> Además de las plataformas genéricas de arriba, el proyecto ya tiene scrapers
> propios por sitio/plataforma: **Maximus, FullH4rd, CompraGamer** (hardware/PC
> — el proyecto ya no es solo moda), **Monkyforce** (gym), **Qloud** (Rockethard)
> y **osCommerce** (Venex). Esos son el "Caso 5" (Page custom) ya
> resueltos; agregá una fila de seed con el `plataforma` correspondiente si
> aparece otra tienda sobre la misma plataforma — ver el patrón abajo.

**Cómo detectar la plataforma**:
1. Ver el HTML fuente: buscar `meta-shopify`, `cdn/shop/`, `LS.store`, `vtex`
2. Probar `https://DOMINIO/products.json` — si devuelve JSON con `"products":[]` → Shopify
3. Ver URL pattern de productos en la tienda

---

## Lo que toda alta comparte: config + fila de seed

Agregar un sitio sobre una plataforma **ya soportada no es una edición de
código**. Desde `V20` la plataforma sale de la columna `sitio.plataforma`, leída
por `SiteRegistry`; los 8 `Set.of(...)` de `ScraperFactory` fueron **borrados**
(`CODE-6`). Son tres piezas, en el **mismo commit**:

### 1. `config.properties`

```properties
sitio.NOMBRE.url=https://DOMINIO.com
sitio.NOMBRE.activo=true
```

### 2. Una migración nueva que siembre la fila en `sitio`

Nunca edites una migración ya aplicada: son byte-frozen y Flyway valida
checksums. Va una `V{N}` nueva. Si la plataforma **ya existe** en el
vocabulario, es sólo el `INSERT` — el `CHECK` no se toca:

```sql
INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen)
VALUES ('Nombre', 'nombre', 'shopify', false, NULL, 'config')
ON CONFLICT (nombre) DO NOTHING;
```

`origen` tiene que ser **`'config'`**: es lo que el test de abajo busca.

`nombre` es el nombre con el que corre el sitio (`ScraperFactory` lo lee de esta fila; sin fila, usa la clave con mayúscula inicial). Puede diferir de la clave (`'Under Armour'` / `underarmour`, `V95`) siempre que `SiteClassification.sitioKey(nombre)` dé la clave: `sp_upsert_sitio_categoria` une por `nombre` y la marca de un sitio monomarca **es** ese `nombre`.
`rubro_forzado` va con el mismo valor que `sitio.NOMBRE.rubro` en
`config.properties`, o `NULL` si no lo declarás.

Un sitio mixto sin `rubro_forzado` puede declarar además `rubro_por_defecto` (`V71`, mismo dominio): es el rubro de las filas
que ninguna categoría decide, y el rubro con el que `/api/sitios` agrupa al sitio en el splash. Va en un `UPDATE` de la misma migración de seed, no en el `INSERT`.

### 3. Agregar esa migración a `SitioSeedSyncTest`

```java
private static final String V25 = "/db/migration/V25__seed_nombre.sql";
...
for (String migration : List.of(V18, V24, V25)) {
```

El test arma el set de sitios sembrados desde una lista **hardcodeada** de
migraciones y exige que todo sitio activo de `config.properties` esté ahí con
`origen='config'`. Sembrar en una migración nueva sin sumarla a esa lista deja
el test rojo aunque la fila exista.

> ⚠️ **Por qué la fila de seed no es opcional, aunque el scraper "ande" sin
> ella.** `SiteRegistry.porKey` se abstiene hacia `"tiendanube"` cuando no
> encuentra la clave, así que un sitio sin sembrar **igual scrapea** — como
> Tiendanube, sea o no Tiendanube. Ese es exactamente el bug de `forever`:
> estaba en `config.properties`, no estaba en el name-set, caía a Tiendanube y
> devolvía 0 productos, y parecía un scraper roto en vez de un sitio sin
> registrar. `SitioSeedSyncTest` existe para atajar esa forma exacta.

---

## Caso 1: Sitio Shopify

Seguí las tres piezas de arriba con `plataforma = 'shopify'`. `ShopifyPage`
llama `/products.json?limit=250&page=N` automáticamente.

---

## Caso 2: Sitio Tiendanube

Las tres piezas de arriba con `plataforma = 'tiendanube'`, y la URL termina en
`/productos/`.

**La fila de seed hace falta igual.** Es tentador saltearla, porque Tiendanube
es justo el destino al que cae un sitio sin registrar: `ScraperFactory` no tiene
un `if` para Tiendanube, es el `default`, y `SiteRegistry` se abstiene hacia
`"tiendanube"`. O sea que el scraper anda sin sembrar nada. Pero
`SitioSeedSyncTest` se pone rojo, y con razón: sin la fila no se puede
distinguir "es Tiendanube" de "nadie lo registró", que es la ambigüedad que
costó los 0 productos de `forever`.

**Nota**: si el sitio usa `/coleccion/`, `/indumentaria/` u otras rutas en lugar de `/productos/`, agregarlo al array `paths` en `TiendanubePage.buildExtractorJs()`.

**Antes de dar la URL por buena, contá lo que sirve.** Que la tienda sea
Tiendanube no garantiza que `/productos/` liste algo: el tema puede pisar esa
ruta con una landing. Un chequeo de cinco segundos, sin browser, porque las
páginas de categoría vienen server-rendered:

```bash
curl -sS -L "https://EL-SITIO/productos/" | rg -c 'data-product-id'
```

Cero ahí no significa "tienda vacía", significa "esta no es la URL del
catálogo". Ver **Caso 2b**.

---

## Caso 2b: Tiendanube sin URL de catálogo (page propia)

Cuando `/productos/` no lista productos y el catálogo vive repartido en
categorías, el extractor compartido **igual sirve** — lo que cambia es la
navegación. No se copia `TiendanubePage`: se hereda y se especializa un seam,
como hacen `MonkyforcePage` (nombre) y `MorashopPage` (URLs de arranque).

Los seams de `TiendanubePage`, todos `protected`:

| Seam | Default | Para qué se overridea |
|------|---------|----------------------|
| `nombreSelectorJs()` | `h1,h2,h3,h4` y después `[class*=name]` | El tema mete otra cosa en el heading (Monkyforce: un `<h4>Sin stock</h4>` en cada card) |
| `imagenPreferidaJs()` | `''` (la foto de la tarjeta) | Un script del tema cambia las fotos después de cargar (Flint: toma la del JSON-LD) |
| `catalogoUrls()` | `List.of(baseUrl)` | La tienda no tiene una URL de catálogo única |
| `usaApi()` | `true` | La API de TN devuelve la tienda **entera** sin filtro por sección: apagala si sólo querés una parte |

La page se registra en `ScraperFactory.PAGINAS` con `paginated(NombrePage::new)`:
recibe `extraUrls` y `maxPaginas` igual que `TiendanubePage`. No hay clase de scraper.

Tres reglas que Morashop dejó aprendidas:

1. **Descubrí, no hardcodees.** Una lista fija de categorías se pudre en
   silencio cuando el sitio agrega la número 13. Leé los hrefs del índice.
2. **Partí en helper puro + borde de browser.** Toda la lógica va a un
   `static` sobre `List<String>` de hrefs, testeable con fixtures y sin
   Playwright (el precedente es `TiendanubePage.resolveNextPageFromHrefs`). El
   borde queda en un `querySelectorAll` que no decide nada.
3. **Vacío es error, no resultado.** Si el descubrimiento no encuentra nada,
   **tirá excepción** y dejala propagar hasta `BaseScraper.ejecutar`, que la
   convierte en `ScrapeResult.error` (`MorashopDiscoveryException`,
   `MaximusPayloadException`). `SiteYieldGuard` no cubre esto: sólo alerta
   cuando un sitio **cae** contra la corrida anterior, así que un sitio que
   rinde cero desde la primera corrida nunca lo despierta.

Una page propia necesita **valor de plataforma propio**, con las cuatro copias
del vocabulario que lista el Caso 5 — desde `V20` el ruteo sale sólo de
`sitio.plataforma`, y rutear por nombre de sitio reintroduce los name-sets que
`V20` borró (`CODE-6`).

**Tope de páginas.** Si el catálogo es grande, `sitio.<n>.max_paginas` sube el
techo por sitio; el default es `TiendanubePage.MAX_PAGINAS_DEFAULT`. Casi nunca
hace falta: el que corta de verdad es el chequeo de dos páginas vacías seguidas.

---

## Caso 3: Sitio VTEX

Las tres piezas de arriba con `plataforma = 'vtex'`.

`VtexPage` intenta primero la API Legacy (`/api/catalog_system/pub/products/search`), y si devuelve vacío, prueba la API IO (`/api/io/_v/api/intelligent-search/product_search/trade-policy/1`).

La API Legacy responde HTTP 400 pasado `_from` ≈ 2550, así que `VtexPage` parte el catálogo por el árbol de `/api/catalog_system/pub/category/tree/3` (`fq=C:/106/108/`) hasta que cada parte entra en `VENTANA_LEGACY`, usando el total del header `resources`. Una hoja más grande que la ventana se crawlea hasta donde llega, con un WARN.

La API lista `categories` **de la hoja hacia la raíz**, y el resto del sitio depende de leerla bien: `raw` sale del camino más profundo. Los fixtures escritos a mano suelen traer el orden inverso; copiá una respuesta real.

**WAF que bloquea `page.request()` (nike).** `page.request()` usa el stack HTTP de Node, no el del navegador, y un WAF de Cloudflare puede darle `403` con un HTML "Attention Required" mientras `page.goto(home)` responde 200 y un `fetch` dentro de esa página devuelve la API (206 con el header `resources`). No es el [Caso 9](#caso-9-sitio-detrás-de-un-challenge-de-cloudflare): ahí el 403 trae `cf-mitigated: challenge` y `Just a moment...`, y el navegador tampoco pasa. `VtexPage` lo resuelve sola, sin flag por sitio: la primera API que da 403 por `page.request()` (WARN en el log) pasa el resto de la corrida a `fetch` dentro de la página, que `prepararSesion` ya dejó en el origen del sitio, y reintenta esa misma URL. Los 429 de ráfaga se reintentan igual en los dos modos, también en el árbol y en los conteos por categoría. Un 403 que el `fetch` también recibe se propaga como error (`BloqueoDeApi`), nunca como catálogo vacío; si ya había productos de particiones anteriores, queda un truncamiento reportado. Para distinguirlo: `curl -sI` al API da 403 sin `cf-mitigated` y el cuerpo dice "Attention Required"; si además el header está, es el Caso 9.

`VtexPage` también persiste el árbol en `sitio_categoria`, en la misma transacción que los productos, y no scrapea los nodos de servicios (`CriterioDeServicio`: "Instalación…", "Armado…") ni las gift cards (en cualquier sitio). Un nodo que no es producto sólo en un sitio (`Bolsas` en `elmundodeljuguete`) se agrega al mapa por sitio de `ServicioPorNombreDeCategoria.para(sitio)`, no a la regla compartida. Un sitio grande y mixto puede sumar una migración que mapee hojas a `categoria`: se consulta cuando el nombre abstiene, antes que `raw`. Excepción: en `elmundodeljuguete` la hoja gana sobre el nombre cuando su categoría es de juguetes (`CategoryGroups.esCategoriaJuguetes`); la lista vive en `NormalizerService.SITIOS_DONDE_LA_HOJA_JUGUETE_GANA` y las hojas no-juguete o sin mapear siguen con el nombre primero. Hoja nueva sin mapear = abstención. Ver `V70` y `V72` en [`DATABASE.md`](./DATABASE.md).

---

## Caso 4: Plataforma Vaypol/City (Rails SSR)

Las tres piezas de arriba con `plataforma = 'vaypol'`.

`VaypolPage` lee primero el `__NEXT_DATA__` de cada `/productos/p/N`: trae 60 productos por página con imagen (`dummy_images`) y precio (`all_prices.sale_price`, o `original` si no hay oferta). La URL canónica es `/<slug>-<id>`: el campo `url` del payload agrega `-<variante>` y hay que cortarla, porque la URL es la clave del upsert.

Sólo si ese parseo da vacío cae a los links del DOM (href que terminan en `-{4-6 dígitos}`, regex en `buildExtractorJs()`), que muestra **12 de los 60** y sin imagen, y después baja cada ficha para su `og:image`. Si `[Vaypol] __NEXT_DATA__ → 0 productos` aparece en cada página, el sitio cambió el payload: es el síntoma de que el parser se rompió, no de que la página esté vacía.

---

## Caso 5: Plataforma completamente custom (nuevo Page)

Cuando ninguno de los anteriores aplica:

### 1. Crear `src/.../pages/NombrePage.java`
```java
public class NombrePage extends BasePage {
    public NombrePage(Page page, int timeoutMs, String sitio, String baseUrl,
                      double precioMin, double precioMax) { ... }

    public List<Product> scrapeAll() {
        // Lógica específica: navegar, extraer, paginar
    }
}
```

**Métodos útiles en BasePage**:
- `navigateTo(url)` — navega y espera `domcontentloaded`
- `parsePrecio(text)` — maneja formatos argentinos ($12.500, $12.500,00)
- `safeText(locator)` — text sin NPE
- `absoluteUrl(href, base)` — resuelve URLs relativas
- `scrollToBottom()` — hace scroll para activar lazy loading

Si la page arma productos con `sitio`, `baseUrl` y banda de precio, extendé
`StorePage` (package-private, entre `BasePage` y las pages de tienda): trae
`precioEnRango`, `producto(...)`, `cards` y `crawlPaginas`. El género desde
JSON sale de `CatalogJson.genero`.

### 2. No hay clase de scraper

`BaseScraper` es una sola clase concreta (browser, stealth, bloqueos de red) que
recibe un `PageFactory`. La page es lo único que se escribe; se registra en el paso 3b.

### 3. Dar de alta la plataforma: migración + `ScraperFactory.java` + los dos tests de sincronía

Desde `V20`, `ScraperFactory.crear` no mantiene un name-set por sitio: lee
`sitio.plataforma` a través de `SiteRegistry`. Un sitio nuevo sobre una
plataforma nueva necesita todas estas piezas en el **mismo commit**
(`site-platform-vocabulary`/Config-and-Seed-Move-Together — si una se olvida,
`SitioSeedSyncTest` o `PlatformVocabularySyncTest` lo marcan rojo):

**a) Migración nueva** (`V{N}__platform_vocabulary_nombre.sql` — nunca edites
una migración ya aplicada, `sitio_plataforma_check` es CHECK, no tabla, por el
mismo criterio de `V6`):
```sql
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN (..., 'nombre_plataforma'));

INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen)
VALUES ('Nombre', 'nombre', 'nombre_plataforma', false, NULL, 'config')
ON CONFLICT (nombre) DO NOTHING;
```

**b) `ScraperFactory.java`** — una entrada más en `PAGINAS`, con la clave igual
al valor de `plataforma`, **nunca** un name-set por sitio (`CODE-6`,
`site-platform-vocabulary`/ScraperFactory Routes Exclusively Off `sitio.plataforma`).
Si la plataforma tiene que ganarle a los fallbacks por URL, sumala a `GANAN_A_LA_URL`:
```java
entry("nombre_plataforma", simple(NombrePage::new)),
```
`ScraperFactoryPlatformTest.cadaPlataforma` lista cada plataforma con su page: sumá la fila.

**c) `PLATAFORMAS_VALIDAS`** en `SitiosRepository.java` — segunda copia
deliberada (valida sitios agregados desde el dashboard, sin tabla `sitio`
todavía). Se amplía junto con el CHECK; `PlatformVocabularySyncTest`
(classpath, sin DB) falla si las dos se desincronizan.

**d) `PlatformVocabularySyncTest`** — mové el puntero a la migración más nueva
que redefine el CHECK. El test compara `PLATAFORMAS_VALIDAS` contra el dominio
de **esa** migración, así que dejarlo apuntando a la anterior lo hace comparar
contra un vocabulario viejo.

**e) `SitioSeedSyncTest`** — sumá la migración a su `List.of(V18, V24)`. El set
de sitios sembrados se arma desde esa lista hardcodeada, así que una fila de
seed en una migración que la lista no nombra es, para el test, un sitio sin
sembrar.

### 4. `config.properties`
```properties
sitio.nombre.url=https://DOMINIO.com
sitio.nombre.activo=true
```

---

## Promos de pago: qué le toca al sitio nuevo

Un sitio nuevo **ya lee promos sin tocar nada**: `ScraperFactory.fuenteDePromos` le asigna una fuente de sitio por plataforma (`TiendanubeSitePromoSource` para
`tiendanube`/`hadriatica`/`monkyforce`/`flint`, `BannerSitePromoSource` para el resto; home + hasta 2 páginas de pagos del mismo host). Qué lee cada plataforma:
[`SITES.md`](./SITES.md) § Señal de promos de pago por sitio. Sólo hace falta código si querés más que eso.

| Querés… | Hacé | Dónde |
|---|---|---|
| Promos que vienen **en el payload del producto** (cuotas, precio especial) | Una clase `XxxPromoExtractor implements ProductPromoExtractor` (`extraer(JsonNode, hoy)`), una por plataforma, y que la page la llame al armar el `Product` (como `VtexPage`, `VaypolPage`…). Sin request extra | `ar.scraper.promos` |
| Promos de la **tienda entera** con otra lectura (otra home, otro formato) | Una `SitePromoSource` nueva y cablearla en `fuenteDePromos`. Contrato: `leer` **nunca lanza**; ante cualquier falla devuelve `NO_LEIDO` (así el sitio no se desactiva en bloque), y `leidas(lista)` —aunque esté vacía— sólo cuando la lectura fue real | `ar.scraper.promos`, `ScraperFactory` |
| Texto libre ("12 cuotas sin interés con Macro (Visa y Mastercard)") | No escribas otro parser: pasá la línea por `PromoTextParser.parsear(texto, alcance, hoy)`, el único dueño de texto → promo | `PromoTextParser` |
| Un banco, billetera o pasarela que no se reconoce | Una entrada en `MediosDePago.TABLA` (nombre canónico, `TipoMedio`, alias). **No hace falta migración**: `sp_upsert_promos` inserta por nombre los medios que no existen, con el `tipo` que traiga | `MediosDePago` |
| Una **red de tarjeta** nueva (Diners, etc.) | La entrada en `MediosDePago.TABLA` con `TipoMedio.TARJETA` **y** la fila `'tarjeta'` en `medio_pago` por una migración nueva. Sin la fila, `sp_upsert_promos` hace `RAISE EXCEPTION` por una `red` inexistente o que no es `tarjeta` y **revierte la corrida entera**, no sólo la promo | migración + `MediosDePago` |
| Que el medio nuevo tenga su icono | Un monograma en `MedioPagoIcon` (ver [`FRONTEND.md`](./FRONTEND.md) § Promos de pago); sin él cae al glifo genérico | `frontend/src/components/MedioPagoIcon.jsx` |

Reglas que valen para cualquier fuente:

- **Abstención (CODE-5).** Si la fuente no dice a qué medio aplica, el medio es el genérico (`Tarjeta de crédito`, `Transferencia`), nunca un banco inventado. Un
  `n × cuota ≈ precio` que no cierra no es "sin interés". Mejor ninguna promo que una falsa; CompraGamer se abstiene por eso.
- **Las promos viajan con el producto o con el sitio**, nunca por SQL desde la page: `Product` lleva las suyas y `ScrapeResult.promosDelSitio` las del sitio; las
  escribe `ProductRepository` en la misma transacción que el upsert (un run que falla no escribe ninguna).
- **Probalo con una página real**: las pruebas del parser con variantes inventadas no alcanzan (ver los fixtures de `src/test/resources/fixtures/site-promos/`).

Un test guarda la sincronía de las redes: `MediosDePagoTest.todaRedDeJavaEstaSembradaComoTarjeta` falla si Java emite una red de tarjeta que la semilla no tiene como
`tarjeta`. ⚠️ **Lee sólo `V101`** (`semillaDeV101`): una red sembrada en una migración posterior, que es lo único legal porque `V101` está congelada, **no la ve** y
el test falla aunque la base esté bien. Al agregar la primera red nueva hay que ampliarlo para que lea todas las migraciones (ver [`KNOWN_ISSUES.md`](./KNOWN_ISSUES.md)).

## Checklist al agregar cualquier sitio

- [ ] La fila de seed en `sitio` existe, con `origen='config'` y el `plataforma` correcto
- [ ] La migración que la siembra está en la `List.of(...)` de `SitioSeedSyncTest`
- [ ] Verificar que la URL responde (no da 404 ni timeout)
- [ ] Confirmar el rango de precios (sitios premium pueden estar sobre $300k)
- [ ] Frontend: una entrada en `LABELS` (`frontend/src/lib/sitios.js`) y el logo con `node scripts/fetch-site-logos.mjs` (revisar a ojo; si es blanco, sumarlo a `LOGOS_SOBRE_OSCURO`). `npm test` falla mientras falte alguno de los dos
- [ ] Primer run: revisar log `[SITIO] NOMBRE → X productos` con fotos
- [ ] Promos: la plataforma ya tiene fuente de sitio; si la home no publica pagos, `[promos] lectura de … fallida` es esperable y no es un error del alta (ver § Promos de pago)
- [ ] Si fotos = 0/X: revisar extractor de imágenes
- [ ] Si productos = 0: activar modo `headless=false` en `config.properties` para ver el browser
- [ ] Eval de categorías: 60 productos etiquetados y 90 % de acierto. `SitiosEvalTest` falla mientras el sitio no tenga set (ver [`ml-tests/eval/README.md`](../ml-tests/eval/README.md) § Eval por sitio)

## Activar modo debug visual

En `config.properties`:
```properties
headless=false
```

Esto abre el browser visible durante el scraping. Útil para ver popups, captchas o estructuras DOM inusuales.

---

## Caso 6 — Headless: la plataforma de atrás **no** es la plataforma

Una tienda puede servir los datos de una plataforma y **no ser** esa plataforma.
INPRO (`inpro.ar`) es el caso testigo: su payload trae los objetos crudos de la
API de Tiendanube —`variants[]`, `compare_at_price`, `promotional_price`,
`stock`, `sku`, imágenes en `acdn-us.mitiendanube.com`— pero la vidriera es un
**Next.js propio en Vercel**. No hay DOM de Tiendanube en ningún lado.

**Por qué importa y no es una sutileza.** Sembrarlo como `plataforma='tiendanube'`
lo rutea a `TiendanubePage`, que sale a buscar selectores de un tema de
Tiendanube que ahí no existen. Resultado: **0 productos, sin error**. Es
exactamente el bug que `V24` cerró para Rockethard y Venex, y la razón por la que
la plataforma es un dato del sitio y no una heurística sobre la URL.

### Cómo detectarlo

1. **Mirá los headers, no sólo el HTML**: `x-powered-by: Next.js` + `server: Vercel`
   sobre un dominio propio es la señal.
2. **Buscá el storefront clásico antes de darlo por hecho.** En INPRO
   `inpro.mitiendanube.com` existe pero redirige a **otra tienda**
   (`inproindumentaria.com.ar`), y los slugs candidatos dan `410`. Adivinar el
   slug `*.mitiendanube.com` es un callejón sin salida: si no lo encontrás en
   dos intentos, no está.
3. **Confirmá de dónde salen los datos**: en Next.js con App Router, del payload
   RSC embebido en chunks `self.__next_f.push([1,"<json escapado>"])`.

### Cómo leerlo

Leer el payload es **estrictamente mejor** que scrapear el DOM renderizado: trae
precio de lista, precio promocional, precio comparado, stock por variante y SKU,
que es más de lo que la vidriera muestra. Tres trampas, las tres medidas contra
el sitio real y las tres invisibles en un fixture escrito a mano:

| Trampa | Qué pasa |
|---|---|
| **El regex para un string JS escapado** | `"(?:[^"\\]|\\.)*"` es una alternancia bajo cuantificador y `java.util.regex` la implementa **con recursión**: `StackOverflowError` con un chunk de 7,5 KB, y los reales son de cientos de KB. Escaneo lineal, siempre |
| **El orden de las claves del JSON** | No es estable entre superficies. En las páginas de categoría el objeto abre con `"id"`; en las de producto abre con `"name"` y el `"id"` aparece después de `"variants"`. Un ancla `{"id":` anda en una superficie y devuelve **0 en la otra**, en silencio. `InproPage.objetosConVariants` escanea con pila y busca el objeto **dueño de la clave `variants`** |
| **Los chunks vienen partidos** | Un objeto de producto puede empezar en un chunk y terminar en el siguiente. Hay que concatenar **todo** antes de leer, y el fixture de test tiene que venir partido también o no prueba nada |

### Enumeración

Usá el **sitemap**, no la API interna: en INPRO `robots.txt` tiene `/api/*` en
`Disallow` y el sitemap declarado en `Sitemap:`. `/server-sitemap.xml` da 106
productos y 16 categorías.

Y separá **visto** de **aceptado**: un producto que la banda de precios descarta
ya se vio, así que la pasada de fallback no tiene que volver a pedir su página.
Medido en INPRO cuando `precio.maximo` era 300.000, esa distinción eran 6
fetches en vez de 38, de ~550 KB cada uno. Con la banda actual (5.000.000) no
filtra nada de INPRO y las dos cuentas dan 6 — pero la distinción sigue
valiendo para cualquier banda que sí filtre.

### La fila de seed

Igual que cualquier alta, más el `CHECK` de plataforma si el valor es nuevo
(`V27` para `inpro`). Si además el sitio inaugura un **rubro**, se amplían
una fila en `rubro` (`V138`: las tres FK a `rubro(clave)` reemplazaron los CHECK, no hay nada que ampliar), las filas de `categoria_rubro` y las
categorías nuevas necesitan su fila en la tabla `categoria` de `V13` — sin eso
la FK rechaza el upsert y, como `ProductRepository` se traga los errores SQL,
el síntoma es **"0 nuevos"** y no un error. Ver `docs/DATABASE.md`.

---

## Caso 7: Sitio PrestaShop 1.7

Las tres piezas de arriba con `plataforma = 'prestashop'`, y la URL es la
**categoría raíz** del listado (en Armytech, `/2-productos`). `PrestashopPage`
pide `?page=N` con `Accept: application/json` + `X-Requested-With: XMLHttpRequest`
desde la página ya navegada: PrestaShop responde el JSON del listado
(`products[]`, `pagination.pages_count`) en vez del HTML.

Dos trampas medidas en Armytech: las filas de marca ("Marca - Intel") vienen con
precio 0 y la banda **no** las corta porque `precio.minimo` es 0, así que la page
las descarta explícitamente; y un producto sin foto trae `cover: false`, no
`null`.

---

## Caso 8: SPA propia sobre una API JSON pública

Es el Caso 5 (plataforma nueva + page) cuando el HTML está vacío: la vidriera es un
SPA y el catálogo sale de una API. Buscá la base (`API_URL`) en el bundle de Vite y
probá el endpoint de búsqueda con `curl`. En Gamer Factory,
`core.gamerfactory.com.ar/products/search?filter={}&page=1&perPage=1000&sort={}`
(parámetros JSON URL-encoded) devuelve **todo el catálogo en una petición**, sin tope
de 100 por página. `GamerFactoryPage` la pide con `fetch` desde la vidriera ya
navegada.

Reglas medidas ahí: una respuesta sin `total`/`data`, o con menos filas que `total`
después de la última página, **lanza** (nunca 0 en silencio); y de los dos precios
que trae, `price.list` es el de tarjeta y `price.special` el de transferencia, que es
el que se muestra como precio. Sólo `strikethrough > special.ARS` es un descuento.

---

## Caso 10: Sitio Magento 2

Plataforma `magento` (`V91`), página `MagentoPage` (familia paginada: recibe `urls_extra` y `max_paginas`). Se lee el HTML
del listado, no una API: Magento suele bloquear `/graphql` (403) y `/rest/V1` (401) para clientes anónimos.

- **Paginación**: `?p=N`, 12 por página, y una página pasada el final trae 0 tarjetas (no se repite). `product_list_limit`
  se ignora. El crawl corta en la primera página sin tarjetas o idéntica a la anterior.
- **Tarjeta**: `li.product-item-info`; nombre y URL en `a.product-item-link`; precio en `data-price-amount` de
  `data-price-type="finalPrice"` (el `oldPrice` es `precioOriginal` si es mayor); imagen en `img.product-image-photo`
  (la primera diapositiva trae `src`; las demás son lazy y llevan `data-src`).
- **Un producto, varias rutas**: el mismo slug aparece bajo cada catálogo que lo contiene. Deduplicar por URL deja copias;
  `MagentoPage` deduplica por el último segmento de la URL.
- **Fallar fuerte**: 0 tarjetas en la página 1 de un catálogo lanza `MagentoPayloadException`; un catálogo muerto o un
  layout nuevo nunca es un "0 productos" silencioso.
- Catálogos extra: `sitio.NOMBRE.urls_extra=` separados por coma. Género, infantil y exclusiones son reglas de la tienda
  (ver Las Pepas en [`SITES.md`](./SITES.md)).

---

## Caso 11: Sitio Salesforce Commerce Cloud (Demandware)

Plataforma `sfcc` (`V121`), página `SfccPage` (familia simple). Cómo reconocerla: `demandware` ~250 veces en el HTML de la home y rutas `/on/demandware.store/Sites-<Id>-Site/es_AR/...`. Ninguna otra
plataforma sirve: no hay `/products.json`, ni API VTEX, ni `wp-json`.

- **Fuente**: el controlador `Search-UpdateGrid?cgid=root&srule=lowest-price&start=N&sz=100` devuelve sólo tarjetas (sin browser, sin JSON), y `root` es todo el catálogo. El id del sitio (`Sites-Dexter-Site`) se lee de la
  home, no se configura. La página igual abre la home en Playwright y hace los `fetch` desde ahí (mismo origen, pasa Cloudflare). Una página pasada el final trae 0 tarjetas.
- **El orden importa**: la relevancia por defecto perdió ~20 de 9.940 tarjetas por reordenamientos entre pedidos; `lowest-price` no. El total anunciado sale de `Search-Show?cgid=root` (`<span class="count">`);
  si llegan menos de 98 % se registra un truncamiento (no se descarta el run).
- **Tarjeta**: `<div class="product" data-pid>`; nombre en `a.link`; precio en `span.sales > span.value[content]` (una tarjeta de rango trae dos: se toma el primero, el menor); `precioOriginal` sólo de
  `strike-through list` si es mayor; imagen en `img.tile-image` (`?sw=600&sh=600`); la marca del payload no es una `marca` sembrada (rompe `fk_productos_marca`), la completa `BrandExtractor`.
- **Categoría y género**: la tarjeta no trae categoría; su `productGtmData` (atributo entre comillas simples: un nombre con `'` rompe un regex `[^']*`) lista hasta cinco ids mezclados con campañas. Los de taxonomía
  (`hombre-calzado-zapatillas`) dan la hoja sin género (`calzado-zapatillas`, hash estable como `origen_id`) y el género (los dos adultos = `unisex`). ~7 % pierde el id en el corte de cinco y queda sin hoja.
- **Fallar fuerte**: 0 tarjetas en la primera página, una home sin `Sites-<Id>-Site` o un fallo en la primera página lanzan `SfccPayloadException`; un fallo posterior corta con truncamiento.
- Alta de un sitio: fila de seed con `plataforma = 'sfcc'` y `config.properties` (`url`, `activo`); curar con `sitio_categoria` sólo las hojas donde el nombre falla (ver `V122`/`V123` y
  `NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). Para sacar las hojas de un sitio nuevo: volcar el crawl y agrupar por `sitioCategoriaOrigenId`.

---

## Caso 12: Sitio Odoo (`website_sale`)

Plataforma `odoo` (`V124`), página `OdooPage` (familia simple). Cómo reconocerla: listado en `/shop`, páginas en `/shop/page/N`, tarjetas `form.oe_product_cart` y rutas `/web/image/product.template/<id>/...`. Es HTML renderizado
en el servidor, sin API ni JSON: HTTP plano, sin Cloudflare.

- **Paginación**: `?ppg=` se ignora, así que se pagina todo. Una página pasada el final **repite la última** en vez de venir vacía: el corte es el último número de `/shop/page/N` de la primera página, o la primera página sin URLs
  nuevas. Una página vacía antes de la última anunciada registra un truncamiento (no se descarta el run); 0 tarjetas en la primera lanza `OdooPayloadException`.
- **Dos temas, un parser**: nombre de `itemprop="name"@content` (Macstation: el `<p>` visible viene acortado), si no el span de `o_wsale_products_item_title`, si no el `aria-label` del form (Gentech). Precio de
  `itemprop="price"` (numérico) o del primer `oe_currency_value` fuera de un `<del>`; el precio de lista es un `<del>` sin `d-none` (Macstation deja uno oculto en cada tarjeta).
- **Locale**: el contexto de Playwright ya es `es-AR` (`105.900,00`); sin ese idioma Odoo redirige a `/en/shop` y formatea `43,900.00`. `OdooPage.monto` lee los dos (el último separador es decimal salvo que le sigan tres dígitos) y la
  URL del producto pierde el prefijo `/en` para que la clave del upsert no dependa del idioma.
- **Basura**: Macstation lista sus descuentos con tarjeta como productos de $1,21 (`10% de descuento tarjeta de crédito`); `DESCUENTO_COMO_PRODUCTO` los descarta.
- **Sin categoría**: la tarjeta no trae id de categoría, así que no hay árbol `sitio_categoria` que curar; decide el nombre (ver las preguntas abiertas de `macstation` en `docs/SITES.md`). El sitio sí publica un árbol en `/shop/category/<slug>-<id>` (por ejemplo `accesorios-accesorios-ipad-180`), pero leerlo exige un pedido por categoría para saber a cuál pertenece cada tarjeta; no se lee. Lo que sale del nombre: `EcosistemaAppleClassifier` (equipos por modelo, correas de reloj, accesorios de iPad/MacBook/AirPods como `Otros` explícito) y `AccesorioSueltoClassifier` (fundas de iPhone sin la palabra), con sus controles en `OdooSitesTaxonomyTest`.
- Alta de un sitio: fila de seed con `plataforma = 'odoo'` y `config.properties` (`url` = el host, sin `/shop`; `activo`). Una tienda de marca propia lleva `monomarca = true` y su fila en `marca` (ver `V126`).

---

## Caso 9: Sitio detrás de un challenge de Cloudflare

El síntoma no es un 403 común: el dominio entero (incluido `robots.txt`) responde
`403` con el header `cf-mitigated: challenge` y un HTML con `<title>Just a moment...</title>`,
`__cf_chl` y `challenge-platform`. Playwright pelado **no alcanza** — el challenge es la
razón de ser de ese HTML — y el peor error es tratar esa página como "catálogo vacío":
el run termina en 0 productos y un log verde. Es exactamente la clase de bug que cierra
`FullH4rdPage` al tirar `CloudflareBlockedException`.

El bypass es FlareSolverr (`ghcr.io/flaresolverr/flaresolverr:latest`), que resuelve el
challenge con un Chromium propio y devuelve `cf_clearance` + el UA que lo ganó:

1. Sembrá `sitio.<nombre>.cloudflare=true` en `config.properties` para que el sitio quede ruteado
   por el bypass, y dejá `scraper.flaresolverr.url=http://localhost:8191` (el default ya sirve
   para la instalación portable).
2. `BaseScraper.ejecutar` resuelve **un solo** clearance por run (`FlareSolverrClient`) y
   replica esas cookies + el UA en su propio `BrowserContext`. No se resuelve por página: el
   clearance dura toda la corrida y volver a pedirlo solo agrega minutos.
3. La cookie `cf_clearance` está atada a la IP que la ganó. Con `EgressProxy` de loopback y el
   solver en la misma red, ambos salen por el mismo NAT, y por eso el replay funciona. Si movés
   el solver a otra red u otro host, el clearance deja de valer aunque las cookies lleguen.
4. En Docker la URL es `http://flare-solverr:8191` (el servicio ya vive en `docker-compose.yml`);
   el jar hornea `localhost`, así que pasá `SCRAPER_FLARESOLVERR_URL` — `ScraperConfig` deja que
   la env gane sobre la property.

Sin solver accesible, `FlareSolverrClient.resolver` devuelve `Optional.empty()` y `BaseScraper`
corta con `ScrapeResult` en error ("bloqueado por Cloudflare: no se pudo resolver el challenge"),
nunca un 0 silencioso. Verificá el bypass con una corrida real y compará contra el total que el
sitio declara (FullH4rd: 1869 de 1890 el 2026-10-12).

## Caso 13: Sitio Empretienda

Plataforma `empretienda` (`V177`), página `EmpretiendaPage`. Se reconoce por la cookie `EMPRETIENDA_SESSION`, las tarjetas `products-feed__product` y el endpoint `/v4/product`; no es Tiendanube. El alta necesita las cuatro copias del vocabulario y la fila de seed del Caso 5.

- **Sesión y paginación**: la página abre primero `/productos/` y pide `/v4/product?filter_page=N&filter_order=0` con `fetch` same-origin, la cookie de sesión y el header `X-CSRF-TOKEN` del meta de la página. La numeración empieza en 0; llegan 12 productos por página y una página con menos de 12 es la última. Un 401 dentro del JSON (sesión expirada), HTTP no exitoso o una corrida sin ningún producto utilizable son errores, nunca un catálogo vacío silencioso. Una página repetida o el límite de 60 páginas quedan señalizados como truncamiento.
- **URLs**: `p_link` es sólo el slug y pedirlo en la raíz da 404. El path de categoría sale de `categorias_flatten`: `c_link_full + "/" + p_link`. El CDN de las fotos sale de `cdn_products` y el archivo de `imagenes[0].i_link`; ninguno de los dos hosts se hardcodea. Un producto con una categoría que no está en esa lista no tiene URL: se saltea con un WARN que lo nombra y la corrida sigue.
- **Categorías**: `EmpretiendaPage` implementa `ArbolDeCategorias` con `categorias_flatten` (`idCategorias` es el `origen_id`, `c_padre` el padre) y cada producto lleva su hoja. Curar las hojas en `sitio_categoria` es parte del alta; si los nombres de la tienda no dicen qué es el producto, sumar el sitio a `NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`.
- **Precio**: se usa `s_precio_oferta` si `s_oferta = 1`, o `p_precio_oferta` si `p_oferta = 1`; el precio regular queda como `precioOriginal` sólo si es mayor. Entre las variantes disponibles se elige la más barata; una variante agotada más barata no define el precio. Sin variantes disponibles se conserva la primera como referencia de precio.
- **Stock**: alguna variante con `s_cantidad > 0` o `s_ilimitado != 0` → `true`; todas con cantidad e indicador de ilimitado informados, cantidades en 0 y sin stock ilimitado → `false`; array vacío o campos incompletos → `null`. Los agotados se conservan como productos.
- **Medido en Tazas Rayuela** (2026-12-17): 161 productos únicos en 14 páginas, 161 con foto, 98 con stock y 63 sin stock, sin estados desconocidos ni truncamiento.
