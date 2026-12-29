# Frontend: rutas y vistas

> Rutas, nav, /favoritos, /apidocs. Movido desde `CLAUDE.md` (2026-09-28), que pasó a ser sólo índice.

## Frontend (rutas)

Catálogo `/catalogo` · Picks `/picks(/:rubro(/:categoria(/:sub)))` · Para ti `/recomendados` ·
Cronjobs `/cronjobs` · Marcas `/marcas` · Suplementos `/suplementos` ·
Análisis `/analisis/mercado` · `/analisis/oportunidades(/:badge)` ·
Cuotas `/financiacion` · Favoritos `/favoritos` ·
Outfits `/outfits` · PCs `/pcs` · Historial de precios `/historial/:key`.
`/tendencias` redirige a `/analisis/mercado`. `/grupos` se borró (2026-11-14) y redirige a
`/catalogo`: comparar tiendas vive en el gráfico de `/historial/:key` (abajo).

## Filtros de `/catalogo`

`components/CatalogoFilterBar.jsx` es la barra pegada bajo el buscador: píldoras **Categoría**, **Marca** y
**Más filtros**, el control de género, el total y la fila de chips aplicados con "Limpiar todo". Los paneles
viven en `components/filtros/` y la lógica pura en `lib/filtros/`. La categoría viaja a `/api/data` como `categoria`, repetido por cada una.

| Ancho | Categoría y Marca | Más filtros | Género |
|---|---|---|---|
| 900 px o más | popover bajo la píldora | cajón derecho | en la barra |
| menos de 900 px | hoja inferior (se cierra arrastrando el tirador) | hoja inferior | dentro de Más filtros |

Los tres son diálogos Radix (foco atrapado, `Escape`, el foco vuelve a la píldora), se cargan con `lazy` y se
precargan al apoyar el puntero, el dedo o el foco.

| Panel | De dónde sale y cómo se llega a todo |
|---|---|
| Categoría | `facets.arbolCategorias` (por `rubro`, no por regex del nombre). Indumentaria se agrupa en Calzado, Arriba, Abajo, Accesorios y **Otras** (lo que no matchea). "Ver las N" abre el resto. Mirar un rubro no filtra |
| Subcategorías | dentro de Categoría, sólo con **exactamente una** categoría elegida; cambiar las categorías las borra. Reemplazan a "Actividad" |
| Marca | `facets.marcas` completo: las que más productos tienen, índice A-Z (`#` para lo que no empieza con letra) y buscador |
| Precio | histograma `facets.precios` (escala logarítmica) con dos manijas y campos Desde/Hasta; una manija en el extremo es "sin límite" |
| Talle | `lib/filtros/talles.js`: Calzado (36 a 46 primero), Ropa y "Ver otros talles" |
| Resto | señales de precio (`badge`), gama (`segment`), estampado, escote, calce (`fit`), deporte, "Ropa para entrenar" (`gymrat`, con sus sub-chips locales) y "Packs y combos" |

- `arbolCategorias` y `precios` vienen sólo de `/api/facets`, no de `meta.facets` de `/api/data`. Sin ellos,
  Categoría usa `facets.categorias` bajo indumentaria y Precio muestra sólo los campos.
- El **Color** no está en el panel (el dato no es confiable). El estado y `colorDominante` siguen, y un color
  activo aparece como chip removible.
- **Varios toques, un pedido:** los cambios hechos desde los filtros salen 250 ms después del último
  (`SET_FILTER` con `agrupar`, o las acciones `TOGGLE_*`) y abortan el pedido anterior. Primera carga, búsqueda,
  orden, paginado y "Limpiar todo" no esperan.
- Sin resultados y con filtros puestos, la grilla muestra los chips para sacarlos.
- Deporte: las etiquetas viven en `lib/deportes.js`; un código desconocido se muestra tal cual.

## Otras rutas y vistas

**`/picks` tiene una card "Gymrat" al final del carrusel de rubros** (y un chip
equivalente en la fila de rubros de la grilla). No es un rubro: `lib/rubros.js` sigue
siendo el dominio de la base. La card pide `fetchMejores('', { gymrat: true })`
→ `GET /api/mejores?gymrat=true`, que junta los productos `gymrat` de las marcas
gym (Bulks, Fuark, Fursten, Baesics, Monkyforce y Under Armour; ver
`SiteClassification.esMarcaGymPicks`); `'gymrat'` es sólo la clave interna de estado/cache del panel y nunca
viaja como `rubro`. Dentro de la galería de Gymrat hay un selector **Hombre | Mujer** (arranca en
Hombre): pide `fetchMejores('', { gymrat: true, genero })` → `GET /api/mejores?gymrat=true&genero=hombre|mujer`
y cachea cada género por separado (`gymrat:hombre`, `gymrat:mujer`); la card de la entrada sigue pidiendo
Gymrat sin género.

**Cada paso de `/picks` es una ruta**: `/picks` (rubros) · `/picks/<rubro>` (galería; el neutro es
`/picks/todos`) · `/picks/<rubro>/<categoria>` (detalle, slug de `lib/cat.js` `slugify`) ·
`/picks/<rubro>/<categoria>/<sub>` (chip de subcategoría, mismo `slugify` sobre `productos.sub_categoria`: `inalámbrico` → `inalambrico`, `80 plus` → `80-plus`) ·
`/picks/gymrat/<hombre|mujer>[/<categoria>]`. `PicksPanel` lee todo de la URL y `App.jsx` lo monta en
**una sola** ruta `picks/*`: rutas separadas lo remontarían y perdería la cache por rubro. Un link viejo
`/picks/<categoria>` (primer segmento que no es rubro) se redirige con `replace` al rubro dueño de la categoría.
La landing y la grilla tienen buscador (`?q=`) y la grilla orden (`?orden=nombre`; por defecto, más productos primero y
`Otros` al final; en `hogar`, `construccion` y `electrodomesticos` el backend no manda `Otros`). La búsqueda corre en el cliente sobre lo ya cargado (`lib/picks.js`): compara desde el inicio de cada
palabra, sin acentos, contra la categoría y sus subcategorías, y debajo ofrece las coincidencias de otros rubros. Cada
tarjeta tiene atajos que abren la subcategoría. La foto de una categoría es la del pick con precio más cercano a la
mediana; la de un rubro sale de `CATEGORIA_DE_PORTADA`. Los colores por rubro y por etiqueta son los pasteles de
`lib/pasteles.js`, con tinta `#26231F` en los dos temas. Los dos carruseles (`CategoryPicksCarousel` + `useCarrusel`)
usan scroll nativo con snap; la barra cuenta contra el total real y el centinela sigue paginando.
El detalle muestra **todos** los productos de la categoría como carrusel **o** como grilla, nunca ambos; el
toggle se recuerda en `localStorage` (`picks:viewMode`), igual que `/favoritos`.
`celulares` (`V140`) es el último rubro de `lib/rubros.js` (ícono 📱); sus chips son `celulares/Celular` con la sub `Smartphone` y, desde `V161`, `celulares/Accesorio de Celular` con `Funda`, `Protector`, `Cargador`, `Batería Externa`, `Cable`, `Soporte` y `Repuesto` (los accesorios dejaron `Celular`). `V161` también mueve los chips `Tinta`, `Tóner` y `Filamento` de `tecnologia/Impresión` a `tecnologia/Insumo de Impresión`, y saca `Malla` de `Reloj` y `Pasta térmica` de `Cooler`. `electrodomesticos` (`V139`) es el anterior; sus chips son `electrodomesticos/Pequeño Electrodoméstico` y `electrodomesticos/TV y Audio` (las 8 subs que se mudaron; `tecnologia/TV y Audio` conserva las 10 porque las tiendas con rubro forzado siguen teniéndolas). `tecnologia/Networking` (`V141`, antes `tecnologia/Red`) tiene ocho chips con las etiquetas de `NetworkingReglas` (`Router`, `Mesh`, `Access Point`, `Switch`, `Repetidor`, `Placa y Adaptador`, `Cable de Red`, `Conector`); `tecnologia/Cable` perdió su chip `red`. `oficina/Mousepad y Mat` (`V142`, reemplaza a `Mousepad` y `Mat Escritorio`) tiene siete chips con las etiquetas de `MousepadReglas` (`Antifatiga`, `Apoyamuñecas`, `Mousepad Ergonómico`, `Mat de Escritorio`, `Mousepad RGB`, `Mousepad XL`, `Mousepad`) y `oficina/Escritorio` un solo chip, `Motorizado`; `tecnologia` ya no tiene chips de pads. `tecnologia/Reloj` (`V143`) tiene cuatro chips (`deportivo`, `malla`, `smartwatch`, `analógico`: se guardan en minúscula, la etiqueta lleva mayúscula) e `indumentaria/Reloj`, uno solo, `analógico`: el reloj común es `indumentaria` en las tiendas sin rubro forzado. `V144` suma cinco categorías de `electrodomesticos` con chips en Title Case: `Lavarropas` (`Lavarropas`, `Lavavajillas`, `Secarropas`), `Cocina y Horno` (`Cocina`, `Horno`, `Microondas`, `Anafe`), `Heladera` (`Heladera`, `Freezer`, `Cava`, `Exhibidora`), `Calefactor` (`Caloventor`, `Convector`, `Estufa`, `Panel`, `Radiador`, `Tiro Balanceado`, `Sin Salida`) y `Termotanque` (`Eléctrico`, `A Gas`); ninguna tienda forzada las tiene, así que no hay chips bajo otro rubro. `Artículo de Bebé` (`juguetes`), `Salud` (`belleza`) y `Librería` (`oficina`) son categorías de rubros que ya existen y no tienen subs: aparecen en el listado de su rubro sin chips, y `rubros.js` no cambia.
Los chips de subcategoría salen de `subCategorias` en `/api/mejores` (tabla `sub_categoria_chip`; `lib/subcategorias.js` sólo los convierte y busca por slug) y el
chip activo es el tercer segmento: elegir uno navega, "Todos" vuelve a la ruta de la categoría. Un `<sub>` que no
corresponde a ningún chip se descarta con `replace` hacia la URL de la categoría. Gymrat no tiene este nivel. El
filtro es del servidor: con un chip activo el detalle pide `/api/mejores/picks?subCategoria=<valor>` (cambiar de chip
reinicia lista y cursor), no muestra los destacados sin filtrar y el encabezado cuenta el `total` de esa sub. Filtrar en
el cliente fallaba en subs profundas (`/almacenamiento/hdd`: 2 de 61, el centinela dejaba de paginar antes de llegar).

**Filtro por deporte** (`?deporte=<código>` en la URL del detalle, ej. `/picks/indumentaria/calza?deporte=running`; no es un segmento de la ruta porque se combina con la sub y la capacidad): el deporte salió de las subs de indumentaria y calzado (la sub es solo el tipo de prenda) y vive en `productos.deporte`. Bajo la fila de subs aparece otra fila de chips, `Todos los deportes` + un chip por deporte con su cuenta (`Running (104)`), tomada de `deportes` de `/api/mejores` (solo los deportes que la categoría tiene en ese contexto; sin ninguno no hay fila). Los rótulos salen de `lib/deportes.js` (`deporteLabel`, el mismo de los chips de "Más filtros" del catálogo; `tenis` se muestra `Tenis y pádel` como en la tabla `deporte`). El filtro es del servidor: con un deporte activo el detalle pide `/api/mejores/picks?deporte=<código>` (con la sub, si hay una, y reinicia lista y cursor), muestra solo lo que devuelve y el encabezado cuenta su `total`. Elegir un deporte reinicia la capacidad; cambiar de sub lo conserva; un deporte que la categoría no ofrece se descarta con `replace`. Los productos con deporte vetado (`futbol`, `tenis`...) no aparecen en el detalle sin filtro: solo salen eligiendo su chip.

**Tercer nivel por capacidad** (`/picks/<rubro>/<categoria>/<sub>/<capacidad>`, sólo `tecnologia/Almacenamiento`, `RAM`, `GPU`, `Fuente` y `Cooler`; en `Fuente` la fila se llama `Potencia` y sus cubetas son vatios: `Hasta 500 W`, `550–650 W`, `700–850 W`, `1000 W o más`; en `Cooler` se llama `Radiador` y sus cubetas son el largo del radiador de una líquida: `120 / 140 mm`, `240 mm`, `280 mm`, `360 mm o más` (las demás subs de `Cooler` no declaran radiador y no muestran fila); el título viene en `capacidadTitulo`): bajo la fila de subs aparece
una segunda fila de chips con las cubetas que devuelve el servidor (`capacidades[]` de `/api/mejores/picks`: `128 GB o menos`, `250 GB`, `1 TB`...,
con su cuenta; sólo las que tienen productos), más "Todas". El chip activo es el cuarto segmento de la URL y se manda como `capacidad`; elegir otra
sub lo reinicia, y un slug que no está entre las cubetas de la sub se descarta con `replace`. Sin sub no hay capacidad (el segmento no existe).

**`/picks` en `belleza`** (antes `perfumeria`; `/picks/perfumeria/...` redirige a `/picks/belleza/...`): la galería lista las categorías reales del rubro (`Perfume`, `Desodorante`,
`Maquillaje`, `Cuidado de la Piel`, `Cuidado del Cabello`). Cada una trae chips por subcategoría (`subCategorias` de `/api/mejores`) que filtran por
`subCategoria` en el servidor (mismo mecanismo que los chips de tecnología). Las cards grises "Próximamente" de la versión anterior eran un mock y se borraron cuando las categorías existieron.

**`/analisis/oportunidades` se filtra por rubro y juzga con `/api/data`.** Una fila de chips
(`RUBROS` de `lib/rubros.js`, sólo texto) elige el rubro y lo deja en la URL como `?rubro=`, así que
se comparte y sobrevive al drill-down y al "Volver" (`lib/oportunidades.js`: `rubroDeQuery`,
`rutaOportunidades`). La página y el drill-down (`/analisis/oportunidades/:badge`) leen de
`GET /api/data` con el mismo `rubro` y la misma `excluirCategoria` fija (`EXCLUIR_CATEGORIAS` =
`Otros`, `Alimentos`, un único dueño en `lib/oportunidades.js`), de modo que una cifra y la lista
detrás coinciden. `SENALES` es el único dueño de título, frase y orden de cada badge; las cuatro
positivas, en el orden de la página, son `all_time_low` (`baja_historica`, la mayor caída relativa
contra su máximo histórico), `verified_deal` (`desc_pct`), `below_market` (`mercado_asc`: `ml_score`
ascendente) y `price_dropping` (`baja_historica`: su precio tachado no está verificado).

La página pide esas cuatro señales (32 filas cada una, `hooks/useOportunidades.js`) y con eso pinta;
el total del rubro y las cifras de En demanda, Caro para el mercado y Descuento dudoso llegan después
y **nunca bloquean ni rompen la página**: si uno falla, sólo se oculta su pieza. Si falla una de las
cuatro, es la pantalla de error con "Reintentar". Un cambio de rubro con pedidos en vuelo descarta
las respuestas viejas (en la página y en el drill-down) y, igual que al salir de la ruta, aborta los pedidos: el
browser abre 6 conexiones por origen y los abandonados dejaban a la página siguiente esperando en la cola; mientras llega el nuevo, el contenido
anterior queda al 50% con `aria-busy`. "Donde coinciden más señales" elige con
`elegirDestacados` los productos con dos o más señales positivas (por cantidad, luego pesos
ahorrados, luego url; uno por categoría y por nombre+tienda); cada fila (`armarFila`) saca a los
destacados y los duplicados, topea 2 por categoría y completa con los salteados si quedó corta; lo
que ya salió en una fila anterior va al final, porque dos señales comparten orden. El
ahorro (`ahorro`) es `precioOrig - precio` sólo con `ml.ofertaReal`; si no, no se muestra. El
porcentaje de "Otras señales" es el real contra el total del mismo rubro y exclusión (la barra mide
ese ancho, no un múltiplo). La página no muestra fecha: `meta.fecha` es la hora del pedido, no la
del precio.

El drill-down abre en el orden propio de la señal (`?orden=`; además, menor y mayor precio), con
favorito y comparar funcionando contra el estado de la app (las dos rutas reciben `favoritos`,
`comparar` y los toggles estables, como `RecomendadosRoute`). `ProductCard`/`ProductGrid` aceptan
una prop opcional `senal` (string): la última línea de la card pasa a ser el ahorro o la
siguiente señal distinta de la de la sección; sin la prop nada cambia y la card sigue memoizada.

**En `/marcas` la URL es el estado** (`?rubro=&orden=&q=&marca=`, sin los valores
por defecto). Abrir una marca agrega historial (`marca`, sin distinguir
mayúsculas) y los filtros lo reemplazan. La categoría y el orden de productos de
una marca no van en la URL, y su encabezado describe la marca entera, sin el
filtro de rubro de la grilla.

**Logos de `/marcas` son archivos del repo** (`frontend/public/brand-logos/`,
mapa marca → archivo en `src/lib/brandLogos.js`, fuentes y licencias en el
`README.md` de la carpeta). Clearbit, que se usaba antes, ya no resuelve
(NXDOMAIN, 2026-10-22). Una marca sin entrada muestra su nombre sobre la placa; un
logo blanco va en `LOGOS_SOBRE_OSCURO` para que se dibuje sobre placa oscura.

**Un solo header fijo** (`.app-header` en `AppLayout`): Topbar + nav, `position: fixed`
con el safe-area de iPhone, y `.app-shell` reserva su alto con `padding-top:
var(--sticky-offset)` (medido por ResizeObserver sobre el header entero). No es
`sticky` a propósito: el catálogo scrollea un contenedor interno (`.grid-wrap`) y el
detalle de picks scrollea la ventana; dentro de un shell de `100dvh` un header sticky
se iba con la ventana. Toda barra sticky de página va a `top: var(--sticky-offset)`.
Bajo 768px la fila del nav no existe (`--tabbar-h` mide 0): se navega con el ☰, que `AppLayout`
le pasa al Topbar por la prop `menu` (`NavDrawer`). El logo se esconde bajo 640px porque con él la
fila no deja lugar a los rubros; el cajón lo muestra. De 768px en adelante la fila scrollea de
costado si no entra (`.primary-nav-scroll`, lleva el destino activo a la vista).

**Armadores y Análisis comparten un solo panel** (`NavMenubar`, Radix `NavigationMenu`) que se
desliza y cambia de tamaño entre los dos botones. El tamaño de cada menú está en `PANELES`; el
`Viewport` va fuera de `.primary-nav-scroll`, que lo recortaría. La ilustración y la línea de cada
destino salen de `escena` y `descripcion` en `nav-config.js` (`NavEscena`). La sombra es un
elemento aparte (`.nav-visor-marco`): con `filter: drop-shadow` la animación perdía la mitad de los
cuadros.

**La marca es Scrappy** y vive en un solo archivo: `public/favicon.svg` es la pestaña y
lo que dibujan `BrandMark`/`BrandLockup` (`components/brand/Brand.jsx`) en Topbar,
splash y login. `public/apple-touch-icon.png` (180×180, iOS no acepta SVG) se renderiza
desde ese SVG sin esquinas redondeadas; si cambia el SVG, se regenera.

**El Topbar es una sola fila** (logo · rubros · indicador de inflación y dólar · ML · usuario). La
fila de chips por sitio se sacó (2026-10-22): ya nada setea `sitioFiltro` (queda en `''`); una
tienda de marca propia se filtra por marca. El indicador (`IndicadorIndices`, de `/api/indices`)
es un botón `shrink-0` de 40px que **no** está dentro de `.topbar-meta` (que se esconde bajo
768px): a 1280px o más muestra las 12 barras y la línea del dólar, de 1100 a 1279 sólo las cifras y
por debajo las barras y la inflación del mes (sin inflación, el dólar); más ancho entre 768 y 1099
empuja el menú de usuario fuera de la pantalla cuando está el botón de scraping. Mientras carga ocupa el
mismo lugar y si no hay dato no dibuja nada. Abre un panel Radix Dialog por portal, nunca adentro
del header, porque el `backdrop-filter` del header es el bloque contenedor de todo `position:
fixed` descendiente: en 768px o más es un popover no modal anclado al botón, en mobile una hoja
modal que se cierra arrastrando (`useArrastreCierre`). La lógica pura (variaciones mensuales,
extremo de 12 meses, costo de $100.000 de hace un año, fechas `YYYY-MM-DD` leídas por partes) vive
en `lib/indices.js`.

**El nav tiene dos menús y cuatro links, y la división es semántica**
(`nav-guardados-armadores`, 2026-09-22): el menú **Armadores** nombra los tres
armadores y nada más (`/outfits` · `/suplementos` · `/pcs`); el menú
**Análisis** las tres vistas de análisis; y **Guardados** es un *link*, no
un menú, porque hay un solo destino. `Marcas` salió a primer nivel: es una
vista de exploración del catálogo, no un armador.

**`/historial/:key` dibuja una curva suave, pero el dato sigue siendo un escalón.**
`precio_historico.fecha` es un `DATE` y el upsert escribe una fila sólo cuando
el precio cambia: el precio rige hasta el próximo registro. Por eso el eje X es
temporal (no un slot por registro), hay **una fila por día** (`serieDiaria`),
una ventana que empieza entre registros abre con el precio vigente, toda
ventana cierra hoy, y el **promedio se pondera por tiempo**. La curva
(`monotone` + `connectNulls`) sólo se ancla en los cambios y en los extremos de
los datos, así que entre dos cambios muestra precios que no existieron: el
tooltip y el punto de hover leen `vigente`, el precio que rigió ese día. Un
solo registro ya alcanza (es una recta hasta hoy); sólo una ventana de cero
días no se dibuja. Los rangos (`1D`…`1A`, `Todo`) acotan gráfico **y** stats,
pero **la vista no se recorta al primer registro**: `Todo` muestra como mínimo
12 meses (la historia entera si es más larga), y los datos arrancan adentro en
`desdeDatos`; las stats cuentan sólo desde ahí. Si no, un producto visto hace
una semana estiraba esa semana a todo el ancho. El sparkline de `DetailPanel`
usa la misma serie pero acotada a los datos: en 280px, un año vacío no deja
ver nada.
El eje Y es el del **producto**, nunca uno fijo por categoría: una escala de
categoría aplasta un -20% a unos pocos píxeles. La categoría entra como
contexto — mediana y banda q1–q3 de `distribucionCategorias` (`/api/tendencias`,
precios **unitarios**, se multiplican por `cantidadUnidades`) — y la mediana se
mete en la escala sólo si está a menos de un rango propio de la serie; más
lejos, un aviso "fuera de escala". Sin stats o con `n < 5`, se abstiene.
Lógica pura en `lib/serieHistorial.js`.

**Si otras tiendas venden el mismo producto, el gráfico suma una línea por tienda.**
`GET /api/producto/{key}/comparado` trae los otros miembros de su grupo (el agrupado de
[`GROUPING.md`](./GROUPING.md)) con su historial. Es **aditivo**: con `[]`, con el pedido
pendiente o fallado, el gráfico es exactamente el de una tienda. Con hermanos, la serie propia
conserva área, stats, rangos y banda; cada tienda suma una `Line` (`connectNulls`), el eje Y se
estira para incluirlas, una leyenda (`ul[aria-label="Tiendas"]`) da sitio y precio actual, marca
"más barato" sólo entre las que tienen stock y punteada/atenuada la "sin stock"; cada tienda abre
su publicación en pestaña nueva. El tooltip lista el precio que regía en cada tienda ese día
(`vigentesEn`: último punto ≤ día; una tienda sin precio todavía no aparece). Las stats son sólo
del producto propio. Lógica pura en `lib/serieComparada.js`.

⚠️ **`/armadores` NO existe más.** Era la misma idea que `/favoritos` en otra
ruta, y el reparto no cerraba: los outfits guardados habían salido de
`/favoritos` hacia `/armadores` en `saved-pcs-armadores`, mientras `Outfits`
colgaba del menú `Guardados` apuntando al **armador**, no a lo guardado.
`/favoritos` junta ahora las tres colecciones, y **una PC guardada se trata
exactamente como un outfit**: es una cosa guardada que tiene partes (`slots` o
`picks`), con la misma fila, el mismo slide y las mismas acciones.
`lib/guardados.js` convierte las tres colecciones en una sola forma (*entrada*) y
es el único que sabe en qué se diferencian.

| | |
|---|---|
| **Dos vistas, una elección guardada** | Carrusel o lista (`localStorage`, `favoritos:viewMode`). Las dos tienen los mismos filtros (Todos, Productos, Outfits, PCs, con su cuenta), orden y acciones. En los dos casos lo que no tiene stock o está descontinuado va al final |
| **Quitar no pregunta: se deshace** | `hooks/useQuitados.js` saca la fila al instante y **demora el `DELETE` real** hasta que se cierra el aviso (6 s, en pausa con el mouse o el foco encima). Deshacer o Ctrl+Z la devuelven a su lugar sin tocar el servidor. Varios seguidos comparten un aviso |
| **Salir confirma** | Cambiar de ruta, ocultar o cerrar la pestaña manda lo pendiente con `keepalive`. Cerrar sesión espera esos borrados antes de cortarla (`onBeforeLogout`, hasta 3 s). Una pestaña muerta dentro de los 6 s puede conservar el favorito |
| **Un borrado que falla vuelve** | La fila reaparece y el aviso ofrece Reintentar hasta que se lo cierra. Depende de que la API conteste el error: `FavoritosRepository.eliminarFavorito` no atrapa la excepción |
| **La estrella sigue al estado, no al servidor** | Lo quitado sale de `S.favoritos` en el momento (`SACAR_GUARDADO` / `DEVOLVER_GUARDADO`), así que la estrella del panel ya se ve apagada. Volver a marcarlo cancela el borrado pendiente |
| **Señal e historial se piden de a uno** | `usePrecioGuardado` los pide cuando la fila está a 200px de verse (en el carrusel, sólo el centro) y los recuerda mientras dura la visita. Con menos de dos puntos no hay línea |
| **Una sola colección abierta a la vez** | El estado es la clave de la entrada, no una bandera por tipo |
| **Los colores no son los de la app** | Violeta para la acción principal y lavanda para lo activo; ni naranja ni botón negro. La escena toma el pastel del rubro, y en oscuro su tono de `TONO_RUBRO`: un rubro nuevo necesita los dos |
| ⚠️ **Hay UN solo panel de detalle, y un llamador flaco lo dibuja a medias** | `DetailPanel` es el mismo archivo para `/catalogo` y para un ítem de un outfit o una PC guardada. Pero un ítem guardado es la **foto** de `saved_outfit_item`/`saved_pc_item` (`slot, sitio, nombre, precio, url, img, marca`): sin `ml` no hay veredicto de respaldo ni segmento; sin `categoria` no hay regla de precio; y "Ver historial completo" está gateado por `p?.key`. Se veía como otro panel, y era el mismo con menos datos. Los dos repositorios ya hacían `LEFT JOIN productos` para `precioActual`, así que mandan también `producto_key` (`null` si el producto ya no existe) y el panel se hidrata solo con `GET /api/producto/{key}` cuando le falta el `ml` (y lo pide siempre que haya `key`, por las promos: ver § Promos de pago). **La foto gana sobre el catálogo vivo** (`{ ...vivo, ...item }`): el panel muestra el mismo nombre y precio que la tarjeta desde la que se abrió |

El estado no se movió: `savedOutfits`/`savedPcs` ya vivían en el reducer de
`AppLayout` y ya los cargaba esta misma ruta.

**El opt-out de los mails de baja de precio vive en `/favoritos`**, junto a los filtros
(`AvisosBajaPrecio`, entrado a `FavoritosPanel` por la prop `avisos` desde `FavoritosRoute`): un
interruptor "Mail si baja más de 5%", visible también sin favoritos, contra
`GET`/`PUT /api/notificaciones/preferencia`. No se renderiza mientras la preferencia es
desconocida. Una cuenta sin email ve en cambio "Para recibir avisos, pedile a un administrador que
cargue tu email" (sin formulario: el email lo carga sólo un ADMIN desde `/admin/manage/users`). Si el guardado falla conserva el
valor anterior y lo dice. Es el destino del enlace del pie del mail.
`/apidocs` — **Consola API**, pública y **sin entrada en el nav**: no hay
botón ni link en ninguna parte de la app, para ningún rol. Se llega tipeando
la URL. Es una **página standalone**: se rutea en `App.jsx` como hermana de
`/splash`, fuera del árbol de `AppLayout`, así que swagger-ui se queda con el
viewport entero y no hereda sidebar ni topbar. Su único adorno es un link
"← Volver" (un visitante anónimo que lo clickea cae en `/login`, que es lo
correcto: la app sí está gateada).

⚠️ **Lo que protege la superficie administrativa es el BODY, no la ruta.**
`GET /api/openapi.yaml` es `PERMIT` en `ApiRoutePolicy`, y
`OpenApiDocumentController` **filtra al servir**: borra toda operación con
`x-access: ADMIN` y descarta entera la path que se queda sin ninguna. De **86**
operaciones documentadas viajan **51** — las 8 `PERMIT` + las 43
`AUTHENTICATED`, exactamente lo que alcanza un VIEWER. Las 35 `ADMIN`
(`DELETE /api/db/productos`,
`/api/agent/**`, `/api/usuarios/**`, `POST /api/scrape`…) **nunca cruzan el
cable**. Filtrar en el frontend sería teatro: el documento completo igual
viajaría y se leería en la pestaña Network.

El recurso del classpath **no se toca** — `OpenApiRouteCoverageTest` lo afirma
byte-idéntico a `docs/openapi.yaml`, y esa garantía es sobre el artefacto, no
sobre la respuesta. El deny-list de try-it-out
(`frontend/src/lib/apiDocs/nonExecutableOperations.js`) bajó de 10 a **3**
entradas por lo mismo: las siete que se fueron eran `ADMIN` y ya no llegan a
la página; quedan las tres de auth, que mutan la sesión de quien llama.
`MlStatusPanel`, `GpuTrainingOverlay` y `AgentChatPanel` son componentes montados
a nivel `AppLayout`, no rutas.

---

## `/analisis/mercado`

Responde "qué pasó con los precios": el cambio de los productos contra su propio precio de hace 7 o
30 días, por rubro, y si vale la pena comprar ahora. Lo alimentan `GET /api/mercado?dias=7|30` (la
foto entera) y `GET /api/mercado/precio` (el "¿Está caro?"); contrato en `docs/API_REFERENCE.md`.

**Estado en la URL** (`lib/mercado.js`: `diasDeQuery`, `armarQuery`, `rubroDeMercado`): `?dias=7`
(30 es el default y no se escribe) y `?rubro=<clave>`. Un valor inválido cae al default. Cambiar el
período conserva el rubro; los cambios usan `replace`, así que no ensucian el historial.
`useMercado` baja el período pedido y precarga el otro, de modo que alternar es instantáneo.

**Qué muestra**, de arriba abajo: titular con la cifra (`tituloDeMercado`) y el selector de período;
un gráfico de barras por rubro (o por categoría si hay rubro) con un área verde hasta la inflación (hasta
cero en 7 días), la línea de inflación y la del dólar; 100 productos; semanas; los que más suben y
bajan; "Cuánto sale lo normal" (rangos p10..p90 por categoría); "¿Está caro?"; descuentos por tienda con enlaces a
`/analisis/oportunidades`. En 7 días no hay inflación (se mide por mes) y se compara sólo con el
dólar. Un rubro sin historial suficiente muestra "Faltan días para comparar" y el enlace a 7 días.

**Los umbrales tienen un único dueño**: `UMBRALES` en `lib/mercado.js` (igual ±0,05, "casi todos"
99,5, mínimos de tiendas 500/100, filas iniciales 8, etc.). Las frases de cada bloque son funciones
puras de ese archivo y se leen igual en pantalla, en la tabla `sr-only` y en el `<output>` único.

**Archivos**: `components/mercado/` (`MercadoPanel` es el contenedor; el resto son bloques
presentacionales), `hooks/useMercado.js`, `hooks/usePrecioDeMercado.js` (debounce 250 ms),
`hooks/useReordenar.js` y `hooks/useContador.js` (movimiento). El estilo es `.mer-*` en `styles.css`.

**Movimiento**: sólo `transform` y `opacity`. La entrada de 850 ms se juega una vez, con el primer
dato (`entrada` en `MercadoPanel`); un cambio de período no la repite: las barras van de un valor al
otro (320 ms) y el porcentaje del titular cuenta. Los bloques de 100 productos y semanas animan al
entrar en pantalla (`useVisibleUnaVez`); sin `IntersectionObserver` quedan en su estado final.

---

## Tema, tipografía y campos

- **Fuente:** Geist / Geist Mono vía `@fontsource-variable/*`, empaquetadas en el
  build (sin CDN: la instalación portable corre offline).
- **Tamaño:** `html { font-size: clamp(15px, .9rem + .25vw, 17px) }`; todo en `rem`
  escala con el viewport. Un `font-size` en `px` no escala.
- **Modo oscuro:** clase `dark` en `<html>`, que redefine los tokens (`--bg`,
  `--s*`, `--t*`, `--p`, `--sem-*`…) en `:root.dark`. Lo maneja
  `hooks/useTheme.js` (localStorage `theme`, si no `prefers-color-scheme`); el
  script inline de `index.html` lo aplica antes del primer paint. El botón es
  `ThemeToggle`, en el Topbar antes del menú de usuario.
- **Colores nuevos:** siempre con un token, nunca hex. `lib/colors.js` → `SEMANTIC`
  devuelve `var(--sem-*)`, así que un sufijo de alpha (`${color}33`) no anda: se usa
  `color-mix(in srgb, <color> 20%, transparent)`.
- **`--on-accent`:** el color de texto/icono sobre un relleno de acento (`--p`, `--g`,
  `--r`, `--y`, `--sem-*`): blanco en claro, tinta oscura en oscuro (allá los acentos
  son claros y el blanco no llega a 4.5:1). Nunca `#fff`/`text-white` sobre un acento:
  `text-on-accent`. El blanco se queda sólo sobre fotos, scrims oscuros y logos.
- **Cambio de tema sin transiciones:** `useTheme` inyecta
  `*{transition:none!important}` durante el cambio y lo quita dos frames después
  (como `disableTransitionOnChange` de next-themes); sin eso, los `transition: all`
  animan cientos de elementos a la vez (~400 ms con 300 cards).
- **iOS:** en touch o `<768px` los campos tienen `font-size` mínimo de 16px (por
  debajo, Safari hace zoom al enfocar). Nunca fijes el tamaño de un campo inline
  (`style={{ font: … }}`): un estilo inline le gana a esa regla. Usá una clase
  (`text-[.82rem]`). `color-scheme` y los dos `<meta name="theme-color">` siguen el tema.

---

## Card y panel de detalle

`ProductCard` la usan `/catalogo`, `/recomendados`, las filas de `/analisis/oportunidades` y la página de un badge de Oportunidades. La card **no linkea a la
tienda**: el botón `.card-abrir` (foto y texto) abre `DetailPanel`; favorito y comparar son sus hermanos, nunca botones adentro de otro; y "Ver en {sitio}" es el pie fijo del panel. `PickCard` (Picks) es otro componente.

| Pieza | Qué hace |
|---|---|
| `lib/reglaPrecio.js` + `ReglaPrecio` | Reemplaza a la barra, el gauge, el box plot y el percentil. La banda q1–q3 ("lo habitual") ocupa siempre del 30% al 70%; el punto se ubica por tramos contra `fence_low`/`fence_high`. Compara `precioUnitario ?? precio` contra el segmento, o la categoría si no hay. Sin q1/q3 no se dibuja |
| `lib/veredicto.js` | **Un** veredicto por card, por prioridad de badge y después la señal. Las etiquetas salen de `lib/colors.js` sin el emoji. Sin stock, lo reemplaza "Visto con stock el 3/12" |
| `lib/precioProducto.js` | `-71%` sólo con `ml.ofertaReal`; un descuento dudoso muestra el precio tachado y nada más |
| `useRecomendacion` | Trae la recomendación y los índices para el veredicto del panel |
| `ComoEvaluamos` | Desplegable con los números: mediana, promedio, dispersión, IPC, confianza |

**Panel:** hoja desde abajo en `<900px`, lateral de 480px en desktop. Se cierra con el botón, Escape, el fondo o
arrastrando la foto hacia abajo (25% del alto o un gesto rápido). "Eliminar del catálogo" vive acá y sólo lo ve un admin.

**Favoritos:** en el panel, `AppLayout.handlePanelFavorito` llama a la API además de cambiar el estado; en la card lo hace
la card. Un llamador nuevo tiene que hacer las dos cosas, o la estrella se marca y se pierde al recargar.

**Para ti:** el evento `ver` sale del pie del panel, por el `onVer` que viaja en `OPEN_DETAIL`. Abrir el panel no cuenta como `ver`.

### Movimiento

Duraciones y curvas son tokens `--dur-*` / `--ease-*` en `styles.css`; los tiempos que necesita JS están en `lib/motion.js`.

- Sólo se animan `transform` y `opacity`. Con `prefers-reduced-motion` quedan fundidos de 120 ms.
- **La cascada es sólo de la primera página** (`usePrimeraPagina`); las cards del scroll infinito no la repiten. La clase va
  en la `.celda` que envuelve a la card, no en la card, para no romper su `memo`.
- **El centinela del scroll infinito no se monta mientras carga la primera página**: si está, pide la página 0 por segunda vez.
- El skeleton aparece recién a los 300 ms (`useRetraso`); al cambiar un filtro, la grilla anterior queda al 50%.
- El panel sigue montado 220 ms después de `CLOSE_DETAIL` (`useSalidaDiferida`); un test que espera que desaparezca usa `waitFor`.
- La foto que viaja de la card al panel es una copia en `document.body` (`useViajeFoto`), que se saca al terminar o cancelar.

⚠️ En `vite dev`, Para ti puede salir sin regla de precio: `StrictMode` monta dos veces y `AppLayout` descarta la primera
respuesta de `/api/tendencias`. En el build de producción no pasa.

---

## Promos de pago: badge, iconos y detalle

Las promos llegan hechas del servidor (ver [`API_REFERENCE.md`](./API_REFERENCE.md): `mejorPromo` y `medios` en cada fila de `/api/data`, `promos` en
`/api/producto/{key}`). El frontend **sólo formatea**: no decide cuál es la mejor ni inventa lo que no llegó (CODE-5: sin dato, silencio).

| Pieza | Qué hace |
|---|---|
| `lib/promos.js` | Dueño único del texto: `textoPromoCorta(mejorPromo)` (`"15% con Transferencia"`, `"6 cuotas sin interés con Santander"`, y con red `"12 cuotas sin interés con Macro Visa"`), `textoPromoLarga(promo)` (el beneficio sin el medio), `vigenciaTexto` (`Del 10/11 al 16/11`, sin pasar por `Date`). Un recargo o una promo sin cifra devuelve `''` y no se pinta |
| `PromoBadge` (`ProductCard`) | Última línea de la card: cupón + `mejorPromo`. Sólo si la fila trae `mejorPromo`. Una línea con elipsis; el texto entero va en el `title`. Los iconos de medios ya no van en la card |
| `MedioPagoIcon` | **Monogramas propios**, dibujados a mano (forma, color de marca e iniciales); no son los logos oficiales ni se descarga nada. La clave es el nombre canónico del seed `medio_pago`, con tildes (`Nación`, `Ualá`). Un medio sin monograma cae al **glifo genérico de tarjeta**: nunca se inventa una marca. El color de cada uno es un token `--medio-*` de `styles.css` (17 monogramas) |
| `agruparPromos` + `PromosDetalle` (`DetailPanel`) | Sección "Cómo pagar": una fila por **beneficio**, no por promo. Agrupa por tipo + cuotas o porcentaje (los descuentos, además, por medio: 20% con MODO y 20% con Go Cuotas son ofertas distintas) y junta las redes de un mismo medio. Días y tope salen de `textoFuente` sólo si el patrón es claro (`condicionDeTexto`); si no, no se muestra condición. Se ven 4 grupos y "Ver las N promos" abre el resto |

**`DetailPanel` pide `GET /api/producto/{key}` siempre que la fila trae `key`**, aunque ya venga entera: las promos viven sólo en el detalle, no en la fila. Antes sólo
pedía cuando faltaba el `ml`. El costo es **+1 request por apertura del panel**; el producto vivo sólo se usa si la fila llegó flaca (`!product.ml`), las promos
se toman siempre. Una fila sin `key` (un ítem guardado cuyo producto ya no existe) no pide nada y no muestra promos.

---

## Estado de la corrida y del ML: un stream, no intervalos

Nada en el frontend pollea el estado. `EventStreamProvider` (`hooks/`, montado en
`App.jsx` dentro de `AuthGate`) mantiene UNA conexión a `GET /api/events` mientras
haya sesión y la cierra al desloguearse o desmontar. La lectura del stream vive en
`lib/eventStream.js` (puro, con `fetch`/`sleep`/`random`/reloj inyectables): parser
SSE incremental, reconexión con jitter completo (1 s → 30 s, se resetea con el primer
frame), watchdog de 45 s sin bytes, y corte definitivo ante 401 tras el refresh o 403.

| Se lee con | Devuelve |
|---|---|
| `useScrapeStatus()` | el status de la corrida (forma de `GET /api/status`), `null` antes del primer `snapshot` |
| `useMlStatus()` | `{ estado, training, backfill, resultado }`; `resultado` es lo que respondería `/api/ml/resultado` |
| `useStreamState()` | `{ phase: 'idle'\|'connecting'\|'live'\|'reconnecting'\|'closed' }` — la salud de la conexión; `idle` fuera del provider |
| `useStreamEvent(nombre, fn)` | suscripción a un evento: `db.changed`, `resync`, `ml.status`, y `training` (snapshot + eventos + relectura de `resync`) |

Fuera del provider los hooks devuelven "sin stream" y cada pantalla sigue funcionando
con su lectura de montaje: por eso los tests que montan un componente suelto no
necesitan el provider. Quién consume qué: el splash (`useScrapeStatusPolling`, que ya
no pollea y mantiene su nombre), `AppLayout` (overlay GPU, banner ML, `scrapeStatus` del
reducer), `Topbar` (indicador "Entrenando ML"), `MlStatusPanel` (progreso y toast de
fin), `CronjobsPage` y `CronJobCard` (releen al llegar `db.changed` de `cron_execution`
o un `resync`). Lo único con reloj que queda es cosmético: el `tick` de 2 s que
refresca el "tiempo transcurrido" de `MlStatusPanel`; no hace un request. El porcentaje del
splash **no** tiene reloj: sale de `sitiosTerminados(progreso)` (`lib/scrapeProgress.js`:
`done`+`error`+`skipped` sobre el total de `sitios`), se muestra como `x/N sitios` y puede
bajar al resetear o retomar una corrida. Ver [`GOTCHAS.md`](./GOTCHAS.md) → "El estado llega
por un stream".
