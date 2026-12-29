# Base de datos — referencia

> **Este archivo es el dueño de todo lo que se sabe de la base**: esquema,
> migraciones, semántica del upsert, estado de normalización y el *porqué* de
> cada decisión, con su SQL de rollback.
>
> El reparto entre los documentos es deliberado:
> [`CLAUDE.md`](../CLAUDE.md) = guía · [`CONTRIBUTING.md`](../CONTRIBUTING.md) = proceso ·
> [`ARCHITECTURE.md`](./ARCHITECTURE.md) = por qué del resto del sistema, e
> **índice** hacia acá para todo lo de base · este archivo = la base.
>
> Los bloques `-- >>> rollback:VN` de acá abajo **los ejecutan los tests**
> (`V*RollbackRoundTripTest`, vía `DocumentedRollback`). No son ilustrativos:
> si el SQL de un bloque deja de correr, la suite se pone roja. Ese es todo el
> motivo por el que viven en un documento y no adentro del `.sql`.
>
> ⚠️ Los headers de `V16`, `V22`, `V23` y `V24` siguen diciendo que su rollback
> está en `docs/ARCHITECTURE.md`. **Es la ruta vieja, y se queda así**: una
> migración aplicada es byte-frozen y corregir el comentario rompería
> `flyway validate`. Este archivo es el dueño; ese puntero es historia.

---

## Regla de admisión: toda tabla nueva cumple 1FN y 3FN

**No es una aspiración, es una precondición.** Una tabla que no está en 1FN y
3FN no entra al esquema; se rediseña antes de escribir la migración.

**1FN pide DOS cosas, no una** — y ese matiz es el que hizo que este esquema
se declarara normalizado durante varias migraciones sin estarlo:

1. Sin grupos repetitivos (nada de `talles`/`ml_badge` como lista en una celda).
2. **Valores atómicos por celda** — un registro entero serializado en una sola
   columna falla 1FN aunque no haya ninguna lista a la vista. Fue exactamente
   el caso de `categoria_stats.payload`, que pasó desapercibido porque sólo se
   miraba la primera mitad de la regla.

**3FN**: ningún atributo no-clave depende de otro atributo no-clave. El caso
canónico acá fue `productos.marca_premium` (`url → sitio → es_premium`), que
`V22` sacó de la tabla.

Tres criterios que ya están decididos y no se re-discuten en cada tabla nueva:

| Pregunta | Criterio |
|---|---|
| ¿Tabla de lookup o CHECK? | CHECK para un vocabulario cerrado y chico que no lleva atributos propios; tabla de lookup cuando el valor **tiene** atributos (`sitio`, `categoria`, `marca`) o cuando se administra desde la app |
| ¿Lleva FK? | Sí, salvo que la fila sea un **registro histórico**: un registro de lo que pasó nunca depende de que el dato mutable siga existiendo (`saved_outfit_item`, `saved_pc_item`, `agent_reclassify_audit`, `precios_externos`) |
| ¿Cómo se dice "no hay valor"? | Con `NULL` o `""`, nunca con un centinela. `0` no es "no se pudo parsear" |

La única excepción viva es `ml_output.payload`, y está argumentada abajo en
**Non-goals**: es un log de corridas, no dato del dominio.
## Esquema

```
productos            -- Catálogo canónico (upsert por URL; cols ML, rubro, gymrat, pack; los atributos visuales viven en `producto_visual` desde V153)
producto_talle       -- Talles por producto, ordenados (url+posicion PK) (V7)
producto_badge       -- Badges ML por producto, principal primero (url+posicion PK) (V7)
cron_job_sitio       -- Sitios de cada cronjob, ordenados (job_id+posicion PK) (V9)
precio_historico     -- Cambios de precio por fecha (UNIQUE url+fecha). Único dueño del historial: el ML lo recibe derivado
ml_output            -- Último output JSON del pipeline
image_embeddings     -- Cache de embeddings Marqo (url PK, bytea, model_version)
categoria_stats      -- Stats de precio por categoría, 12 columnas tipadas + FK a categoria (V16)
segmento_precio_stats -- Stats de precio del nodo de segmento contra el que el ML puntuó: PK = FK a `segmento`, 12 columnas tipadas (V173)
tipo_producto        -- "El mismo artículo, lo venda quien lo venda": una fila por (categoria, clave exacta); `productos.tipo_producto_id` apunta acá (V176)
sitios_dinamicos     -- Sitios agregados desde el dashboard
sitio                -- Identidad de sitio: plataforma, es_premium, rubro_forzado (V18), rubro_por_defecto (V71); leída por SiteRegistry desde V20
favoritos            -- Productos guardados
precios_externos     -- Comparativas MercadoLibre
outfit_feedback_item -- Likes/dislikes por ítem (la tabla legacy por-outfit se borró en V15)
saved_outfits        -- Outfits persistidos
saved_pcs / saved_pc_item -- Builds del armador de PCs persistidos (V34)
categoria_dismiss    -- Categorías "no me interesa" del feed
financiacion_presets -- Presets de cuotas/recargo
cron_jobs / cron_executions -- Scraping programado + historial
agent_reclassify_audit      -- Auditoría de reclasificaciones humanas (V2)
indice / indice_valor       -- Índices macro (IPC, USD oficial) + su serie histórica (V33)
gama                        -- Lookup sembrado: ECONOMICA/MEDIA/ALTA (V35)
preferencia_armador         -- Última gama/presupuesto/conGpu pedida por usuario (V35)
notificacion_precio         -- Outbox de avisos de baja de precio entre 5% y 90%: una fila por (usuario, url, precio nuevo) (V49)
recomendacion_evento        -- Señales implícitas de /recomendados por usuario (impresión, detalle, ver, favorito, like, dislike) (V150)
sub_categoria               -- Vocabulario cerrado de subcategorías, clave natural `nombre`; FK de productos y sitio_categoria (V151)
sub_categoria_chip          -- Chips curados de /picks por categoría: etiqueta y orden de cada sub (V151)
socket / ddr / form_factor / tipo_memoria / certificacion / tipo_almacenamiento
                             -- Lookups sembrados de los atributos de tecnología (V35; V152 suma AM3/LGA1151/LGA1200/LGA2011-3 a socket y DDR2 a ddr)
producto_attr_cpu / _motherboard / _ram / _gpu / _fuente / _gabinete / _cooler / _almacenamiento / _minipc
                             -- Atributos de tecnología tipados, una tabla por familia, url PK (V152; reemplazan a producto_tech_specs)
producto_attr_cooler_socket -- Sockets que soporta cada cooler, (url, socket_id) PK (V152)
clase_disipador             -- Lookup sembrado: DOBLE_TORRE/TORRE (V152)
producto_visual             -- fit/estampado/escote/color de cada producto, url PK; la fila existe sólo si algo se conoce (V153)
fit / estampado / escote / color
                             -- Lookups sembrados de los atributos visuales, id smallint + nombre UNIQUE (V153)
producto_attr_suplemento    -- Subtipo, familia y valor del tamaño de cada suplemento, url PK (V154)
suplemento_subtipo          -- Lookup sembrado: los 43 subtipos de suplemento, id smallint + nombre UNIQUE (V154, vocabulario de V178)
producto_attr_perfume / _desodorante
                             -- Volumen en ml (y concentración del perfume), url PK (V155)
concentracion_perfume       -- Lookup sembrado: Extracto, Eau de Parfum, Eau de Toilette, Colonia, Body Splash (V155)
producto_attr_calzado       -- Modelo canónico de cada zapatilla, url PK (V156)
modelo_calzado              -- Lookup sembrado: los 186 modelos canónicos de ModeloDeCalzado (V156)
producto_attr_juguete       -- Franquicia de cada juguete, url PK (V158)
franquicia_juguete          -- Lookup sembrado: las 39 franquicias que sabe nombrar FranquiciaDeJuguete (V158)
producto_attr_celular       -- Almacenamiento, RAM y pantalla de cada Celular, url PK (V159)
producto_attr_televisor     -- Pulgadas y watts de cada TV y Audio, url PK (V159)
producto_attr_heladera      -- Litros de cada Heladera, url PK (V159)
producto_attr_lavarropas    -- Carga en kg de cada Lavarropas, url PK (V159)
producto_attr_electro       -- Watts y litros de Pequeño Electrodoméstico, Calefactor, Aspiradora y Cocina y Horno, url PK (V159)
producto_attr_colchon       -- Ancho, largo y alto en cm de cada Colchón, url PK (V160)
producto_attr_pintura       -- Litros de cada Pintura, url PK (V160)
producto_attr_iluminacion   -- Watts de cada Iluminación, url PK (V160)
marca_chip / chipset_tier / tipo_cooler
                             -- Lookups sembrados más para preferencia_armador y los atributos de tecnología (V36)
tamanio_gabinete            -- Lookup sembrado: MINI/MID/FULL, tamaño de torre (V37)
uso                         -- Lookup sembrado: GAMING/HOMELAB (V39)
medio_pago                  -- Banco/billetera/tarjeta/pasarela/medio de pago, nombre canónico UNIQUE, sembrado (V101)
promo_financiacion          -- Promo de un sitio con un medio de pago: cuotas sin interés, descuento o recargo (V101)
promo_financiacion_producto -- Vínculo promo -> producto, sólo para promos de alcance 'producto' (V101)
```

### Migraciones

Flyway, en `scraper/src/main/resources/db/migration/`. **Una migración aplicada
es byte-frozen**: Flyway valida checksums y hasta agregar un comentario rompe
`flyway validate`. Por eso el SQL de rollback vive **en este archivo**, más
abajo, donde además lo **ejecutan** los `V*RollbackRoundTripTest` (vía
`DocumentedRollback`) para que el documento no pueda desincronizarse.

| | Qué hace |
|---|---|
| `V1` | Baseline: 15 tablas + `sp_upsert_run`/`sp_soft_delete_ausentes` |
| `V2` | `agent_reclassify_audit` |
| `V3` | Lock de clasificación manual |
| `V4` | FKs hacia `productos(url)`, política `ON DELETE` por tabla |
| `V5` | 8 columnas INTEGER-boolean → `BOOLEAN`; 2 fechas → `DATE` |
| `V6` | Tres CHECK de dominio sobre `genero`/`rubro`/`ml_segment` |
| `V7` | `talles` y `ml_badge` → `producto_talle` / `producto_badge` |
| `V8` | Las 19 columnas `*_at` restantes → `TIMESTAMPTZ` |
| `V9` | `cron_jobs.sitios_json` → `cron_job_sitio` |
| `V10` | `saved_outfits.*_json` → `jsonb` (revertido por `V14`) |
| `V11` | Valida `fk_favoritos_url`, sólo si no hay huérfanos |
| `V12` | Cierra el vocabulario de `categoria`, con bucket `Otros` |
| `V13` | Tabla `categoria(nombre PK)` + FK, clave natural |
| `V14` | `saved_outfit_item`: los blobs SÍ eran dato del dominio |
| `V15` | Borra `outfit_feedback` (legacy) |
| `V16` | `categoria_stats.payload` → 12 columnas tipadas + FK |
| `V17` | `precio_orig` → `double precision`, tres parsers colapsan en uno |
| `V18` | Tabla `sitio` (identidad de sitio), sembrada |
| `V19` | `BrandExtractor` abstiene en vez de caer al nombre del sitio |
| `V20` | `sitio` pasa a ser la fuente de `plataforma`; `RubroResolver` por igualdad |
| `V21` | Tabla `marca` + FK, clave natural |
| `V22` | Dropea `productos.marca_premium` (3FN) |
| `V23` | `productos.sitio_key` (generada) + FK a `sitio(sitio_key)` |
| `V24` | `sitio.plataforma` 9→11 valores (`qloud`, `oscommerce`) + seed Rockethard/Venex |
| `V25` | `productos.producto_key` (generada) + índice único — handle corto para rutas |
| `V33` | `indice` (lookup sembrado) + `indice_valor`, para `ar.scraper.indices` |
| `V34` | `saved_pcs` + `saved_pc_item`: builds guardados del armador de PCs |
| `V35` | `gama` (lookup sembrado) + `preferencia_armador`; `saved_pcs.gama_id`; seis lookups más + `producto_tech_specs` |
| `V36` | `marca_chip`/`chipset_tier`/`tipo_cooler` (lookups sembrados) + columnas de preferencias en `preferencia_armador` y `producto_tech_specs` |
| `V37` | `tamanio_gabinete` (lookup sembrado) + `radiador_mm` y las cuatro preferencias finas de la fase 9 |
| `V38` | Categoría `Mini PC` (`categoria`, lookup) — fase 10 del armador |
| `V39` | `uso` (lookup) + `preferencia_armador.uso_id` — perfil homelab, fase 10 |
| `V40` | `catalog_version` (una fila) + triggers: versión del catálogo para cachear facetas |
| `V41` | `notify_status_change()` + triggers `pg_notify` sobre `scrape_run`, `scrape_run_site` y `cron_executions` |
| `V42` | `productos.nombre` y `productos.sitio` no pueden ser vacíos ni sólo espacios (CHECK) |
| `V47` | `preferencia_armador.ram_minima_gb`: piso de GB de RAM pedido por el armador de PCs |
| `V48` | `preferencia_armador.gastar_todo`: modo Ahorrar / Gastar todo del armador de PCs |
| `V49` | `notificacion_precio` (outbox de avisos de baja de precio) + `usuario.notificar_bajas_precio` |
| `V50` | `notificacion_precio.lease_hasta`: distingue un lease vivo de un backoff (tope de mails por minuto del cluster) |
| `V51` | `idx_notificacion_precio_terminadas`: índice de la purga por retención del outbox |
| `V52` | `sitio.monomarca`: en una tienda de marca propia la marca ES el sitio; seed, filas en `marca` y backfill |
| `V53` | Índices GIN `gin_trgm_ops` sobre `productos(nombre)` y `productos(marca)` (extensión `pg_trgm`): los usa la búsqueda por palabras (`q`) del catálogo |
| `V54` | Seed de Baesics (Shopify, gym, marca propia): fila en `sitio` con `monomarca` y su fila en `marca` |
| `V63` | `sitio_categoria` (árbol de categorías del sitio, 3FN) + `productos.sitio_categoria_id` |
| `V64` | 26 categorías de `construccion` (obra gruesa, maderas, techos, construcción en seco, pinturas, aberturas, pisos y revestimientos) |
| `V65` | 14 categorías de `construccion` para instalaciones (plomería, gas, electricidad); la iluminación reutiliza `Iluminación` (`V27`) |
| `V66` | 21 categorías de `construccion` para herramientas, fijaciones, herrajes, cintas y protección personal |
| `V67` | 27 categorías de `hogar` para baños y cocinas, muebles, organización y limpieza, textil, decoración y bazar |
| `V68` | 49 categorías de `hogar` (jardín, parrillas, piletas, camping, mascotas, automotor, electrodomésticos) y `TV y Audio` en `tecnologia` |
| `V69` | Rubros `deporte` y `juguetes` (`chk_productos_rubro_domain` pasa de 6 a 8 valores) y 9 categorías de tiempo libre |
| `V70` | `sitio_categoria.categoria` (FK nullable a `categoria`): el mapeo curado de las hojas de Easy, sembrado |
| `V71` | `sitio.rubro_por_defecto` (nullable, mismo dominio que `rubro_forzado`): el rubro de las filas que llegan a la cola de `RubroResolver`; sembrado `construccion` para Easy |
| `V72` | 19 hojas más en el mapeo curado de Easy (`sitio_categoria.categoria`): las que daban una categoría equivocada por `raw` o la perdían al renormalizar |
| `V73` | Índice parcial `idx_productos_rubro_precio` para `/api/data?rubro=…`: evita los dos seq scans por request sobre un catálogo de 60 mil filas |
| `V74` | 6 categorías (`Videojuego`, `Consola`, `Figura Coleccionable`, `Peluche`, `Juego de Mesa`, `Libro`), rubro `libros` en `chk_productos_rubro_domain` (9 valores), `sitio_rubro_por_defecto_check` + `juguetes` y seed de Hadriatica (Tiendanube, `rubro_por_defecto` = juguetes) |
| `V75` | Seed de Dellorean (Tiendanube, sitio mixto con `rubro_por_defecto = 'tecnologia'`) |
| `V76` | Plataforma `hadriatica`: `sitio_plataforma_check` pasa a 17 valores y la fila de Hadriatica deja `tiendanube` |
| `V77` | Seed de El Mundo del Juguete (VTEX, sitio de juguetes con cola no juguete, `rubro_por_defecto = 'juguetes'`) |
| `V78` | 66 hojas de El Mundo del Juguete en el mapeo curado (`sitio_categoria.categoria`), sin categorías nuevas |
| `V79` | Las 30 hojas de El Mundo del Juguete que `V78` dejó sin mapear (6 a `Otros` explícito), sin categorías nuevas |
| `V80` | Toda fila de El Mundo del Juguete pasa a `genero = 'infantil'` (sacaba mochilas y vestidos de muñeca de los picks de adultos) |
| `V81` | Señales de nombre infantiles sin talle (`juvenil`, `escolar`, `Footy`, personajes que sólo venden a chicos) pasan a `genero = 'infantil'` |
| `V82` | Categoría `Combo de Actualización` (kits CPU + motherboard) y realineación de las filas que estaban en `Motherboard`/`CPU`/`Cooler` |
| `V83` | Los shorts y boxers de baño (`Swim Short`, `Short de baño`, `Trajes de baño`…) guardados como `Short`/`Calzoncillos`/`Bermuda` pasan a `Malla` |
| `V84` | Categoría `Bombacha` (ropa interior de abajo de mujer; `tanga` sale de `Calzoncillos`) y realineación de las filas guardadas, con `genero = 'mujer'` |
| `V85` | Deporte `snowboard` (antes de `natacion`) y realineación de las filas sin deporte o en `natacion` que lo nombran |
| `V86` | Seed de Oneplaceworld, Burtonargentina, Kingofthekongo (Tiendanube) y Equus (VTEX), los cuatro `monomarca` con su fila en `marca` |
| `V87` | Plataforma `kevingston`: `sitio_plataforma_check` pasa a 18 valores y seed de Kevingston (`monomarca`) |
| `V88` | Categorías `Top` y `Top Deportivo` (salen de `Musculosa`), `croptop` pasa de `Corpino` a `Top`, las canilleras a `Accesorio Deportivo` y el inyector de sellante a `Repuesto de Bicicleta`; los tops movidos quedan con `genero = 'mujer'` salvo señal de hombre o infantil |
| `V89` | Índice parcial `idx_productos_marca_precio` sobre `(lower(coalesce(marca,'')), precio, url) WHERE activo`: una marca paginada por cursor (`/api/data?cursor=`) pasa de barrer 87 mil filas a un rango de índice |
| `V90` | Rubro `perfumeria` (renombrado `belleza` en `V112`): `chk_productos_rubro_domain` pasa a 10 valores; las filas `Perfume` guardadas con nombre de fragancia se realinean |
| `V91` | Plataforma `magento`: `sitio_plataforma_check` pasa a 19 valores y seed de Las Pepas (`monomarca`) |
| `V92` | Categoría `Bijouterie` (aros, collar, choker, anillo, broche...) y los "Perfume para Auto" pasan de `Perfume`/`perfumeria` a `Limpieza de Auto`/`hogar` |
| `V93` | Categorías `Desodorante` (rubro `perfumeria`, hoy `belleza`) y `Llavero` (en ningún grupo de rubro); los desodorantes guardados como `Perfume` se mueven y las `Perfume` sin palabra de fragancia (juguetes `Splash`, `Teja Colonial`) se realinean |
| `V94` | Categorías `Vincha`, `Bandana` y `Traje Deportivo` (indumentaria); las `Gorra` con vincha/bandana, los `tracksuit`/`catsuit` guardados como `Traje`/`Conjunto`, todo Funko (a `Juguete`/`juguetes`, sin subcategoría de deporte) y las `Juguete` LEGO (`sub_categoria = 'lego'`) se realinean |
| `V95` | Seed de Under Armour y Nike (VTEX), las dos `monomarca` con su fila en `marca`; Nike devuelve 403 a `page.request()` y `VtexPage` lee su API con `fetch` dentro de la página |
| `V96` | Categorías `Camisaco` (indumentaria), `LEGO` y `TCG` (juguetes) y `Wall Panel` (construcción); los `blazer` que no lideran el nombre salen de `Saco`, los `Top` con palabra de limpieza/suplemento se corrigen, ninguna `Camisa`/`Chomba` es `gymrat`, y las `Juguete` LEGO, los juegos de cartas coleccionables y los wall panel pasan a su categoría |
| `V97` | Las `Juguete` LEGO de Elmundodeljuguete (hoja `Lego` / `Sets de Ladrillos y Bloques` → `Juguete`, que ganaba al nombre) pasan a `LEGO`; los libros de LEGO siguen `Libro` |
| `V98` | Seed de Ayrun (Tiendanube, gym de mujer, marca propia): fila en `sitio` con `monomarca` y su fila en `marca` |
| `V99` | Estado de stock por producto: `en_stock`, `visto_en_stock_at`, `stock_chequeado_at` en `productos` y el CHECK `ck_productos_stock_chequeado` |
| `V100` | Dos índices parciales de `productos` para el filtro de stock de `/api/data`: `idx_productos_sin_stock` (el conjunto excluido) e `idx_productos_activo_precio` (el orden por defecto) |
| `V101` | Promos de financiación: `medio_pago` (lookup sembrado), `promo_financiacion` y `promo_financiacion_producto`; `sp_upsert_promos` vive en `R__sp_upsert_promos.sql` |
| `V102` | `promo_financiacion.red_medio_pago_id`: la red de tarjeta que la promo exige además del banco o billetera; entra en la clave natural |
| `V103` | `sub_categoria` de hardware por plataforma (`CPU`/`Motherboard`: socket; `RAM`: `notebook`/`ddr5`/`ddr4`/`ddr3`; `GPU`: fabricante; `Auricular`; `PC`: `gamer`/`oficina`), recategoriza lo que el sustantivo líder desmiente (`GPU`/`Auricular` que son coolers, soportes, combos) y limpia los deportes que el tier 2 le puso a categorías de tecnología |
| `V104` | Seed de Arredo (VTEX, ropa de cama y deco, `rubro_por_defecto = 'hogar'`) y sus 36 hojas curadas en `sitio_categoria.categoria`; la regla `SITIOS_SOLO_HOGAR` de `NormalizerService` descarta nombres que no son de hogar |
| `V105` | Seed de Sportline (VTEX, retail deportivo multimarca) y 90 hojas de accesorios curadas en `sitio_categoria.categoria` |
| `V106` | Categoría `Celular` (rubro tecnología): teléfonos y accesorios atados a un teléfono, con `sub_categoria` Smartphone, Funda, Protector, Cargador, Cable, Soporte y Repuesto |
| `V107` | Seed de Samsung (VTEX, tienda oficial `monomarca`, `rubro_por_defecto = 'tecnologia'`), su fila en `marca` y 87 hojas curadas; la hoja gana sobre el nombre |
| `V108` | Seed de Prestigio (VTEX, ferretería y hogar mixto, `rubro_por_defecto = 'construccion'`) y 97 hojas curadas; el nodo `Colores` (muestras de pintura) se excluye |
| `V109` | Seed de Naldo (VTEX, tienda por departamentos, `rubro_por_defecto = 'hogar'`) y 133 hojas curadas; la hoja gana sobre el nombre |
| `V110` | Seed de Cetrogar (VTEX, electro y muebles, `rubro_por_defecto = 'tecnologia'`) y 125 hojas curadas; el nodo `Garantias` se excluye |
| `V111` | Dos hojas que el nombre no ubica: `ROPA INTERIOR` de Sportline (hombre `Calzoncillos`, mujer `Bombacha`) y `Batas` de Arredo (`Toalla`, sub `Bata`) |
| `V112` | El rubro `perfumeria` pasa a llamarse `belleza`: `chk_productos_rubro_domain` se re-lista completo y las filas guardadas se mueven |
| `V113` | Categorías `Maquillaje`, `Cuidado de la Piel` y `Cuidado del Cabello` (rubro `belleza`) con sus sub-categorías; `Perfume` gana la sub `Extracto` |
| `V114` | Seed de Oncity (VTEX, tienda por departamentos, `rubro_por_defecto = 'hogar'`) y 325 hojas curadas; el nodo `Supermercado` se excluye (espera al rubro `supermercado`) |
| `V115` | Seed de Somos Rex (Magento 2, ferretería y pinturería, `rubro_por_defecto = 'construccion'`); sin hojas: el listado de Magento no trae categoría |
| `V116` | Seed de Sommier Center (Magento 2, colchones y camas, `rubro_por_defecto = 'hogar'`); sin hojas |
| `V117` | Categoría `Pila` (rubro hogar): pilas AA/AAA/botón y recargables, sin paso de datos |
| `V118` | `sub_categoria` de `Silla` (gamer, oficina, infantil, exterior, comedor) y rubro `hogar` para las de hogar; en las filas activas e inactivas, sin tocar los sitios con `rubro_forzado` |
| `V121` | Plataforma `sfcc` (Salesforce Commerce Cloud): `sitio_plataforma_check` pasa a 20 valores; sin sitios (los siembran `V122` y `V123`) |
| `V122` | Seed de Dexter (SFCC, retail deportivo multimarca, sin `rubro_por_defecto`) y 115 hojas de accesorios curadas; calzado e indumentaria quedan sin mapear (decide el nombre) |
| `V123` | Seed de Moov (SFCC, mismo grupo, más urbano) y 27 hojas de accesorios curadas |
| `V124` | Plataforma `odoo` (Odoo `website_sale`): `sitio_plataforma_check` pasa a 21 valores; sin sitios (los siembran `V125` y `V126`) |
| `V125` | Seed de Macstation (Odoo, revendedor Apple, `rubro_por_defecto = 'tecnologia'`); sin hojas: el listado no trae categoría |
| `V126` | Seed de Gentech (Odoo, marca propia de suplementos, `monomarca`, `rubro_por_defecto = 'suplementos'`) y su fila en `marca`; sin hojas |
| `V127` | Categoría `Accesorio Apple` (rubro tecnología): lo que se vende para un iPad, un Mac, AirPods, un AirTag o un Apple Watch, con `sub_categoria` iPad, MacBook, AirPods y Apple Watch; reubica las filas guardadas que la regla reclama |
| `V128` | `sub_categoria` de `Pequeño Electrodoméstico` (13 valores: `Cafetera`, `Licuadora y Exprimidor`, `Secador de Pelo`...) y de `TV y Audio` (10: `Parlante`, `Televisor`, `Soporte`...) por sustantivo líder; reescribe las filas guardadas con la misma regla que `ElectroSubcategoryResolver` |
| `V129` | `sub_categoria` de `Iluminación` (14 valores: `Velador`, `Lamparita`, `Colgante`, `Plafón`...) y de `Mueble` (13: `Alacena`, `Bajo Mesada`, `Rack de TV`...) con el vocabulario del comercio argentino, por sustantivo líder; reescribe las filas guardadas con la misma regla que `HogarSubcategoryResolver` |
| `V130` | `sub_categoria` de `Ropa de Cama` (8 valores por tipo: `Juego de Sábanas`, `Acolchado`, `Cubrecama`, `Frazada y Manta`...) y de `Colchón` (6 por tamaño en plazas: `1 Plaza`, `1 1/2 Plaza`, `2 Plazas`, `2 1/2 Plazas`, `Queen`, `King`); reescribe las filas guardadas con la misma regla que `CamaSubcategoryResolver` |
| `V131` | `sub_categoria` de `Herramienta Manual` (12 valores con los nombres de una ferretería: `Pinza y Alicate`, `Llave y Tubo`, `Corte y Limado`, `Medición`...) por sustantivo líder; reescribe las filas guardadas con la misma regla que `HerramientaSubcategoryResolver` |
| `V132` | `sub_categoria` de `Bicicleta` (10 valores por tipo de bici: `Mountain Bike`, `Paseo y Playera`, `Infantil`, `BMX`...); si el nombre no trae el tipo, decide el rodado; reescribe las filas guardadas con la misma regla que `BicicletaSubcategoryResolver` |
| `V133` | Mueve las `Zapatilla` sin tipo a `Zapatilla Skate/Running/Entrenamiento/Urbana` por el modelo del nombre (listas nuevas que solo aplican junto a una palabra de calzado, con veto deportivo); no toca `sub_categoria` |
| `V134` | Categoría `Zapatilla Trekking` (palabra propia `trekking`/`senderismo` o modelo `terrex`, `x ultra`, `columbia`, `merrell`, `outdoor`... sin señal de running); mueve a ella las filas de `Zapatilla` y de sus cuatro hermanas; la sub de deporte del calzado suma `basquet`, `handball` y `golf` |
| `V135` | Categoría `Accesorio Gaming` (rubro tecnología): fundas, estuches, docks, bases de carga, adaptadores, cables AV, lectores de tarjeta, gift cards, la unidad de disco de la PS5; mueve a ella 312 filas activas, rescata de `Otros` juegos, consolas y controles, y da `sub_categoria` por plataforma a `Consola` (6), `Videojuego` (10) y `Joystick` (`gamepad`/`volante`, más ancho) |
| `V136` | Une las filas gemelas de Tiendanube (`?entry_path=category[&entry_category_id=N]`) en la URL canónica: una fila por producto, hijos reubicados, trabas e historial conservados. **No es reversible desde los datos**: el rollback es el `pg_dump` previo |
| `V137` | Plataforma de Fursten: `sitio.plataforma` pasa de `tiendanube` a `shopify` (sólo esa columna). Las filas viejas no se mapean a los handles nuevos: las retira el barrido de la primera corrida |
| `V138` | La taxonomía de rubros pasa a tablas, sin cambio de comportamiento: `rubro` (vocabulario, índice, pesos), `categoria_rubro` (categoría y sub → rubro, `pisa_forzado`), `categoria.indice`; los tres CHECK de rubro se reemplazan por FK a `rubro(clave)` |
| `V139` | Rubro `electrodomesticos` (orden 11, IPC, pesa como `hogar`): las 11 categorías de electrodoméstico salen de `hogar`, ocho subs de `TV y Audio` pasan a él en los sitios sin rubro forzado, Cetrogar lo toma por defecto y las partes de repuesto de Samsung entran a `Pequeño Electrodoméstico`; reubica las filas guardadas (activas e inactivas) y bumpea `catalog_version` una vez |
| `V140` | Rubro `celulares` (orden 12, dólar, `peso_categoria` 0: pesa como `tecnologia` como categoría): `Celular` sale de `tecnologia` en los sitios sin rubro forzado, sub nueva `Batería Externa` (power banks, antes `Cargador`); reubica las filas guardadas (activas e inactivas) y bumpea `catalog_version` una vez |
| `V141` | Categoría `Networking` reemplaza a `Red` (mismo rubro e índice): router, mesh, access point, switch, repetidor, placa y adaptador, cable de red y conector, con sub-categorías en Title Case; los cables de red, fichas RJ45 y adaptadores a Ethernet salen de `Cable` (que pierde su sub `red`); mueve las filas (activas e inactivas) y todas las referencias en orden de FK, y bumpea `catalog_version` una vez |
| `V142` | Categoría `Mousepad y Mat` reemplaza a `Mousepad` y `Mat Escritorio`, con rubro `oficina` en toda tienda (`pisa_forzado`, índice en dólares) y siete subs (`Antifatiga`, `Apoyamuñecas`, `Mousepad Ergonómico`, `Mat de Escritorio`, `Mousepad RGB`, `Mousepad XL`, `Mousepad`); `Escritorio` suma la sub `Motorizado` (motor probado en el nombre, también `oficina` y `pisa_forzado`) |
| `V143` | Subs `malla` (una correa: sigue siendo accesorio de tecnología) y `analógico` (un reloj sin palabra inteligente ni deportiva; `categoria_rubro` lo manda a `indumentaria`) de `Reloj`, en minúscula como `smartwatch` y `deportivo`; reescribe las filas guardadas. Cargadores y fundas de reloj pasan a `Celular` por el clasificador, no por la migración |
| `V144` | Categorías `Artículo de Bebé` (`juguetes`), `Salud` (`belleza`) y `Librería` (`oficina`), las tres por IPC; subs en Title Case de cinco electrodomésticos (`Lavarropas`, `Cocina y Horno`, `Heladera`, `Calefactor`, `Termotanque`) sobre las filas guardadas; `sitio_categoria.sub_categoria` (nullable): la sub que una hoja curada aporta cuando el nombre no dice ninguna |
| `V145` | Seed de Fravega (VTEX, tienda por departamentos de electro y tecnología, `rubro_por_defecto = 'electrodomesticos'`) y 360 de sus 366 hojas curadas, 123 con `sub_categoria`; la hoja gana sobre el nombre |
| `V146` | Subs de profundidad para `/picks`: `Webcam` (`4k`, `2k`, `full hd`, `hd`), `Impresión` (`impresora 3d`, `filamento`), `Librería` (Title Case: `Cartuchera`, `Carpeta`, `Cuaderno`, `Agenda`, `Arte`, `Marcador y Lápiz`), `Combo de Actualización` (`am4`, `am5`, `lga1700`, `lga1851`) y `comedor` para las sillas sin sub que nombran un material o un artículo de comedor; sólo llena subs vacías (en `Impresión` también las `impresora` que son 3D), con las mismas reglas que el Java |
| `V147` | Fugas y subs de `tecnologia`, lote 2: saca de `Tablet`, `Notebook` y `Micrófono` lo que se vende *para* el equipo (soportes, fundas, cargadores, webcams, brazos de micrófono, e-readers...) a una categoría que ya existe (`Soporte Laptop`, `Mochila`, `Librería`, `Mesa`, `Webcam`, `Teclado`, `Joystick`, `TV y Audio`, `Otros`) y suma subs: `Micrófono` (`Corbatero`, `Inalámbrico`, `USB`, `Condensador`, `Dinámico`), `UPS` (`UPS`, `Estabilizador`), `Tablet` (`Kids`, `iPad`, `Samsung`, `Lenovo`), `Notebook` (`macbook`, `core ultra`, `intel core`, `ryzen`, `básica`) y `Accesorio Gaming` por plataforma; sólo llena subs vacías, con las mismas reglas que el Java |
| `V148` | Fugas y subs de `tecnologia` y `oficina`, lote 3: saca de `Teclado` los teclados musicales (`Otros`), de `Fuente` lo que no es de PC (LED y CCTV a `Iluminación`, PoE a `Networking`, cargadores USB / PD a `Celular` (sub `Cargador`), moldes a `Bazar`...) y de `Notebook` los periféricos que sólo nombran la notebook; suma subs: `Teclado` (`Combo teclado + mouse`), `Mouse` (`ergonómico`), `Cooler` (`Cooler de aire`, `Ventilador`, y `líquida` ahora también para `watercooler`), `Mini PC` (`Barebone`, `Intel`, `AMD Ryzen`) y `Escritorio` (`Gamer`); con las mismas reglas que el Java |
| `V149` | Subs de `Gabinete` por tipo (`Con fuente`, `Panorámico`, `Mini / Micro`, `Full Tower`, `Airflow / Mesh`; el resto queda vacío) y los 6 ventiladores "para gabinete" de `Gabinete` a `Cooler` (sub `gabinete`); con las mismas reglas que el Java |
| `V150` | `recomendacion_evento`: una fila por señal implícita de `/recomendados` (`impresion`, `detalle`, `ver`, `favorito`, `like`, `dislike`) de un usuario, con `dwell_ms` y `posicion` opcionales; sólo captura, no cambia el ranking |
| `V151` | `sub_categoria` pasa a vocabulario cerrado: tablas `sub_categoria` y `sub_categoria_chip`, FK desde `productos.sub_categoria` y `sitio_categoria.sub_categoria`, el centinela `''` de `productos` pasa a `NULL` y `sp_upsert_run` guarda `NULL` ante una sub fuera del vocabulario en vez de perder el lote |
| `V152` | Atributos de tecnología: `producto_tech_specs` se reemplaza por una tabla por familia (`producto_attr_cpu`, `_motherboard`, `_ram`, `_gpu`, `_fuente`, `_gabinete`, `_cooler` + `_cooler_socket`, `_almacenamiento`, `_minipc`), lookup `clase_disipador`, `socket` suma `AM3`/`LGA1151`/`LGA1200`/`LGA2011-3` y `ddr` suma `DDR2`; la tabla vieja se descarta sin copiar y se repone desde los extractores |
| `V153` | Atributos visuales: `fit`, `estampado`, `escote` y `color_dominante` salen de `productos` a `producto_visual(url PK, fit_id, estampado_id, escote_id, color_id)` con un lookup sembrado por atributo; el `''` pasa a `NULL` y `sp_upsert_run` escribe la tabla nueva sin pisar un valor conocido con uno vacío |
| `V154` | Atributos de suplemento: `producto_attr_suplemento(url PK, subtipo_id, tamanio_familia, tamanio_valor)` y el lookup `suplemento_subtipo` con los 33 subtipos de `TaxonomiaDeSuplementos`; la tabla se llena desde el extractor (reposición al arrancar y renormalizar), no se copia nada |
| `V155` | Atributos de perfume y desodorante: `producto_attr_perfume(url PK, volumen_ml, concentracion_id)`, `producto_attr_desodorante(url PK, volumen_ml)` y el lookup `concentracion_perfume`; se llenan desde `ExtractorDeAtributosBelleza`, no se copia nada |
| `V156` | Atributos de calzado: `producto_attr_calzado(url PK, modelo_id)` y el lookup `modelo_calzado` (186 modelos canónicos); se llena desde `ExtractorDeAtributosCalzado`, no se copia nada |
| `V157` | Marcas de juguetes: 26 filas nuevas en `marca` (Funko, LEGO, Hot Wheels, Barbie, Ditoys…), una por cada entrada que `BrandExtractor.MARCAS` suma; sin la fila, `fk_productos_marca` rechaza el producto y el scrape lee "0 nuevos" |
| `V158` | Atributos de juguete: `producto_attr_juguete(url PK, franquicia_id)` y el lookup `franquicia_juguete`; se llenan desde `ExtractorDeAtributosJuguete`, no se copia nada |
| `V159` | Atributos de celular, televisor, heladera, lavarropas y electro: cinco tablas `producto_attr_*` con las medidas que traen los nombres (GB, RAM, pulgadas, mAh, watts, litros, kg); se llenan desde `ExtractorDeAtributosCelular` y `ExtractorDeAtributosElectrodomesticos`, no se copia nada |
| `V160` | Atributos de colchón, pintura e iluminación: `producto_attr_colchon(url PK, ancho_cm, largo_cm, alto_cm)`, `producto_attr_pintura(url PK, litros)` y `producto_attr_iluminacion(url PK, watts)`; se llenan desde `ExtractorDeAtributosHogar`, no se copia nada |
| `V161` | Seis categorías partidas (`Accesorio de Celular`, `Insumo de Impresión`, `Correa de Reloj`, `Pasta Térmica`, `Repuesto de Electrodoméstico`, `Soporte TV`): filas de `categoria`, `categoria_rubro` y `sub_categoria_chip`; no mueve ningún producto, los mueve `CorteDeCategoria` en el próximo scrape o `renormalizar` |
| `V162` | Subs de diez categorías de hogar (`Bazar`, `Decoración`, `Termo y Botella`, `Mesa`, `Cortina`, `Caja y Canasto`, `Sillón`, `Cama`, `Grifería`, `Maceta`): filas de `sub_categoria` y 64 chips; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar` |
| `V163` | Subs de nueve categorías de hogar más (`Toalla`, `Artículo de Limpieza`, `Accesorio de Auto`, `Estantería`, `Accesorio de Baño`, `Parrilla`, `Accesorio para Mascota`, `Cama para Mascota`, `Máquina de Jardín`): filas de `sub_categoria` y 71 chips; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar` |
| `V164` | Subs de `Alimento para Mascota` por animal (`Perro`, `Gato`; decisión de Santi 2026-12-08): filas de `sub_categoria` y 2 chips; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar` |
| `V165` | Subs de nueve categorías de construcción (`Pintura`, `Impermeabilizante`, `Accesorio de Caño`, `Herraje`, `Herramienta Eléctrica`, `Revestimiento`, `Tornillo`, `Llave de Luz`, `Fijación`): filas de `sub_categoria` y 74 chips; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar` |
| `V166` | Subs de `Artículo de Bebé` (14) y `Figura Coleccionable` (6): filas de `sub_categoria` y 20 chips; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar`. `Juguete`, `Peluche` y `Juego de Mesa` no se siembran (< 80 %) |
| `V167` | Subs de `Aspiradora` (6), `Ventilador` (6) y `Aire Acondicionado` (3), y subs agregadas a las que ya tenían `Cámara` (4) y `Cable` (4): filas de `sub_categoria` y 23 chips (los de las dos categorías que ya tenían chips se agregan después de los suyos); no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar`. `Organización`, `Libro`, `Monitor` y `Gabinete` no se siembran (< 80 %) |
| `V168` | Tres filas de la tabla `deporte` (`running`, `handball`, `escalada`): el deporte sale de `sub_categoria` en indumentaria y calzado y vive solo en `productos.deporte`; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar` |
| `V169` | Subs de `Botines` (3: `campo`, `césped sintético`, `futsal`) y `Ojotas` (4): filas de `sub_categoria` y 7 chips; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar`. `Pantalón`, `Short`, `Calza`, `Bermuda`, `Malla`, `Medias`, `Zapatilla*`, `Sneaker`, `Mochila`, `Bolso`, `Gorra`, `Guantes`, `Lentes` y `Accesorio Deportivo` no se siembran (< 80 %) |
| `V170` | Tabla `grupo_precio_stats` (grupo de precio con el que el ML puntuó: clave del pipeline, etiqueta y las 12 columnas de `categoria_stats`, sin FK) y columna `productos.ml_grupo` (NULL hasta el próximo scoring; el frontend cae a `categoria_stats`) |
| `V173` | Tabla `segmento_precio_stats` (stats de precio por nodo de `segmento`, las 12 columnas de `categoria_stats`, PK = FK al nodo) y columna `productos.ml_segmento_id` (FK a la fila de stats del nodo contra el que se puntuó; NULL hasta el próximo scoring) |
| `V174` | Retira `V170`: borra la tabla `grupo_precio_stats` y la columna `productos.ml_grupo`; el segmento (`V171`, `V173`) es la única población de precio que se persiste |
| `V175` | Categorías `Corbata` (corbata, corbatín, moño) y `Body` (body, bodysuit, leotardo), rubro `indumentaria`; no mueve ningún producto, los mueve el normalizador Java en el próximo scrape o `renormalizar` |
| `V176` | Tabla `tipo_producto` (identidad de un artículo entre tiendas: `categoria` FK, `marca`, `modelo`, `clave` exacta, `etiqueta`, UNIQUE `(categoria, clave)`), columna `productos.tipo_producto_id` (FK, NULL = sin entidad) con índice parcial, función `tipo_producto_asegurar` y el trigger que lo anula si cambia la categoría |
| `V177` | Plataforma `empretienda`, seed de `tazasrayuela` (`rubro_forzado = hogar`, `monomarca`) y su fila en `marca` |
| `V178` | Nuevo vocabulario de `suplemento_subtipo` (43 subtipos en 9 grupos, antes 33) y borrado de `producto_attr_suplemento`, que la reposición al arrancar recalcula |
| `V179` | `sitio_plataforma_check` suma `flint` (Tiendanube con page propia) |
| `V180` | Seed de Flint y ENA (Shopify), tiendas de marca propia de suplementos (`monomarca`, `rubro_por_defecto = 'suplementos'`), y la fila `Flint` en `marca` |
| `V181` | Seed de Lufit (Tiendanube, gym de mujer, marca propia): fila en `sitio` con `monomarca` y su fila en `marca` |
| `V182` | Seed de Blinktrash (Tiendanube, coleccionables, `rubro_por_defecto = 'juguetes'`), 18 marcas de juguetes y la sub `Model Kit` de `Figura Coleccionable` |
| `V183` | `sitio.creado_en`: cuándo entró el sitio al registro. Con el historial de corridas da los sitios nuevos sin scrapear |
| `V184` | Muebles de interior y de exterior separados: categorías `Mesa de Exterior`, `Silla de Exterior`, `Sillón de Exterior`, `Juego de Jardín` y `Juego de Comedor`, la sub `Banqueta y Taburete` de `Silla`, subs y chips; no mueve ningún producto, los mueve `AmbienteDeMuebles` en el próximo scrape o `renormalizar` |
| `V185` | `Mueble` partido en `Mueble de Cocina`, `Rack de TV`, `Mesa de Luz`, `Cómoda y Chifonier`, `Biblioteca`, `Vajillero y Aparador` y `Zapatero` |
| `V186` | Electrodomésticos partidos por producto (`Cafetera`, `Cocina`, `Horno`, `Freezer`, `Cuidado Personal`…) y las subs nuevas de `Calefactor` |
| `V187` | Iluminación partida en cinco categorías, `Neumático`, y subs de `Accesorio de Pintura`, `Sanitario` y `Artículo de Camping` |
| `V188` | Hojas de `Otros` mapeadas y cinco categorías para los grupos sin lugar |
| `V189` | Categorías `Bebida` (subs `Bebidas Proteicas` y `Energizantes`) y `Patineta y Skate` |
| `V190` | Categorías `Mate`, `Valija`, `Casco` y `Dock y Hub`, y las hojas de tienda que les corresponden |
| `V191` | Categoría `Rompecabezas`, `Golosinas` dentro de `Alimentos` y subs de `Juego de Mesa` y `Libro` |
| `R__sp_upsert_run` | **La** definición de la función. Repetible: se edita acá |
| `R__sp_soft_delete_ausentes` | Ídem |
| `R__sp_upsert_sitio_categoria` | `sp_upsert_sitio_categoria` (el árbol) y `sp_vincular_sitio_categoria` (producto → hoja). Repetible |

> ⚠️ **Las funciones plpgsql se editan en su archivo `R__`, y en ningún
> otro lado.** No agregues una migración versionada para tocarlas. Flyway
> re-aplica una repetible cuando cambia su checksum, y las corre después de
> todas las versionadas. Las copias históricas en `V1`/`V3`/`V5`/`V7`/`V17`/
> `V21`/`V22` son inmutables y quedan sólo como registro.

**El porqué de cada una está más abajo, en *Decisiones y su justificación*.**
Los criterios que se repiten —cuándo tabla de lookup y cuándo CHECK, qué lleva
FK y qué no, cómo se dice que un valor no está— están arriba, en **Regla de
admisión**, porque aplican a toda tabla nueva y no sólo a las que ya existen.

### Estado normal

El esquema está en **1FN** y **2FN**. 3FN está parcialmente alcanzada: `V22`
cerró `marca_premium`, que era la violación más filosa (`url → sitio →
es_premium`), y `V23` le puso integridad referencial al sitio. Queda
`ml_output.payload` como **único** blob del esquema, deliberado: es un log de
corridas —se poda a 10 filas, nunca se consulta adentro, siempre se lee
entero— no dato del dominio. Guarda el resumen de la corrida, no los `scores` por
producto (ver abajo).

> El matiz de 1FN que hizo falsa la afirmación anterior durante varias
> migraciones está arriba, en **Regla de admisión**. El desarrollo completo
> está más abajo, en *Por qué el esquema decía estar en 1FN sin estarlo*.

**Upsert:** URL nueva → INSERT + historial · precio igual → `touched_at` ·
precio cambió → UPDATE + historial · ausente en el run → soft-delete
(`activo=false`) · **vuelve tras un soft-delete → se reactiva y nada más**: se
lo trata por su precio, como a cualquier fila existente, no como a una URL
nueva. Corre **server-side** en `sp_upsert_run`/`sp_soft_delete_ausentes`. La
concurrencia la resuelve Postgres MVCC: no hay locks de aplicación.

⚠️ **`precio_historico` registra cambios de precio, no avistajes.** Por eso
`sp_upsert_run` lee el precio previo **sin** filtrar por `activo` y usa `FOUND`
para separar "no existe" de "existe pero está inactivo". Con el filtro puesto,
la fila inactiva no matcheaba, el precio previo salía `NULL` —indistinguible de
una URL nunca vista— y la reactivación escribía un punto de historial aunque el
precio no se hubiera movido. El `UNIQUE(url, fecha)` tapaba el síntoma mientras
el producto volviera el mismo día; recién se veía cuando volvía días después,
que es el caso real.

⚠️ **Varios cambios el mismo día dejan el ÚLTIMO precio.** La rama de cambio de
`sp_upsert_run` inserta con `ON CONFLICT (url, fecha) DO UPDATE SET precio =
EXCLUDED.precio`: la fila del día es el precio vigente, que es lo que el ML
siempre conservó. (Con `DO NOTHING` quedaba el primero.) La rama de producto nuevo
sigue en `DO NOTHING`. El ML recibe esta tabla densificada a un punto por día, ver
[`ML_PIPELINE.md`](./ML_PIPELINE.md) → Historial de precios.

⚠️ **El soft-delete está acotado a los sitios del batch, y esa cota no es
opcional.** `sp_soft_delete_ausentes` recibe `p_sitios` y sólo desactiva dentro
de esos sitios. "Ausente" únicamente significa algo dentro de un sitio que se
miró: para uno que no se miró no hay evidencia de nada, y `activo=false` es una
afirmación, no la falta de una. Sin esa cota, scrapear un rubro solo daba por
desaparecido el catálogo entero — pasó de verdad (2026-08-15): un run de solo
tecnología desactivó 5806 productos de 19 sitios no visitados, Sporting de 1860
a 0. **El alcance nunca sale de la lista de sitios pedidos**: un sitio cuyo
scraper se rompió llega con 0 productos, y "se rompió" no es "se vació" — para
eso está `SiteYieldGuard`. Un batch vacío no desactiva nada.

**De dónde sale el alcance, desde `scrape-run-persistence-and-resume` (D4).**
Con una corrida persistida, los dos arrays salen de una sola consulta dentro de
la transacción del upsert, después de `sp_upsert_run`:

```sql
SELECT p.url, p.sitio
  FROM productos p
 WHERE p.touched_at >= <scrape_run.started_at>
   AND EXISTS (SELECT 1 FROM scrape_run_site s
                WHERE s.scrape_run_id = <scrape_run.id>
                  AND s.sitio_key = p.sitio_key
                  AND s.error IS NULL)
```

`s.error IS NULL` deja afuera al sitio **cortado**: terminó `DONE` pero su
paginación se interrumpió por un error, así que lo que trajo es un pedazo del
catálogo y su ausencia no prueba nada. Se upsertea lo visto y no se desactiva
nada de ese sitio. Sin corrida persistida, el camino batch hace lo mismo con
`sitiosParciales`. El porqué y el incidente están en
[`GOTCHAS.md`](./GOTCHAS.md) → Corridas parciales y retomas.

Eso es "todo lo que esta corrida vio", y abarca las dos mitades de un resume
porque `upsertParcial` va commiteando cada sitio a medida que termina. Sin
corrida —un llamador sin corrida— el alcance vuelve a derivarse del batch, que
es el comportamiento previo exacto.

⚠️ **El `EXISTS` no estaba, y una ventana de tiempo no es una corrida.** Hasta
`fix/resume-and-discard-an-interrupted-run` la condición era sólo
`touched_at >= started_at`, y el `started_at` de una corrida **retomada** puede
ser de hace días: todo sitio que **otra** corrida hubiera tocado en esa ventana
entraba a `p_sitios`, aunque ésta no lo hubiera mirado nunca. Medido
(2026-09-24): la corrida 16 arrancó el 22 a las 16:49 y se retomó el 24 a las
14:54, con cinco corridas en el medio —una completa—, así que su ventana
nombraba los 28 sitios del catálogo para una corrida que había mirado cinco.
Volvía a significar algo sobre un sitio que nadie visitó, que es exactamente lo
que esta sección prohíbe.

Tres cosas que hay que conservar al tocarlo:

1. **Es un angostamiento puro.** Un sitio entra sólo si la corrida lo enroló
   **y** escribió filas suyas en la ventana. Un sitio enrolado cuyo scraper se
   rompió llega con 0 productos y sigue quedando afuera por el lado del tiempo
   — la regla de arriba, intacta.
2. **Sigue siendo UNA consulta.** El `EXISTS` acota los dos arrays a la vez, así
   que la invariante de abajo no se toca.
3. **El join va por `sitio_key`.** `productos.sitio` es la forma de display
   (`Vcp`) y `scrape_run_site.sitio_key` es identidad (`vcp`) — las dos formas
   que documenta el header de `V29`. Compararlas directo no matchea nada y vacía
   el alcance **en silencio**.

⚠️ **Los dos arrays se ensanchan juntos o ninguno.** Ensanchar `p_sitios` a
todos los sitios de la corrida dejando `p_urls` con las URLs de una sola mitad
haría que *todos* los productos de los demás sitios parezcan ausentes: los
desactiva **enteros**, estrictamente peor que el bug que se quería arreglar. Por
eso `ProductRepository` los devuelve en un único `record Alcance` y no como dos
búsquedas separadas — el error deja de ser representable en vez de quedar
desaconsejado en un comentario.

**La cota es inclusiva (`>=`) a propósito.** `touched_at` se escribe con formato
de segundo entero (`"yyyy-MM-dd HH:mm:ss"`) y `ScrapeRunRepository.crear`
trunca `started_at` al segundo para que coincida. Las filas escritas durante el
primer segundo de la corrida comparan iguales y quedan **dentro**. Con una cota
exclusiva —o con un `started_at` con precisión sub-segundo— esas filas se leerían
como ausentes y se soft-deletearían productos que la corrida acababa de escribir.
Es la dirección opuesta a la cota del lector (`touched_at < started_at`), y la
asimetría es deliberada: el barrido tiene que proteger de más, el lector puede
mostrar una fila fresca de más.

`R__sp_soft_delete_ausentes.sql` **no se tocó**: su contrato ya era correcto,
lo que era demasiado angosto era la noción de "esta corrida" del llamador.

⚠️ **El upsert se traga los errores SQL**: `ProductRepository` loguea y
devuelve `UpsertStats(0,0,0,0)`, que sale como `"0 nuevos"` y nunca como error.
Todo test de round-trip afirma `nuevos()` **antes** que cualquier valor de
columna, porque `0` es la firma exacta de un fallo tragado.

En una corrida, cada sitio se persiste con `upsertParcial` apenas termina, así
que la línea final `[DB] Upsert:` casi siempre dice `0 nuevos`: no le queda
nada por insertar. Los números reales de la corrida son la suma por sitio, en
`[DB] Por sitio: N nuevos / M precio cambió / K sin cambio` después de `[FIN]`
(#286). Ahí un `0` sí es sospechoso.

### Transacciones

Las unidades de escritura son atómicas **por declaración** (`backend-hardening` T4):
`@Transactional(rollbackFor = Exception.class)` en el método público del adaptador,
nunca `setAutoCommit(false)` a mano. `TransactionConfig` declara el pool Hikari
(mismo binding `spring.datasource.*`), un `DataSourceTransactionManager` sobre el pool
crudo y un `TransactionAwareDataSourceProxy` como `DataSource` primario: adentro de una
transacción `getConnection()` devuelve la conexión de la transacción, afuera se comporta
como el pool. Flyway usa el pool crudo (`@FlywayDataSource`).

| Unidad | Método |
|---|---|
| PC / outfit guardado | `guardarPc`, `guardarOutfit` (cabecera + ítems) |
| Presets | `activarPreset`, `eliminarPreset` |
| Cron | `insertCronJob`, `updateCronJob` (job + sitios), `deleteCronJob` (ejecuciones + job) |
| Sitios | `guardarSitio`, `eliminarSitio` (dos tablas; `SiteRegistry.reload()` corre **después** del commit) |
| Catálogo | `upsertProductos`, `upsertParcial`, `aplicarReclasificacionAuditada`, `actualizarNormalizacion`, `limpiarProductos` |
| Corrida | `ScrapeRunRepository.crear`, `reabrir`, `descartarInterrumpidas` |
| Otros | `guardarPreciosExternos`, `guardarCategoriaStats`, `guardarMlOutput`, `guardarCategoriaDismiss` |
| Cuentas | `UsuarioRepository.crearConRol`, `reemplazarRol`, `sembrarAdministracion`; `PasswordResetService.confirmar` |

⚠️ **Un método que devuelve un centinela (`-1`, `false`, `UpsertStats(0,0,0,0)`) se
traga la excepción, y una excepción tragada COMMITEA.** Por eso el `catch` llama a
`Sql.marcarRollback()` (rollback-only) antes de devolver el centinela. `confirmar` hace
lo mismo en sus ramas `false`: un token consumido con la password sin cambiar no puede
sobrevivir. Consecuencia: si ni siquiera se puede *abrir* la transacción (base caída),
la excepción sale en vez del centinela.

**Quedan fuera de toda transacción, a propósito:** el commit por sitio de `upsertParcial`
(el alcance del soft-delete lo lee de vuelta), `ResultAggregator.agregar`, el scoring ML,
`CronJobRunner.runJob`, los inserts/updates del log de ejecución de cron (tienen que
persistir aunque el job falle), los seeders de arranque y `PasswordResetService.despachar`
(token + mail).

**El upsert del catálogo va en lotes, no en un solo JSON.** `ProductRepository.upsertEnLotes`
serializa con un `JsonGenerator` en streaming (sin árbol Jackson ni `String` del catálogo
entero) y llama a `sp_upsert_run` y `sp_vincular_sitio_categoria` cada
`FILAS_POR_LOTE` (2000) filas, todo dentro de la misma transacción. Las dos funciones
son fila por fila, así que partir no cambia el resultado: `nuevos`/`actualizados`/
`sinCambios` se suman, una URL repetida entre lotes se resuelve en el mismo orden que
dentro de un lote, y el soft-delete, `purgarHistorialViejo` y el rollback-only no se
tocaron. Medido con 80.000 filas (estado estable, todo `sinCambios`): 518 MB asignados
antes, 156 MB después; tiempo ~56,0 s antes y ~54,1 s después (medianas de 7 rondas
intercaladas; lo domina la base, no la serialización). Un constructor nuevo de
`ProductRepository` con dos constructores necesita `@Autowired` en el de Spring.

**Acceso: `JdbcTemplate`, nunca `dataSource.getConnection()` a mano.** Cada adaptador de
`db/` arma su `new JdbcTemplate(dataSource)` en el constructor, sobre el mismo proxy, así
que entra en la transacción del llamador. `Sql.traducir` convierte tanto `SQLException`
como `DataAccessException` en `PersistenciaException`. Las únicas conexiones crudas que
quedan: `DbNotificationListener` (LISTEN/NOTIFY necesita un `PGConnection` dedicado) y
`ProductRepository.obtenerProducto` (`jdbc.execute(ConnectionCallback)`: fila + dos hijas
en una sola conexión). El porqué está en [`ARCHITECTURE.md`](./ARCHITECTURE.md).

**Mantenimiento: un único `VACUUM`, y es de la app.** `ProductRepository.compactarTrasEscrituraMasiva` ejecuta
`VACUUM (ANALYZE) productos` por `JdbcTemplate.execute`, sin `@Transactional` (el `VACUUM` no puede correr dentro de
una transacción) y con la conexión en autocommit. Solo lo llama `ScraperService.renormalizarCatalogo`, y solo si
escribió filas; el motivo (visibility map y el `COUNT(*)` de `/api/data`) está en [`GOTCHAS.md`](./GOTCHAS.md) →
Entorno. El resto del mantenimiento queda en autovacuum.

### Lecturas

**`/api/data` y `/api/facets` consultan SQL** desde `sql-catalog-filtering`:
los 18 filtros, el orden y la paginación son `WHERE`/`ORDER BY`/`LIMIT`,
`talle` y `badge` salen por `EXISTS` contra las tablas hijas, y las facetas son
un `GROUP BY` cada una. `senal` y `finan` no se persisten: se calculan sobre
los ~24 productos de la página. El resto de las superficies (`/api/grupos`,
`/api/mejores`, outfits, recomendados, agente) lee el snapshot en memoria.

---

## Decisiones y su justificación

### ¿Por qué PostgreSQL y no SQLite/H2?

**Decisión** (decouple-services-postgres, Batch 1, design D1-D3): `postgresql` JDBC + HikariCP + Flyway, reemplazando `sqlite-jdbc`.

**Historia**: el proyecto arrancó con SQLite (un archivo `scraper.db`, cero configuración, visible/transferible) por su simplicidad para un usuario único en Windows. Esa elección tuvo un costo real: SQLite es single-writer, y a medida que se agregaron cronjobs + API + scraping concurrente, apareció `SQLITE_BUSY_SNAPSHOT` (escrituras solapadas pisándose commits) que se parcheó con un lock-dance de aplicación (`writeLock`/`readLock`/`refrescarSnapshot()` + `readConn` dedicada) — una solución cada vez más frágil para un problema que SQLite no está diseñado para resolver.

**Razón del swap**: Postgres da concurrencia real vía MVCC — múltiples escritores/lectores sin locks de aplicación. El write-path (upsert + historial + soft-delete) se movió a funciones `plpgsql` server-side (`sp_upsert_run`/`sp_soft_delete_ausentes`, design D2) para que la decisión "¿cambió el precio?" ocurra DENTRO de una sola sentencia SQL, eliminando la carrera de "leer precio actual → decidir → escribir" entre callers concurrentes. `UNIQUE(url, fecha)` + `ON CONFLICT DO NOTHING` hace el insert en `precio_historico` idempotente incluso con escritores solapados.

**Trade-off**: ya no hay un archivo único portable — Postgres corre como proceso (portátil bajo `_tools/pgsql`, provisionado por el installer, o un Postgres externo vía `DATABASE_URL`). A cambio, las migraciones son versionadas (Flyway `V1__baseline.sql`), no `ALTER TABLE` manual, y el problema de concurrencia queda resuelto estructuralmente en vez de parchado.

---

### ¿Por qué upsert en lugar de truncate+insert?

**Decisión**: upsert por URL + soft-delete para productos ausentes.

**Razones**:
1. **Historial de precios**: si truncamos, perdemos la historia. El upsert solo registra en `precio_historico` cuando el precio cambia.
2. **Memoria estable**: la tabla `productos` nunca crece más allá del catálogo real (~5k-10k filas). Sin upsert, cada run duplicaría los datos.
3. **Soft delete**: un producto que desaparece temporalmente (stock agotado, sitio caído) se marca `activo=false` (columna `BOOLEAN` desde `V5`, `normalize-db-schema-fks-1nf`) pero mantiene su historial. Si vuelve, se reactiva.

---

### ¿Por qué cada FK a `productos` tiene una política de borrado distinta?

**Decisión** (`normalize-db-schema-fks-1nf`, V4): las cuatro tablas que
referencian `productos(url)` no comparten una política uniforme. Cada una recibe
la que le corresponde según qué tipo de dato guarda.

| Tabla | Política | Razón |
|-------|----------|-------|
| `precio_historico` | `ON DELETE CASCADE` | Dato derivado. No significa nada sin el producto que describe. |
| `precios_externos` | `ON DELETE CASCADE` | Ídem: comparativas de MercadoLibre atadas a un producto del catálogo. |
| `favoritos` | `ON DELETE RESTRICT` | Dato del usuario. Una limpieza de catálogo no tiene autoridad para destruirlo. |
| `agent_reclassify_audit` | **sin FK** | Un audit trail no se ata a datos mutables: si el borrado del producto se lleva puesto el registro de quién lo reclasificó, deja de ser auditoría. |

**Por qué no una política uniforme**: CASCADE en todo es lo cómodo, y borra en
silencio los favoritos del usuario y el rastro de reclasificaciones humanas cada
vez que alguien vacía el catálogo. RESTRICT en todo obliga a `limpiarProductos()`
a borrar tabla por tabla en orden explícito, lo que es correcto pero convierte
datos derivados en ceremonia. La distinción real no es técnica: es qué dato se
puede regenerar con un scrape y cuál no.

**Consecuencia visible**: `DELETE /api/db/productos` devuelve **409** si hay
favoritos vivos, y no borra nada. No hay `?force=` — un override reintroduce
exactamente el borrado silencioso que la política evita. El conteo y el DELETE
comparten transacción: chequear en la capa del endpoint dejaría una ventana
TOCTOU donde un favorito agregado en el medio convierte el 409 en un 500 crudo.

**`favoritos` se crea `NOT VALID`**: la constraint valida desde el primer día
los INSERT y UPDATE nuevos y dispara igual el RESTRICT al borrar el padre; lo
único diferido es el chequeo de backfill sobre filas históricas. Una instalación
vieja con huérfanos no puede quedar bloqueada, y la migración no tiene permiso
para borrar datos de usuario para satisfacerse a sí misma.

---

### ¿Por qué CHECK y no una tabla de lookup para genero/rubro/ml_segment?

**Decisión** (`normalize-db-schema-fks-1nf`, V6): `productos.genero`, `rubro`
y `ml_segment` son `TEXT` con tres CHECK enumerando el dominio exacto, no una
FK a una tabla `generos`/`rubros`/`segments` de tres o cuatro filas. Una
tabla de lookup para un enum que nunca gana una quinta columna (nombre para
mostrar, orden, metadata) es normalización de manual, no de datos reales — el
CHECK dice lo mismo con cero JOINs y cero tabla adicional que mantener.

Los tres dominios se verificaron **en vivo** contra el catálogo completo
(13543 productos, obs #839) antes de escribir la migración, no se
adivinaron: `rubro` y `ml_segment` no tuvieron ninguna violación; `genero`
tuvo exactamente una — una fila con `'Mujer'` con mayúscula. Por eso las tres
constraints se agregan **VALID** de una (no `NOT VALID` como `favoritos` en
V4): el riesgo que `NOT VALID` mitigaría —una instalación con huérfanos que
la migración no puede borrar— no existe acá, porque el propio dominio se
enumeró de forma exhaustiva.

**NULL pasa en las tres** porque ninguna de las tres columnas es `NOT NULL`
desde el baseline (`V1__baseline.sql:38,44,46`) — agregar esa restricción
ahora sería un cambio de contrato distinto, no parte de esta migración.
**El string vacío pasa solo en `genero`**: es el sentinel de abstención de
`GenderResolver` (`CODE-5` — "vacío es sin opinión, nunca malo"), y un CHECK
que lo rechazara convertiría "no sé" en un error de escritura cada vez que el
clasificador se abstiene, que es exactamente el caso que `CODE-5` prohíbe
penalizar.

**De dónde salió el `'Mujer'` con mayúscula, y por qué se validan DOS lugares**:
se rastrearon los caminos que persisten `genero` sin pasar por
`GenderResolver`, y resultaron ser dos, no uno.

El primero es `ProposeReclassifyTool` (la herramienta LLM de
`propose_reclassify`), que valida `categoria` contra su taxonomía canónica
pero dejaba pasar `genero` crudo. El diseño D7 lo señaló como *el* origen del
dato sucio. **No lo es**: esa herramienta nunca escribe — solo devuelve el
diff que el humano confirma.

El que escribe es `AgentEndpoints.agentApply` →
`aplicarReclasificacionAuditada`, y es alcanzable por HTTP **sin pasar jamás
por la herramienta**. Tomaba `genero` del body (`ReclassifyProposal.generoPropuesto()`)
sin ninguna validación, a diferencia de `categoria`, que el mismo método sí
valida contra la taxonomía unas líneas más arriba. Ese es el camino por el que
se coló el dato vivo, y validar solo la herramienta habría dejado el agujero
abierto mientras el CHECK convertía la anomalía silenciosa en un 500 opaco —
exactamente lo que D7 decía querer evitar.

Los dos validan ahora, contra **una sola definición del dominio**
(`ProposeReclassifyTool.VALID_GENEROS`, público por esta razón): dos copias de
la misma lista de cinco literales se desincronizan de V6 la primera vez que el
dominio cambia. Ambos **rechazan** en vez de normalizar en silencio — la
herramienta con `ToolResult.error`, el endpoint con un 400 que nombra el valor
ofensivo.

Una sutileza que el endpoint sí distingue y la herramienta no necesita: ahí un
`genero` **vacío o ausente significa "no lo cambies"** (cae a `previo.genero()`),
no un valor a escribir. Validarlo como valor rechazaría un no-op legítimo, así
que la validación se saltea el blanco a propósito. El `''` sigue siendo
admisible como valor real en el CHECK; son dos capas con dos preguntas
distintas.

---

### ¿Cómo se revierte `V5` (booleans + fechas) si hace falta?

**Por qué esto no vive dentro de `V5__boolean_and_date_column_types.sql`**:
cualquier byte agregado a una migración de Flyway ya aplicada rompe la
validación de checksum (`flyway_schema_history.checksum` queda desactualizado)
la próxima vez que esa base arranque — el backend directamente no bootea
(`FlywayValidateException`, "Migration checksum mismatch"). Verificado de
forma empírica, no asumido: se aplicó la cadena `V1..V5` completa contra un
`postgres:16-alpine` descartable vía el CLI oficial de Flyway, se le agregó
una sola línea de comentario a `V5` en disco, y tanto `flyway validate` como
`flyway migrate` fallaron con exactamente ese error. `V5` ya está commiteada;
agregarle un bloque de rollback ahí adentro reabre ese riesgo para cualquier
instalación que ya la haya corrido. La documentación del rollback vive acá en
cambio — este documento explica decisiones, no ejecuta SQL, así que no tiene
checksum que romper.

**La secuencia ingenua no alcanza.** `ALTER COLUMN col TYPE integer USING
col::int` falla con el mismo error que `V5` tuvo que sortear en el sentido
forward ("default for column ... cannot be cast automatically to type
integer") en cualquier columna booleana que conserve su `DEFAULT`. Hace falta
el mismo baile de tres pasos que `V5` ya usa, en reversa: `DROP DEFAULT` ->
`TYPE ... USING ...` -> `SET DEFAULT <literal original de V1>`.

```sql
-- 9 columnas booleanas -> INTEGER, con el DEFAULT original de V1 restaurado
ALTER TABLE productos ALTER COLUMN activo DROP DEFAULT;
ALTER TABLE productos ALTER COLUMN activo TYPE integer USING (activo::int);
ALTER TABLE productos ALTER COLUMN activo SET DEFAULT 1;

ALTER TABLE productos ALTER COLUMN gymrat DROP DEFAULT;
ALTER TABLE productos ALTER COLUMN gymrat TYPE integer USING (gymrat::int);
ALTER TABLE productos ALTER COLUMN gymrat SET DEFAULT 0;

ALTER TABLE productos ALTER COLUMN marca_premium DROP DEFAULT;
ALTER TABLE productos ALTER COLUMN marca_premium TYPE integer USING (marca_premium::int);
ALTER TABLE productos ALTER COLUMN marca_premium SET DEFAULT 0;

ALTER TABLE productos ALTER COLUMN ml_oferta DROP DEFAULT;
ALTER TABLE productos ALTER COLUMN ml_oferta TYPE integer USING (ml_oferta::int);
ALTER TABLE productos ALTER COLUMN ml_oferta SET DEFAULT 0;

ALTER TABLE cron_jobs ALTER COLUMN force_retrain DROP DEFAULT;
ALTER TABLE cron_jobs ALTER COLUMN force_retrain TYPE integer USING (force_retrain::int);
ALTER TABLE cron_jobs ALTER COLUMN force_retrain SET DEFAULT 0;

ALTER TABLE cron_jobs ALTER COLUMN use_gpu DROP DEFAULT;
ALTER TABLE cron_jobs ALTER COLUMN use_gpu TYPE integer USING (use_gpu::int);
ALTER TABLE cron_jobs ALTER COLUMN use_gpu SET DEFAULT 1;

ALTER TABLE cron_jobs ALTER COLUMN enabled DROP DEFAULT;
ALTER TABLE cron_jobs ALTER COLUMN enabled TYPE integer USING (enabled::int);
ALTER TABLE cron_jobs ALTER COLUMN enabled SET DEFAULT 1;

ALTER TABLE outfit_feedback_item ALTER COLUMN liked DROP DEFAULT;
ALTER TABLE outfit_feedback_item ALTER COLUMN liked TYPE integer USING (liked::int);
ALTER TABLE outfit_feedback_item ALTER COLUMN liked SET DEFAULT 0;

ALTER TABLE financiacion_presets ALTER COLUMN activo DROP DEFAULT;
ALTER TABLE financiacion_presets ALTER COLUMN activo TYPE integer USING (activo::int);
ALTER TABLE financiacion_presets ALTER COLUMN activo SET DEFAULT 0;

-- 2 columnas DATE -> TEXT (sin DEFAULT que restaurar, igual que en V1)
ALTER TABLE precio_historico ALTER COLUMN fecha TYPE text USING fecha::text;
ALTER TABLE precios_externos ALTER COLUMN fecha TYPE text USING fecha::text;

-- 2 columnas TIMESTAMPTZ -> TEXT (sin DEFAULT que restaurar, igual que en V1)
ALTER TABLE productos ALTER COLUMN touched_at TYPE text USING touched_at::text;
ALTER TABLE productos ALTER COLUMN created_at TYPE text USING created_at::text;

-- + restaurar sp_upsert_run (cuerpo de V3__manual_classification_lock.sql,
--   verbatim) y sp_soft_delete_ausentes (cuerpo de V1__baseline.sql, verbatim)
-- vía dos CREATE OR REPLACE FUNCTION, en su propia migración forward.
```

Verificado extremo a extremo contra un `postgres:16-alpine` descartable: se
aplicó `V1..V5` real vía Flyway, se corrió esta secuencia completa (los 13
`ALTER COLUMN` más las dos `CREATE OR REPLACE FUNCTION`), y `information_schema.columns`
confirmó que las 13 columnas volvieron exactamente al `data_type` y
`column_default` que `V1__baseline.sql` declara — no una aproximación, los
mismos literales (`1`, `0`, sin default en los 6 columns que nunca lo
tuvieron).

---

### ¿Por qué `talles` y `ml_badge` se fueron a tablas hijas con `posicion`?

**Decisión** (`normalize-db-schema-fks-1nf`, V7): `productos.talles` (un array
JSON serializado dentro de un `TEXT`) y `productos.ml_badge` (un string separado
por comas) se convirtieron en `producto_talle` y `producto_badge`, ambas con la
misma forma: `(url, posicion)` como PK, FK a `productos(url)` con `ON DELETE
CASCADE`, y una sola columna de valor. Las dos columnas viejas se **borraron**.

**Por qué `posicion` y no `PRIMARY KEY (url, badge)`**: `ml_badge` siempre fue
"comma-delimited, principal-first" y `badges().get(0)` **es** el badge principal
—`all_time_low` antes que `below_market`, y así hasta `fake_discount`. Una PK
sin ordinal deduplica en silencio y deja el orden de la lista a merced del plan
de ejecución: la misma consulta puede devolver otro badge principal mañana. Los
talles no tienen una semántica de orden demostrable, pero usar una sola forma
para las dos tablas no cuesta nada (`CODE-6`) y evita dos idiomas de lectura.

**Por qué DELETE + INSERT y no `ON CONFLICT`**: una lista que se **achica** es
el caso que importa. `ON CONFLICT` actualiza las posiciones que llegan y deja
vivas las que sobran — un producto que pasa de `S,M,L` a `S` seguiría ofreciendo
talle L. Que `talles` fuera OVERWRITTEN y no fill-only siempre significó eso;
ahora está escrito como tal en `sp_upsert_run` y en `ProductRepository`.

**Por qué las escrituras van adentro del loop de `sp_upsert_run`**: un rewrite
set-based sobre todo el array `p_rows` es medible­mente más barato, pero
reestructura la función lo suficiente como para que el test de drift
(`StoredProcedureDriftTest`) pierda su propiedad — "todo lo demás es idéntico a
la migración anterior" — justo en la migración más riesgosa del cambio. Ese
rewrite es un follow-up **cerrado sobre un número, no sobre una opinión**
(`CODE-3`): medir el upsert de una corrida completa y abrirlo solo si el costo
agregado supera ~15% del tiempo de DB de la corrida.

**Por qué el backfill incluye los productos inactivos**: `obtenerProducto()`
nunca filtró por `activo`, así que un backfill "solo lo vivo" vaciaba los talles
de todos los descontinuados — 6914 de 13543 filas en la base de desarrollo. La
lectura del catálogo (`cargarProductos`) sigue siendo de **3 sentencias
constantes**: las dos tablas hijas se leen enteras, planas y ordenadas antes del
loop y se mergean por url. Un lookup por producto serían 27086 round trips.

**Riesgo residual asumido**: el guard `talles ~ '^\s*\['` del backfill es un
filtro, no una prueba de validez. Un valor como `[oops` sigue abortando la
migración. Postgres no tiene try-cast, y manejar la excepción fila por fila
cambia una falla ruidosa por un backfill parcial silencioso.

---

### ¿Cómo se revierte `V7` (tablas hijas) si hace falta?

Mismo motivo que con `V5` para que esto viva acá y no dentro del `.sql`: una
migración ya aplicada es **byte-frozen** (Flyway valida checksums; agregarle un
comentario rompe el arranque). La reversión es **lossless justamente porque
existe `posicion`** — sin ordinal habría que inventar un orden al re-agregar.

El bloque de abajo no es prosa: `V7RollbackRoundTripTest` lo lee de este archivo
entre los marcadores `rollback:V7` y lo ejecuta contra el esquema real dentro de
una transacción que siempre se revierte. Si alguien lo edita mal, el test falla.

```sql
-- >>> rollback:V7
ALTER TABLE productos ADD COLUMN talles TEXT;
ALTER TABLE productos ADD COLUMN ml_badge TEXT DEFAULT '';

UPDATE productos p SET talles = COALESCE((
    SELECT json_agg(t.talle ORDER BY t.posicion)::text
    FROM producto_talle t WHERE t.url = p.url
), '[]');

UPDATE productos p SET ml_badge = COALESCE((
    SELECT string_agg(b.badge, ',' ORDER BY b.posicion)
    FROM producto_badge b WHERE b.url = p.url
), '');

DROP TABLE producto_badge;
DROP TABLE producto_talle;
-- <<< rollback:V7
```

Falta, fuera del bloque porque no se puede ejecutar dos veces contra el mismo
esquema de prueba: restaurar `sp_upsert_run` con el cuerpo de
`V5__boolean_and_date_column_types.sql` **verbatim**, vía un `CREATE OR REPLACE
FUNCTION` en su propia migración forward.

---

### ¿Por qué las 19 columnas `*_at` restantes pasaron a `TIMESTAMPTZ`, y por qué eso cambia la API?

**Decisión** (`normalize-db-schema-fks-1nf`, V8): todas las columnas de fecha/hora
que quedaban en `TEXT` pasaron a `TIMESTAMPTZ`. `V5` había retipado solo las dos
que escribe `sp_upsert_run`, porque Postgres no tiene redefinición parcial de
función y cargar el cuerpo entero es la parte cara; estas 19 se escriben desde
sentencias Java comunes, no cuestan ninguna recopia, y por eso viajaron en su
propio slice.

**Lo que rompe del lado de la escritura**: `ps.setString()` contra un parámetro
bindeado a `TIMESTAMPTZ` falla —`column "bloqueado_at" is of type timestamp with
time zone but expression is of type character varying`—, exactamente la misma
clase de falla que `date < character varying` en `V5`. Los nueve repositorios
tenían cada uno su propio `DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")`:
nueve copias de una decisión que nadie había tomado una sola vez. Ahora hay un
único seam, `ar.scraper.db.Timestamps`, y los timestamps propios se bindean como
`OffsetDateTime`. Donde el valor entra como `String` por una API pública que no
valía la pena romper (`insertCronExecution`, `touchLastRunAt`, `updateNextRunAt`),
el cast es explícito en el SQL (`?::timestamptz`) — la conversión sigue siendo
visible en el lugar donde ocurre.

**Lo que cambia del lado de la lectura, a propósito**: la API ya no devuelve
`2026-08-11 17:15:00`. Devuelve **ISO-8601 UTC al segundo**,
`2026-08-11T20:15:00Z`. El cambio de payload estaba aceptado; la forma exacta es
una decisión de este slice, y la alternativa era peor: `rs.getString()` sobre un
`TIMESTAMPTZ` renderiza en la zona horaria de la JVM con offset de dos dígitos
(`2026-08-11 17:15:00.936768-03`), o sea filtra la zona del servidor dentro de la
API y no es ISO 8601 válido — `new Date(...)` devuelve `Invalid Date`. Se
descartó `OffsetDateTime.toString()` porque **omite los segundos en cero**
(`2026-08-11T20:15Z`): la forma del payload cambiaría según el dato.

**Consecuencia en el frontend**: había dos supuestos hardcodeados y contrarios
sobre el formato —los campos de cron asumían que el string CONTIENE una `T`
(`.replace('T',' ')`), los outfits guardados que contiene un ESPACIO
(`.replace(' ','T')`)— repartidos en seis lugares. Ahora hay un solo parser,
`frontend/src/lib/fechas.js`, que acepta la forma nueva y también la vieja: una
pestaña abierta durante la migración sigue teniendo payloads previos en memoria,
y "Invalid Date" es peor respuesta que parsear lo que sí se entiende.

**Y un consumidor que el audit de frontend no cubría**: el propio poller.
`CronJobService.parseAsZoned` hacía `LocalDateTime.parse` sobre `next_run_at`
—que ahora vuelve con offset—, así que sin ese arreglo el scheduler dejaba de
disparar todos los jobs. Acepta las dos formas por la misma razón: `computeNextRun`
sigue produciendo una hora LOCAL sin offset, y esa es la que se persiste.

---

### ¿Cómo se revierte `V8` (los `TIMESTAMPTZ` restantes) si hace falta?

Igual que `V5`/`V7`, vive acá y no dentro del `.sql`, porque una migración
aplicada es byte-frozen. El bloque de abajo lo ejecuta
`V8RollbackRoundTripTest` contra el esquema real dentro de una transacción que
siempre revierte.

**Volver a `TEXT` NO devuelve el string original**: `col::text` sobre un
`TIMESTAMPTZ` rinde `2026-08-11 20:15:00+00`, no `2026-08-11 20:15:00`. El
instante se conserva; la forma no. Por eso revertir el esquema sin revertir
además el commit de aplicación deja el código viejo parseando algo que no
espera — el rollback completo son las dos cosas.

> `outfit_feedback` ya no figura en este bloque: `V15` borró esa tabla (estaba
> muerta y era la última violación de 1FN del esquema). Revertir `V8` en una
> base que ya pasó por `V15` no puede retipar una columna que no existe —
> `V8RollbackRoundTripTest` lo cazó apenas se borró la tabla, que es para lo
> que este bloque es ejecutable y no prosa.

```sql
-- >>> rollback:V8
ALTER TABLE productos              ALTER COLUMN bloqueado_at    TYPE text USING bloqueado_at::text;
ALTER TABLE image_embeddings       ALTER COLUMN computed_at     TYPE text USING computed_at::text;
ALTER TABLE ml_output              ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE sitios_dinamicos       ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE categoria_stats        ALTER COLUMN updated_at      TYPE text USING updated_at::text;
ALTER TABLE favoritos              ALTER COLUMN added_at        TYPE text USING added_at::text;
ALTER TABLE favoritos              ALTER COLUMN last_checked_at TYPE text USING last_checked_at::text;
ALTER TABLE outfit_feedback_item   ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE categoria_dismiss      ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE financiacion_presets   ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE saved_outfits          ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE cron_jobs              ALTER COLUMN created_at      TYPE text USING created_at::text;
ALTER TABLE cron_jobs              ALTER COLUMN updated_at      TYPE text USING updated_at::text;
ALTER TABLE cron_jobs              ALTER COLUMN last_run_at     TYPE text USING last_run_at::text;
ALTER TABLE cron_jobs              ALTER COLUMN next_run_at     TYPE text USING next_run_at::text;
ALTER TABLE cron_executions        ALTER COLUMN started_at      TYPE text USING started_at::text;
ALTER TABLE cron_executions        ALTER COLUMN finished_at     TYPE text USING finished_at::text;
ALTER TABLE agent_reclassify_audit ALTER COLUMN applied_at      TYPE text USING applied_at::text;
-- <<< rollback:V8
```

---

### ¿Por qué `cron_jobs.sitios_json` se normalizó y `saved_outfits.slots_json` no?

**Decisión** (`normalize-db-schema-fks-1nf`, V9/V10): las dos eran columnas
`TEXT` con un JSON adentro, y sin embargo recibieron tratamientos opuestos. La
diferencia no es la forma del dato: es **quién lo interpreta**.

`sitios_json` lo parsea el backend y de esa lista salen los sitios que el job
scrapea. Es un grupo repetitivo que el dominio entiende, sobre el que tiene
sentido preguntar "qué jobs scrapean Freres" — hoy imposible sin un `LIKE`.
Va a `cron_job_sitio`, con la misma forma que las hijas de V7.

`slots_json`/`suplementos_json` los serializa el backend desde el cuerpo del
request y los devuelve verbatim; **nunca consulta adentro**. Son documentos del
cliente. Normalizarlos sería inventarle a la base un esquema que sólo el
frontend conoce y que puede cambiar sin que la base tenga voz. Lo único
exigible sin inventar nada es que sean JSON válido: como `TEXT`, un string roto
se guardaba feliz y explotaba al leerlo; como `jsonb`, la base lo rechaza en el
INSERT, que es donde todavía se puede hacer algo.

**La regla que queda**: normalizá lo que el dominio consulta. Un documento
opaco no se normaliza — se valida.

`outfit_feedback` es el tercer caso y tampoco se tocó: sus columnas
`torso_url`/`piernas_url`/`calzado_url` violan 1FN, pero la tabla está muerta
desde que `outfit_feedback_item` la reemplazó (la única referencia viva es un
`DELETE FROM`). Normalizar una tabla muerta es trabajo tirado, y borrarla
destruye historial del usuario: es una decisión de producto, no de esquema.

---

### `V23` — la FK del sitio, sobre la **clave** y no sobre el nombre

La FK que faltaba, y que el design E7 había especificado pero nunca se
implementó — lo encontró el verify, no el review. Sin ella `productos.sitio`
seguía siendo un string suelto contra una tabla que ya es la fuente
autoritativa de `plataforma`, `es_premium` y `rubro_forzado`.

**El design decía `productos.sitio → sitio(nombre)`, y estaba mal.** Se
implementó tal cual y reventó 28 tests con un mensaje que explica el problema
entero:

```
Key (sitio)=(VCP) is not present in table "sitio".
```

`V18` sembró ese sitio como `'Vcp'`. El scraper y los fixtures escriben
`'VCP'` y `'vcp'`. **Los tres son el mismo sitio**: `sitioKey()` los manda a
`'vcp'`. Una FK sobre `nombre` enforcea igualdad de string de display, o sea
sensibilidad a mayúsculas — que no es lo que significa identidad de sitio en
ningún otro lado de este sistema. `SiteClassification.sitioKey()` existe
precisamente porque el display **no** es la identidad, y por eso `V18` lleva
las dos columnas desde el principio. Así que la FK va sobre `sitio_key`, y
`productos.sitio` queda como lo que siempre fue: lo que reportó el scraper,
sin reescribir.

**La columna es generada, no mantenida.** `productos.sitio_key` es
`GENERATED ALWAYS AS ... STORED` con la misma expresión que corre `sitioKey()`
en Java. No hay camino de escritura que actualizarla ni forma de que se
desincronice de `sitio`. Una columna derivada mantenida a mano habría sido una
copia más para desalinear, que es justo el problema que este cambio entero vino
a cerrar. El `nullif(..., '')` hace que un sitio vacío o nulo dé `NULL`, y una
FK ignora los NULL, así que un producto sin sitio no rebota.

**Sola sería una trampa.** Un scrape de un sitio que todavía no está en
`sitio` la violaría dentro de `sp_upsert_run`, y ese error lo atrapa
`ProductRepository`, que loguea y devuelve `UpsertStats(0,0,0,0)`: sale como
`"0 nuevos"`, nunca como error. Por eso la FK viaja junto con un
**get-or-create** en `R__sp_upsert_run.sql` — la fila de `sitio` se crea antes
que el producto que la referencia. `SitioGetOrCreateTest` prueba las dos
mitades y afirma `nuevos()` antes que cualquier columna.

`ON CONFLICT DO NOTHING` **sin target** es deliberado: cubre las dos
restricciones únicas de la tabla (`nombre` PK y `sitio_key`), así que cuando
llega `'VCP'` y la clave `'vcp'` ya existe bajo `'Vcp'`, no inserta nada — y
eso ahora está **bien**, porque la FK mira la clave. Un sitio ya sembrado
tampoco se pisa: Harvey conserva su `es_premium`.

Este fue además el primer cambio declarado contra una migración **repetible**
en vez de una copia versionada nueva, y es lo que el movimiento a `R__`
compraba: editar el archivo puso el salto del drift test en rojo por su cuenta,
exigiendo la declaración.

> El bloque de abajo lo ejecuta `V23RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V23
ALTER TABLE productos DROP CONSTRAINT fk_productos_sitio;
-- <<< rollback:V23
```

Lossless para el esquema. **No** borra las filas `origen='historico'` que el
backfill haya creado: son identidades de sitio reales y observadas, no basura
de la migración, y borrarlas perdería información que nadie más tiene.

---

### `V24` — el dominio de `plataforma` pasa de 9 a 11 valores (`qloud`, `oscommerce`)

`fix-zero-yield-tech-sites`: Rockethard y Venex scrapeaban 0 productos porque
nunca estuvieron registrados — sin fila en `config.properties`, sin fila en
`sitio` (el seed de `V18` es de 23 filas, ninguna de las dos). El mismo
criterio de `V6` aplica de nuevo: `sitio.plataforma` es un dominio cerrado y
chico (9 valores antes de esto), así que sigue siendo `CHECK`, no una tabla —
`V13` sólo se justifica pasado el orden de las decenas.

**Por qué migración nueva y no editar `V18`.** `V18` está aplicada y
Flyway-checksummeada: hasta un comentario agregado ahí rompe `flyway
validate`. La única forma de ampliar un `CHECK` ya aplicado es un `DROP
CONSTRAINT` + `ADD CONSTRAINT` en una migración versionada nueva.

**El nombre del constraint se confirmó contra el esquema real antes de
escribir esto** (`pg_constraint`/`information_schema.table_constraints`), no
se asumió: el `CHECK` inline y sin nombre de `V18` lo auto-nombró Postgres
`sitio_plataforma_check`. Se mantiene ese nombre — renombrarlo haría que el
rollback de abajo dejara de ser literal.

**Sólo dos valores, no tres.** La exploración original consideraba también
`logg` para un tercer sitio (Logg). Su fuente de hidratación (grid renderizado
por JS, sin endpoint identificado) nunca se aisló — ver "Bloqueo conocido:
Logg queda fuera de `fix-zero-yield-tech-sites`" más abajo — así que no hay
`V25` en este cambio y el dominio no lleva `logg`. Sembrar una plataforma sin
scraper sería exactamente el bug que este cambio existe para cerrar: un sitio
registrado que scrapea 0 en silencio.

Las dos filas de seed llevan `rubro_forzado='tecnologia'`, mismo criterio que
`maximus`/`fullh4rd`/`compragamer` en `V18`.

> El bloque de abajo lo ejecuta `V24RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte. El orden importa —
> primero las filas de seed, después el `CHECK` — y el test lo prueba:
> revertir en el otro orden dejaría, por un instante, un `CHECK` más angosto
> que datos que todavía lo violan.

```sql
-- >>> rollback:V24
DELETE FROM sitio s WHERE s.plataforma IN ('qloud','oscommerce')
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer'));
-- <<< rollback:V24
```

El `NOT EXISTS` existe porque `V23` le puso una FK a `productos.sitio_key ->
sitio(sitio_key)`: si ya corrió un scrape de Rockethard o Venex, borrar su
fila de `sitio` rompería esa referencia. Consecuencia honesta, documentada en
vez de escondida: **antes** del primer scrape el rollback es lossless;
**después**, retirar el sitio es `origen='historico'` (soft), no angostar el
dominio.

---

### Las funciones plpgsql pasan a migraciones repetibles (`R__`)

`sp_upsert_run` llegó a tener **siete copias** —`V1`, `V3`, `V5`, `V7`, `V17`,
`V21`, `V22`— de la misma función de ~90 líneas, y `sp_soft_delete_ausentes`
dos. No fue descuido: Postgres no tiene redefinición parcial de función, así
que cambiar una línea obliga a un `CREATE OR REPLACE` del cuerpo entero; y una
migración Flyway aplicada es byte-frozen, porque Flyway valida checksums. Las
dos reglas juntas hacen que cada cambio de una línea produzca una copia nueva.

El costo real no era el espacio. Cada copia es una oportunidad de introducir
una diferencia que nadie pidió, y ese riesgo es exactamente el que
`StoredProcedureDriftTest` vino a atajar: deshace las sustituciones declaradas
de cada salto y exige que el resultado sea el cuerpo anterior, carácter por
carácter. Funcionó —atajó el caso de `V22`, donde `rg marca_premium` encuentra
sólo dos de los tres sitios— pero era un test defendiéndonos de una duplicación
que no hacía falta tener.

**Una migración repetible (`R__`, sin número de versión) es la herramienta que
Flyway tiene para esto**, y su caso de uso declarado son funciones, vistas y
procedimientos. Dos propiedades la hacen correcta acá:

1. **Las repetibles corren después de todas las versionadas.** No es
   convención ni suerte de ordenamiento alfabético:
   `ResolvedMigrationComparator` ordena cualquier migración con versión antes
   que cualquiera sin versión. Verificado en el log de una corrida real:
   `... to version "22 - drop marca premium"` → `... with repeatable migration
   "sp upsert run"` → `Successfully applied 24 migrations, now at version v22`.
   Así que el cuerpo del `R__` es siempre la última palabra, incluso en una
   instalación desde cero que aplica `V1`..`V22` y crea la función siete veces
   antes de llegar ahí.
2. **Se re-aplica sola cuando cambia su checksum.** Editar el archivo YA es la
   migración; no hay que escribir una versionada nueva que vuelva a copiar
   todo.

Las siete copias históricas quedan donde están —son inmutables por
definición— y sirven como registro de cómo llegó el cuerpo hasta acá.
`StoredProcedureDriftTest` gana dos saltos finales, `V22 → R__` y `V5 → R__`,
con **cero sustituciones declaradas**: un salto sin sustituciones no afloja la
aserción de igualdad, la deja sola, así que exige que el cuerpo del `R__` sea
idéntico al de la última copia versionada. Eso es precisamente lo que hay que
probar al mover una definición: que mover no cambió nada. Se verificó que la
aserción muerde perturbando el archivo a propósito y viendo el rojo antes de
revertir.

De acá en adelante, cuando una de las dos funciones cambie de verdad, ese
salto se pone en rojo y **el diff de git es la declaración del cambio** — que
es como debería haber funcionado desde el principio, en vez de con siete
copias y una tabla de sustituciones.

---

### Decisiones de `V3`, `V4`, `V6`, `V11`, `V13` y `V14`

Vivían en `CLAUDE.md`, que pasó a ser guía/índice. El razonamiento es el que
sigue aplicando cuando aparece un caso parecido.

**`V3` no agrega tablas.** Marca en `productos` la clasificación fijada a mano
para que el pipeline no la pise, y extiende `agent_reclassify_audit`. El guard
es `bloqueado_por IS NULL`, que aparece dentro de `sp_upsert_run` sobre las
cinco columnas que un humano puede corregir.

**`V4`: la política `ON DELETE` se decidió por tabla, no de forma uniforme.**
`precio_historico.url` y `precios_externos.producto_url` en `CASCADE` (VALID —
cero orfandades verificadas en vivo); `favoritos.url` en `RESTRICT`, y
deliberadamente `NOT VALID`: enforcea igual en inserts y deletes nuevos pero no
exige que el historial completo de una instalación existente esté sano.
`agent_reclassify_audit.url` **sin FK** — un audit trail no puede depender de
que el dato mutable siga existiendo. Ese último criterio se repite después en
`saved_outfit_item` (V14) y es el que decide cualquier tabla histórica.
Consecuencia visible: `DELETE /api/db/productos` devuelve **409** con la
cantidad bloqueante si algún favorito referencia un producto vivo, y no hay
`?force=` — decisión explícita para no reabrir el borrado silencioso.

**`V6`: CHECK, no tabla, y el porqué del corte.** Tres CHECK VALID sobre
`productos` (`genero`, `rubro`, `ml_segment`). `NULL` pasa en las tres (ninguna
es `NOT NULL`); el string vacío pasa sólo en `genero`, que es el sentinel de
abstención de `GenderResolver`. El criterio contra `V13`: con **pocos** valores
estables un CHECK alcanza, con **muchos** obliga a una migración por valor
nuevo y ahí gana la tabla de lookup.

**`V11` valida `fk_favoritos_url`, pero sólo si no hay huérfanos.** Un
`VALIDATE` incondicional es exactamente la migración que no se quiso escribir:
la que le rompe el arranque a alguien por datos que la migración misma no puede
borrar sin decidir por él.

**`V13`: clave natural, no `categoria_id`.** El nombre ya es único y estable, y
es lo que devuelve la API — un id sustituto costaría un JOIN por lectura y
plomería de ids por toda la API a cambio de nada. **No lleva columna `rubro`**:
`categoria → rubro` NO es una dependencia funcional, `RubroResolver` deriva el
rubro de (sitio, categoría, rubro previo), y en datos vivos `Conjunto` es
`tecnologia` en Fullh4rd e `indumentaria` en Sporting.

> ⚠️ La FK obligó a corregir **192 literales en 53 archivos de test**: los
> fixtures escribían categorías en plural (`"Remeras"`, `"Buzos"`) que
> producción nunca produce. Dos lugares quedaron en plural a propósito porque
> ahí SÍ es válido: los nombres de producto de `CategoryClassifierTest`
> ("Zapatillas Running Hombre" es un nombre, no una categoría) y
> `FacetCalculatorTest`, que es puro en memoria y no lo alcanza la FK.

**`V14` corrige a `V10`.** `slots_json`/`suplementos_json` **sí eran dato del
dominio**, no documentos opacos: cada elemento traía la `url` del producto —la
misma clave que ya lleva FK en tres tablas— más copias congeladas de su fila.
El argumento que lo decidió: *la estructura de las tablas condiciona al
frontend, no al revés*. Con un blob no se puede preguntar qué outfits contienen
un producto, ni relacionar prendas con un futuro `user_uuid`. Semántica **foto
+ precio actual**: la fila guarda lo que el producto ERA al guardarse, y la
`url` permite traer el precio de HOY por LEFT JOIN. Por eso esa `url` **no
lleva FK**, mismo criterio que el audit trail de `V4`: un producto
discontinuado no puede borrar un outfit del usuario.

---

### Por qué el esquema decía estar en 1FN sin estarlo

Vale la pena dejarlo escrito, porque la afirmación falsa sobrevivió varias
migraciones sin que nadie la cuestionara, y el motivo es una media verdad muy
fácil de repetir.

**1FN pide DOS cosas, no una.** Sin grupos repetitivos, sí — pero también
valores **atómicos** por celda. La primera mitad se venía cerrando con
disciplina: `talles`/`ml_badge` salieron a tablas hijas en `V7`, `sitios_json`
en `V9`, `slots_json`/`suplementos_json` en `V14`, y `V15` borró las cuatro
columnas `*_url` de `outfit_feedback`, que eran un grupo repetitivo desplegado
en columnas, la forma más clásica que hay.

Y ahí se declaró la victoria. Pero la segunda mitad seguía rota:
`categoria_stats.payload` era un `TEXT` con un registro entero serializado
adentro — un valor compuesto en una sola celda. Ningún grupo repetitivo, y aun
así no atómico.

La lección que queda: *"no quedan columnas multivaluadas"* **no** es lo mismo
que *"está en 1FN"*, y confundirlas es cómodo porque los grupos repetitivos son
visibles de un vistazo mientras que un blob serializado parece una columna
normal. `V16` cerró esa segunda mitad, y recién ahí la afirmación se volvió
cierta.

---

### `close-1nf-and-3nf-foundation` (V16-V19): cerrar 1FN de una vez

Cuatro migraciones, una por concern, mismo patrón que V4-V8: la más
riesgosa (V17, re-copia `sp_upsert_run`) queda sola y chica. El orden
V16→V17→V18→V19 **no es load-bearing** — las cuatro son mutuamente
independientes, Flyway se detiene en la primera que falla y una migración
detenida rompe el arranque de Spring de cualquier forma. El orden se
mantuvo porque es el que la propuesta le hizo esperar a quien revisa el PR,
no porque exista una dependencia real entre ellas.

#### `categoria_stats`: de blob JSON a 12 columnas tipadas (V16)

**Decisión**: `categoria_stats.payload` (un `TEXT` con un JSON adentro) pasa
a 12 columnas tipadas — `n` (`INTEGER`, un conteo, nunca redondeado por
Python) y diez campos de plata en `BIGINT` (`round()` sin `ndigits` en
Python devuelve un `int` sin límite, y `fence_high` en una categoría tech
no tiene techo — `INTEGER` no ahorra nada acá) más `cv` en
`DOUBLE PRECISION` (`round(cv, 1)`). Es la misma clase de violación que
`talles`/`ml_badge` (V7) y `sitios_json` (V9), un nivel más adentro: en vez
de una columna con una lista, una columna entera con un registro
estructurado serializado en un TEXT, sin poder tipar ni un campo.

**Sin backfill, tabla vaciada primero.** Cada clave existente es la salida
de `norm_cat` (`"medias"`); `categoria(nombre)` (V13) tiene el canon en
Title Case (`"Medias"`). Una FK sobre las filas actuales rechazaría todas.
La tabla es upsert-only, tope de 20 categorías por corrida, y se
regenera entera en el próximo run de ML — traducir las claves es más
trabajo que borrarlas. **Consecuencia declarada**: `distribucionCategorias`
sale `{}` hasta el próximo run de ML. Se verificó (no se asumió) que los
tres call sites del frontend que leen `catStats?.[...]` ya usan optional
chaining desde antes de este cambio — no hay pantalla que reviente.

**El filtro de claves no canónicas es por-clave, no por-batch.**
`CategoriaStatsRepository.guardarCategoriaStats` descarta contra
`CategoryGroups.canonicalCategories()` **antes** de bindear — nunca llega
a la base una clave inválida — así que una categoría inventada por el
pipeline no puede volver a tirar abajo el batch entero como el upsert
principal ya sabe hacer en silencio (`upsert-swallows-sql-errors`, la
misma clase de bug, una tabla al lado).

**Productor Python** (`ml_pipeline.py`, el loop que arma `cats_precios`):
la clave pasa de `norm_cat((categoria or 'General').strip() or 'General')`
a `(categoria or '').strip() or 'Otros'` — la categoría CANÓNICA, no
`norm_cat`, y el fallback de vacío es `'Otros'` (el bucket de abstención de
V12, que SÍ está en el canon de V13; `'general'` nunca estuvo). `norm_cat`
se mantiene intacto para todo lo demás: sigue siendo la clave de
`grupos_precios`/`elegir_cat`, que es el scoring por producto (percentil,
z-score, badges), un concern distinto. El fallback de ese scoring hacia
`stats_cats.get(cat_nc)` es en la práctica inalcanzable — `stats_grupos`
ya cubre a cualquier producto con la clave que él mismo aportó al
construir `grupos_precios`, con la misma condición de umbral (`>= 20`)
evaluada dos veces sobre el mismo `cat_counts` — así que este cambio de
clave no le pega al scoring, sólo a lo que se persiste.

> El bloque de abajo lo ejecuta `V16RollbackRoundTripTest` contra el
> esquema real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V16
ALTER TABLE categoria_stats DROP CONSTRAINT fk_categoria_stats_categoria;
ALTER TABLE categoria_stats ADD COLUMN payload TEXT;
UPDATE categoria_stats SET payload = json_build_object(
    'n', n, 'mean', mean, 'median', median, 'mode', mode, 'std', std, 'cv', cv,
    'q1', q1, 'q3', q3, 'iqr', iqr, 'mad', mad,
    'fence_low', fence_low, 'fence_high', fence_high)::text;
ALTER TABLE categoria_stats ALTER COLUMN payload SET NOT NULL;
ALTER TABLE categoria_stats
    DROP COLUMN n,   DROP COLUMN mean, DROP COLUMN median, DROP COLUMN mode,
    DROP COLUMN std, DROP COLUMN cv,   DROP COLUMN q1,     DROP COLUMN q3,
    DROP COLUMN iqr, DROP COLUMN mad,  DROP COLUMN fence_low, DROP COLUMN fence_high;
-- <<< rollback:V16
```

Lossless en **forma** (los 12 campos vuelven adentro de un blob JSON); NO
lossless en **vocabulario de clave** — vuelven en canon V13, no en salida
de `norm_cat`. Inocuo: la tabla se regenera entera en la próxima corrida
de ML.

#### `precio_orig`: de TEXT crudo a `double precision` (V17) — la migración riesgosa

**Decisión**: `productos.precio_orig` pasa de `TEXT` (lo que el sitio haya
escrito: `"$ 1.249.999,99"`, `"ARS 45.000"`, cualquier cosa) a
`double precision`. Un valor no interpretable es `NULL`, nunca un string
centinela ni `0` (D1) — esa era la causa real del bug `-666x` en el orden
`% Oferta`: un parser regex del lado SQL confundía el separador de miles con
un decimal (`"$45.000"` → `45.0`) y el `(precio_orig - precio) / precio_orig`
resultante explotaba a un número absurdo.

**Un solo parser canónico, tres verificaciones cruzadas (DD2).**
`ar.scraper.aggregator.text.PrecioParser` (Java, corre en el momento del
scrape — ver el retype de `Product.precioOriginal` más abajo) y
`sp_parse_precio_ar` (SQL, sólo para el backfill de esta migración) implementan
el MISMO contrato de 8 reglas, verbatim de `ml_pipeline.py:354-389`
(`safe_price`, que era la spec de la que se portaron y que después se borró al
quedar sin callers — ver `docs/ML_PIPELINE.md`). Los dos se prueban contra el MISMO
fixture, `scraper/src/test/resources/price-parser-cases.tsv` — `PrecioParserTest`
corre el Java, `V17BackfillParityTest` extrae `sp_parse_precio_ar` del archivo
de migración y lo corre dentro de una transacción que siempre se revierte.
Ninguno de los dos puede quedar verde si sus semánticas divergen.

**`sp_parse_precio_ar` es de un solo uso.** Existe ÚNICAMENTE para el
`ALTER COLUMN ... USING sp_parse_precio_ar(precio_orig)` de este archivo, y se
dropea inmediatamente después. El camino de escritura ONGOING
(`sp_upsert_run`) NO lo llama — para cuando una fila llega al upsert,
`PrecioParser` ya corrió en Java al momento del scrape, así que el JSON que
llega es un número limpio o `null`, y un cast directo alcanza.

**La re-copia de `sp_upsert_run` es de UNA sola línea editada**, no dos como
suponía la propuesta original: el `INSERT ... VALUES` gana
`(r->>'precioOrig')::DOUBLE PRECISION` (antes `r->>'precioOrig'`, texto crudo);
la línea del `ON CONFLICT` (`precio_orig = EXCLUDED.precio_orig`) no necesita
tocarse — `EXCLUDED` ya lleva el valor tipado en cuanto el `INSERT VALUES`
lo castea. `StoredProcedureDriftTest` prueba mecánicamente que esa es la
ÚNICA diferencia entre el cuerpo de V7 y el de V17 (un solo `Substitution`
declarado, sin DB).

**Verificación en dos capas, porque el modo de falla conocido es el silencio.**
Un bind mal tipado alguna vez se manifestó como "0 nuevos" y 78 tests
fallando en otro lado, nunca como un error. Por eso
`SpUpsertRunPrecioOrigRoundTripTest` asegura primero
`UpsertStats.nuevos == 3` (la firma exacta de un upsert que rollbackeó
completo) **antes** de mirar ninguna columna — sólo entonces compara los
tres valores (número / `NULL` / `NULL`). Invertir el orden dejaría pasar un
upsert totalmente fallido como "no hay filas, no hay discrepancia".

**`% Oferta` (D6): `NULLS LAST`, no `ELSE 0.0`.** La expresión vieja
(`CASE ... ELSE 0.0 END`) trataba "no sé" como si fuera "0% de descuento" —
un producto con un descuento NEGATIVO genuino (el precio subió) terminaba
ordenado DESPUÉS de un producto sin ningún dato, porque `0.0 > -0.25`. La
nueva expresión, `(p.precio_orig - p.precio) / p.precio_orig`, propaga `NULL`
sola cuando no hay precio original — sin `CASE`, sin regex — y
`ORDER BY ... DESC NULLS LAST` manda lo desconocido al final SIEMPRE, incluso
detrás de un descuento negativo conocido. `CatalogOrdenTest` lo pinea.

> El bloque de abajo lo ejecuta `V17RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V17
ALTER TABLE productos ALTER COLUMN precio_orig TYPE text
    USING CASE WHEN precio_orig IS NULL THEN NULL
               ELSE to_char(precio_orig, 'FM999999999.99') END;
-- <<< rollback:V17
```

**No lossless, y el doc no lo disimula.** Los strings de origen (`"$ 1.249.999,99"`,
`"ARS 45.000"`) ya no existen — esto devuelve strings numéricos canónicos.
Fuera del bloque (no puede correr dos veces contra el mismo esquema):
restaurar `sp_upsert_run` con el cuerpo de V7 **verbatim** vía un
`CREATE OR REPLACE FUNCTION` en su propia migración hacia adelante — misma
salvedad que el bloque de rollback de V7.

#### `sitio`: tabla de identidad de sitio, sembrada pero leída por nadie (V18)

**Decisión** (DD3): tabla `sitio` con clave natural `nombre` (forma de
display, `"Harvey"`) más una columna separada `sitio_key`
(`SiteClassification.sitioKey()`, `"harvey"`) — son valores genuinamente
distintos y una sola columna recrearía el mismo mismatch que esta tabla
existe para dejar de esconder. `plataforma`/`rubro_forzado`/`origen` van por
`CHECK` (9, 2 y 3 valores — el criterio de V6, no el de V13) en vez de tabla
de lookup.

**Sembrada pero leída por nadie en este slice.** `es_premium`,
`rubro_forzado` y la mitad por nombre de `plataforma` siguen viviendo en
`SiteClassification`/`ScraperFactory` — moverlos es la extracción 3FN que
sigue, no esta migración. Lo que esta migración compra es que el seed ya NO
es una cuarta copia sin verificar: `SitioSeedSyncTest` (classpath, sin DB)
parsea las filas `INSERT` de este archivo y las compara, en las dos
direcciones, contra `SITIOS_PREMIUM`, `TECH_SITIOS`/`SUPPL_SITIOS` (nombres
bare — las variantes con dominio como `compragamer.com` colapsan sobre el
mismo `sitio_key`) y los 8 name-sets de `ScraperFactory.crear` — las cinco
copias que hoy pueden desalinearse sin que nada avise dejan de poder hacerlo
sin romper un build.

**Cero FKs hacia `sitio` (DD4), y por razones distintas según la tabla.**
`productos.sitio`/`favoritos.sitio`/`cron_job_sitio.sitio`: `POST
/api/sitios` escribe `sitios_dinamicos` y `ScraperConfig` lee
`config.properties` — ninguno de los dos hace upsert en `sitio` — así que
una FK acá rompería el primer scrape de un sitio agregado desde el
dashboard, adentro del path de error silenciado de `ProductRepository`
(se leería como "0 nuevos", nunca como un error). `saved_outfit_item.sitio`
no lleva FK **de forma permanente** — mismo criterio que
`agent_reclassify_audit.url`: una foto histórica no puede depender de que
el dato mutable siga vivo.

**El fix de rubro de `foreverbstrd` no es cosmético (DD5).** Sacarlo de
`TECH_SITIOS` no autocura los productos ya persistidos: `RubroResolver.resolver`
cae a `rubroExistente` cuando ningún sitio/categoría fuerza un rubro, y una
fila releída del snapshot de DB (`fromDBParcial`) arrastra el `'tecnologia'`
viejo para siempre. Por eso el `UPDATE` vive en esta misma migración, no
como una optimización aparte.

> El bloque de abajo lo ejecuta `V18RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V18
ALTER TABLE productos       DROP CONSTRAINT IF EXISTS fk_productos_sitio;
ALTER TABLE scrape_run_site DROP CONSTRAINT IF EXISTS fk_scrape_run_site_sitio;
ALTER TABLE IF EXISTS sitio_categoria DROP CONSTRAINT IF EXISTS fk_sitio_categoria_sitio;
ALTER TABLE IF EXISTS promo_financiacion DROP CONSTRAINT IF EXISTS fk_promo_financiacion_sitio;
DROP TABLE sitio;
-- <<< rollback:V18
```

⚠️ **Este bloque dejó de ser trivial cuando llegó `V23`.** Cuando se escribió,
`sitio` no tenía FKs entrantes y un `DROP TABLE` pelado alcanzaba. `V23` le
agregó `fk_productos_sitio`, así que ahora hay que soltar la restricción
primero — `DROP TABLE` falla con *"constraint fk_productos_sitio on table
productos depends on table sitio"*. Se prefiere el `DROP CONSTRAINT` explícito
antes que un `CASCADE`, que soltaría en silencio cualquier otra cosa que
llegue a depender de la tabla más adelante. El `IF EXISTS` deja el bloque
válido también en una base que quedó en `V18` sin llegar a `V23`.

Y **volvió a dejar de ser trivial con `V29`**, que le agregó a `sitio` su
segunda FK entrante (`fk_scrape_run_site_sitio`, desde `scrape_run_site`). El
patrón se repite y conviene nombrarlo: **un rollback documentado no es
estable, es una función del esquema que exista cuando corra.** Cada migración
nueva que apunte a una tabla puede romper el rollback de la migración que la
creó, y el rojo aparece en el test de la vieja, no en el de la nueva — que es
justo donde nadie lo está buscando. Por eso `V29` bautiza su restricción en vez
de dejar que Postgres la nombre: este bloque la suelta por nombre, y un nombre
autogenerado metería un detalle de implementación del motor adentro de un
documento que un test ejecuta.

`V63` es la tercera FK entrante (`fk_sitio_categoria_sitio`, desde `sitio_categoria`) y también está bautizada; el
`ALTER TABLE IF EXISTS` es porque en una cadena de rollbacks el de `V63` corre antes y la tabla ya no está.
`V101` es la cuarta (`fk_promo_financiacion_sitio`, desde `promo_financiacion`), con el mismo `IF EXISTS`.

Que esto se haya detectado es mérito de `V18RollbackRoundTripTest`, que
**ejecuta** el bloque en vez de sólo mostrarlo: un rollback documentado que ya
no corre es peor que no documentar ninguno.

Fuera de eso el rollback no pierde comportamiento downstream — sólo la tabla
misma. El `UPDATE` de rubro de `foreverbstrd` NO es reversible desde el
esquema (el valor previo no se guardó) pero sí es re-derivable
determinísticamente: revertir el edit de `TECH_SITIOS` y volver a scrapear.

#### `marca` abstiene en vez de caer al nombre del sitio (V19)

**Decisión** (DD8, declarado como cambio de comportamiento — `CODE-2`):
`BrandExtractor.extraer` devuelve `""` cuando ninguna marca curada matchea,
en vez de devolver `sitio`. Un producto sin marca reconocida no es "de la
tienda que lo vende" — esa era la mentira que `marca="Bullbenny"` en un jean
sin marca real dejaba escrita en el dato.

**El backfill no puede ser `WHERE marca = sitio` a secas.** Tres marcas
curadas SON también nombre de sitio: `Bulks`, `Fuark`, `Harvey` están en
`BrandExtractor.MARCAS` (matcheadas por `\b`, no por igualdad de string) y
son tiendas configuradas en `sitio`. Un producto "Remera Bulks Oversize"
vendido por la tienda Bulks tiene `marca='Bulks'` **legítimamente** — un
`UPDATE` ciego por igualdad la destruiría junto con el fallback real que se
quiere limpiar. Rechazado: portar el `\b` de Java a `\m`/`\M` de Postgres con
los literales de marca escapados — reabre el mismo riesgo de drift que
`PrecioParser`/`sp_parse_precio_ar` existen para cerrar, por un `UPDATE` de
una sola vez. Elegido: `WHERE marca = sitio AND marca NOT IN ('Bulks','Fuark','Harvey')`.
El costo es conservador en la dirección segura — un puñado de `marca` con
nombre de sitio genuino sobrevive en esas tres tiendas y converge en el
próximo scrape, contra destruir dato de marca real.

`MarcasSiteIntersectionTest` (classpath, sin DB) prueba que la intersección
de `MARCAS` con `sitio.nombre` es EXACTA y ÚNICAMENTE esos tres literales —
si una marca nueva o un sitio nuevo agrandara esa intersección, el build se
pone rojo en vez de que la lista de excepción quede desactualizada en
silencio. También resuelve, por construcción, la duda que el artefacto de
tasks había marcado sobre el orden `V18`→`V19`: este test nunca corre Flyway
ni toca una base viva — parsea `V18__sitio_lookup_table.sql` como texto de
classpath, igual que `SitioSeedSyncTest` — así que el orden de aplicación de
las migraciones le es irrelevante.

`MarcasPicksEndpoints`'s tres capas de workaround (`marca==sitio` exacto, un
set hardcodeado de 18 sitios, un mínimo de 2 caracteres) quedan muertas y se
borran: con `BrandExtractor` abstiniendo, `marca` sólo puede ser `""`
(filtrada) o una entrada real de `MARCAS` — nunca un nombre de sitio.

Sin rollback: la regla vieja era literalmente `marca = sitio`, no hay nada
que reconstruir desde el esquema.

#### `sitio` pasa de sembrada-pero-leída-por-nadie a única fuente de `plataforma` (V20)

close-1nf-and-3nf-foundation, extensión 3FN (design E1). `V18` dejó
`sitio.plataforma` sembrada pero leída por nadie (DD3) — `plataforma` seguía
viviendo, en paralelo, en `sitios_dinamicos.plataforma` y en los 8 name-sets
de `ScraperFactory` + `PLATAFORMA_NOMBRES`. `V20` cierra esa duplicación:
`SiteRegistry` (bean único, cargado al boot, refrescado por
`POST`/`DELETE /api/sitios`) pasa a ser el único lector de `sitio`, y los 8
name-sets + `PLATAFORMA_NOMBRES` de `ScraperFactory` junto con
`SiteClassification.TECH_SITIOS`/`SUPPL_SITIOS`/`SITIOS_PREMIUM` se BORRAN,
no se mantienen en paralelo (`CODE-6`).

**Antes de soltar la columna, un `UPDATE` de re-sync, no un `DROP` a secas.**
`V18` sembró `sitio.plataforma` desde `sitios_dinamicos` en el instante en que
corrió esa migración; un sitio agregado desde el dashboard *después* de `V18`
y *antes* de `V20` pudo haber cambiado de plataforma sin que `sitio` se
enterara (nada lo leía todavía, así que nada lo mantenía sincronizado). El
`UPDATE ... FROM sitios_dinamicos` re-absorbe cualquier drift de esa ventana
antes de que la columna deje de existir. `sitios_dinamicos` conserva
`(nombre, url, created_at)` — su único trabajo que queda es "la URL a
scrapear"; `plataforma` se lee ahora vía `SitiosRepository.cargarSitiosDinamicos`
con un `LEFT JOIN sitio` + `COALESCE(..., 'tiendanube')` — el mismo default de
abstención que un nombre no matcheado siempre tuvo, en vez de un `INNER JOIN`
que podría hacer desaparecer una fila de la respuesta.

**El backfill de `rubro_forzado` que NO viaja en `V20` (design E3).** El
`RubroResolver` que hasta acá comparaba por substring
(`sitioKey.contains(token)`) pasa a comparar por igualdad contra
`SiteRegistry.rubroForzado`. La pregunta que importa no es si el código
cambia — es si algún `sitio` real cambia de rubro bajo esa igualdad. Medido
contra la base de dev real (23 filas en `sitio`, TODAS `origen='config'` —
no existe ninguna fila `dinamico`/`historico` en esa base para ejercer el
riesgo hacia adelante que sigue sin medir): **0 filas**. Los cuatro tokens
(`compragamer`, `fullh4rd`, `maximus`, `entreno`) son iguales a su propio
`sitio_key` exactamente; las variantes con dominio
(`compragamer.com`, `fullh4rd.com.ar`, `maximus.com.ar`, `entreno.com.ar`)
eran, y siguen siendo, inalcanzables — `sitioKey()` saca los puntos, así que
sólo podrían matchear un sitio literalmente llamado así, y ninguno existe.
`V20` no manda ningún `UPDATE` de rubro: uno vacío se vería igual a uno que sí
hizo algo, y esa distinción **sí** importa para el próximo que lea el diff.
`RubroResolverEqualityParityTest` (classpath, sin DB) prueba mecánicamente
que la igualdad nueva concuerda con el substring viejo sobre 23 sitios × 81
categorías × 5 rubros previos — 9.315 triples — con el substring viejo
conservado ÚNICAMENTE en el archivo de test, nunca en `main` (`CODE-6`).

**Medido, no estimado (`CODE-3`).** Mismo harness (jshell, JIT calentado con
20 pasadas antes de medir, 500 pasadas × 9.315 combinaciones = 4.657.500
llamadas) antes/después del cambio: el substring viejo (`stream().anyMatch` +
`replaceAll` por elemento del set, por llamada) da **~1.288 ns/llamada**; el
lookup de igualdad nuevo (un `HashMap.get`) da **~139 ns/llamada** — ~9,3x
más rápido. Esperable y no el objetivo del cambio (el objetivo es cerrar el
riesgo de substring, E3), pero se reporta el número real en vez de asumirlo.

**`marcaPremium` también migra de lectura.** `NormalizerService` leía
`SiteClassification.SITIOS_PREMIUM.contains(sitioKey)` directamente; ahora lee
`SiteRegistry.esPremium(sitioKey)` — mismo dato (`harvey` → `true`), un solo
dueño. `productos.marca_premium` en sí **no se toca** en esta migración — eso
es `V22`, condicionado a la medición de `EXPLAIN` de esa fase.

**El write path que DD4 dejaba pendiente queda resuelto en este slice.**
`SitiosRepository.guardarSitio` ahora hace upsert en `sitio` ADEMÁS de
`sitios_dinamicos` — con la `plataforma` recibida validada contra el mismo
dominio cerrado del `CHECK` (si no matchea, cae a `'tiendanube'`, igual que
`V18`'s propio `INSERT ... SELECT` desde `sitios_dinamicos`) — y
`eliminarSitio` marca `sitio.origen='historico'` en vez de borrar la fila
(un sitio retirado sigue siendo un nombre históricamente válido, el mismo
criterio que le dio origen a la columna `origen`). Ambos métodos terminan con
`SiteRegistry.reload()`, así que un alta o baja desde el dashboard es visible
sin reiniciar el proceso.

> El bloque de abajo lo ejecuta `V20RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V20
ALTER TABLE sitios_dinamicos ADD COLUMN plataforma TEXT;
UPDATE sitios_dinamicos d SET plataforma = s.plataforma
FROM sitio s WHERE s.nombre = d.nombre;
UPDATE sitios_dinamicos SET plataforma = 'tiendanube' WHERE plataforma IS NULL;
ALTER TABLE sitios_dinamicos ALTER COLUMN plataforma SET NOT NULL;
-- <<< rollback:V20
```

Lossless para toda fila `dinamico` que siga en `sitio` (la inmensa mayoría):
su `plataforma` se reconstruye exactamente desde la copia que `sitio` ya
tiene. El único caso no perfectamente reversible es una fila `sitios_dinamicos`
cuyo `sitio` correspondiente ya no exista (no debería pasar — `guardarSitio`
escribe las dos en la misma llamada — pero si pasara, el `UPDATE` de default
la deja en `'tiendanube'`, la misma abstención que un nombre nunca visto
siempre obtuvo).

#### `marca` pasa a tabla de lookup con FK, clave natural (V21)

close-1nf-and-3nf-foundation, extensión 3FN (design E4) — el equivalente de
`V13`, pero para marca. `CREATE TABLE marca (nombre TEXT PRIMARY KEY)`,
sembrada con **58 filas** medidas parseando `BrandExtractor.MARCAS`
(`CODE-3` — el design doc había estimado 59 antes de contar; se corrige acá,
no se lo hace coincidir en silencio). Clave natural, no un `marca_id`: el
nombre ya es único, estable, y es lo que la API devuelve — un id sustituto
cuesta un JOIN por lectura y plomería de ids por toda la API a cambio de
nada. Tabla y no `CHECK`: con más de 50 valores es territorio de `V13`, no
de `V6`.

**El sentinel `""`: `NULL` en la DB, `""` en el borde Java — y por qué el
precedente de `V6` no aplica.** `V6` dejó pasar `genero=''` porque un
`CHECK` restringe un VALOR; una FK afirma una REFERENCIA, y no hay marca a
la que referenciar cuando `BrandExtractor` abstiene. Sembrar una fila
`('')` habría convertido el string vacío en una marca más — la faceta de
marca y `/api/marcas-browser` la habrían enumerado. Guardar `NULL` mantiene
la abstención significando exactamente lo mismo que en el resto del
esquema. El radio de impacto es casi nulo porque el código de lectura ya
era null-safe en esta columna: `ProductRowMapper.java:76`
(`marca != null ? marca : ""`), `CatalogQueryRepository.java:141`/`:201` —
ninguno necesitó cambio.

**Desvío del diseño original, descubierto a mitad de la aplicación, no
anticipado.** El diseño planeaba UN solo re-copy de `sp_upsert_run` en `V23`,
juntando las tres sustituciones de esta extensión (E4/E2/E7). Al aplicar
`V21` en TDD, la suite completa se rompió: `BrandExtractor` en Java YA emite
`marca:""` (nunca omite la clave) para un producto abstenido, así que
`COALESCE(r->>'marca', '')` —el `sp_upsert_run` heredado de `V17`— sigue
escribiendo `''`, y `''` no es `NULL`: viola `fk_productos_marca` en el
PRIMER upsert de cualquier producto sin marca reconocida. El razonamiento
original ("las cuatro migraciones aplican juntas en un solo boot de Flyway,
antes de que el proceso pueda aceptar un scrape") es cierto para producción,
pero falso para la suite de tests: decenas de tests existentes hacen upsert
de fixtures con marca abstenida contra el esquema YA migrado a `V21`, en el
mismo commit — exactamente lo que `TEST-1` (suite verde en CADA commit)
exige cubrir. La solución: la sustitución `nullif(r->>'marca','')` se
adelanta a ESTE mismo archivo — un cuarto re-copy de `sp_upsert_run`
(`V17`→`V21`), no el tercero que el diseño había planeado consolidar en
`V23`. `V23` sigue existiendo, pero con sólo dos sustituciones (la baja de
`marca_premium` y el get-or-create de `sitio`), no tres.
`StoredProcedureDriftTest` gana el hop `V17`→`V21` con esta única
sustitución declarada.

**Segundo hallazgo del mismo tipo, misma sesión: `marca` tenía un
`DEFAULT ''` a nivel de columna** (`V1__baseline.sql:47`), invisible al
grep-verify que E4 hizo sobre los sitios de LECTURA. Cualquier `INSERT`
crudo que omite `marca` — y varios fixtures de test lo hacen, porque sólo
fijan las columnas que les importan — caía en `''` por default, no `NULL`,
violando la FK igual que el caso de `sp_upsert_run`. `ALTER TABLE productos
ALTER COLUMN marca DROP DEFAULT` cierra el mismo agujero desde el otro lado:
una columna omitida ahora se comporta exactamente como un `NULL` explícito,
que es la semántica de abstención que la FK ya asume. Medido, no asumido:
9 clases de test (`CatalogSqlEquivalenceTest`, `CheckDomainTest`,
`CategoriaLookupTableTest`, y 6 más bajo `ar.scraper.web`) fallaban con
`fk_productos_marca` antes de este fix — la re-ejecución completa de la
suite después de ambos cambios (el `nullif` de `sp_upsert_run` y el `DROP
DEFAULT`) es la prueba, no una inspección de código.

**Agregar una marca curada sin migración.** Igual que `sitio`, el seed
estático de `V21` sólo existe para que la FK pueda ser VALID al momento de
migrar. `MarcaSeeder` (`ApplicationRunner`, `@Order(HIGHEST_PRECEDENCE)`)
re-siembra `marca` desde `BrandExtractor.MARCAS` en cada boot con
`ON CONFLICT DO NOTHING` — agregar una marca es una línea en `MARCAS`, la
fila aparece en el próximo boot, ninguna migración nueva. `MarcaSeedSyncTest`
(classpath, sin DB) prueba una sola dirección: el seed de `V21` ⊆ `MARCAS`
— nunca la inversa, porque `V21` queda congelado el día que se aplica y
`MARCAS` puede crecer después sin que este test tenga que tocarse.

> El bloque de abajo lo ejecuta `V21RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V21
ALTER TABLE productos DROP CONSTRAINT fk_productos_marca;
ALTER TABLE productos ALTER COLUMN marca SET DEFAULT '';
DROP TABLE marca;
-- <<< rollback:V21
```

Lossless para el esquema (la FK y la tabla vuelven exactamente a como
estaban). NO intenta deshacer el `UPDATE marca = NULL WHERE marca = ''` —
no es reversible (no queda registro de qué fila era `''` contra cuál ya
era `NULL` antes) y tampoco hace falta: el borde de lectura ya trata ambos
casos de forma idéntica (`marca != null ? marca : ""`), así que revertir el
`DROP` no cambia ningún comportamiento observable.

---

### `V22` — `marca_premium` sale de `productos` (3FN)

`productos.marca_premium` dependía transitivamente de `sitio`, no de la
clave. A pesar del nombre nunca se derivó de la marca: `NormalizerService`
lo calculaba como `SITIOS_PREMIUM.contains(sitioKey)`, así que la
dependencia funcional real era `url → sitio → es_premium`. Eso es la
violación de 3FN de manual, y `sitio.es_premium` (`V18`) ya tiene el valor
autoritativo.

**Por qué se resuelve en Java y no con un JOIN.** El design planteó una
disyuntiva: leer el valor por `LEFT JOIN sitio`, o quedarse con la columna
denormalizada. Las dos se midieron contra el catálogo de dev (6540
productos, `cargarProductos()` como query de gate, 5 rondas intercaladas
para que el ruido de máquina pegue igual en los dos lados):

| Implementación | `cargarProductos()` | vs. baseline |
|---|---|---|
| `LEFT JOIN sitio` | 10,004 ms | **+28,03 %** |
| Resuelto en Java | 7,858 ms | **−3,76 %** |

El umbral de aborto pre-comprometido era 5 %, así que el JOIN quedaba
afuera — pero quedarse con la columna habría sido una denormalización
justificada por un número que sólo valía para **una** forma de leerla.
`marca_premium` no es filtro, ni orden, ni faceta: `CatalogQueryRepository`
no lo menciona y `CatalogoEndpoints` sólo lo emite en el JSON. El tercer
camino no cuesta nada — `SiteRegistry` ya tiene el mapa de sitios en
memoria (≤30 filas, cargado una vez) y `ProductRowMapper` resuelve premium
con un lookup de hash donde ya está armando la fila, **después** de tener
el `ResultSet` y por lo tanto fuera del plan de query.

**La re-copia de `sp_upsert_run` viaja en la MISMA migración.** La función
escribe `marca_premium`, así que dropear la columna la rompe. Postgres
**no** valida cuerpos plpgsql cuando se dropea una columna —son
late-bound— de modo que una migración que dropea sin re-copiar aplica
perfecto y el problema aparece recién en el primer upsert, donde
`ProductRepository` lo traga y devuelve `UpsertStats(0,0,0,0)`: sale como
`"0 nuevos"`, nunca como error. Un scrape entero escribiendo nada, en
silencio. El plan tenía esto como `V22` (drop) + `V23` (re-copia); juntarlas
elimina la ventana en la que una función viva referencia una columna
borrada, y baja la cuenta de re-copias de esta extensión de dos a una.

**Tres sitios cambian, y el tercero es la razón por la que
`StoredProcedureDriftTest` los declara uno por uno en vez de confiar en el
review:** `rg marca_premium` encuentra sólo **dos**. La expresión del
`INSERT VALUES` lee la clave JSON en camelCase, `(r->>'marcaPremium')`, así
que una limpieza guiada por grep saca la columna de la lista y del `SET`,
deja el valor, y produce un `INSERT` con 26 columnas y 27 valores — que,
otra vez, falla en silencio en runtime.

> El bloque de abajo lo ejecuta `V22RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V22
ALTER TABLE productos ADD COLUMN marca_premium BOOLEAN DEFAULT false;
-- <<< rollback:V22
```

Devuelve la columna con exactamente el tipo y el default que tenía tras
`V5`. **No** restaura el cuerpo de `sp_upsert_run`, igual que el rollback de
`V21` tampoco lo hace: la convención acá es revertir el *esquema*, no la
función. En la práctica no cambia nada observable, porque después de `V22`
ningún camino de lectura consulta esa columna — `marcaPremium` sale de
`SiteRegistry`, así que una columna revivida y nunca escrita queda en
`false` sin que nadie la mire.

Tampoco restaura `sp_upsert_run` a su forma de `V17` — mismo precedente que
`V17`'s propio bloque: una función no se puede recrear dos veces contra el
mismo esquema dentro de un round-trip de test. Fuera del bloque: restaurar
`COALESCE(r->>'marca', '')` requiere un `CREATE OR REPLACE FUNCTION` con el
cuerpo de `V17` verbatim, en su propia migración hacia adelante.

---

### `V25` — `producto_key`, un handle corto para direccionar un producto

**Decisión**: `productos` gana una columna `producto_key TEXT GENERATED ALWAYS
AS (substr(md5(url), 1, 16)) STORED`, con índice único.

**Qué problema resuelve, y cuál no.** La vista de historial se direccionaba con
la URL entera como query param — ilegible, hay que encodearla en cada borde, y
mete el dominio del sitio scrapeado adentro de nuestra propia ruta.

Esto **no** es una clave primaria nueva y **no** cambia la normalización.
`productos.url` sigue siendo la PK. `url → producto_key` es un atributo
no-clave dependiendo de la clave, que es exactamente lo que 3FN permite; no hay
dependencia transitiva. Es un alias de presentación con un índice atrás.

Vale aclararlo porque la intuición habitual es la contraria: que "traer por id"
está más normalizado. No lo está. Las formas normales hablan de dependencias
funcionales, no del tipo de dato de la clave, y `url` ya era clave candidata —
única, `NOT NULL`, con todo lo demás dependiendo de ella. Un `id BIGSERIAL` no
habría movido ni una forma normal; habría agregado una segunda clave candidata
y obligado a reescribir las 5 FKs, `sp_upsert_run` y el frontend entero.

**Por qué generada.** `GENERATED ALWAYS AS ... STORED` significa que no hay
camino de escritura que actualizarla ni forma de desincronizarla de `url` —
mismo argumento que `V23` ya hizo para `sitio_key`. `md5()` y `substr()` son
IMMUTABLE, que es lo que una columna generada exige; `sha256()` habría
necesitado castear a `bytea`, y ese cast no lo es.

No es un uso criptográfico: es un identificador opaco, y se le pide ser
determinístico y estar bien distribuido, nada más.

**Por qué 16 caracteres y por qué UNIQUE.** 16 hex = 64 bits. Con n productos,
P(existe alguna colisión) ≈ n²/2^65: con 100.000 da ~2,7e-10, y el catálogo
real ronda los 10.000. El `UNIQUE` no baja esa probabilidad — elige **dónde**
falla si alguna vez ocurre. Con él, una colisión rompe fuerte y temprano, al
aplicar la migración sobre los datos existentes. Sin él, dos productos
compartirían handle y la vista mostraría el producto equivocado en silencio.
Entre un fallo ruidoso improbable y un dato incorrecto callado, el ruidoso.

**La misma expresión corre en Java** (`ar.scraper.catalog.ProductKey.of`,
movida de `web/` en F3b — el header de `V25` sigue nombrando el paquete viejo
porque una migración aplicada es byte-frozen), porque
el frontend necesita el handle sin ir a la base. Que no puedan divergir lo
prueba `ProductKeyParityTest` contra un Postgres real, sobre un corpus de URLs
con no-ASCII, espacios, `%` ya encodeados, comillas y emoji — mismo criterio
que `PrecioParser` / `sp_parse_precio_ar`.

```sql
-- >>> rollback:V25
DROP INDEX IF EXISTS idx_productos_producto_key;
ALTER TABLE productos DROP COLUMN IF EXISTS producto_key;
-- <<< rollback:V25
```

El rollback es total: la columna es derivada, así que soltarla no pierde ningún
dato que `url` no tenga ya.

---

### `V26` — cuentas, roles, tokens y el dueño de los datos personales

**Decisión**: cinco tablas de identidad (`usuario`, `rol`, `usuario_rol`,
`refresh_token`, `password_reset_token`) y una columna `usuario_id` **nullable**
en las cuatro tablas de datos personales (`favoritos`, `saved_outfits`,
`outfit_feedback_item`, `categoria_dismiss`).

**Esta migración no cierra ninguna puerta.** Al terminar la fase 1 no existe
ningún `SecurityFilterChain` y todos los endpoints siguen tan abiertos como
hoy. Sin estas tablas no hay a quién autenticar, pero tenerlas no protege nada
por sí solo.

**Por qué el dueño es nullable.** Hay un orden que no se puede invertir: Flyway
corre `V26` durante el arranque y la cuenta admin se siembra después, en un
`ApplicationRunner` — la única etapa garantizada tras el refresh completo del
contexto. En el momento en que la columna se crea todavía no existe ninguna
fila de usuario a la que las favoritos existentes puedan pertenecer. De ahí
salen las dos consecuencias que más chocan al leer el esquema:

1. `usuario_id` es nullable porque no hay id que poner.
2. La clave compuesta de `favoritos` viaja como `UNIQUE (usuario_id, url)`,
   **no como PRIMARY KEY**: una PK prohíbe NULLs. Promoverla a PK compuesta
   real, cuando toda fila ya tenga dueño, es una migración posterior.

La adopción de las filas huérfanas la hace el seeder en código, en la misma
transacción en que confirma la cuenta admin. Por eso el archivo no contiene ni
una credencial ni un id literal — y hay un test que lo verifica sobre el texto
del `.sql`, no sobre la base: una migración aplicada queda congelada byte a
byte, así que un secreto escrito ahí no se puede sacar nunca más, y este
repositorio es público.

**El índice parcial no es decoración.** `favoritos.url` era PRIMARY KEY, así que
la misma url no se podía guardar dos veces. Al soltar esa PK,
`UNIQUE (usuario_id, url)` **no** alcanza para conservar la garantía: en SQL dos
NULL son distintos entre sí, y mientras la aplicación siga escribiendo
`usuario_id = NULL` los dos inserts de la misma url pasarían. Sería una
regresión silenciosa introducida por la migración que se suponía aditiva.
`uq_fav_unowned_url` conserva la garantía exactamente durante la ventana en que
se puede violar. `NULLS NOT DISTINCT` de Postgres 15 lo diría en una cláusula,
pero la versión del Postgres portable de `_tools/pgsql` no está fijada.

**Consecuencia para todo upsert contra `favoritos`**: `ON CONFLICT (url)` no
infiere un índice parcial solo. La cláusula tiene que repetir el
`WHERE usuario_id IS NULL` del índice, o Postgres rechaza la sentencia entera —
el primer insert incluido, no sólo el que conflictúa. `FavoritosRepository`
loguea y se traga la excepción, así que ese error se ve como "no hay favoritos",
no como un error.

**Requisito de versión**: `gen_random_uuid()` es núcleo desde Postgres 13. No se
usa `pgcrypto` para no depender de una extensión que puede pedir superusuario.

```sql
-- >>> rollback:V26
-- 1. `favoritos` vuelve a su clave natural. La de-duplicación va PRIMERO y no
--    es opcional: con dos dueños sobre la misma url, restaurar
--    PRIMARY KEY (url) es imposible sin elegir qué fila sobrevive. Se conserva
--    la más vieja.
DELETE FROM favoritos f
      USING favoritos otra
      WHERE f.url = otra.url AND f.id > otra.id;

DROP INDEX IF EXISTS uq_fav_unowned_url;
ALTER TABLE favoritos DROP CONSTRAINT IF EXISTS uq_fav_owner_url;
ALTER TABLE favoritos DROP COLUMN IF EXISTS id;
ALTER TABLE favoritos ADD PRIMARY KEY (url);

-- 2. Las columnas de dueño y sus índices.
DROP INDEX IF EXISTS idx_fav_usuario;
DROP INDEX IF EXISTS idx_saved_outfits_usuario;
DROP INDEX IF EXISTS idx_ofi_usuario;
DROP INDEX IF EXISTS idx_catdismiss_usuario;
ALTER TABLE favoritos            DROP COLUMN IF EXISTS usuario_id;
ALTER TABLE saved_outfits        DROP COLUMN IF EXISTS usuario_id;
ALTER TABLE outfit_feedback_item DROP COLUMN IF EXISTS usuario_id;
ALTER TABLE categoria_dismiss    DROP COLUMN IF EXISTS usuario_id;

-- 3. Identidad.
DROP TABLE IF EXISTS password_reset_token;
DROP TABLE IF EXISTS refresh_token;
-- `V29` le agregó a `usuario` una FK entrante desde `scrape_run`, `V34` otra
-- desde `saved_pcs`, y `V35` una tercera desde `preferencia_armador`. Las tres
-- se sueltan por nombre, no con CASCADE: un CASCADE acá arrastraría en
-- silencio lo que llegue a depender de la tabla más adelante.
ALTER TABLE scrape_run DROP CONSTRAINT IF EXISTS fk_scrape_run_usuario;
ALTER TABLE saved_pcs  DROP CONSTRAINT IF EXISTS saved_pcs_usuario_id_fkey;
ALTER TABLE preferencia_armador DROP CONSTRAINT IF EXISTS fk_preferencia_armador_usuario;

DROP TABLE IF EXISTS usuario_rol;
DROP TABLE IF EXISTS usuario;
DROP TABLE IF EXISTS rol;
-- <<< rollback:V26
```

**El rollback no es total, y la parte que pierde datos es el primer bloque.**
Las cinco tablas de identidad se sueltan enteras; las columnas de dueño también.
Lo que no se puede deshacer es la de-duplicación: si dos personas llegaron a
marcar el mismo producto, volver a `PRIMARY KEY (url)` exige quedarse con una
sola fila. Por eso este es el primer rollback de este cambio que hay que
**ejecutar** antes de creerle — lo corre `V26RollbackRoundTripTest` contra un
Postgres real, sobre un dataset que incluye ese caso.
### `V27` — `oficina` entra al dominio de `rubro`, e `inpro` al de `plataforma`

`add-inpro-office-store`: INPRO (`inpro.ar`) vende sillas ergonómicas,
standing desks, brazos de monitor e iluminación de escritorio. Ninguna de esas
cosas es indumentaria, ni tecnología, ni suplemento, y forzarla a uno de los
tres sería precisamente lo que `V6` vino a impedir — un valor de dominio que
miente sobre el producto. Así que el dominio se abre a un cuarto rubro en vez
de reetiquetar el catálogo.

Tres `CHECK` se amplían acá, y siguen siendo `CHECK` y no tabla de lookup por
el criterio de `V6`/`V18`/`V24`: dominios chicos y cerrados (3, 2 y 11 valores
antes de esto). La inversión de `V13` —81 valores, pasa a tabla— sigue sin
aplicar.

| Constraint | Antes | Después |
|---|---|---|
| `chk_productos_rubro_domain` | 3 valores | `+ 'oficina'` |
| `sitio_rubro_forzado_check` | 2 valores | `+ 'oficina'` |
| `sitio_plataforma_check` | 11 valores | `+ 'inpro'` |

**Los tres nombres se confirmaron contra un Postgres real antes de escribir la
migración** (`pg_constraint`), no se asumieron — mismo criterio que `V24`.
`V6` nombra el suyo explícitamente; los dos de `V18` son `CHECK` inline y sin
nombre, y Postgres los auto-nombró `sitio_plataforma_check` y
`sitio_rubro_forzado_check`. Se mantienen esos nombres: renombrarlos haría que
el bloque de rollback de abajo dejara de ser literal.

**Por qué `inpro` es una plataforma propia y no `tiendanube`.** Los datos que
sirve INPRO *son* los objetos crudos de la API de Tiendanube —`variants[]`,
`compare_at_price`, `promotional_price`, `stock`, `sku`, imágenes en
`acdn-us.mitiendanube.com`— pero la vidriera no lo es: es un Next.js propio
hosteado en Vercel, y el storefront clásico no es alcanzable
(`inpro.mitiendanube.com` redirige a **otra** tienda, `inproindumentaria.com.ar`;
los slugs candidatos dan 410). Sembrarlo como `tiendanube` lo rutearía a
`TiendanubePage`, que iría a buscar un DOM que en `inpro.ar` no existe: 0
productos, en silencio. Es exactamente el bug que `V24` cerró para Rockethard y
Venex, y la razón por la que la plataforma es un dato del sitio y no una
heurística de URL.

**Por qué `V27` y no `V26`.** La rama `feature/user-accounts-and-roles`, abierta
en paralelo, ya tiene su propia `V26`. Este cambio sale de `master`, donde la
última migración es `V25`, así que `V26` queda **reservada** para esa rama.
El hueco es inocuo —Flyway aplica por orden de versión y tolera faltantes— pero
el orden de merge no lo es: si este cambio entra primero, la `V26` de la otra
rama queda *out-of-order* y `validateOnMigrate` la rechaza. **Mergear este
cambio después de `user-accounts-and-roles`, o renumerar.**

> El bloque de abajo lo ejecuta `V27RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte. El orden importa y
> el test lo prueba: primero la fila de seed, después los tres `CHECK` —
> revertir en el otro orden dejaría, por un instante, un `CHECK` más angosto
> que datos que todavía lo violan.

```sql
-- >>> rollback:V27
DELETE FROM sitio s WHERE s.plataforma = 'inpro'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
UPDATE productos SET rubro = NULL WHERE rubro = 'oficina';
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Silla','Escritorio','Soporte Monitor','Soporte Laptop',
     'Iluminación','Mat Escritorio','Organización');
DELETE FROM categoria WHERE nombre IN
    ('Silla','Escritorio','Soporte Monitor','Soporte Laptop',
     'Iluminación','Mat Escritorio','Organización');
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce'));
ALTER TABLE sitio DROP CONSTRAINT sitio_rubro_forzado_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_rubro_forzado_check
    CHECK (rubro_forzado IN ('tecnologia','suplementos'));
ALTER TABLE productos DROP CONSTRAINT chk_productos_rubro_domain;
ALTER TABLE productos
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos'));
-- <<< rollback:V27
```

**El rollback sólo aplica antes del primer scrape, y eso está probado, no
prometido.** El `NOT EXISTS` del `DELETE` existe por la FK que `V23` le puso a
`productos.sitio_key`: con productos de INPRO vivos protege la fila de `sitio`
— y entonces angostar `sitio_plataforma_check` choca contra esa misma fila y el
bloque **falla entero**. `V27RollbackRoundTripTest` tiene un test por cada uno
de los dos estados: round-trip limpio sin productos, y fallo ruidoso con
productos. Pasado el primer scrape, retirar el sitio es `origen='historico'`
(soft), no angostar el dominio — igual que en `V24`.

El `UPDATE ... SET rubro = NULL` cubre el otro caso, el que sí sobrevive al
`DELETE`: un producto de **otro** sitio que quedó en `rubro='oficina'` por una
reclasificación manual del agente LLM. Degradarlo a `NULL` —la abstención que
el propio dominio ya admite— lo deja pasar el `CHECK` angostado sin borrar la
fila, a costa de la clasificación.

---

### `V28` — el dominio de `plataforma` suma `morashop`

Morashop es un Tiendanube genuino: el extractor compartido lee sus cards sin un
solo cambio. El valor propio de plataforma no está por la extracción sino por el
**ruteo**. Desde `V20` `ScraperFactory` elige la clase leyendo
`sitio.plataforma` vía `SiteRegistry`, y los name-sets en código se borraron
(`CODE-6`). Morashop necesita page propia —descubre las categorías hoja en
runtime, porque la tienda no tiene URL de catálogo: su `/productos/` es una
landing del tema con cero productos— y rutear eso por clave de sitio
reintroduciría exactamente lo que `V20` sacó. Mismo criterio que `monkyforce` y
que `inpro` en `V27`.

`rubro_forzado='suplementos'` como Entreno, el único otro sitio del rubro. No se
toca `chk_productos_rubro_domain` ni `sitio_rubro_forzado_check`: `suplementos`
ya es válido en los dos, y re-listarlos les borraría el `oficina` que agregó
`V27`.

**El dominio pasa de 12 a 13**, no de 11 a 12: esta migración se escribió contra
un baseline sin `V27` y se rebaseó sobre el dominio ya mergeado al aterrizar.
Es lo que su header pedía — rebasear la lista, nunca renumerar, porque todas
estas migraciones hacen `DROP` + `ADD` del dominio completo y la colisión es de
contenido.

> El bloque de abajo lo ejecuta `V28RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte. El orden importa —
> primero la fila de seed, después el `CHECK`— por lo mismo que en `V24` y
> `V27`: al revés dejaría, por un instante, un `CHECK` más angosto que datos
> que todavía lo violan. Y **restaura los doce de `V27`, no los once viejos**:
> un rollback que devolviera el dominio de antes de `V27` borraría `inpro` de
> abajo de una fila viva.

```sql
-- >>> rollback:V28
DELETE FROM sitio s WHERE s.plataforma = 'morashop'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro'));
-- <<< rollback:V28
```

El `NOT EXISTS` es el mismo de `V24` y `V27`, por la FK que `V23` le puso a
`productos.sitio_key -> sitio(sitio_key)`.

**Los rollbacks componen al revés, y ya van dos veces que eso obliga a tocar un
test ajeno.** `V27` tuvo que editar el de `V24`; `V28` tuvo que editar los dos.
Hoy `V24RollbackRoundTripTest` ejecuta `V28` → `V27` → `V24`, de más nuevo a más
viejo, porque cada bloque encuentra vivas las filas que sembraron los de arriba.
Editar un test ajeno es legítimo bajo una regla precisa, y conviene tenerla
escrita para que no se degrade en "editá lo que esté rojo": **una aserción de
dominio cerrado puede ir de `n` a `n+1` si toda aserción de comportamiento
alrededor queda idéntica.** El olor inverso —ablandar un
`containsExactlyInAnyOrder` a un `contains`— es justo lo que la regla atrapa.

---

## `V29` — `scrape_run` + `scrape_run_site`

Una corrida deja de ser un estado en memoria y pasa a ser una entidad
persistida y direccionable. De ese único hecho cuelga todo lo demás del cambio:
`started_at` es la cota de aislamiento de lectura, las filas de
`scrape_run_site` son el conjunto autoritativo de sitios para un resume, y una
fila que quedó `RUNNING` con `finished_at IS NULL` es la señal de que el
proceso anterior se murió a mitad.

| Columna | Por qué |
|---|---|
| `scrape_uuid UUID UNIQUE` | Cómo se direcciona una corrida entre procesos |
| `started_at TIMESTAMPTZ NOT NULL` | La cota. **Truncada al segundo**, ver abajo |
| `finished_at TIMESTAMPTZ NULL` | `NULL` es "sigue viva", y el CHECK lo hace vinculante |
| `triggered_by → usuario(id)` | Nullable: una corrida de cron no tiene humano |
| `cron_job_id → cron_jobs(id)` | Nullable: una corrida manual no tiene job |
| `status` | Dominio cerrado por CHECK |

**`elapsed_time` no existe**, y no es un olvido: se deriva de
`finished_at - started_at`. Guardarla sería una dependencia funcional sobre
no-clave —3FN— y, peor que la teoría, una segunda cosa que mantener
sincronizada: cualquier corrección de `finished_at` dejaría la duración
mintiendo sin que nada lo señale.

**`scrape_run_site.started_at` es el arranque real del sitio, no su encolado.**
Hasta 2026-10-07 se marcaba al hacer submit al pool: las 29 filas de una corrida
compartían `started_at` y la duración derivada incluía la espera en cola (Venex:
1322 s en la base, 813 s scrapeando). Hoy lo marca el worker al arrancar, y un
sitio en cola sigue `PENDING` — el resume ya trata `PENDING` y `RUNNING` igual.
Importa porque `ScrapeRunPort.duracionesHistoricasMs()` (mediana de las últimas 3
filas `DONE`) decide el orden de submit, más largos primero. Las filas anteriores
a ese cambio inflan a los sitios que esperaban en cola; se lavan en ≤ 3 corridas.

### El CHECK apareado es toda la detección de interrupciones

```sql
CHECK ((status = 'RUNNING') = (finished_at IS NULL))
```

En las **dos** direcciones, a propósito. La detección al arranque es "buscá una
corrida `RUNNING` sin `finished_at`", y esa pregunta deja de significar algo en
cuanto una sola escritura desalinea las columnas: un `COMPLETED` sin
`finished_at` se lee como interrumpido en **cada** reinicio, para siempre, y un
`RUNNING` con `finished_at` se esconde de la detección justo cuando hay que
encontrarlo. Una sola dirección deja pasar el segundo caso, que es exactamente
lo que produce un proceso muerto a mitad.

### `started_at` está truncado al segundo, y eso no es cosmética

`productos.touched_at` es `timestamptz` —microsegundos— pero **todo** valor que
entra viene de `LocalDateTime.now().format("yyyy-MM-dd HH:mm:ss")`
(`ProductRepository:44`, usado en `:71` y `:213`), así que en la práctica la
columna sólo contiene `.000000`. Medido: 19 769 filas en la base real, cero con
parte fraccionaria.

Si `started_at` conservara precisión sub-segundo, `touched_at >= started_at`
**dejaría afuera toda fila tocada durante el primer segundo de la propia
corrida** — y la unión del soft-delete construida sobre ese predicado las leería
como ausentes y las desactivaría. Por eso `ScrapeRunRepository.crear` trunca
siempre, adentro, y **el llamador no tiene por dónde saltearlo**: la regla
original ("el mismo reloj Java, nunca `DEFAULT now()`") se puede obedecer al pie
de la letra con `Timestamp.from(Instant.now())` y llevarse el bug igual. Una
regla que se puede cumplir y fallar no es una regla.

Dos consecuencias, las dos aceptadas explícitamente:

- **Ensancha la unión, no la angosta.** Con los dos lados en `:00.000000`, el
  `>=` también captura filas tocadas por lo que haya corrido antes en ese mismo
  segundo. Para el soft-delete esa es la dirección segura: protege de más, nunca
  barre de más.
- **El lector las OCULTA, y está bien.** La cota de lectura es
  `touched_at < started_at`, y una fila del primer segundo tiene
  `touched_at == started_at`, así que no se sirve. Los dos predicados coinciden:
  esa fila es de la corrida en vuelo, que es justo lo que la unión tiene que
  barrer y lo que el lector tiene que esconder. **Ocultarla es el aislamiento
  funcionando, no un agujero** — no lo "arregles".
- **La asimetría real** es que ensanchar alcanza también a lo escrito en ese
  mismo segundo *antes* de que la corrida abriera: para la unión eso protege de
  más, y para el lector significa que una escritura de menos de un segundo de
  antigüedad queda invisible hasta que la corrida termina. Nadie pierde datos.
  La alternativa era una columna `scrape_run_id` en `productos`, descartada por
  tocar la tabla más caliente del esquema.

### La FK de sitio va sobre la clave, no sobre el nombre

`scrape_run_site.sitio_key → sitio(sitio_key)`, igual que `V23`, y por el mismo
motivo: `sitio.nombre` es display (`'Vcp'`, `'Freres'`) y `sitio_key` es
identidad (`'vcp'`, `'freres'`). Acá pesa todavía más, porque el valor sale de
`buildSiteList` → `SiteConfig.nombre()`, que es la clave de config en minúscula
(`ScraperConfig:66`): contra `sitio(nombre)` **cada insert violaría la FK en el
arranque de la corrida**, antes de scrapear un solo producto.

⚠️ **Esto NO es lo mismo que la unión del soft-delete**, que saca sus sitios de
`productos.sitio` —la forma de display— porque `sp_soft_delete_ausentes` compara
contra esa columna. Dos tablas, dos formas, las dos correctas donde están.
Unificarlas por consistencia rompe una de las dos.

Y hay una diferencia con `V23` que muerde: `productos.sitio_key` es
`GENERATED ALWAYS AS ... STORED`, pero **`sitio.sitio_key` (`V18:29`) es una
columna común**. Nadie la calcula sola. `ScrapeRunRepository` suministra el
valor normalizándolo **en SQL**, con la misma expresión de
`R__sp_upsert_run.sql:97`, y no con `SiteClassification.sitioKey()`: las dos
copias **no** son equivalentes —Java baja a minúscula y después filtra contra
`[a-z0-9]`, el SQL filtra contra `[a-zA-Z0-9]` y después baja— así que bajo
locale turco `"INPRO"` da `npro` en Java e `inpro` en SQL. Usar la expresión SQL
no evita "una tercera copia": hace **estructuralmente imposible** que
`scrape_run_site.sitio_key` discrepe de `productos.sitio_key`.

Además, esas filas se insertan **antes** de que corra ningún scrape, así que el
get-or-create de `sitio` que hace `sp_upsert_run` todavía no pasó: el
repositorio hace el suyo, o un sitio nuevo de `/api/sitios` impide arrancar la
corrida.

### `SET NULL` y no `CASCADE`, contra lo que hace todo `V26`

Todas las FK a `usuario` de `V26` son `ON DELETE CASCADE`, y está bien: son los
datos **personales** del usuario —favoritos, outfits, tokens— y dar de baja la
cuenta tiene que borrarlos. Un `scrape_run` no es dato personal: es el registro
**operativo** de lo que hizo el sistema. Cascadearlo borraría el historial de
corridas porque se dio de baja a un admin. Se pierde la procedencia, se conserva
el hecho, que es lo que se le pide a una bitácora. Igual con `cron_job_id`:
borrar un job no puede borrar las corridas que produjo.

La regla sigue la semántica de propiedad del dato, no un estilo de la casa.

### El índice sobre `touched_at`: medido y NO agregado

El diseño (D1) argumentó contra indexar `touched_at`, pero un argumento no es un
número, así que `V29` ships con la **medición** en vez del índice.
`ScrapeRunIndexBenchmarkTest` la corre: 20 000 filas, 60% tocadas después de la
cota, 50 warmup + 200 medidas, y el datasource **envuelto en `HikariDataSource`**
—no negociable: sin pool los tiempos de base salen inflados 31x en este repo, y
un número así no es lento, es ficticio—.

| Brazo | p50 | vs. sin cota |
|---|---|---|
| Sin cota | 5,911 ms | — |
| Con cota, **sin** índice | 5,550 ms | **−6,1%** |
| Con cota, **con** índice | 3,403 ms | −42% |

`EXPLAIN (ANALYZE, BUFFERS)` con el índice presente: `Bitmap Index Scan on
idx_prod_touched_at (rows=8000)`.

**Decisión: sin índice.** La regla se fijó ANTES de medir y es conjuntiva —se
agrega sólo si la cota es >10% más lenta **Y** el índice lo recupera **Y** el
planner efectivamente lo elige—. Falla la primera condición, y por eso el índice
no entra.

⚠️ **Pero las dos premisas de D1 resultaron falsas, y eso importa más que la
conclusión.** D1 decía que la cota sería de baja selectividad y que *"un btree
que el planner no va a elegir es puro impuesto sobre el write-path"*. Medido:

- **El planner SÍ lo elige** (`Bitmap Index Scan`, arriba).
- **El índice SÍ ayuda**: 5,550 → 3,403 ms, 39% más rápido.
- **Y la cota no cuesta nada**: es 6% más *rápida* que no tenerla, porque
  descarta el 60% de las filas antes del `ORDER BY`/`LIMIT` — hay menos que
  ordenar.

O sea que el índice se rechaza **no porque no funcione, sino porque el problema
que resolvería no existe**. Quien lea la justificación de D1 y quiera
verificarla se va a encontrar con lo contrario, y quien agregue el índice
"porque el planner lo usa" va a pagar ~20 000 actualizaciones de índice × 26
sitios en cada corrida —`sp_upsert_run` toca `touched_at` en toda fila aunque el
precio no haya cambiado (`V1:212`)— para acelerar una consulta que no está
lenta.

Si alguna vez la cota **sí** empieza a costar, los tres números están acá y la
regla sigue siendo la misma. Re-medir, no deducir.

> El bloque de abajo lo ejecuta `V29RollbackRoundTripTest` contra el esquema
> real, dentro de una transacción que siempre se revierte.

```sql
-- >>> rollback:V29
DROP TABLE scrape_run_site;
DROP TABLE scrape_run;
-- <<< rollback:V29
```

La hija primero: `ON DELETE CASCADE` gobierna filas, no `DROP TABLE`, así que
soltar `scrape_run` con `scrape_run_site` viva falla. Y `V29` **obligó a editar
el rollback de `V18`**, que hace `DROP TABLE sitio` y ahora se topa con una
segunda FK entrante — la tercera vez en este esquema que una migración nueva
rompe el rollback de una vieja. El rojo aparece en el test de la vieja, no en el
de la nueva.

---

## Non-goals de `close-1nf-and-3nf-foundation` (explícitos, con motivo)

Los tres primeros items de esta lista **dejaron de ser non-goals**: el usuario
decidió plegar el trabajo de 3FN dentro del mismo PR, así que `V20` hizo el
swap de `RubroResolver` a igualdad, `V21` le dio a `marca` su tabla de lookup y
`V22` sacó `marca_premium` de `productos`. Quedan dos, y los dos son "se queda
así, y acá está el motivo", no "no llegamos".

| Item | Se queda como está porque |
|---|---|
| `ml_output.payload` | Set de claves dinámico por corrida (scores, clusters de tendencia) — no tiene una forma fija que tipar; los badges ya se normalizaron a `producto_badge` desde `V7`; se poda a 10 filas, nunca se consulta adentro y siempre se lee entero. Es un log de corrida, no dato de dominio: falla el test de `V14` en vez de pasarlo. Desde `run-health-identity-heap` el payload es el resumen: `scores` pasa a `{"total": N}` (ver el párrafo siguiente) |
| `precios_externos` | Sus columnas `sitio`/`titulo`/`precio`/`condicion` dependen de `externo_url`, no del `id` sustituto — es una dependencia transitiva real. Pero cada fila es una **captura fechada** de una publicación de MercadoLibre: el título y el precio de esa URL cambian, y la fila registra lo que ERA el día que se comparó. Normalizarla a una tabla de publicaciones destruiría exactamente el dato que se guarda. Mismo carve-out que `saved_outfit_item` (V14) y `agent_reclassify_audit` (V4): un registro histórico no se normaliza contra una entidad mutable |

**`ml_output.payload` guarda el resumen, no los scores por producto.** Antes cada fila
pesaba ~100–140 MB (≈150.000 entradas de `scores`, copiadas a la tabla en cada corrida y diez
veces por la poda), y lo único que se leía de ahí era `tendencias` más "`scores` es un objeto no
vacío" (`/api/tendencias`, que al arrancar lo carga con `cargarMlOutput`). Hoy
`MlOutputRepository.guardarMlOutput` valida el output completo y guarda `MlOutputLiviano.aligerar`
de él: todos los campos, y `scores` como `{"total": N}`. `cargarMlOutput` lee las dos formas y
devuelve la liviana, así que las filas viejas siguen cargando sin migración (y sin armar el árbol
de scores); se van solas con la poda a 10 filas. El badge, el score y la categoría de cada producto
nunca salieron de esta tabla: están en `productos` y `producto_badge`. No hay migración ni
rollback: el esquema no cambia.

**El único blob que sobrevive en el esquema es `ml_output.payload`.** Los
`jsonb` de `saved_outfits` no cuentan: `V14` los borró (`slots_json` y
`suplementos_json`, ambos `DROP COLUMN`).

`close-1nf-and-3nf-foundation` empezó siendo una base y terminó cerrando
también la extracción — pero 3FN sigue sin estar "completa" en el sentido
formal, y `precios_externos` es la razón, documentada arriba a propósito para
que la próxima sesión no la trate como un olvido.

---

### ¿Por qué `/api/data` filtra en SQL y el resto del catálogo no?

**Decisión** (`sql-catalog-filtering`): `/api/data` y `/api/facets` consultan la
base; `/api/grupos`, `/api/mejores`, los armadores de outfits, el feed y el
agente siguen leyendo el snapshot en memoria.

El corte no es arbitrario. `/api/data` **filtra y pagina**: es exactamente lo
que un motor relacional hace mejor que un `stream()`, y sus dos filtros más
caros —`talle` y `badge`— eran justamente los que no se podían expresar en SQL
hasta que V7 sacó esas listas a tablas hijas. Los otros consumidores hacen otra
cosa: `/api/grupos` agrupa por similitud Jaccard sobre nombres normalizados
(no es un `GROUP BY`), y los armadores corren MCKP con branch-and-bound sobre el
catálogo entero. Esos algoritmos quieren el set completo en memoria por diseño;
pasarlos por SQL no compra nada y arriesga bastante.

**Lo que sí cambia de contrato**: el dashboard ya no devuelve 204 sobre 13543
productos sólo porque en esta sesión nadie scrapeó. `senal` y
`senalFinanciacion` no se persisten —se calculan— y pasaron de calcularse para
todo el catálogo en la agregación a calcularse para los ~24 productos de la
página: menos trabajo, no más. Los errores por sitio siguen saliendo del
snapshot, porque describen la última corrida y no el catálogo.

**Cómo se hizo sin romper nada**: cada filtro corre dos veces sobre el mismo
dataset —una por los predicados en memoria originales, copiados al test como
oráculo, y otra por SQL— y se exige el mismo set de URLs. El oráculo cubre los
FILTROS, no el orden, que es lo que permitió arreglar de paso dos bugs viejos
sin que el propio oráculo los defendiera: `orden=ml_score` mostraba los peores
scores primero, y `orden=desc_pct` filtraba adentro del comparador, así que
cambiar el orden cambiaba el total y la cantidad de páginas.

---

## `V30` — seed de Zentra y MMartinez

Dos sitios Tiendanube genuinos. **No hay plataforma nueva ni CHECK tocado**:
`'tiendanube'` es válido desde `V6` y `'oficina'` desde `V27`, así que la
migración es un solo `INSERT`. Re-listar cualquiera de esos dominios acá
borraría lo que agregaron `V27` y `V28`, porque cada una hace `DROP` + `ADD`
del dominio **completo**.

| Sitio | `plataforma` | `rubro_forzado` | Por qué |
|---|---|---|---|
| Zentra | `tiendanube` | `oficina` | Sillas ergonómicas y standing desks, el mismo catálogo que INPRO |
| Mmartinez | `tiendanube` | `NULL` | Calzado — cae en el default de indumentaria, como Harvey o Midway |

Medido contra los sitios en vivo antes de escribir la migración, que es
exactamente el paso que se salteó el bug que cerró `V24`: Zentra sirve 44
productos en una sola página y `?page=2` viene vacía (el corte por dos vacías
seguidas de `TiendanubePage` la ve y para); MMartinez sirve 37 de a 12 y
`?page=N` pagina de verdad, mientras `?mpage=N` devuelve la página 1 — marcador
client-side, igual que en `entreno`.

### Rollback

```sql
-- >>> rollback:V30
DELETE FROM sitio s WHERE s.sitio_key IN ('zentra','mmartinez')
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V30
```

El `NOT EXISTS` es el mismo de `V24`, `V27` y `V28`, por la FK que `V23` le puso
a `productos.sitio_key -> sitio(sitio_key)`. No hay bloque de CHECK que
restaurar porque esta migración no angostó ni ensanchó ninguno.

**Y van tres veces que los rollbacks al revés obligan a tocar un test ajeno.**
`V27` editó el de `V24`; `V28` editó los dos; `V30` vuelve a editar esos dos.
Hoy `V24RollbackRoundTripTest` ejecuta `V30` → `V28` → `V27` → `V24`. El motivo
es concreto y vale anotarlo porque no es el mismo que las veces anteriores: la
fila de Zentra lleva `rubro_forzado='oficina'`, así que el bloque de `V27` —que
angosta `sitio_rubro_forzado_check` sacando justo ese valor— es rechazado por
Postgres mientras esa fila siga viva. No es que el test se ponga rojo por
gusto: sin sacar la fila primero, el `ALTER` no puede aplicarse en ninguna base.
Sigue valiendo la misma regla acotada para editar el test de otro: **una
aserción de dominio cerrado puede ir de `n` a `n+1` si toda aserción de
comportamiento alrededor queda idéntica.**

---

## `V31` — quince categorías nuevas de tecnología y deporte

Un solo `INSERT` a la tabla lookup de `V13`. **No toca ningún CHECK ni ningún
dominio**, así que no hereda el problema de `V24`/`V27`/`V28`, donde re-listar
un dominio completo borra lo que agregó la migración anterior.

**Por qué hace falta la migración y no alcanza con el código:**
`productos.categoria` tiene FK a `categoria(nombre)` desde `V13`. Sin estas
filas, todo producto que el clasificador mande a una de ellas viola la FK en el
upsert — y como `ProductRepository` **se traga los errores SQL** y devuelve
`UpsertStats(0,0,0,0)`, el síntoma no sería un error sino `"0 nuevos"` en una
corrida que se ve perfectamente sana.
`CategoriaLookupTableTest.laTablaYElCanonDeJavaNoPuedenDiverger` exige que esta
tabla y `CategoryGroups.canonicalCategories()` sean el **mismo** conjunto,
exactamente para que esto no se pueda olvidar.

**De dónde salió la lista: de contar, no de imaginar.** Medido sobre las 16.830
filas activas, `Otros` tenía 2.974 productos —14% del catálogo— y adentro había
453 teclados, 302 mouses, 285 fuentes, 231 discos, 161 productos de red, 130
cables, 101 de impresión, 89 pelotas y 88 mousepads. No estaban mal
clasificados: **ningún keyword los nombraba**. `KW_TECLADO` no tenía la palabra
`teclado` pelada, sólo `"teclado gamer"`/`"teclado mecanico"`. El criterio de
alta fue ≥20 productos reales, sustantivo propio, y ninguna categoría existente
donde entren sin mentir.

| Categoría | Rubro | De dónde salió |
|---|---|---|
| `Cooler` | tecnología | **De adentro de `CPU`**, no de `Otros` — ver abajo |
| `Fuente` · `Motherboard` · `Red` · `Cable` · `Impresión` · `Mousepad` · `Joystick` · `Micrófono` · `UPS` · `Tablet` · `Cámara` · `Reloj` | tecnología | `Otros` |
| `Pelota` · `Paleta` | deporte | `Otros` |

El piso de 20 no es arbitrario y se eligió mirando el consumidor, no la
estética: `ml_pipeline.py` usa `MIN_GROUP = 10` para decidir si calcula stats
sobre la categoría o cae al padre, y `MIN_SAMPLE = 3` para z-score y cercos de
Tukey. Una categoría de 20 productos entra con margen sobre los dos; una de 5
habría entrado al vocabulario para producir estadística de ruido.

`Almacenamiento` **no está** en `V31`: entró al canon y a esta tabla en `V13`.
Lo que le faltaba era un keyword que la produjera, y eso es código, no esquema —
231 discos vivían en `Otros` mientras la categoría existía y estaba vacía.

### `Cooler` es la que más importaba, y no venía de `Otros`

De las 646 filas de `CPU`, **321 eran disipadores** — la mitad de la categoría.
`KW_CPU` declaraba `"cpu "` sin espacio adelante, así que `"Cooler CPU
ID-Cooling SE-214-XT"` matcheaba igual que `"Procesador Intel Core i5"`.

Media categoría a un orden de magnitud de precio de la otra media no le miente a
un filtro del dashboard: le miente a la **distribución** de la que vive el
pipeline ML. Mediana, IQR, percentiles y cercos de Tukey de `CPU` se calculaban
sobre dos poblaciones distintas mezcladas, y de ahí salen los badges.

### Las categorías nuevas no son de indumentaria, y eso es deliberado

`Pelota` y `Paleta` viven en su propio set (`CATEGORIAS_DEPORTE`), **fuera** de
`INDUMENTARIA_O_CALZADO_EXTRA`. Si entraran ahí, `GymratTagger` las taggearía y
los tres armadores de outfits considerarían una pelota una prenda vestible.

### Rollback

```sql
-- >>> rollback:V31
UPDATE productos SET categoria = 'Otros'
 WHERE categoria IN ('Cooler','Fuente','Motherboard','Red','Cable','Impresión',
                     'Mousepad','Joystick','Micrófono','UPS','Tablet','Cámara',
                     'Reloj','Pelota','Paleta');
DELETE FROM categoria_stats
 WHERE categoria IN ('Cooler','Fuente','Motherboard','Red','Cable','Impresión',
                     'Mousepad','Joystick','Micrófono','UPS','Tablet','Cámara',
                     'Reloj','Pelota','Paleta');
DELETE FROM categoria
 WHERE nombre IN ('Cooler','Fuente','Motherboard','Red','Cable','Impresión',
                  'Mousepad','Joystick','Micrófono','UPS','Tablet','Cámara',
                  'Reloj','Pelota','Paleta');
-- <<< rollback:V31
```

**El orden de las tres sentencias es obligatorio, no estético.** `productos.categoria`
(`V13`) y `categoria_stats.categoria` (`V16`) tienen FK a esta tabla: borrar la
fila de lookup con productos todavía apuntándole falla, y el `UPDATE` a `'Otros'`
es lo que los suelta primero. Es el mismo motivo por el que el `DELETE` de
sitios de `V24`/`V27`/`V28`/`V30` lleva su `NOT EXISTS`.

A diferencia de esos cuatro, **este rollback no obliga a tocar ningún test
ajeno**: `V31` no angosta ni ensancha un dominio cerrado, así que ninguna
migración anterior deja de aplicar mientras sus filas sigan vivas.


---

## `V32` — el split de `Proteína`: aislada y vegetal

Un solo `INSERT` a la tabla lookup de `V13`, misma forma que `V31`: **no toca
ningún CHECK ni ningún dominio cerrado**, así que no hereda el problema de
`V24`/`V27`/`V28` donde re-listar un dominio completo borra lo que agregó la
migración anterior.

| Categoría | Rubro | De dónde salió |
|---|---|---|
| `Proteína Isolada` | suplementos | **De adentro de `Proteína`** (30 filas) |
| `Proteína Vegetal` | suplementos | **De adentro de `Proteína`** (22 filas) |

**Por qué hace falta la migración y no alcanza con el código:** igual que en
`V31`, `productos.categoria` tiene FK a `categoria(nombre)` desde `V13`. Sin
estas filas, todo producto que el clasificador mande a una de ellas viola la FK
en el upsert — y como `ProductRepository` **se traga los errores SQL**, el
síntoma sería `"0 nuevos"` en una corrida sana, no un error.

### De dónde salió: de contar, no de imaginar

Medido sobre el catálogo vivo el **2026-09-02**, `Proteína` tenía **201 filas
activas** en rubro `suplementos` — la categoría más grande del rubro, y la
primera que muestra `/api/mejores`. Adentro había 30 aislados/hidrolizados y 22
proteínas vegetales, las dos por encima del piso de ≥20 que ya usó `V31`.

**La caseína quedó afuera a propósito: una sola fila.** El piso no es estético —
`ml_pipeline.py` usa `MIN_GROUP = 10` para decidir si calcula stats sobre la
categoría o cae al padre, y `MIN_SAMPLE = 3` para z-score y cercos de Tukey. Una
categoría de 1 producto entra al vocabulario a producir estadística de ruido.

### Lo que esta migración NO hace: renombrar `Proteína`

Renombrarla a `"Proteína en Polvo"` movería 201 filas, la fila semilla de `V13`
y el mapeo de `SupplementCombo.SUBTIPO_POR_CATEGORIA`, a cambio de nada que el
usuario no lea igual: **con el aislado y el vegetal afuera, `Proteína` ya
significa whey/concentrado en polvo.** El subtipo del combo sigue llamándose
`"Proteína en Polvo"` y las tres categorías mapean a él — el combo ofrece
formato, no origen.

### El orden del clasificador es dato, no prolijidad

`KW_PROTEINA_VEGETAL` corre **antes** que `KW_PROTEINA_ISOLADA`. Un aislado de
arveja es las dos cosas a la vez —`"GOLD NUTRITION Vegetal Protein Isolate"`— y
para quien compra manda el origen: la restricción alimentaria decide la compra,
el grado de filtrado sólo la matiza.

### El split no era el problema principal — la contaminación sí

**61 de esas 201 filas (30%) no eran proteína**, y splitear sin limpiar habría
dado sub-baldes sucios. Tres familias de token, y dos son **marcas** que llevan
una palabra de proteína en el nombre:

| Causa | Qué archivaba como proteína | Filas |
|---|---|---|
| `"protein "` sin espacio adelante | `MYPROTEIN`, `The Protein Lab` → un shaker de 600 ml, omega 3, zinc, vitamina D3 | 17 |
| `"whey"` | la marca `Natural Whey`, que en este catálogo vende **cero** whey: magnesio, taurina, vitamina C, colágeno, potasio, ashwagandha | 13 |
| `"concentrate"` | `"Lipo6 Black Ultra Concentrate"`, `"HMB Ultra Concentrated"` | 4 |
| `KW_PROTEINA_BARRA` sin la forma `"barrita"` | las 13 barritas de MRS TASTE, más barras y un alfajor | 25 |
| `KW_GAINERS` sólo con `"mass gainer"` | `"DULKRE GAINER WHEY PROTEIN"`, `"True-mass 1200"` | 3 |

### Los dos Tier B: un reclamo dietario tampoco es un sustantivo

Las dos ramas del split se atraparon robando filas **durante el mismo cambio que
las creó**, y por el mismo motivo que existe el ticket entero: un adjetivo del
envase decidiendo la categoría.

| Rama | Token | Qué se llevaba |
|---|---|---|
| `Proteína Isolada` | `"hidroliz"` | los **11 colágenos hidrolizados** del catálogo. `Colágeno` corre debajo de `KW_PROTEINA` **a propósito** —hay whey fortificada con colágeno— y esta rama nueva se metió por encima |
| `Proteína Vegetal` | `" vegano "`, `"de soja"` | citrato de magnesio "60 Cápsulas Vegano", galletas "Plant Based", barritas "Sin Tacc Vegan" y la **salsa de soja** de MRS TASTE |

Por eso cada rama está partida en dos tiers, igual que `KW_BOTIN_GENERICO` y
`KW_OJOTA_MARCA`: el Tier A nombra la proteína y clasifica solo; el Tier B sólo
clasifica cuando co-ocurre una cabeza de proteína
(`CategoryClassifier.esContextoProteina`). `"Colágeno Hidrolizado Puro"` no
nombra ninguna, así que pasa de largo; `"ISO Gold Protein Hidrolized"` sí, y se
queda.

### Una línea de producto puede significar "aislada" sin decir "isolate"

Tres aislados del catálogo eran invisibles para el set de keywords porque su
nombre comercial no usa la palabra, y **uno de ellos era el único que vende
ENA** — la primera marca de `SUPLEMENTO_MARCA_PRIORIDAD`, que por eso no podía
ganar nunca el pick de proteína.

| Token | Dónde vive | Por qué ahí |
|---|---|---|
| `"isoprot"` | Tier A | `"ENA Isoprot 2,05 LB"` es el nombre completo y no trae ninguna otra palabra de proteína: un guard de cabeza lo dejaría afuera. El token es inequívoco —una fila, y es la línea de aislado de ENA— así que se sostiene solo |
| `"isopure"` · `"iso protein"` · `"iso gold"` | Tier B (`KW_PROTEINA_ISOLADA_MARCA`) | Son **marcas**, y una marca vende más de una cosa: `"Isopure Collagen"` es colágeno y `"Isopure Protein Powder Plant Based Vegan"` es proteína vegetal. Ninguna nombra suero, así que ninguna dispara |

Las marcas **se borran del texto** antes de clasificar nutrición
(`CategoryClassifier.sinMarcasQueNombranProteina`), no se vetan: así
`"MYPROTEIN Impact Whey Protein"` sigue matcheando `"whey"` en el resto del
título y sigue siendo `Proteína`, que es lo correcto. Vetar el producto habría
costado los whey legítimos de esas mismas marcas.

### Rollback

```sql
-- >>> rollback:V32
UPDATE productos SET categoria = 'Proteína'
 WHERE categoria IN ('Proteína Isolada','Proteína Vegetal');
DELETE FROM categoria_stats
 WHERE categoria IN ('Proteína Isolada','Proteína Vegetal');
DELETE FROM categoria
 WHERE nombre IN ('Proteína Isolada','Proteína Vegetal');
-- <<< rollback:V32
```

**El orden de las tres sentencias es obligatorio**, por el mismo motivo que en
`V31`: `productos.categoria` (`V13`) y `categoria_stats.categoria` (`V16`)
tienen FK a esta tabla.

**El destino del `UPDATE` es `'Proteína'` y no `'Otros'` como en `V31`**, y la
diferencia importa: acá las filas no vienen de estar sin clasificar, vienen de
adentro de una categoría que sigue existiendo. Mandarlas a `Otros` no sería
revertir el split — sería perder la clasificación que ya tenían antes de él.

Igual que `V31`, **este rollback no obliga a tocar ningún test ajeno**: `V32` no
angosta ni ensancha un dominio cerrado.

## `V33` — `indice` + `indice_valor`, para el área `ar.scraper.indices`

Dos tablas nuevas, sin tocar ninguna existente. `indice` es un lookup sembrado
(mismo patrón que `sitio`/`categoria`/`marca`): dos filas, `IPC` y
`USD_OFICIAL`, cada una con su `frecuencia` (`MENSUAL`/`DIARIO`) porque
`Extrapolador` proyecta distinto según cuál sea — componer la última variación
observada tiene sentido para un IPC mensual, no para un dólar que el BCRA fija
día a día. `indice_valor` es la serie: un valor por `(indice, fecha)`.

```sql
CREATE TABLE indice (
    codigo     TEXT PRIMARY KEY,
    nombre     TEXT NOT NULL,
    frecuencia TEXT NOT NULL CHECK (frecuencia IN ('MENSUAL', 'DIARIO'))
);

CREATE TABLE indice_valor (
    indice TEXT NOT NULL REFERENCES indice(codigo),
    fecha  DATE NOT NULL,
    valor  NUMERIC(14,4) NOT NULL CHECK (valor > 0),
    PRIMARY KEY (indice, fecha)
);
```

**1FN/3FN**: `indice_valor` no tiene grupo repetitivo ni columna serializada, y
su único atributo no-clave (`valor`) depende de la clave completa
`(indice, fecha)`, no de una parte de ella ni de otro atributo no-clave.

**Por qué `frecuencia` es un CHECK y no una tercera tabla de lookup**: es un
vocabulario de dos valores fijos que no lleva atributos propios y no se
administra desde la app — el caso exacto que **Regla de admisión** (arriba en
este documento) reserva para CHECK, no para tabla.

**`valor` es un NIVEL, no una tasa** — y esa distinción obligó a una conversión
en el adaptador, no sólo en el esquema. La fuente HTTP de IPC
(`api.argentinadatos.com/v1/finanzas/indices/inflacion`) publica la variación
mensual porcentual (`-5.6`, `1.7`…, puede ser negativa), no un nivel de índice;
`ArgentinaDatosIpcFuente` la integra a un índice sintético
(`nivel[0]=100; nivel[i]=nivel[i-1]*(1+tasa/100)`) antes de devolver
`PuntoIndice`, porque `valor` es el numerador/denominador del factor
`valorEn(hasta)/valorEn(desde)` y el `CHECK (valor > 0)` rechazaría de todos
modos un mes de deflación si se guardara la tasa cruda.

**Por qué hace falta la migración y no alcanza con el código**: sin la fila
seed de `indice`, `indice_valor.indice` no tiene qué referenciar — el primer
`INSERT` de cualquier corrida real fallaría por FK, y como
`IndiceRepository.guardar` loguea y descarta la excepción SQL en vez de
propagarla (mismo patrón que `ProductRepository` — ver **Upsert** arriba), el
síntoma sería una serie vacía en silencio, no un error.

### Rollback

```sql
-- >>> rollback:V33
DROP TABLE indice_valor;
DROP TABLE indice;
-- <<< rollback:V33
```

El orden es obligatorio: `indice_valor.indice` referencia `indice(codigo)`, así
que borrar `indice` primero fallaría por FK. Ninguna otra tabla referencia a
estas dos, así que no hace falta `CASCADE` ni contención adicional — el
`DROP TABLE indice_valor` de arriba ya alcanza sin arrastrar nada ajeno.

## `V34` — `saved_pcs` + `saved_pc_item`, para el armador de PCs

Mismo molde que `saved_outfits` + `saved_outfit_item` (`V14`/`V26`): una
cabecera con dueño (`usuario_id`, NULLABLE por el mismo motivo que `V26` —
todavía puede no haber sujeto autenticado) y un hijo con un pick por posición.
`saved_pc_item.url` no lleva FK a `productos(url)`: es el mismo carve-out de
**registro histórico** que `saved_outfit_item` — la fila guarda lo que el pick
ERA cuando se guardó, y un producto discontinuado no puede romper (ni
bloquear) un build que el usuario ya guardó.

**1FN/3FN**: `saved_pc_item` no tiene grupo repetitivo; cada columna depende
de la clave completa `(pc_id, posicion)`, no de una parte de ella ni de otra
columna no-clave.

### Rollback

```sql
-- >>> rollback:V34
DROP TABLE saved_pc_item;
DROP TABLE saved_pcs;
-- <<< rollback:V34
```

El orden es obligatorio: `saved_pc_item.pc_id` referencia `saved_pcs(id)`, así
que borrar `saved_pcs` primero fallaría por FK. Ninguna otra tabla referencia
a estas dos.

## `V35` — `gama` + `preferencia_armador`, T4 de `pc-builder-gama`

`gama` es un lookup sembrado, mismo molde que `rol` (`V26`): `smallint`
identity + `nombre` UNIQUE + un CHECK de dominio (`ECONOMICA`/`MEDIA`/`ALTA`),
en vez de un TEXT con su propio CHECK — la diferencia que **Regla de
admisión** (arriba en este documento) fija entre las dos formas es si el
vocabulario se administra desde la app o queda fijo en el schema; acá además
importa que una FK real es lo único que impide que la gama de un PC guardado
sea un string inventado, que es exactamente el pedido original.

`preferencia_armador` es **una fila por usuario** (D9), no un historial: es un
ajuste de UI que se relee, y un historial sería una tabla distinta que nadie
pidió. Eso lo hace `uq_preferencia_armador_usuario`, un índice único
**parcial** sobre `usuario_id` — no un `UNIQUE (usuario_id)` liso, porque en
SQL dos NULL son distintos entre sí y un UNIQUE liso dejaría pasar filas
anónimas sin límite mientras seguía topando a un usuario real en una sola.
`uq_preferencia_armador_anonimo` cierra ese hueco con un índice sobre un
predicado constante (`(true)`): a lo sumo una fila anónima, sin importar
cuántas columnas más tenga la clave.

```sql
CREATE TABLE gama (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_gama_nombre_domain
        CHECK (nombre IN ('ECONOMICA', 'MEDIA', 'ALTA'))
);

CREATE TABLE preferencia_armador (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id  uuid,
    gama_id     smallint NOT NULL REFERENCES gama(id),
    presupuesto double precision,
    con_gpu     boolean NOT NULL DEFAULT false,
    updated_at  timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT fk_preferencia_armador_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuario(id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX uq_preferencia_armador_usuario
    ON preferencia_armador (usuario_id) WHERE usuario_id IS NOT NULL;
CREATE UNIQUE INDEX uq_preferencia_armador_anonimo
    ON preferencia_armador ((true)) WHERE usuario_id IS NULL;

ALTER TABLE saved_pcs ADD COLUMN gama_id smallint REFERENCES gama(id);
```

**Consecuencia para todo upsert contra `preferencia_armador`**: igual que
`favoritos` en `V26`, `ON CONFLICT` no infiere un índice parcial solo — la
cláusula tiene que repetir exactamente el `WHERE usuario_id IS NOT NULL` del
índice, o Postgres rechaza la sentencia entera, primer insert incluido.
`PreferenciaArmadorRepository.guardar` lo hace así.

**`saved_pcs.gama_id` es NULLABLE a propósito**: un build guardado antes de
esta migración no tiene gama que reportar, y no se le puede inventar una
después del hecho — el mismo criterio que ya usa `saved_outfit_item`/
`saved_pc_item` con sus columnas históricas.

**Mapeo Java↔base**: `Gama.DESCONOCIDA` es el centinela de abstención del
dominio (D10) — nunca se siembra una fila "DESCONOCIDA" en `gama`, y
`PreferenciaArmadorRepository.guardar` la rechaza con
`IllegalArgumentException` antes de tocar la base, exactamente el error que
`marca=''` no tuvo en el write path del agente (ver `V21`). `Gama.BAJA` es la
única de las tres que no coincide en texto con su fila: mapea a la fila
`ECONOMICA`.

**1FN/3FN**: `preferencia_armador` no tiene grupo repetitivo; sus tres
atributos no-clave (`gama_id`, `presupuesto`, `con_gpu`) dependen de la clave
completa (`id`, con `usuario_id` acotado por los dos índices parciales de
arriba), no de una parte de ella ni de otro atributo no-clave.

### `producto_tech_specs` y sus seis lookups, T5 de `pc-builder-gama`

> `V152` reemplazó `producto_tech_specs` por una tabla por familia (ver `V152` más abajo); esta sección describe lo que `V35`–`V37` crearon y lo que sus rollbacks esperan encontrar, no lo que hay hoy en la base. Los CHECK de `socket` y `ddr` de abajo también se ampliaron (ocho y cuatro valores).

Misma `V35`, mismo molde que `gama`: seis tablas de lookup (`socket`, `ddr`,
`form_factor`, `tipo_memoria`, `certificacion`, `tipo_almacenamiento`) —
`smallint` identity + `nombre` UNIQUE + un CHECK de dominio — y una tabla
hija, `producto_tech_specs`, con una fila por producto tech y `url` como PK
que referencia a `productos(url)` con `ON DELETE CASCADE`, igual que
`producto_badge` y `producto_talle`: un producto discontinuado no puede
dejar specs huérfanas.

```sql
CREATE TABLE socket (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_socket_nombre_domain
        CHECK (nombre IN ('AM4', 'AM5', 'LGA1700', 'LGA1851'))
);
CREATE TABLE ddr (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_ddr_nombre_domain
        CHECK (nombre IN ('DDR3', 'DDR4', 'DDR5'))
);
CREATE TABLE form_factor (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_form_factor_nombre_domain
        CHECK (nombre IN ('ITX', 'MATX', 'ATX', 'EATX'))
);
CREATE TABLE tipo_memoria (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_tipo_memoria_nombre_domain
        CHECK (nombre IN ('DIMM', 'SODIMM'))
);
CREATE TABLE certificacion (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_certificacion_nombre_domain
        CHECK (nombre IN ('WHITE', 'BRONZE', 'SILVER', 'GOLD', 'PLATINUM', 'TITANIUM'))
);
CREATE TABLE tipo_almacenamiento (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_tipo_almacenamiento_nombre_domain
        CHECK (nombre IN ('NVME', 'SSD', 'HDD'))
);

CREATE TABLE producto_tech_specs (
    url                    text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    socket_id              smallint REFERENCES socket(id),
    ddr_id                 smallint REFERENCES ddr(id),
    form_factor_id         smallint REFERENCES form_factor(id),
    tipo_memoria_id        smallint REFERENCES tipo_memoria(id),
    certificacion_id       smallint REFERENCES certificacion(id),
    gama_id                smallint REFERENCES gama(id),
    tipo_almacenamiento_id smallint REFERENCES tipo_almacenamiento(id),
    watts                  integer,
    capacidad_gb           integer,
    velocidad_mhz          integer,
    actualizado_at         timestamptz NOT NULL DEFAULT now(),

    CONSTRAINT chk_producto_tech_specs_enteros_positivos CHECK (
        (watts IS NULL OR watts > 0)
        AND (capacidad_gb IS NULL OR capacidad_gb > 0)
        AND (velocidad_mhz IS NULL OR velocidad_mhz > 0)
    )
);
```

**D10 — toda columna `*_id` es NULLABLE y NULL significa abstención**, igual
que en `gama`/`preferencia_armador`: ninguno de los seis lookups siembra una
fila "DESCONOCIDA"/"NINGUNA" — `Gama.DESCONOCIDA`, `Certificacion.NINGUNA` y
`TipoAlmacenamiento.DESCONOCIDO` son centinelas de abstención del dominio
Java, y un centinela de abstención no es un valor de FK (la misma lección de
`marca=''` en `V21`). `watts`/`capacidad_gb`/`velocidad_mhz` son NULL cuando
`TechSpecsParser` se abstuvo (su propio centinela ahí es `0`, no un valor que
esta tabla repita) — el CHECK `chk_producto_tech_specs_enteros_positivos` es
lo que impide que un `0` se escriba alguna vez.

**D11 — write path propio**, molde de `ml_output`: `TechSpecsIndexer` (en
`pcs/`) parsea el catálogo tech vivo después de agregar y llama a
`TechSpecsPort.upsertSpecs(...)`, implementado por `TechSpecsRepository`
(`@Repository` package-private en `db/`). `sp_upsert_run` no se toca — el
camino por el que entra todo el catálogo queda intacto.

**1FN/3FN**: `producto_tech_specs` no tiene grupo repetitivo; sus diez
atributos no-clave dependen de la clave completa (`url`), no de una parte de
ella ni de otro atributo no-clave. Los seis lookups son la misma
normalización que ya usan `gama`, `rol` y `categoria`: el vocabulario cerrado
vive en una tabla propia, no repetido como TEXT con su propio CHECK en cada
fila que lo necesita.

### Rollback

```sql
-- >>> rollback:V35
ALTER TABLE saved_pcs DROP COLUMN gama_id;
DROP TABLE producto_tech_specs;
DROP TABLE preferencia_armador;
DROP TABLE socket;
DROP TABLE ddr;
DROP TABLE form_factor;
DROP TABLE tipo_memoria;
DROP TABLE certificacion;
DROP TABLE tipo_almacenamiento;
DROP TABLE gama;
-- <<< rollback:V35
```

El orden es obligatorio: `producto_tech_specs` referencia a `socket`, `ddr`,
`form_factor`, `tipo_memoria`, `certificacion`, `tipo_almacenamiento` y
`gama`, así que tiene que soltarse antes que cualquiera de los siete. Dentro
de ese grupo, tanto `preferencia_armador.gama_id` como `saved_pcs.gama_id`
siguen referenciando `gama(id)`, así que `gama` se suelta último, después de
`preferencia_armador` y de la columna de `saved_pcs`. Ninguna otra tabla
referencia a estos ocho objetos, así que no hace falta `CASCADE`.

## `V36` — `marca_chip` + `chipset_tier` + `tipo_cooler`, T5 de `pc-builder-deep-taxonomy`

Tres lookups más, mismo molde que los seis de `V35`: `smallint` identity +
`nombre` UNIQUE + un CHECK de dominio, sembrados. Respaldan las preferencias
técnicas pedidas — marca
del chip (CPU/GPU), tier de chipset de motherboard, tecnología de cooler — y
los ejes correspondientes que `TechSpecsParser` ya lee desde T3/T4 de esa
misma feature, ahora persistidos en `producto_tech_specs`.

```sql
CREATE TABLE marca_chip (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_marca_chip_nombre_domain
        CHECK (nombre IN ('INTEL', 'AMD', 'NVIDIA'))
);
CREATE TABLE chipset_tier (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_chipset_tier_nombre_domain
        CHECK (nombre IN ('X_Z', 'B', 'A_H'))
);
CREATE TABLE tipo_cooler (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_tipo_cooler_nombre_domain
        CHECK (nombre IN ('LIQUIDO', 'AIRE'))
);

ALTER TABLE preferencia_armador
    ADD COLUMN ddr_id                 smallint REFERENCES ddr(id),
    ADD COLUMN marca_cpu_id           smallint REFERENCES marca_chip(id),
    ADD COLUMN marca_gpu_id           smallint REFERENCES marca_chip(id),
    ADD COLUMN tipo_almacenamiento_id smallint REFERENCES tipo_almacenamiento(id),
    ADD COLUMN ram_dual               boolean NOT NULL DEFAULT false,
    ADD COLUMN wifi                   boolean NOT NULL DEFAULT false;

ALTER TABLE producto_tech_specs
    ADD COLUMN marca_chip_id   smallint REFERENCES marca_chip(id),
    ADD COLUMN chipset_tier_id smallint REFERENCES chipset_tier(id),
    ADD COLUMN tipo_cooler_id  smallint REFERENCES tipo_cooler(id),
    ADD COLUMN generacion      smallint,
    ADD COLUMN modulos         smallint,
    ADD COLUMN wifi            boolean;
```

**`tipo_cooler` no siembra `DESCONOCIDO`** (D10, como el resto): es el
centinela de abstención de `TipoCooler` en Java, no un valor de FK.

**Las seis columnas nuevas de `preferencia_armador` son NULLABLE, NULL =
"no pedida" (D1)**, salvo `ram_dual`/`wifi`: esas dos son `boolean NOT NULL
DEFAULT false`, porque D2 las trata distinto — `FALSE` se comporta exactamente
como "no pedida", nunca como abstención, así que no hace falta un tercer
estado. `ddr_id` reusa el lookup `ddr` de `V35` (incluye `DDR3`, aunque
`PreferenciasDeArmado` sólo permite pedir `DDR4`/`DDR5` — esa restricción es
de la app, no de la FK). `tipo_almacenamiento_id` reusa `tipo_almacenamiento`
de `V35` igual.

**Las seis columnas nuevas de `producto_tech_specs` son NULLABLE, NULL =
abstención del parser (D10)** — con una excepción documentada: `wifi` en esta
tabla puede ser NULL por dos razones distintas ("el parser no leyó nada" y
"esta fila no es una Motherboard"), y las dos se escriben igual, NULL. Sólo
una fila cuya categoría es Motherboard recibe `true`/`false` real —
`TechSpecsIndexer` es quien conoce la categoría del producto al momento de
escribir, así que la distinción se resuelve ahí, no en la tabla.

**1FN/3FN**: ninguna de las tres tablas nuevas tiene grupo repetitivo; sus
columnas nuevas en `preferencia_armador`/`producto_tech_specs` dependen de la
clave completa de cada tabla, no de una parte de ella ni de otro atributo
no-clave. Los tres lookups son la misma normalización que ya usan `gama` y
los seis de `V35`.

### Rollback

```sql
-- >>> rollback:V36
ALTER TABLE producto_tech_specs
    DROP COLUMN marca_chip_id,
    DROP COLUMN chipset_tier_id,
    DROP COLUMN tipo_cooler_id,
    DROP COLUMN generacion,
    DROP COLUMN modulos,
    DROP COLUMN wifi;
ALTER TABLE preferencia_armador
    DROP COLUMN ddr_id,
    DROP COLUMN marca_cpu_id,
    DROP COLUMN marca_gpu_id,
    DROP COLUMN tipo_almacenamiento_id,
    DROP COLUMN ram_dual,
    DROP COLUMN wifi;
DROP TABLE marca_chip;
DROP TABLE chipset_tier;
DROP TABLE tipo_cooler;
-- <<< rollback:V36
```

El orden es obligatorio: las columnas nuevas de `producto_tech_specs` y de
`preferencia_armador` referencian `marca_chip`, `chipset_tier` y
`tipo_cooler`, así que se sueltan antes que las tres tablas. `V35` no se toca:
esta migración nunca agregó columnas a ningún objeto que `V35` no haya creado
ella misma, así que rolling back `V36` deja `preferencia_armador` y
`producto_tech_specs` en pie (con sus columnas de `V35`, sin las de `V36`) —
el mismo invariante que `V35RollbackRoundTripTest` verifica para lo que deja
de `V34`. Ninguna otra tabla referencia a estos tres objetos, así que no hace
falta `CASCADE`.

## `V37` — `tamanio_gabinete` + las cuatro preferencias finas, fase 9 del armador

Un lookup más, mismo molde que los nueve de `V35`/`V36`: `smallint` identity +
`nombre` UNIQUE + un CHECK de dominio, sembrado con `MINI`/`MID`/`FULL`.
Respalda el tamaño de torre del gabinete, que es un eje **distinto** de
`form_factor`: el tamaño es cuánto ocupa el gabinete, el form factor es qué
placa entra adentro. El veto Gabinete ⊇ Mother sigue corriendo sobre
`form_factor`, sin tocarse.

`producto_tech_specs` suma `tamanio_gabinete_id` (FK nullable) y `radiador_mm`
(entero nullable, el tamaño del radiador de una refrigeración líquida).
`preferencia_armador` suma las cuatro preferencias nuevas: `capacidad_minima_gb`,
`tamanio_gabinete_id`, `tipo_cooler_id` y `watts_minimos`, **todas nullable =
"no pedida"** (D1 de la fase 7).

⚠️ **El CHECK de enteros positivos de `producto_tech_specs` se DROPEA y se
vuelve a crear, no se edita.** `V35` está aplicada y es byte-frozen; la única
forma de ampliar su constraint para que cubra también `radiador_mm` es
reemplazarla acá. Lo mismo para los dos pisos de `preferencia_armador`, que
llevan su propio CHECK: `PreferenciasDeArmado` rechaza un piso de `0` a
propósito —un filtro que no filtra no es un pedido— y la base no puede
contradecirla.

`tamanio_gabinete` no siembra una fila `DESCONOCIDO`, igual que los nueve
lookups anteriores: un centinela de abstención es un concepto del dominio
Java, nunca un valor al que una foreign key pueda apuntar (la regla que `V21`
fijó con `marca=''`).

**1FN/3FN**: la tabla nueva no tiene grupo repetitivo, y las columnas nuevas de
`preferencia_armador`/`producto_tech_specs` dependen de la clave completa de su
tabla, no de una parte ni de otro atributo no-clave.

### Rollback

```sql
-- >>> rollback:V37
ALTER TABLE preferencia_armador
    DROP CONSTRAINT chk_preferencia_armador_pisos_positivos,
    DROP COLUMN capacidad_minima_gb,
    DROP COLUMN tamanio_gabinete_id,
    DROP COLUMN tipo_cooler_id,
    DROP COLUMN watts_minimos;
ALTER TABLE producto_tech_specs
    DROP CONSTRAINT chk_producto_tech_specs_enteros_positivos;
ALTER TABLE producto_tech_specs
    DROP COLUMN tamanio_gabinete_id,
    DROP COLUMN radiador_mm;
ALTER TABLE producto_tech_specs
    ADD CONSTRAINT chk_producto_tech_specs_enteros_positivos CHECK (
        (watts IS NULL OR watts > 0)
        AND (capacidad_gb IS NULL OR capacidad_gb > 0)
        AND (velocidad_mhz IS NULL OR velocidad_mhz > 0)
    );
DROP TABLE tamanio_gabinete;
-- <<< rollback:V37
```

El orden es obligatorio en los dos sentidos. Adentro del bloque: las dos
columnas que referencian `tamanio_gabinete` se sueltan antes que la tabla, y el
CHECK ampliado se restaura a su forma de `V35` **después** de soltar
`radiador_mm` —un CHECK no puede nombrar una columna que ya no existe—, para
que revertir `V37` deje el esquema exactamente como `V36` lo dejaba.

⚠️ Y entre bloques: **los rollbacks componen en orden inverso**. `V37` agrega
`preferencia_armador.tipo_cooler_id`, que referencia la tabla `tipo_cooler` que
`V36` creó, así que el `DROP TABLE tipo_cooler` del bloque de `V36` **falla**
mientras `V37` siga aplicada. Por eso `V36RollbackRoundTripTest` ejecuta primero
el bloque de `V37` y después el suyo: cada bloque sigue siendo dueño exactamente
de sus propios objetos, en vez de que `V36` tenga que conocer columnas que no
creó.

## `V38` — categoría `Mini PC`, fase 10 del armador (homelab)

Un solo `INSERT` a la tabla lookup de `V13`, misma forma que `V31`/`V32`: **no
toca ningún CHECK ni ningún dominio cerrado**.

**Por qué hace falta la migración y no alcanza con el código:** igual que en
`V31`/`V32`, `productos.categoria` tiene FK a `categoria(nombre)` desde `V13`.
Sin esta fila, todo mini PC que el clasificador mande a `Mini PC` viola la FK
en el upsert — y como `ProductRepository` **se traga los errores SQL**, el
síntoma sería `"0 nuevos"` en una corrida sana, no un error.
`CategoriaLookupTableTest.laTablaYElCanonDeJavaNoPuedenDiverger` exige que esta
tabla y `CategoryGroups.canonicalCategories()` sean el mismo conjunto.

**De dónde salió: de contar, no de imaginar.** Medido sobre el catálogo vivo
(dev DB, filas activas de `tecnologia`, 2026-09-24): 24 mini PCs, y **18 de
ellos vivían en `CPU`** — `"Mini Pc Cx Amd Ryzen 7 6800H..."` tiene `" amd "`
y caía en `KW_CPU`, la misma clase de bug que las PCs armadas de la fase 7
(ver `docs/GOTCHAS.md`, "El sustantivo líder beats keyword order").

**`Mini PC` es distinta de `PC`**:
las dos son un equipo completo, pero el armador homelab necesita elegirla como
una pieza única (D6, el modo mini PC) — no compite por los mismos slots que
una torre armada con componentes sueltos.

### Rollback

```sql
-- >>> rollback:V38
UPDATE productos SET categoria = 'CPU' WHERE categoria = 'Mini PC';
DELETE FROM categoria_stats WHERE categoria = 'Mini PC';
DELETE FROM categoria WHERE nombre = 'Mini PC';
-- <<< rollback:V38
```

**El orden es obligatorio**, mismo motivo que `V31`/`V32`: `productos.categoria`
(`V13`) y `categoria_stats.categoria` (`V16`) tienen FK a esta tabla. **El
destino del `UPDATE` es `'CPU'` y no `'Otros'`**: antes de esta migración el
clasificador mandaba estos productos a `CPU` (el bug que la migración corrige),
así que revertir vuelve exactamente a ese estado, no a "sin clasificar".

Igual que `V31`/`V32`, **este rollback no obliga a tocar ningún test ajeno**:
`V38` no angosta ni ensancha un dominio cerrado.

## `V39` — `uso` + `preferencia_armador.uso_id`, fase 10 del armador (homelab)

Un lookup más, mismo molde que los diez de `V35`/`V36`/`V37`: `smallint`
identity + `nombre` UNIQUE + un CHECK de dominio. Respalda el perfil de uso
pedible del armador: `GAMING`
(el armado de hoy, default) y `HOMELAB` (fase 10).

```sql
CREATE TABLE uso (
    id     smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nombre text NOT NULL UNIQUE,
    CONSTRAINT chk_uso_nombre_domain
        CHECK (nombre IN ('GAMING', 'HOMELAB'))
);
INSERT INTO uso (nombre) VALUES ('GAMING'), ('HOMELAB');

ALTER TABLE preferencia_armador
    ADD COLUMN uso_id smallint REFERENCES uso(id);
```

**`uso` siembra las DOS filas — a diferencia de los diez lookups anteriores,
que nunca siembran su centinela de abstención (D10, `V35`).** Acá `GAMING` NO
es un centinela: es un valor pedible como cualquiera, con su propia fila
normalizada, igual que las tres de `gama` (`ECONOMICA`/`MEDIA`/`ALTA`) o las
dos de `tipo_cooler`. Guardar una fórmula tipo TEXT con CHECK repetido, o un
booleano `es_homelab`, habría duplicado el mismo hecho en dos formas — el
lookup + FK es la única representación (pedido explícito del usuario,
2026-09-24).

`uso_id` es **NULLABLE**, y por una sola razón: toda fila de
`preferencia_armador` guardada **antes** de esta migración no tiene ningún
uso elegido — eso sí es abstención real ("nunca se pidió"), y NULL es lo que
le corresponde por D10, nunca una fila sentinela inventada. Desde `V39` en
adelante, `UsoMapeo` (en `db/`, mismo molde que `GamaMapeo`) **nunca vuelve a
escribir NULL a propósito**: guardar `Uso.GAMING` busca la fila `'GAMING'`,
guardar `Uso.HOMELAB` busca la fila `'HOMELAB'`. Al leer, NULL sigue
interpretándose como `Uso.GAMING` — mismo default de siempre —, pero no
porque `GAMING` viva ahí: porque "todavía no se guardó nada" y "se guardó
gaming" son indistinguibles para quien arma hoy, y las dos deben comportarse
igual.

**1FN/3FN**: la tabla nueva no tiene grupo repetitivo, y `uso_id` depende de
la clave completa de `preferencia_armador` (`id`), no de una parte ni de otro
atributo no-clave — misma normalización que `gama` y los diez lookups
anteriores: vocabulario cerrado en su propia tabla, referenciado por FK,
nunca repetido como TEXT/CHECK ni duplicado como una columna derivada.

### Rollback

```sql
-- >>> rollback:V39
ALTER TABLE preferencia_armador
    DROP COLUMN uso_id;
DROP TABLE uso;
-- <<< rollback:V39
```

El orden es obligatorio: `preferencia_armador.uso_id` referencia `uso`, así
que se suelta antes que la tabla. Ninguna otra tabla referencia `uso`, así que
no hace falta `CASCADE`. `V35`/`V36`/`V37` no se tocan: esta migración nunca
agregó columnas a ningún objeto que ellas no hayan creado.

## `V40` — `catalog_version`, para cachear `facetas()`/`resumen()`

`/api/data` y `/api/facets` recalculaban las mismas ocho facetas y el mismo
resumen en CADA request, aunque el catálogo no hubiera cambiado entre dos
llamadas (`catalog-facets-perf`, medido: 22.191 filas activas, ~210-230 ms por
endpoint). Cachearlos necesita saber CUÁNDO invalidar, y ninguna de las dos
formas obvias sirve:

- **TTL**: o está stale dentro de la ventana (un scrape que acaba de terminar
  no se ve hasta que expira), o fuerza a acortar la ventana hasta que deja de
  ahorrar nada. Ninguna duración es correcta, porque la pregunta real no es
  "cuánto hace que cacheé" sino "cambió algo" — y esa pregunta tiene una
  respuesta exacta si el catálogo la contesta él mismo.
- **Un contador plano incrementado en el mismo UPDATE que cambia el dato**:
  serializa a los escritores entre sí (dos transacciones concurrentes
  compitiendo por la MISMA fila desde el momento en que cada una toca
  `productos`, no sólo al final).

`catalog_version` es una tabla de una sola fila (`id boolean PRIMARY KEY
DEFAULT true CHECK (id)` — la única fila posible, sin significado propio más
que impedir una segunda) con un `version bigint`. El valor sale de
`catalog_version_seq`: `nextval()` es libre de lock, así que ningún escritor
espera a otro para OBTENER un número — sólo compiten, brevemente, al escribir
ese número en la fila.

```sql
CREATE SEQUENCE catalog_version_seq;

CREATE TABLE catalog_version (
    id      boolean NOT NULL PRIMARY KEY DEFAULT true CHECK (id),
    version bigint  NOT NULL
);
INSERT INTO catalog_version (version) VALUES (nextval('catalog_version_seq'));
```

**Un trigger la mantiene, nunca la aplicación.** `bump_catalog_version()` corre
sobre `productos`, `producto_talle` y `producto_badge` — las tres tablas que
`CatalogQueryRepository.facetas()`/`resumen()` leen. Es `CREATE CONSTRAINT
TRIGGER ... DEFERRABLE INITIALLY DEFERRED FOR EACH ROW`: el lock sobre la
fila de `catalog_version` se toma UNA vez, recién al COMMIT — nunca durante
los 20000 `INSERT`/`UPDATE` de un batch de `sp_upsert_run` en curso. Una GUC
transaccional (`set_config('catalog_version.bumped_txid', txid_current()::text,
true)`) hace que, dentro de esa misma transacción, sólo la PRIMERA de esas
20000 firings realmente incremente la versión — las otras 19999 son un
`IF` que no hace nada. `TRUNCATE` no admite trigger diferible en Postgres, así
que esos tres disparan de inmediato — la misma sentencia ya toma un lock
exclusivo sobre la tabla truncada, así que un lock extra e inmediato sobre
`catalog_version` no cuesta nada ahí.

```sql
CREATE FUNCTION bump_catalog_version() RETURNS trigger
LANGUAGE plpgsql
SET search_path = pg_catalog, public
AS $$
DECLARE
    v_txid text := txid_current()::text;
BEGIN
    IF current_setting('catalog_version.bumped_txid', true) IS DISTINCT FROM v_txid THEN
        UPDATE catalog_version SET version = nextval('catalog_version_seq') WHERE id;
        PERFORM set_config('catalog_version.bumped_txid', v_txid, true);
    END IF;
    RETURN NULL;
END;
$$;
```

**Sin cambio de privilegios**: la función es `SECURITY INVOKER` (el default —
nunca se declara `SECURITY DEFINER`), no otorga ningún `GRANT` nuevo, y fija
su `search_path` (`pg_catalog, public`) para que resuelva `catalog_version` y
`nextval` siempre igual, sin importar el `search_path` de quien la dispare.

**1FN/3FN**: una sola fila, una sola columna de dato real (`version`); `id`
es un centinela CHECKeado, no una clave con significado — no hay grupo
repetitivo ni un atributo que dependa de otra cosa que no sea la identidad de
esa única fila.

**`PostgresTestBase.truncateAll` la deja afuera a propósito** — mismo motivo
que `rol`/`indice`/`gama`: su fila la siembra la migración, no es residuo de
test. Truncarla dejaría el cache sin fila que leer ("sin fila, no cachear",
por diseño) en vez de una fila fresca. Igual no puede quedar stale entre
tests que comparten un Spring context: `productos`/`producto_talle`/
`producto_badge` SÍ están en esa lista, y el trigger de `TRUNCATE` la sube por
cada una — así que la versión que un test siguiente ve es siempre mayor que
cualquiera que un decorator de cache haya visto antes, nunca igual ni menor.

El cache en sí (`CachingCatalogQueryPort`, en `ar.scraper.db`) lee la versión
ANTES de calcular y la usa como parte de la clave `(cota, version)`: una
entrada puede quedar más fresca que su etiqueta (si algo commitea entre la
lectura y el cálculo), nunca más vieja. Ver `docs/ARCHITECTURE.md` para el
porqué del diseño del cache en sí (decorator + single-flight).

**Para la próxima migración que escriba en `productos`/`producto_talle`/
`producto_badge` y le haga `ALTER TABLE` a esa MISMA tabla — un fix de datos
seguido de un cambio de esquema, típicamente.** Flyway corre cada `.sql` como
una única transacción, y los triggers de más arriba son `DEFERRABLE INITIALLY
DEFERRED`: el evento queda pendiente hasta el COMMIT de esa transacción, y
Postgres rechaza un `ALTER TABLE` sobre una tabla con eventos de trigger
pendientes dentro de la misma transacción —
`ERROR: cannot ALTER TABLE "productos" because it has pending trigger events`.
Ya pasó: `V25RollbackRoundTripTest` insertaba en `productos` y después corría
el rollback de `V25` (un `ALTER TABLE ... DROP COLUMN`) en la misma
transacción — ver `SET CONSTRAINTS ALL IMMEDIATE` en ese test para el arreglo
aplicado ahí. Dos salidas para una migración real:

1. `SET CONSTRAINTS ALL IMMEDIATE;` antes del `ALTER TABLE`, en el mismo
   `.sql` — fuerza el trigger pendiente a correr ya (sólo bumpea
   `catalog_version`, no cambia nada más) y libera la tabla para el DDL.
2. Partir en dos migraciones: una que escribe filas, otra —posterior— que
   hace el `ALTER TABLE`. Cada `.sql` es su propia transacción, así que la
   segunda arranca sin eventos pendientes.

### Rollback

```sql
-- >>> rollback:V40
DROP TRIGGER trg_catalog_version_productos_truncate ON productos;
DROP TRIGGER trg_catalog_version_producto_talle_truncate ON producto_talle;
DROP TRIGGER trg_catalog_version_producto_badge_truncate ON producto_badge;
DROP TRIGGER trg_catalog_version_productos ON productos;
DROP TRIGGER trg_catalog_version_producto_talle ON producto_talle;
DROP TRIGGER trg_catalog_version_producto_badge ON producto_badge;
DROP FUNCTION bump_catalog_version();
DROP TABLE catalog_version;
DROP SEQUENCE catalog_version_seq;
-- <<< rollback:V40
```

Los triggers se sueltan antes que la función que ejecutan, y la función antes
que la tabla — mismo criterio que toda la serie: nunca `CASCADE`, el orden lo
hace explícito. `catalog_version` se suelta antes que su secuencia por la
misma razón que en `V39`: nada más referencia a ninguna de las dos, así que
no hay ambigüedad de orden entre ellas, pero soltar la tabla primero evita
dejar un default huérfano si alguna vez lo tuviera.

## `V41` — la base avisa los cambios de estado

La UI consultaba el estado de la corrida, del ML y de los cron por polling
(1,8 s / 2 s / 4 s por pestaña): cada pestaña abierta es tráfico contra la app
y, detrás, contra la base. `backend-hardening` T3 invierte el sentido: **la base
avisa hacia afuera, la aplicación no le pregunta.**

`notify_status_change()` es un trigger `AFTER INSERT OR UPDATE ... FOR EACH ROW`
sobre `scrape_run`, `scrape_run_site` y `cron_executions` que hace
`pg_notify('status_events', payload)`. Un solo canal; el payload es un `jsonb`
chico con la tabla lógica (`t`), la operación (`op`), los identificadores y el
estado nuevo:

| Tabla | Payload |
|---|---|
| `scrape_run` | `{"t":"scrape_run","op","id","status"}` |
| `scrape_run_site` | `{"t":"scrape_run_site","op","run","site","status"}` |
| `cron_executions` | `{"t":"cron_execution","op","id","job","status"}` |

- **Transaccional**: `pg_notify` entrega al COMMIT. Un rollback no avisa nada, y
  un batch que toca varias filas avisa una vez por fila cambiada.
- **Sólo cambios de estado**: en un `UPDATE` que deja `status` igual (por
  ejemplo `productos_count` subiendo durante una corrida) el trigger vuelve sin
  notificar. No hay triggers de `DELETE`.
- **Sin texto libre**: `error` y `log_output` nunca viajan. El payload de NOTIFY
  tiene un tope de 8000 bytes, y un mensaje de error largo lo reventaría.
- **La función vive en el `V41`, no en un `R__`**: las repetibles corren después
  de las versionadas, así que los triggers de este mismo archivo fallarían en
  una base nueva. Como el `V40`, fija `search_path = pg_catalog, public`.
- **Quién escucha**: una única conexión `LISTEN` fuera de Hikari
  (`ar.scraper.db.DbNotificationListener`). El estado del scrape y del ML en curso
  vive en memoria (`ScraperService`, `PythonRunner`) y un trigger no lo ve: eso lo
  publica la aplicación directo al bus de eventos, no pasa por la base.

```sql
CREATE FUNCTION notify_status_change() RETURNS trigger ...
CREATE TRIGGER trg_status_notify_scrape_run       AFTER INSERT OR UPDATE ON scrape_run       ...
CREATE TRIGGER trg_status_notify_scrape_run_site  AFTER INSERT OR UPDATE ON scrape_run_site  ...
CREATE TRIGGER trg_status_notify_cron_executions  AFTER INSERT OR UPDATE ON cron_executions  ...
```

El SQL completo está en `V41__status_notify.sql`.

### Rollback

```sql
-- >>> rollback:V41
DROP TRIGGER trg_status_notify_cron_executions ON cron_executions;
DROP TRIGGER trg_status_notify_scrape_run_site ON scrape_run_site;
DROP TRIGGER trg_status_notify_scrape_run ON scrape_run;
DROP FUNCTION notify_status_change();
-- <<< rollback:V41
```

Los triggers se sueltan antes que la función que ejecutan; nunca `CASCADE`.
Los rollbacks componen en orden inverso: el de `V41` corre ANTES que el de
`V29` (que suelta `scrape_run`) y que cualquiera que suelte `cron_executions`.
Soltar una de esas tablas primero se llevaría el trigger y dejaría la función
huérfana, y este bloque fallaría con `does not exist`.

## `V42` — un producto necesita nombre y sitio visibles

`Product` rechaza un `sitio` o un `nombre` vacío en su constructor, y
`ProductRowMapper` arma un `Product` por cada fila que lee: una fila en blanco
haría fallar la carga entera del catálogo (`cargarProductos` loguea el error y
devuelve una lista parcial; `CatalogQueryRepository` ni siquiera lo atrapa).
`NOT NULL` (`V1`) ya descartaba `NULL`; el `V42` descarta `''` y el texto de
sólo espacios, para que la base nunca guarde lo que el modelo no puede leer.

| Constraint | Predicado |
|---|---|
| `chk_productos_nombre_not_blank` | `nombre ~ '\S'` |
| `chk_productos_sitio_not_blank` | `sitio ~ '\S'` |

- **Nacen válidas**: la base de dev tenía 0 filas violatorias (33.455 revisadas).
  Una instalación ajena con filas en blanco hace fallar el `ADD CONSTRAINT`, que
  es lo que se quiere: ese dato no se puede cargar de todos modos.
- **El FK de `sitio` no alcanza**: `productos.sitio_key` se deriva de `sitio` y
  apunta a `sitio.sitio_key`; un `sitio` en blanco sólo pasa si existe una fila
  con clave vacía, y el CHECK cubre ese caso.
- **El upsert se traga el rechazo**: un producto en blanco que llegue por
  `sp_upsert_run` se ve como `"0 nuevos"`, no como excepción. El test del `V42`
  inserta directo y afirma el SQLState `23514`.

### Rollback

```sql
-- >>> rollback:V42
ALTER TABLE productos DROP CONSTRAINT chk_productos_sitio_not_blank;
ALTER TABLE productos DROP CONSTRAINT chk_productos_nombre_not_blank;
-- <<< rollback:V42
```

Es el bloque más nuevo: en una cadena de rollbacks corre PRIMERO, antes que el
de `V41`. No depende de ningún otro objeto.

---

## `V43` — seed de Flowin y Armytech, plataforma `prestashop`

Flowin es Shopify genuino (sólo seed, `rubro_forzado='oficina'`). Armytech es
PrestaShop 1.7 con page propia (`PrestashopPage`), así que el dominio de
`sitio_plataforma_check` pasa de 13 a 14 valores re-listando el **completo**
de `V28` más `prestashop`, y su fila lleva `rubro_forzado='tecnologia'`.
`chk_productos_rubro_domain` y `sitio_rubro_forzado_check` no se tocan.

### Rollback

```sql
-- >>> rollback:V43
DELETE FROM sitio s WHERE s.sitio_key IN ('flowin','armytech')
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop'));
-- <<< rollback:V43
```

Es el bloque más nuevo de los que tocan `sitio`: corre antes que `V30`, `V28`,
`V27` y `V24` (los rollbacks componen al revés). Sin sacar primero la fila de
Armytech, el `CHECK` de esos bloques rechaza `plataforma='prestashop'`, y la de
Flowin (`oficina`) rechaza el de `V27`.

---

## `V44` — seed de Gamer Factory, plataforma `gamerfactory`

Gamer Factory es una SPA React propia sobre una API JSON pública, con page
propia (`GamerFactoryPage`). El dominio de `sitio_plataforma_check` pasa de 14
a 15 valores re-listando el **completo** de `V43` más `gamerfactory`, y su fila
(`Gamerfactory`, el nombre que la config le da a `product.sitio`) lleva
`rubro_forzado='tecnologia'`. `chk_productos_rubro_domain` y
`sitio_rubro_forzado_check` no se tocan.

### Rollback

```sql
-- >>> rollback:V44
DELETE FROM sitio s WHERE s.sitio_key = 'gamerfactory'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop'));
-- <<< rollback:V44
```

En una cadena de rollbacks corre después del de `V45` y antes que el de `V43`. Sin sacar antes la fila de Gamer Factory, el `CHECK` de `V43` y los
anteriores rechazan `plataforma='gamerfactory'`.

---

## `V45` — rubros `construccion` y `hogar`, tres sitios de revestimientos

Revestimientos autoadhesivos (placas, vinilos, pisos, césped, adhesivos) y
textiles de decoración (almohadones, fundas, mantas, manteles, alfombras) no son
de ninguno de los cuatro rubros. `chk_productos_rubro_domain` pasa de 4 a 6
valores y `sitio_rubro_forzado_check` de 3 a 5, re-listando el dominio
**completo** (sin eso se pierde el `oficina` de `V27`). Entran 13 filas a
`categoria` y 3 a `sitio`, las tres `tiendanube` clásico:

| Sitio | `rubro_forzado` |
|---|---|
| `mrplacadeco`, `vayzenhome` | `construccion` |
| `ambiancedeco` | `hogar` (su catálogo mezcla ~17 revestimientos y ~90 textiles; la categoría decide el rubro de cada uno) |

### Rollback

```sql
-- >>> rollback:V45
DELETE FROM sitio s WHERE s.sitio_key IN ('mrplacadeco','vayzenhome','ambiancedeco')
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
UPDATE productos SET rubro = NULL WHERE rubro IN ('construccion','hogar');
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Placa Decorativa','Vinilo Decorativo','Piso','Césped Sintético','Adhesivo',
     'Moldura','Planta Artificial','Almohadón','Funda','Manta','Mantel','Alfombra',
     'Respaldo');
DELETE FROM categoria_stats WHERE categoria IN
    ('Placa Decorativa','Vinilo Decorativo','Piso','Césped Sintético','Adhesivo',
     'Moldura','Planta Artificial','Almohadón','Funda','Manta','Mantel','Alfombra',
     'Respaldo');
DELETE FROM categoria WHERE nombre IN
    ('Placa Decorativa','Vinilo Decorativo','Piso','Césped Sintético','Adhesivo',
     'Moldura','Planta Artificial','Almohadón','Funda','Manta','Mantel','Alfombra',
     'Respaldo');
ALTER TABLE sitio DROP CONSTRAINT sitio_rubro_forzado_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_rubro_forzado_check
    CHECK (rubro_forzado IN ('tecnologia','suplementos','oficina'));
ALTER TABLE productos DROP CONSTRAINT chk_productos_rubro_domain;
ALTER TABLE productos
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos', 'oficina'));
-- <<< rollback:V45
```

Es el bloque más nuevo: en una cadena de rollbacks corre PRIMERO, antes que el
de `V44`. **Sólo aplica antes del primer scrape** (probado en
`V45RollbackRoundTripTest`): con productos vivos el `NOT EXISTS` conserva la
fila de `sitio` y angostar `sitio_rubro_forzado_check` choca contra ella, así
que el bloque falla entero en vez de perder datos. El `UPDATE ... SET rubro =
NULL` cubre el producto de **otro** sitio reclasificado a mano a uno de los dos
rubros nuevos.

---

## `V46` — plataforma `ambiancedeco`

Ambiancedeco sigue siendo Tiendanube, pero necesita page propia
(`AmbiancedecoPage`): el paginador del tema pone el link de la página actual
antes que el de la siguiente y el extractor genérico lo seguía. El dominio de
`sitio_plataforma_check` pasa de 15 a 16 valores re-listando el **completo** de
`V44` más `ambiancedeco`, y la fila sembrada por `V45` pasa de `tiendanube` a
`ambiancedeco`.

### Rollback

```sql
-- >>> rollback:V46
UPDATE sitio SET plataforma = 'tiendanube' WHERE sitio_key = 'ambiancedeco';
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory'));
-- <<< rollback:V46
```

Es el bloque más nuevo: en una cadena de rollbacks corre PRIMERO, antes que el
de `V45`. Sin devolver antes la fila a `tiendanube`, el `CHECK` de 15 valores
la rechaza.

---

## `V47` — `preferencia_armador.ram_minima_gb`

Suma el piso de RAM del armador de PCs ("al menos N GB", sobre el total del kit:
`2x16GB` es 32). **Nullable = "no pedida"**, y lleva su propio `CHECK (ram_minima_gb
IS NULL OR ram_minima_gb > 0)`: `PreferenciasDeArmado` rechaza un piso de `0` a
propósito, y la base no puede contradecirla (mismo criterio que
`capacidad_minima_gb` en `V37`). Es del PEDIDO, no del producto: no toca
`producto_tech_specs`. Una columna que depende de la clave completa de su tabla,
así que no cambia nada para 1FN/3FN.

### Rollback

```sql
-- >>> rollback:V47
ALTER TABLE preferencia_armador
    DROP CONSTRAINT chk_preferencia_armador_ram_minima_positiva,
    DROP COLUMN ram_minima_gb;
-- <<< rollback:V47
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de
`V48`. No depende de ningún otro objeto y ningún otro depende de él, así que ningún
rollback anterior necesita saber de esta columna.

---

## `V48` — `preferencia_armador.gastar_todo`

Recuerda la elección Ahorrar / Gastar todo del armador de PCs: con presupuesto, "gastar
todo" vuelca lo que le sobró al armado en una motherboard mejor. `boolean NOT NULL DEFAULT
false`, como `ram_dual` y `wifi`: `false` es el comportamiento de siempre, así que las filas
existentes no cambian. Es del PEDIDO, no del producto. Una columna que depende de la clave
completa de su tabla, así que no cambia nada para 1FN/3FN.

### Rollback

```sql
-- >>> rollback:V48
ALTER TABLE preferencia_armador DROP COLUMN gastar_todo;
-- <<< rollback:V48
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V49`.
No depende de ningún otro objeto y ningún otro depende de él.

---

## `V49` — `notificacion_precio` (outbox de avisos de baja de precio)

Cuando una corrida baja el precio de un producto más de 5% (y no más de 90%: una caída mayor, o a 0,
es un error de carga o de scrapeo y no se avisa), cada usuario activo, con
email y con el aviso encendido, que lo tiene en favoritos recibe un mail. La tabla es un
**outbox transaccional**: `sp_upsert_run` encola la fila en la misma transacción que
escribe el precio, así que no hay "precio guardado, aviso perdido" ni el inverso. Un relay
en el backend la drena (ver `ARCHITECTURE.md`).

| Columna | Qué guarda |
|---|---|
| `usuario_id` | FK a `usuario`, `ON DELETE CASCADE`. El email **no se copia**: se lee de `usuario` al enviar (3FN) |
| `url` | FK a `productos`, `ON DELETE CASCADE`. El nombre y el sitio también se leen de `productos` al enviar |
| `precio_anterior`, `precio_nuevo` | Los dos precios de la baja, tal como los vio la corrida |
| `estado` | `PENDIENTE` → `ENVIADA` (con `enviada_at`) o `FALLIDA` tras agotar los intentos |
| `intentos`, `proximo_intento_at`, `ultimo_error` | Reintento con backoff; `proximo_intento_at` también hace de lease mientras una fila está reclamada |

`UNIQUE (usuario_id, url, precio_nuevo)` es la deduplicación: re-correr el mismo upsert no
duplica el aviso, y una baja posterior a otro precio sí genera uno nuevo. El índice parcial
`idx_notificacion_precio_pendientes` cubre sólo las filas `PENDIENTE`, que son las que el
relay consulta.

`sp_upsert_run` junta las bajas durante el loop y las encola con **un** `INSERT ... SELECT` sobre
`unnest(...) JOIN favoritos JOIN usuario` después de él (no una sentencia por fila), y emite un
único `pg_notify('notificaciones', '')` por llamada si algo quedó encolado; el `NOTIFY` se
entrega al commit, así que un rollback no despierta a nadie.

El claim del relay toma el lock de la fila de `usuario` (`FOR NO KEY UPDATE OF u SKIP LOCKED`) y
alquila todas las filas vencidas de esos usuarios en la misma sentencia: dos relays nunca se
reparten a un usuario. La purga por retención borra `ENVIADA`/`FALLIDA` con
`COALESCE(enviada_at, proximo_intento_at)` más viejo que la ventana (`FALLIDA` no tiene
timestamp propio; `proximo_intento_at` es su última actividad), así que **olvida también la clave de
`UNIQUE`**. Corre como máximo cada 6 h, en trozos de 5000 filas (cada trozo es su propia
transacción) y lo atiende `idx_notificacion_precio_terminadas` (V51).

`idx_fav_url` en `favoritos(url)` es el camino url → quién la vigila: hasta acá `favoritos` sólo se indexaba por `(usuario_id, url)`.

`usuario.notificar_bajas_precio boolean NOT NULL DEFAULT true` es el opt-out; las cuentas
existentes quedan optadas y las de servicio no reciben nada porque no tienen email.

### Rollback

```sql
-- >>> rollback:V49
DROP INDEX idx_fav_url;
DROP TABLE notificacion_precio;
ALTER TABLE usuario DROP COLUMN notificar_bajas_precio;
-- <<< rollback:V49
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V50`, antes que el de `V48`.
Si se revierte, también hay que volver el `R__sp_upsert_run.sql` a la versión anterior (el
cuerpo actual inserta en esta tabla); `StoredProcedureDriftTest` documenta la diferencia.

---

## `V50` — `notificacion_precio.lease_hasta`

`proximo_intento_at` hace de dos cosas: cuándo reintentar y cuándo vence el lease de una fila
reclamada. Una fila esperando su backoff se ve igual que una que un relay está enviando
ahora mismo, y el tope `NOTIFICACIONES_MAX_POR_MINUTO` del cluster sólo cuenta la segunda.
`lease_hasta` se escribe al reclamar y se limpia al marcar la fila (enviada, fallida o
retirada); un lease que vence por un crash deja de contar solo, sin que nadie lo limpie.

Con tope, el claim toma `pg_advisory_xact_lock` dentro de su transacción y cuenta los
destinatarios distintos con `ENVIADA` en los últimos 60 s más los que tienen `lease_hasta > now()`;
reclama como máximo la diferencia. Sin tope no toma el candado y los relays siguen en paralelo.
`idx_notificacion_precio_en_vuelo` es parcial (`WHERE lease_hasta IS NOT NULL`): sólo indexa
lo que hay en vuelo, que es una fracción de un lote.

### Rollback

```sql
-- >>> rollback:V50
DROP INDEX idx_notificacion_precio_en_vuelo;
ALTER TABLE notificacion_precio DROP COLUMN lease_hasta;
-- <<< rollback:V50
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V51`, antes que el de `V49`.
Volver atrás el código del claim es parte del mismo rollback (el SQL actual escribe la columna).

---

## `V51` — índice de la purga del outbox

La retención borra `ENVIADA`/`FALLIDA` por `COALESCE(enviada_at, proximo_intento_at)` (`FALLIDA`
no tiene timestamp propio). Ningún índice responde esa expresión: sin éste, cada purga recorre
la tabla entera para encontrar la cola vieja, y la tabla sólo crece con el volumen de bajas.

`idx_notificacion_precio_terminadas` es un índice **sobre esa expresión**, parcial a los dos
estados terminales: las filas `PENDIENTE` (las calientes) no lo tocan. El `DELETE` lo usa en
trozos (`WHERE id IN (SELECT id ... ORDER BY la expresión LIMIT 5000)`, un bucle de sentencias,
cada una su transacción), y el panel de Grafana "Avisos enviados por hora" y el de fallos
filtran por la misma expresión, así que lo comparten. Para sembrar ≥1M filas terminales ver
`tests/perf/outbox/purga-seed.sql`.

### Rollback

```sql
-- >>> rollback:V51
DROP INDEX idx_notificacion_precio_terminadas;
-- <<< rollback:V51
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V52`. No depende de
ningún otro objeto; sin el índice la purga sigue siendo correcta, sólo lenta.

---

## `V52` — `sitio.monomarca`

`V19` hizo que `BrandExtractor` abstenga en vez de caer al nombre del sitio. Correcto para una tienda
multimarca; en una tienda de marca propia (Monkyforce, Fuark, Freres...) dejó `marca` NULL en todos
sus productos, así que `/api/marcas-browser` (que descarta la marca vacía) y el buscador nunca las
encontraban.

`sitio.monomarca boolean NOT NULL DEFAULT false` es dato, no una lista en Java (`CODE-6`):
`NormalizerService` lo lee por `SiteRegistry` y, en un sitio monomarca, asigna `marca = sitio.nombre`
(gana incluso sobre una marca curada en el título: el `Champion` suelto de Fuark). Marcados: los 21
sitios de marca propia sembrados. Fuera: Zentra (revende el catálogo de INPRO), toda tecnología y las
multimarca (entreno, morashop, sporting, vaypol, city, dcshoes).

- **FK**: el upsert NO crea filas en `marca` (sí en `sitio`), así que `V52` inserta el `nombre` de cada
  sitio monomarca. Un sitio nuevo marcado monomarca necesita su fila en `marca` en la misma migración:
  si falta, el upsert rechaza la fila y la corrida dice `"0 nuevos"`.
- **Backfill**: `productos.marca = sitio.nombre` para los productos de esos sitios, salvo los que tienen
  `bloqueado_por` (misma regla que `sp_upsert_run`: una fila bloqueada a mano conserva su `marca`).
  `V52` es idempotente (`ADD COLUMN IF NOT EXISTS`) para que `V52SitioMonomarcaTest` pueda reejecutarla
  sobre filas insertadas después.

### Rollback

```sql
-- >>> rollback:V52
ALTER TABLE sitio DROP COLUMN monomarca;
-- <<< rollback:V52
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V53`. **El backfill es de una sola vía**,
como el de `V19`: las `marca` reescritas y las filas de `marca` sembradas se quedan (son datos válidos
y quitarlas rompería `fk_productos_marca`). Con el código anterior, el próximo scrape las vuelve a NULL.

---

## `V53` — índices trigram para la búsqueda del catálogo

El filtro `q` del catálogo busca cada palabra adentro de `nombre` o de `marca`. Un btree no
sirve un comodín inicial, así que el conteo y la query de la página recorrían `productos` entera.
`V53` crea `pg_trgm` (extensión *trusted* desde PG13: no pide superusuario) y dos índices GIN
`gin_trgm_ops`, `idx_productos_nombre_trgm` e `idx_productos_marca_trgm`. El planner los combina con
un `BitmapOr` para el `OR`.

- Un término de menos de 3 caracteres no tiene trigramas, y el plan genérico de la sentencia preparada
  no ve el largo: elegía el índice igual y lo recorría entero (2,4x un seq scan, medido). Para esos
  términos `BusquedaSql` emite `(p.nombre || '')`, que esconde la columna del
  índice y deja el seq scan. Siguen ~20% más lentos que antes de `V52`: es el costo del `OR marca`.
- `BusquedaSql` arma una condición por palabra, todas con `AND`, con las reglas de `BusquedaPorPalabras` (las mismas que
  `/api/grupos`). Los acentos van en la regex (`nombre ~* 'r[eéèë]m[eéèë]r[aáàä]'`), que el índice trigram también responde:
  no hace falta otro índice ni una columna normalizada. Con uno sobre el texto sin acentos, `auricular inalambrico` baja de
  78 a 10 ms, pero cuesta una migración y 28 MB.
- Una palabra que empieza con un número lleva además un `ILIKE ANY` que sí usa el índice: la regex sola, con el borde
  numérico, terminaba en un seq scan (`1tb`: 530 ms contra 20 ms).
- No es `CONCURRENTLY`: Flyway corre la migración en una transacción.
- Costo de escritura: dos índices GIN más que mantener en cada upsert del scrape.

### Rollback

```sql
-- >>> rollback:V53
DROP INDEX idx_productos_marca_trgm;
DROP INDEX idx_productos_nombre_trgm;
-- <<< rollback:V53
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V54`. **No dropea `pg_trgm`**: otro objeto
puede depender de ella más adelante (un índice trigram nuevo, `similarity()`), y dejarla instalada no
cuesta nada. Sin los índices la búsqueda sigue siendo correcta, sólo lenta.

---

## `V54` — seed de Baesics

Baesics es ropa de gym de marca propia sobre Shopify genuino: sólo seed, `'shopify'` ya era válido.
Como es monomarca, la misma migración inserta `'Baesics'` en `marca` (el upsert no crea filas ahí, ver
`V52`). El tag `gymrat` no es dato de la base: sale de `SiteClassification.GYM_SITIOS`.

### Rollback

```sql
-- >>> rollback:V54
DELETE FROM sitio s WHERE s.sitio_key = 'baesics'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Baesics'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre);
-- <<< rollback:V54
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V55` y antes que el
de `V52` (que dropea `monomarca`). Con productos ya scrapeados no borra nada: esas filas referencian el sitio y la marca.

---

## `V55` — `gymrat` sólo en indumentaria

`GymratTagger` no tenía guard de rubro: el keyword `performance` de `KW_TRAINING_ROPA` y las
`GYM_MARCAS` taggeaban gabinetes, monitores y pasta térmica como gymrat (40 filas en dev, 34
activas, 2026-10-27). El tagger ahora rechaza todo rubro que no sea indumentaria; `V55` alinea las
filas ya guardadas en vez de esperar a que se vuelva a scrapear cada sitio afectado.

- **Una sola sentencia** `UPDATE … WHERE gymrat AND rubro <> 'indumentaria'`: atómica dentro de la
  transacción de Flyway, e idempotente porque sólo toca filas que siguen marcadas.
- **`rubro IS NULL` queda afuera** por la semántica de `<>`, que es lo que quiere: el tagger trata el
  rubro vacío como indumentaria.
- **Toca filas inactivas también.** Si un producto vuelve a aparecer, el upsert reescribe `gymrat`
  desde el tagger nuevo igual (`gymrat = EXCLUDED.gymrat` en `R__sp_upsert_run`).
- **Costo:** seq scan de `productos` sin índice nuevo; en dev (36.455 filas, 40 afectadas) el
  `EXPLAIN ANALYZE` da 15 ms (seq scan 9 ms, 3.590 buffers). Una corrección de una sola vez no justifica un índice parcial que viva para siempre.

### Rollback

```sql
-- >>> rollback:V55
-- No-op a propósito: gymrat es derivado y cada scrape lo recalcula (GymratTagger).
-- Restaurar las 40 filas sería restaurar datos que el código ya considera incorrectos;
-- el rollback real es revertir GymratTagger, y el próximo scrape vuelve a marcarlas.
SELECT 1;
-- <<< rollback:V55
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V56` y antes que el de `V54`.

---

## `V56` — una prenda adelante sale de las categorías de hardware

`CategoryClassifier` evaluaba TECH antes que ropa, así que un token de hardware *más atrás* en un
nombre de ropa ganaba: `"Zapatillas … Gtx"` (Gore-Tex) era `GPU`, `"Mochila … Notebook"` era
`Notebook`, `"Sweater Canguro Mother"` era `Motherboard`. `KW_PRENDA_LIDER` ahora salta TECH (ver
`GOTCHAS.md` → Taxonomía); `V56` alinea las filas ya guardadas (37 activas en dev, 2026-10-27).

- **Una sola sentencia** `UPDATE … FROM (subconsulta)`: atómica dentro de la transacción de Flyway.
  Idempotente porque una fila movida ya no está en ninguna categoría origen.
- **Sólo se mueven** las filas en una categoría que TECH puede devolver, más las loncheras que estaban
  en `Otros`. **Nunca una fila bloqueada a mano** (`bloqueado_por`, `V3`). Los zapatillas Asics que
  la base tiene en `Otros` son drift de un arreglo anterior, no de éste: quedan para el scrape.
- **Destino grueso.** Cada sustantivo líder va a su categoría canónica (`Zapatilla`, `Borcego` si el
  nombre trae un keyword de `KW_BORCEGO`, `Mochila`, `Campera`…). El próximo scrape puede refinarla
  (`Zapatilla` → `Zapatilla Running`); la fuente de verdad sigue siendo el clasificador.
- **`sub_categoria` vuelve a `''`.** Se resuelve con `(nombre, categoria)`: el valor calculado para
  `Notebook` no es un hecho sobre una `Mochila`. `''` es la abstención; el scrape la recalcula.
- **Una zapatilla nunca es gymrat** (guard de calzado de `GymratTagger`), así que las que pasan a
  calzado quedan con `gymrat = false`.
- **`producto_tech_specs` no se toca:** las filas de esas mochilas están todas en NULL.
- **Costo:** en dev (36.455 filas, 39 movidas: 37 activas) el `EXPLAIN ANALYZE` da ~100 ms, casi todo
  en evaluar los regex sobre los candidatos (`Otros` es grande); hash join contra un seq scan. Una
  corrección de una sola vez no justifica un índice. Corrida en seco contra el clasificador nuevo:
  coincide en 36 de 37 filas activas; la que difiere es `"Mochila Notebook … Triple Kit"`, que SQL
  deja en `Mochila` y el clasificador manda a `Conjunto` por `" kit "` (el scrape decide).

### Rollback

```sql
-- >>> rollback:V56
-- No-op a propósito: categoria, sub_categoria y gymrat son derivados y cada scrape los recalcula.
-- Volver a poner "GPU" en una zapatilla sería restaurar un error; el rollback real es revertir
-- KW_PRENDA_LIDER en CategoryClassifier, y el próximo scrape las vuelve a clasificar así.
SELECT 1;
-- <<< rollback:V56
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V57` y antes que el de `V55`.

---

## `V57` — género, compresión y prendas de gym fuera de `Otros`

La sección Gymrat de `/picks` se parte en Hombre/Mujer y las remeras de compresión tienen su tarjeta.
Eso pedía tres reglas que el código no tenía; `V57` alinea las filas ya guardadas (dev, 2026-10-28:
410 de 1179 filas gymrat sin `genero`, ~50 remeras de compresión, 89 filas de sitios gym en `Otros`)
en vez de esperar a que se vuelva a scrapear cada sitio.

- **Tres sentencias en la transacción de Flyway:** atómicas en conjunto, cada una idempotente porque una
  fila ya tratada deja de cumplir su propio `WHERE`.
- **`Otros` → categoría.** `tank`/`stringer`/`musculos` → `Musculosa`, `boxy`/`long sleeve`/`slim fit`/
  `v-neck` → `Remera`, `croptop`/`crop top`/`bras` → `Corpino`, `bandana` → `Gorra` (los mismos
  keywords que `GarmentTaxonomy.KW_*_TARDIA`; el espacio es el límite de palabra). Sólo se mueven filas
  que están en `Otros`, y `sub_categoria` vuelve a `''`. Lo que no es prenda (gift card, llavero,
  sticker, perfume) se queda en `Otros`; el Gymrat de `/picks` ya no muestra `Otros`.
- **`genero`.** Las filas sin género (`''` o `NULL`) con `wmn`/`girl`/`croptop`/`crop top`/`bras` como
  palabra completa pasan a `mujer`. Una fila que ya dice `hombre` o `unisex` conserva lo suyo.
- **`sub_categoria = 'compresión'`** para `Remera` y `Musculosa` con `compression`/`compresion` en el
  nombre (acentos quitados), pisando `deportiva`. Corre después del movimiento, así que las prendas
  recién movidas también la reciben.
- **Nunca una fila bloqueada a mano** (`bloqueado_por`, `V3`). `chk_productos_genero_domain` admite
  `mujer`; `sub_categoria` no tiene CHECK.

### Rollback

```sql
-- >>> rollback:V57
-- No-op a propósito: categoria, sub_categoria y genero son derivados y cada scrape los recalcula.
-- Devolver a Otros una musculosa o dejar un short sin género sería restaurar un error; el
-- rollback real es revertir GenderResolver, SubcategoryResolver y GarmentTaxonomy.KW_*_TARDIA, y
-- el próximo scrape vuelve a clasificar así.
SELECT 1;
-- <<< rollback:V57
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V58` y antes que el de `V56`.

---

## `V58` — la palabra de mujer en el nombre le gana al género del sitio

`GenderResolver` dejaba que el `genero` crudo del sitio (colecciones de Monkyforce: `hombre`/`unisex`)
le ganara a una palabra de mujer en el NOMBRE, y `woman`/`calza` no eran señal. Ahora el nombre manda;
`V58` alinea las filas ya guardadas (dev, 2026-10-29: 42 filas, 30 sin `genero`, 7 `hombre`, 5 `unisex`)
en vez de esperar a que se vuelva a scrapear cada sitio. El próximo scrape es la fuente de verdad.

- **Regla (igual a `GenderResolver`):** nombre sin acentos (`ñ`→`n`), palabra completa de
  `wmn|girl|croptop|crop top|bras|woman|women|mujer|mujeres|dama|damas|femenino|calza|calzas` y NINGUNA de
  `hombre|hombres|men|mens|masculino|caballero|caballeros|varon|varones` → `genero = 'mujer'`. El `top`
  suelto no es señal.
- **Infantil se salta:** filas con `infantil` o cuyo nombre contiene `nino|nina|kids|infantil|bebe`.
- **Falsos positivos conocidos:** "Antiparras … Wonder Woman" y "Colchoneta … Girl Fit".
- **Una sentencia, idempotente:** una fila tratada ya es `mujer` y deja de cumplir su `WHERE`.
- **Nunca una fila bloqueada a mano** (`bloqueado_por`, `V3`).

### Rollback

```sql
-- >>> rollback:V58
-- No-op a propósito: genero es un derivado y cada scrape lo recalcula. Devolver una prenda de mujer a
-- hombre sería restaurar un error; el rollback real es revertir GenderResolver, y el próximo scrape
-- vuelve a resolver así.
SELECT 1;
-- <<< rollback:V58
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V59` y antes que el de `V57`.

---

## `V59` — `deporte`: el deporte de la prenda, como dimensión

La merch deportiva (camisetas de club, mallas, hockey, rugby…) vivía mezclada en `Remera`/`Short`/`Buzo` y
entraba a los armadores y recomendaciones. `deporte` es una dimensión al lado de `genero`/`rubro`, no una
categoría: una camiseta de Boca sigue siendo `Remera` y gana `deporte = 'futbol'`.

- **`deporte` (tabla de dominio, 3NF):** `codigo` PK + `nombre`, sembrada con `futbol`, `natacion`, `hockey`,
  `rugby`, `tenis` (incluye pádel), `basquet`, `voley`, `ciclismo`, `golf`, `combate`. Un deporte nuevo es una fila acá
  más una entrada en `SportTaxonomy`.
- **`productos.deporte`:** `TEXT NULL REFERENCES deporte(codigo)` con índice parcial `WHERE deporte IS NOT NULL`.
  "Sin deporte" es `NULL`, nunca `''`: un centinela de abstención no es un valor de FK. El upsert escribe
  `NULLIF(r->>'deporte','')`.
- **`sp_upsert_run`** (editado en su `R__`): `deporte` se actualiza en `ON CONFLICT` con el patrón de
  `bloqueado_por` (una fila bloqueada a mano conserva el suyo). Un código fuera de la tabla rompe la FK y,
  como el upsert se traga los errores SQL, se ve como `"0 nuevos"`.
- **Backfill (misma transacción de Flyway):** espeja `SportResolver` — nombre sin acentos, la puntuación
  cuenta como espacio, palabra completa, gana el primer deporte en orden de `SportTaxonomy`, `Botines` es
  fútbol. Sólo indumentaria (`rubro` NULL/vacío incluido), nunca una fila bloqueada, nunca una que ya tiene
  deporte. El archivo entero es re-ejecutable; el próximo scrape es la fuente de verdad.
- **Falsos positivos evitados:** los clubes van por nombre completo (`river plate`, no `river`) y `arena` no
  es palabra de natación (es un color). `V59DeporteTest.parityWithJava` compara SQL y Java sobre cada keyword.

### Rollback

```sql
-- >>> rollback:V59
ALTER TABLE productos DROP COLUMN deporte;
DROP TABLE deporte;
-- <<< rollback:V59
```

El orden es obligatorio: la FK de `productos.deporte` apunta a `deporte`, así que la columna se suelta primero
(el índice parcial se va con ella). Después hay que revertir `R__sp_upsert_run.sql` y el código (`Product`,
`ProductRepository`, `ProductRowMapper`), o el upsert escribe una columna que ya no existe.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V60` y antes que el de `V58`.

---

## `V60` — talles infantiles con sufijo (`Jr`, `Kid`, `Youth`…)

`GenderResolver` sólo veía `nino|nina|kids|infantil|bebe` como subcadena, así que lo infantil rotulado con un
sufijo de talle (`Jr`, `Junior`, `Kid`, `Kids`, `Youth`, `PS`, `GS`, `TD`, `Toddler`) conservaba su género adulto
o vacío y llegaba a los armadores (dev, 2026-11-02: ~126 filas). Ahora el resolver también los reconoce como
palabra completa; `V60` alinea las filas ya guardadas en vez de esperar a que se vuelva a scrapear cada sitio.
El próximo scrape es la fuente de verdad.

- **Regla (igual a `GenderResolver`):** nombre sin acentos, la puntuación cuenta como espacio, palabra completa de
  `jr|junior|kid|kids|youth|ps|gs|td|toddler` → `genero = 'infantil'`. Palabra completa a propósito: "Boca
  Juniors" y "Argentinos Juniors" no son `junior`. En el mismo cambio, `GenderResolver` pasó también a palabra
  completa las señales viejas (`nino|nina|kids|infantil|bebe`, más `w|men|male|dama` para adulto), que como
  subcadena marcaban "argiNINA" como `infantil` y "New Balance" como `mujer`. Eso no tiene backfill: sin el
  `genero` crudo del sitio no se sabe de dónde salió el valor guardado, y lo corrige el próximo scrape.
- **Sólo indumentaria** (`rubro` NULL/vacío incluido): `PS` también es una consola. Activa o no.
- **Nunca una fila bloqueada a mano** (`bloqueado_por`, `V3`) ni una que ya es `infantil`.
- **Una sentencia, idempotente:** una fila tratada ya es `infantil` y deja de cumplir su `WHERE`.
- **Dominio:** `infantil` está en el `CHECK` de `genero` desde `V6`.
- **Sólo mira el nombre:** el resolver también lee el `genero` crudo del sitio, que la base no conserva; esas
  filas esperan al próximo scrape.

### Rollback

```sql
-- >>> rollback:V60
-- No-op a propósito, y con pérdida: genero es un derivado y cada scrape lo recalcula, pero el género
-- anterior de las filas tratadas no se guardó, así que no se puede restaurar. Devolverlas a adulto sería
-- inventar un valor; el rollback real es revertir GenderResolver, y el próximo scrape vuelve a resolver así.
SELECT 1;
-- <<< rollback:V60
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V61` y antes que el de `V59`.

---

## `V61` — seed de NotebooksPro

NotebooksPro vende notebooks, monitores y mini PC sobre WooCommerce (tema Flatsome): sólo seed, `'woocommerce'`
ya era una `plataforma` válida y `'tecnologia'` un `rubro_forzado` válido. Revende marcas de terceros, así que no
lleva `monomarca` ni fila en `marca`.

### Rollback

```sql
-- >>> rollback:V61
DELETE FROM sitio s WHERE s.sitio_key = 'notebookspro'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V61
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V62` y antes que el de `V60`. Con
productos ya scrapeados no borra nada: esas filas referencian el sitio.

---

## `V62` — seed de Easy

Easy (easy.com.ar) es una tienda VTEX de mejoramiento del hogar: herramientas, plomería, electricidad, pinturas,
aberturas, jardín, muebles y electrodomésticos. Sólo seed: `'vtex'` ya era una `plataforma` válida. Es un sitio
mixto, así que `rubro_forzado` queda en NULL y el rubro lo resuelve cada producto por su categoría. Revende marcas
de terceros, así que no lleva `monomarca` ni fila en `marca`.

### Rollback

```sql
-- >>> rollback:V62
DELETE FROM sitio s WHERE s.sitio_key = 'easy'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V62
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V63` y antes que el de `V61`. Con
productos ya scrapeados no borra nada: esas filas referencian el sitio.

---

## `V63` — `sitio_categoria`: el árbol de categorías del sitio

Un sitio VTEX publica su propio árbol de categorías (`/api/catalog_system/pub/category/tree/N`). Hasta acá el
scraper lo usaba sólo para partir el crawl y lo tiraba; ahora se guarda, para usarlo como verdad de referencia al
medir el clasificador y para excluir los servicios (`es_servicio`).

| Columna | Qué guarda |
|---|---|
| `id` | Identidad propia (`GENERATED ALWAYS AS IDENTITY`) |
| `sitio_key` | FK a `sitio(sitio_key)`, `ON DELETE CASCADE`: el árbol no sobrevive a su sitio. Misma clave que usan `productos` y `scrape_run_site` |
| `origen_id` | El id de la categoría en el sitio de origen. `UNIQUE (sitio_key, origen_id)`: es la clave natural por la que se hace el upsert |
| `padre_id` | FK a `sitio_categoria(id)`, `ON DELETE SET NULL`. NULL = categoría raíz; no hay centinela |
| `nombre` | Nombre de la categoría tal como lo publica el sitio |
| `es_servicio` | `NOT NULL DEFAULT false`. `true` = la categoría vende un servicio (instalación, armado), no un producto. Lo decide el scraper, ver abajo |

`productos.sitio_categoria_id` es una FK nullable a `sitio_categoria(id)` con `ON DELETE SET NULL`: la hoja del
árbol donde el sitio ubica al producto. NULL es "sin hoja conocida" (un sitio que no publica árbol, o un producto
cuyo `categoryId` no está en el árbol), no un valor. Los dos índices son parciales (`padre_id IS NOT NULL`,
`sitio_categoria_id IS NOT NULL`): casi todo el catálogo no tiene hoja, y el índice sólo existe para el
`ON DELETE SET NULL` y los joins.

**Atomicidad.** El árbol y los productos de un sitio se escriben en UNA transacción, la de
`ProductRepository.upsertParcial(sitio, productos, arbol)`: primero `sp_upsert_sitio_categoria(sitio, nodos)`
(upsert por `(sitio_key, origen_id)` que actualiza `nombre`, y después un `UPDATE` que resuelve `padre_id`, así
que el orden de los nodos no importa), después `sp_upsert_run`, después `sp_vincular_sitio_categoria(filas)`, que
resuelve el `sitioCategoriaOrigenId` de cada fila a `productos.sitio_categoria_id` por `(sitio_key, origen_id)`
(sin match, NULL). Si cualquiera falla, `status.setRollbackOnly()` se lleva árbol y productos juntos. La pasada
final del agregador (`upsertProductos`) no lleva el árbol: reusa el que la pasada por sitio ya dejó y sólo
re-vincula.

`sp_upsert_run` **no cambió**: el vínculo es una función aparte en `R__sp_upsert_sitio_categoria.sql`, una
responsabilidad por función. Por eso `StoredProcedureDriftTest` no gana ningún salto.

**Servicios.** `VtexPage` marca un nodo como servicio con un `CriterioDeServicio` inyectado (por defecto
`ServicioPorNombreDeCategoria`: el nombre empieza con Instalación/Instalaciones/Armado/Armados/Servicio/Colocación,
anclado al inicio para que "Accesorios de instalación" siga siendo producto). El flag se hereda a los hijos. Los
productos cuya hoja es un servicio no se emiten, así que nunca llegan a `productos`; el nodo sí se guarda, con
`es_servicio = true`, y el upsert lo actualiza en cada corrida (`ON CONFLICT ... SET es_servicio`). En Easy
(2026-11-03) son 12 nodos y 377 SKUs.

### Rollback

```sql
-- >>> rollback:V63
DROP FUNCTION sp_vincular_sitio_categoria(jsonb);
DROP FUNCTION sp_upsert_sitio_categoria(text, jsonb);
DROP INDEX idx_productos_sitio_categoria;
ALTER TABLE productos DROP COLUMN sitio_categoria_id;
DROP TABLE sitio_categoria;
-- <<< rollback:V63
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V64` y antes que el de `V62`. Además de correr el
bloque hay que borrar `R__sp_upsert_sitio_categoria.sql`: Flyway lo re-aplicaría y las funciones volverían a
nacer apuntando a tablas que ya no existen. Se pierde el árbol y los vínculos; el catálogo no pierde filas.

---

## `V64` — categorías de `construccion`: obra, maderas, pinturas, aberturas, pisos

Easy mezcla ferretería y corralón: sin estas categorías, sus ladrillos, pinturas, puertas y cerámicos caen en
`Otros`. `V64` agrega 26 filas a `categoria` (sólo datos, sin cambio de esquema); el `rubro` sale de
`CategoryGroups.CATEGORIAS_CONSTRUCCION`, que `RubroResolver` consulta, así que no hay un `rubro` que sembrar.

| Familia | Categorías nuevas |
|---|---|
| Obra gruesa | `Cemento` (cementos, cales, morteros, revoques), `Ladrillo` (ladrillos, bloques, adoquines), `Árido`, `Hierro`, `Impermeabilizante` |
| Maderas y techos | `Madera`, `Tablero`, `Chapa`, `Aislante` |
| Construcción en seco | `Placa de Yeso`, `Perfilería` |
| Pinturas | `Pintura`, `Enduido`, `Diluyente`, `Accesorio de Pintura`, `Empapelado` |
| Aberturas | `Puerta`, `Ventana`, `Portón`, `Mosquitero`, `Toldo`, `Escalera` |
| Pisos y revestimientos | `Cerámico`, `Porcelanato`, `Pastina`, `Revestimiento` |

`Piso`, `Moldura` y `Adhesivo` (de `V45`) no se tocan en la base: sólo amplían sus keywords. Una categoría nueva son
dos cambios (keyword + migración); sin la fila, el upsert viola `fk_productos_categoria` y el síntoma es `"0 nuevos"`.

### Rollback

```sql
-- >>> rollback:V64
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Cemento','Ladrillo','Árido','Hierro','Impermeabilizante','Madera','Tablero','Chapa',
     'Aislante','Placa de Yeso','Perfilería','Pintura','Enduido','Diluyente',
     'Accesorio de Pintura','Empapelado','Puerta','Ventana','Portón','Mosquitero','Toldo',
     'Cerámico','Porcelanato','Pastina','Revestimiento','Escalera');
DELETE FROM categoria_stats WHERE categoria IN
    ('Cemento','Ladrillo','Árido','Hierro','Impermeabilizante','Madera','Tablero','Chapa',
     'Aislante','Placa de Yeso','Perfilería','Pintura','Enduido','Diluyente',
     'Accesorio de Pintura','Empapelado','Puerta','Ventana','Portón','Mosquitero','Toldo',
     'Cerámico','Porcelanato','Pastina','Revestimiento','Escalera');
DELETE FROM categoria WHERE nombre IN
    ('Cemento','Ladrillo','Árido','Hierro','Impermeabilizante','Madera','Tablero','Chapa',
     'Aislante','Placa de Yeso','Perfilería','Pintura','Enduido','Diluyente',
     'Accesorio de Pintura','Empapelado','Puerta','Ventana','Portón','Mosquitero','Toldo',
     'Cerámico','Porcelanato','Pastina','Revestimiento','Escalera');
-- <<< rollback:V64
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V65` y antes que el de `V63`. Los productos
reclasificados quedan con `categoria` NULL hasta el próximo scrape.

---

## `V65` — categorías de `construccion`: plomería, gas y electricidad

Easy vende instalaciones sanitarias, de gas y eléctricas: sin estas categorías, sus caños, llaves de luz y
térmicas caen en `Otros`. `V65` agrega 14 filas a `categoria` (sólo datos, sin cambio de esquema); el `rubro`
sale de `CategoryGroups.CATEGORIAS_CONSTRUCCION`.

| Familia | Categorías nuevas |
|---|---|
| Plomería | `Caño` (también el conduit eléctrico), `Accesorio de Caño`, `Llave de Paso` (incluye válvula esférica), `Flexible`, `Tanque de Agua` (incluye cisterna y cámara séptica), `Bomba de Agua`, `Canaleta` (pluvial) |
| Gas | `Regulador de Gas` |
| Electricidad | `Cable Eléctrico`, `Llave de Luz` (líneas armadas, tomacorrientes, interruptores, tapas), `Térmica`, `Caja Eléctrica`, `Cablecanal`, `Ficha y Prolongador` |

La iluminación no suma una categoría: `Iluminación` ya existe desde `V27` (rubro `oficina` por sitio) y ahora
también está en `CATEGORIAS_CONSTRUCCION`. `RubroResolver` evalúa `rubro_forzado = oficina` antes que la
categoría, así que los sitios de oficina no cambian; un sitio sin `rubro_forzado` como Easy resuelve `construccion`.
`InstalacionesClassifier` corre justo después de `ConstruccionClassifier` y antes de `OficinaClassifier`.
Una categoría nueva son dos cambios (keyword + migración); sin la fila, el upsert viola `fk_productos_categoria` y el
síntoma es `"0 nuevos"`.

### Rollback

```sql
-- >>> rollback:V65
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Caño','Accesorio de Caño','Llave de Paso','Flexible','Tanque de Agua','Bomba de Agua','Canaleta',
     'Regulador de Gas','Cable Eléctrico','Llave de Luz','Térmica','Caja Eléctrica','Cablecanal',
     'Ficha y Prolongador');
DELETE FROM categoria_stats WHERE categoria IN
    ('Caño','Accesorio de Caño','Llave de Paso','Flexible','Tanque de Agua','Bomba de Agua','Canaleta',
     'Regulador de Gas','Cable Eléctrico','Llave de Luz','Térmica','Caja Eléctrica','Cablecanal',
     'Ficha y Prolongador');
DELETE FROM categoria WHERE nombre IN
    ('Caño','Accesorio de Caño','Llave de Paso','Flexible','Tanque de Agua','Bomba de Agua','Canaleta',
     'Regulador de Gas','Cable Eléctrico','Llave de Luz','Térmica','Caja Eléctrica','Cablecanal',
     'Ficha y Prolongador');
-- <<< rollback:V65
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V66` y antes que el de `V64`. Los productos
reclasificados quedan con `categoria` NULL hasta el próximo scrape.

---

## `V66` — categorías de `construccion`: herramientas, ferretería y protección personal

Easy vende herramientas eléctricas y manuales, fijaciones, herrajes y equipo de seguridad: sin estas categorías,
sus taladros, tornillos y guantes de trabajo caen en `Otros` (o en una categoría de ropa). `V66` agrega 21 filas a
`categoria` (sólo datos, sin cambio de esquema); el `rubro` sale de `CategoryGroups.CATEGORIAS_CONSTRUCCION`.

| Familia | Categorías nuevas |
|---|---|
| Herramientas eléctricas | `Taladro` (también atornilladores y rotomartillos), `Amoladora` (también pulidoras), `Sierra` (eléctricas: circular, caladora, ingletadora), `Soldadora`, `Hidrolavadora`, `Herramienta Eléctrica` (lijadoras, compresores, hormigoneras, pistolas de calor y de pintar, grupos electrógenos) |
| Herramientas manuales y accesorios | `Herramienta Manual` (destornilladores, martillos, pinzas, llaves, llanas, serruchos, niveles, cinta métrica), `Accesorio de Herramienta` (discos, mechas, brocas, baterías y cargadores de 18/20 V), `Lija`, `Caja de Herramientas` |
| Fijaciones | `Tornillo` (también bulones y tirafondos), `Tarugo` (también tacos con tornillo y anclajes), `Clavo`, `Fijación` (alambre, tuercas, arandelas, remaches, abrazaderas, cable de acero) |
| Herrajes | `Bisagra`, `Cerradura` (también picaportes y manijas), `Candado` (también cofres y cajas de llaves), `Herraje` (correderas, tiradores, patas, ruedas, ménsulas) |
| Cintas y seguridad | `Cinta Adhesiva` (embalar, papel, aisladora, doble faz), `Guante de Trabajo`, `Protección Personal` (casco y antiparras de seguridad, protector auditivo, barbijo, calzado y ropa de trabajo) |

`Guantes`, `Lentes` y los cascos deportivos conservan su clasificación: `Guante de Trabajo` exige un calificador de obra
(vaqueta, látex, nitrilo, anticorte…), y `Protección Personal` exige `seguridad`, `trabajo` o `protección` junto al
sustantivo. `HerramientasClassifier` y `FerreteriaClassifier` corren justo después de `InstalacionesClassifier` y antes
de `NutricionTempranaClassifier`; sólo matchean el sustantivo líder, así que `Kit …` y `Set …` siguen siendo `Conjunto`.
Una categoría nueva son dos cambios (keyword + migración); sin la fila, el upsert viola `fk_productos_categoria` y el
síntoma es `"0 nuevos"`.

### Rollback

```sql
-- >>> rollback:V66
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Taladro','Amoladora','Sierra','Soldadora','Hidrolavadora','Herramienta Eléctrica',
     'Herramienta Manual','Accesorio de Herramienta','Lija','Caja de Herramientas','Tornillo','Tarugo','Clavo',
     'Fijación','Bisagra','Cerradura','Candado','Herraje','Cinta Adhesiva','Guante de Trabajo',
     'Protección Personal');
DELETE FROM categoria_stats WHERE categoria IN
    ('Taladro','Amoladora','Sierra','Soldadora','Hidrolavadora','Herramienta Eléctrica',
     'Herramienta Manual','Accesorio de Herramienta','Lija','Caja de Herramientas','Tornillo','Tarugo','Clavo',
     'Fijación','Bisagra','Cerradura','Candado','Herraje','Cinta Adhesiva','Guante de Trabajo',
     'Protección Personal');
DELETE FROM categoria WHERE nombre IN
    ('Taladro','Amoladora','Sierra','Soldadora','Hidrolavadora','Herramienta Eléctrica',
     'Herramienta Manual','Accesorio de Herramienta','Lija','Caja de Herramientas','Tornillo','Tarugo','Clavo',
     'Fijación','Bisagra','Cerradura','Candado','Herraje','Cinta Adhesiva','Guante de Trabajo',
     'Protección Personal');
-- <<< rollback:V66
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V67` y antes que el de `V65`. Los productos
reclasificados quedan con `categoria` NULL hasta el próximo scrape.

---

## `V67` — categorías de `hogar`: baños, cocinas, muebles, organización y textil

Easy vende sanitarios, grifería, muebles, organizadores, textil de cama y decoración: sin estas categorías sus
inodoros caen en `Otros` (o en `Malla`, `Mochila`), sus placares en `Otros` y sus plumones en `Puffer`. `V67` agrega 27 filas a
`categoria` (sólo datos, sin cambio de esquema); el `rubro` sale de `CategoryGroups.CATEGORIAS_HOGAR`, que a diferencia de
`CATEGORIAS_CONSTRUCCION` gana sobre `rubro_forzado` en todos los sitios salvo `tecnologia` y `oficina`.

| Familia | Categorías nuevas |
|---|---|
| Baños y cocinas | `Sanitario` (inodoro, bidet, depósito, lavatorio, columna de baño, asiento y tapa), `Grifería`, `Ducha`, `Bañera`, `Mampara`, `Vanitory`, `Bacha` (también piletas de cocina), `Accesorio de Baño` (toallero, jabonera, portacepillos, escobilla, set de baño) |
| Muebles | `Mueble` (cómoda, rack de TV, biblioteca, mesa de luz, zapatero, despensero), `Placard` (también clóset y ropero), `Cama` (también sommier y cucheta), `Colchón`, `Mesa` (también comedor y juegos de comedor), `Sillón` (también futón, puff, sitial, sofá) |
| Organización y limpieza | `Estantería` (estante, repisa, rack metálico), `Caja y Canasto` (canasto, cesto, baúl, caja organizadora), `Basurero`, `Tendedero`, `Colgador` (percha, perchero, gancho), `Artículo de Limpieza` (mopa, escoba, esponja, bolsas de residuos), `Sistema Modular` (rieles, barras, escuadras y tableros de los sistemas modulares) |
| Textil y decoración | `Espejo`, `Cortina` (también roller, persiana y barral), `Ropa de Cama` (sábana, plumón, almohada, acolchado), `Toalla`, `Decoración` (cuadro, florero, farol, vela, adornos navideños), `Bazar` (frasco, copa, jarra, vajilla) |

`Silla`, `Escritorio` y `Organización` ya existían como categorías de `oficina` y siguen ganando donde ganaban: un `Silla Comedor` de
Easy sigue siendo `Silla`, y su rubro no sale de `hogar`. Los cuatro clasificadores nuevos (`BanoCocinaClassifier`,
`MueblesClassifier`, `OrganizacionHogarClassifier`, `TextilDecoClassifier`) corren justo después de `FerreteriaClassifier` y antes de
`NutricionTempranaClassifier`; sólo matchean el sustantivo líder, y los nombres ambiguos (`toalla` deportiva, `cama` de mascota,
`mesa` de ping pong, `baúl` de moto, `cuadro` de bicicleta, `roller` de patines) tienen un veto. `caja` es prefijo de venta, así que las
reglas de caja usan el texto sin recortar. Una categoría nueva son dos cambios (keyword + migración); sin la fila, el upsert viola
`fk_productos_categoria` y el síntoma es `"0 nuevos"`.

### Rollback

```sql
-- >>> rollback:V67
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Sanitario','Grifería','Ducha','Bañera','Mampara','Vanitory','Bacha','Accesorio de Baño',
     'Mueble','Placard','Cama','Colchón','Mesa','Sillón','Estantería','Caja y Canasto','Basurero',
     'Tendedero','Colgador','Artículo de Limpieza','Sistema Modular','Espejo','Cortina','Ropa de Cama',
     'Toalla','Decoración','Bazar');
DELETE FROM categoria_stats WHERE categoria IN
    ('Sanitario','Grifería','Ducha','Bañera','Mampara','Vanitory','Bacha','Accesorio de Baño',
     'Mueble','Placard','Cama','Colchón','Mesa','Sillón','Estantería','Caja y Canasto','Basurero',
     'Tendedero','Colgador','Artículo de Limpieza','Sistema Modular','Espejo','Cortina','Ropa de Cama',
     'Toalla','Decoración','Bazar');
DELETE FROM categoria WHERE nombre IN
    ('Sanitario','Grifería','Ducha','Bañera','Mampara','Vanitory','Bacha','Accesorio de Baño',
     'Mueble','Placard','Cama','Colchón','Mesa','Sillón','Estantería','Caja y Canasto','Basurero',
     'Tendedero','Colgador','Artículo de Limpieza','Sistema Modular','Espejo','Cortina','Ropa de Cama',
     'Toalla','Decoración','Bazar');
-- <<< rollback:V67
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V68` y antes que el de `V66`. Los productos
reclasificados quedan con `categoria` NULL hasta el próximo scrape.

---

## `V68` — categorías de jardín, automotor y electrodomésticos

Easy vende parrillas, piletas, carpas, productos para mascotas, repuestos y línea blanca: sin estas categorías sus heladeras caen en `Otros`, sus piletas en `Malla`, sus fuentes de jardín en `Fuente` (la de PC) y sus plantas en `Alimentos`. `V68` agrega 50 filas a `categoria` (sólo datos, sin cambio de esquema ni del `CHECK` de `rubro`, decisión D-1 de `easy-com-ar-site`). 49 van a `CategoryGroups.CATEGORIAS_HOGAR` y `TV y Audio` a `CATEGORIAS_TECH`, así que su rubro es `tecnologia`: `RubroResolver` resuelve `tecnologia` por categoría en los sitios sin `rubro_forzado`, porque si no heredaría el `indumentaria` que el builder deja por defecto. Desde la decisión D-5 la rama cubre todo `CATEGORIAS_TECH` y no sólo esta categoría: un monitor o un reloj de un sitio mixto también es `tecnologia`.

| Familia | Categorías nuevas |
|---|---|
| Jardín | `Planta`, `Semilla`, `Tierra y Fertilizante`, `Maceta`, `Riego`, `Pulverizador`, `Cerco y Media Sombra`, `Decoración de Jardín`, `Herramienta de Jardín`, `Máquina de Jardín`, `Gazebo y Sombrilla`, `Reposera y Hamaca`, `Mueble de Exterior`, `Depósito de Jardín` |
| Parrillas | `Parrilla`, `Accesorio de Parrilla`, `Carbón y Leña` |
| Piletas | `Pileta`, `Inflable`, `Químico de Pileta`, `Accesorio de Pileta` |
| Camping | `Carpa`, `Bolsa de Dormir`, `Conservadora`, `Termo y Botella`, `Artículo de Camping` |
| Mascotas | `Alimento para Mascota`, `Cama para Mascota`, `Higiene de Mascota`, `Accesorio para Mascota` |
| Automotor | `Lubricante`, `Líquido Automotor`, `Batería de Auto`, `Escobilla de Auto`, `Limpieza de Auto`, `Accesorio de Auto`, `Herramienta de Auto`, `Seguridad Vial` |
| Electrodomésticos | `Termotanque`, `Calefón`, `Calefactor`, `Ventilador`, `Aire Acondicionado`, `Heladera`, `Lavarropas`, `Cocina y Horno`, `Campana y Extractor`, `Aspiradora`, `Pequeño Electrodoméstico` |
| TV y audio | `TV y Audio` (`tecnologia`) |

Los siete clasificadores nuevos (`PiletaClassifier`, `AutomotorClassifier`, `ParrillaClassifier`, `CampingClassifier`, `MascotasClassifier`, `JardinClassifier`, `ElectrodomesticosClassifier`) corren **antes** que `HogarClassifier`, porque una `Alfombra para Auto` o una `Fuente de Agua` necesitan ganarle a la familia que hoy las captura. Sólo matchean el sustantivo líder, y los ambiguos exigen un calificador o tienen un veto (`aceite` de oliva, `cera` depilatoria, `fuente` de PC, `tensor` de fitness, `filtro` de gabinete). `Tiempo libre` de Easy (bicicletas, fitness, juguetes) quedó para `V69`.

Como `CATEGORIAS_HOGAR` gana sobre `rubro_forzado` salvo en `tecnologia` y `oficina`, una carpa o una botella de un sitio deportivo pasan a rubro `hogar` en su próximo scrape.

### Rollback

```sql
-- >>> rollback:V68
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Planta','Semilla','Tierra y Fertilizante','Maceta','Riego','Pulverizador','Cerco y Media Sombra',
     'Decoración de Jardín','Herramienta de Jardín','Máquina de Jardín','Gazebo y Sombrilla','Reposera y Hamaca','Mueble de Exterior','Depósito de Jardín',
     'Parrilla','Accesorio de Parrilla','Carbón y Leña','Pileta','Inflable','Químico de Pileta','Accesorio de Pileta',
     'Carpa','Bolsa de Dormir','Conservadora','Termo y Botella','Artículo de Camping','Alimento para Mascota','Cama para Mascota',
     'Higiene de Mascota','Accesorio para Mascota','Lubricante','Líquido Automotor','Batería de Auto','Escobilla de Auto','Limpieza de Auto',
     'Accesorio de Auto','Herramienta de Auto','Seguridad Vial','Termotanque','Calefón','Calefactor','Ventilador',
     'Aire Acondicionado','Heladera','Lavarropas','Cocina y Horno','Campana y Extractor','Aspiradora','Pequeño Electrodoméstico',
     'TV y Audio');
DELETE FROM categoria_stats WHERE categoria IN
    ('Planta','Semilla','Tierra y Fertilizante','Maceta','Riego','Pulverizador','Cerco y Media Sombra',
     'Decoración de Jardín','Herramienta de Jardín','Máquina de Jardín','Gazebo y Sombrilla','Reposera y Hamaca','Mueble de Exterior','Depósito de Jardín',
     'Parrilla','Accesorio de Parrilla','Carbón y Leña','Pileta','Inflable','Químico de Pileta','Accesorio de Pileta',
     'Carpa','Bolsa de Dormir','Conservadora','Termo y Botella','Artículo de Camping','Alimento para Mascota','Cama para Mascota',
     'Higiene de Mascota','Accesorio para Mascota','Lubricante','Líquido Automotor','Batería de Auto','Escobilla de Auto','Limpieza de Auto',
     'Accesorio de Auto','Herramienta de Auto','Seguridad Vial','Termotanque','Calefón','Calefactor','Ventilador',
     'Aire Acondicionado','Heladera','Lavarropas','Cocina y Horno','Campana y Extractor','Aspiradora','Pequeño Electrodoméstico',
     'TV y Audio');
DELETE FROM categoria WHERE nombre IN
    ('Planta','Semilla','Tierra y Fertilizante','Maceta','Riego','Pulverizador','Cerco y Media Sombra',
     'Decoración de Jardín','Herramienta de Jardín','Máquina de Jardín','Gazebo y Sombrilla','Reposera y Hamaca','Mueble de Exterior','Depósito de Jardín',
     'Parrilla','Accesorio de Parrilla','Carbón y Leña','Pileta','Inflable','Químico de Pileta','Accesorio de Pileta',
     'Carpa','Bolsa de Dormir','Conservadora','Termo y Botella','Artículo de Camping','Alimento para Mascota','Cama para Mascota',
     'Higiene de Mascota','Accesorio para Mascota','Lubricante','Líquido Automotor','Batería de Auto','Escobilla de Auto','Limpieza de Auto',
     'Accesorio de Auto','Herramienta de Auto','Seguridad Vial','Termotanque','Calefón','Calefactor','Ventilador',
     'Aire Acondicionado','Heladera','Lavarropas','Cocina y Horno','Campana y Extractor','Aspiradora','Pequeño Electrodoméstico',
     'TV y Audio');
-- <<< rollback:V68
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V69` y antes que el de `V67`. Los productos
reclasificados quedan con `categoria` NULL hasta el próximo scrape.

---

## `V69` — rubros `deporte` y `juguetes`, y las categorías de tiempo libre

El equipamiento deportivo (bicicletas, fitness, kayaks) y los juguetes no son de ninguno de los seis rubros, y
`Pelota` y `Paleta` ya eran equipamiento que `RubroResolver` dejaba en el `indumentaria` por defecto del builder
(decisión D-6 de `easy-com-ar-site`). `chk_productos_rubro_domain` pasa de 6 a 8 valores re-listando el dominio
**completo** (sin eso se pierden `oficina`, `construccion` y `hogar`). `sitio_rubro_forzado_check` **no se toca**:
ningún sitio fuerza todavía `deporte` ni `juguetes`; el día que uno lo haga, esa ampliación es de su migración.
Entran 9 filas a `categoria`:

| Rubro | Categorías nuevas | Ya existentes que se suman al rubro |
|---|---|---|
| `deporte` | `Bicicleta`, `Monopatín`, `Repuesto de Bicicleta`, `Pesas`, `Accesorio de Fitness`, `Kayak y Bote`, `Equipamiento Deportivo` | `Pelota`, `Paleta` |
| `juguetes` | `Juguete`, `Cama Elástica` | |

El rubro sale de la categoría **sólo en los sitios sin `rubro_forzado`**, como `oficina` y `TV y Audio`: un rubro
forzado gana siempre, y `suplementos`, `construccion` y `hogar` por categoría siguen ganando antes. La ropa deportiva
(remeras, botines, medias de ciclismo) sigue en `indumentaria`. El `deporte` **dimensión** (`SportResolver`, `V59`) es
otra cosa y no cambia: la camiseta de Boca es `Remera` + `deporte='futbol'`.

Las cinco familias nuevas (`BicicletasClassifier`, `FitnessClassifier`, `CanchaClassifier`, `KayakClassifier`,
`JuguetesClassifier`) corren **antes** de `NonTextileGuard` y de las demás: el guard veta por primera palabra
(`cadena`, `aro`, `arco`, `red de`, `casco bici`) justo los nombres que ahora tienen dónde ir, y una `Caja Pedalera Sram`
no puede seguir siendo `Joystick`. Sólo matchean el sustantivo líder; los genéricos (`cadena`, `cable`, `asiento`,
`casco`, `luz`) exigen contexto de bicicleta (`shimano`, `sram`, `trek`, `ciclismo`, `mtb`…), y los ambiguos tienen veto
(`disco` SSD o de freno de auto, `barra` proteica o de sonido, `pistola de agua` de riego, `juguete para perro`).

### Rollback

```sql
-- >>> rollback:V69
UPDATE productos SET rubro = NULL WHERE rubro IN ('deporte','juguetes');
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Bicicleta','Monopatín','Repuesto de Bicicleta','Pesas','Accesorio de Fitness',
     'Kayak y Bote','Equipamiento Deportivo','Juguete','Cama Elástica');
DELETE FROM categoria_stats WHERE categoria IN
    ('Bicicleta','Monopatín','Repuesto de Bicicleta','Pesas','Accesorio de Fitness',
     'Kayak y Bote','Equipamiento Deportivo','Juguete','Cama Elástica');
DELETE FROM categoria WHERE nombre IN
    ('Bicicleta','Monopatín','Repuesto de Bicicleta','Pesas','Accesorio de Fitness',
     'Kayak y Bote','Equipamiento Deportivo','Juguete','Cama Elástica');
ALTER TABLE productos DROP CONSTRAINT chk_productos_rubro_domain;
ALTER TABLE productos
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos',
                                          'oficina', 'construccion', 'hogar'));
-- <<< rollback:V69
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V70`, antes que el de `V68`, y en cualquier
caso **antes que el de `V45`**: ése angosta el dominio a 4 valores y fallaría contra una fila `deporte` o `juguetes`; y si `V69` corriera
después, volvería a ensanchar el dominio a 6. Los productos reclasificados quedan con `categoria` y `rubro` NULL hasta el
próximo scrape (NULL se lee como `indumentaria`).

---

## `V70` — `sitio_categoria.categoria`: el mapeo curado de las hojas del sitio

`sitio_categoria.categoria` es una FK **nullable** a `categoria(nombre)` (`fk_sitio_categoria_categoria`). La clave de
`categoria` es su `nombre` TEXT, igual que en `productos.categoria` y `categoria_stats.categoria`, así que la columna se
llama `categoria` y no `categoria_id`. NULL es "esta hoja se abstiene", nunca un centinela: una hoja mezclada o sin
categoría canónica verdadera queda NULL.

El clasificador la consulta **sólo cuando el nombre se abstiene** (`CategoryClassifier.normalizarCategoria(raw, nombre,
categoriaDelArbol)`): nombre, mapeo del árbol, `raw`, alias, peso, `Otros`. El nombre siempre gana (`CODE-6`: el
clasificador sigue siendo el único dueño de la decisión), y el rubro sigue a la categoría resultante por `RubroResolver`
sin cambios. Un sitio sin mapeo (todos menos Easy) pasa `null` y se comporta exactamente igual que antes.

El mapeo es **curado a mano** a partir de la ruta de la hoja y de una muestra de nombres, sin mirar qué categoría
devolvía el clasificador: si se derivara de la moda del clasificador por hoja, el reporte de acuerdo sería circular y
los errores del clasificador se propagarían al árbol (decisión D-7 de `easy-com-ar-site`). Una hoja entra sólo si casi
todos sus productos son de esa categoría. La migración **siembra** las 304 hojas mapeadas de Easy con `INSERT ... ON
CONFLICT (sitio_key, origen_id) DO UPDATE SET categoria`, porque la tabla está vacía hasta el primer scrape; `padre_id`
queda NULL y lo completa el primer `sp_upsert_sitio_categoria`.

`sp_upsert_sitio_categoria` **no cambió**: su `ON CONFLICT` actualiza sólo `nombre` y `es_servicio`, por lo que un
re-scrape (o un renombre del nodo en VTEX) preserva `categoria`. Una hoja nueva del sitio entra con `categoria` NULL y
se abstiene hasta que alguien la mapee en una migración nueva.

La lectura va por `SitioCategoriaPort.categoriaPorOrigen(sitio)`: un `SELECT` por sitio y por lote. `NormalizerService`
sólo lo pide para los sitios que traen al menos un producto con `sitioCategoriaOrigenId`, nunca por producto. Si la
lectura falla se loguea y el sitio normaliza sin mapeo (abstiene). `renormalizarCatalogo` carga las filas de la base sin
`sitioCategoriaOrigenId`, así que le agrega la hoja con `ProductPort.origenDeCategoriaDelSitioPorUrl()`; sin eso
volvería a `Otros` todo lo que el árbol había rescatado.

### Rollback

```sql
-- >>> rollback:V70
DELETE FROM sitio_categoria WHERE sitio_key = 'easy' AND categoria IS NOT NULL AND padre_id IS NULL;
ALTER TABLE sitio_categoria DROP CONSTRAINT fk_sitio_categoria_categoria;
ALTER TABLE sitio_categoria DROP COLUMN categoria;
-- <<< rollback:V70
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V71` y antes que el de `V69`. Tiene que correr antes que los de
`V64`..`V69`, que borran filas de `categoria`: con la FK puesta, esos `DELETE` fallarían contra las hojas sembradas. El
`DELETE` de la primera línea quita sólo las hojas sembradas que ningún scrape tocó (`padre_id` NULL y con categoría;
las hojas de Easy tienen siempre un padre, así que tras el primer scrape ya no matchea nada); las filas del árbol que
un scrape sí cargó se conservan, con `categoria` perdida.

---

## `V71` — `sitio.rubro_por_defecto`: el rubro de la cola del resolver

`sitio.rubro_por_defecto` es **nullable** y tiene el mismo dominio que `rubro_forzado`
(`sitio_rubro_por_defecto_check`: `tecnologia`, `suplementos`, `oficina`, `construccion`, `hogar`). NULL es "este sitio no
declara default" y se comporta exactamente como antes. `RubroResolver` lo usa **sólo en la cola**: después de las ramas de
`oficina`, `deporte`, `juguetes` y `tecnologia` por categoría y **antes** de `rubroExistente`, porque el default del
builder (`indumentaria`) llena siempre ese argumento (mismo motivo que `D-3`). Una categoría textil, de suplementos, de
construcción o de hogar y un `rubro_forzado` ganan siempre sobre el default; no hay un `if` por sitio.

Sólo Easy lo lleva sembrado (`construccion`): de sus 1.733 filas en `Otros` y `Conjunto`, 1.221 (70 %) cuelgan de
Ferretería, Plomería, Electricidad, Construcción, Herramientas y Pinturas. El costo es aceptado: el otro ~30 % (Textil,
Organización, Jardín) recibe un rubro equivocado en vez del `indumentaria` equivocado de hoy. Un sitio nuevo con
catálogo mixto lo declara en su migración de seed. `SiteRegistry.rubroPorDefecto(sitioKey)` lo expone y `JdbcSiteSource`
lo lee con el resto de la fila; `SitiosRepository` y `ScrapeRunRepository` insertan filas de `sitio` sin la columna (NULL).

### Rollback

```sql
-- >>> rollback:V71
ALTER TABLE sitio DROP CONSTRAINT sitio_rubro_por_defecto_check;
ALTER TABLE sitio DROP COLUMN rubro_por_defecto;
-- <<< rollback:V71
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V72`, antes que el de `V70`. No toca datos de `productos`: las
filas ya clasificadas conservan su `rubro` hasta la próxima corrida, que vuelve a resolver la cola con `indumentaria`.

## `V72` — `sitio_categoria.categoria`: las hojas que `raw` resolvía mal

Sólo datos: mapea 19 hojas de Easy más, con el mismo criterio curado de `V70` y sin categorías nuevas. Hacen falta desde que `VtexPage` toma como `raw` la hoja y no el departamento: esa categoría cruda rescata filas, pero a veces por coincidencia de palabras y, además, se pierde.

- **Coincidencia de palabras:** `raw` "Depósitos y repuestos de estanque" daba `Depósito de Jardín` para repuestos de cisterna, y "Piletas y accesorios" de Desagües daba `Pileta`.
- **Pérdida al renormalizar:** `renormalizarCatalogo` usa la categoría guardada como `raw`, y un nombre de categoría suelto no siempre se reclasifica (`Fijación` volvía a `Otros`). El árbol sí se vuelve a consultar, así que una hoja mapeada es estable.

Una hoja que se resuelve mal por `raw` se arregla acá, con una migración nueva: las aplicadas son byte-frozen.

### Rollback

```sql
-- >>> rollback:V72
DELETE FROM sitio_categoria WHERE sitio_key = 'easy' AND padre_id IS NULL
    AND origen_id IN (179, 201, 218, 219, 259, 267, 270, 323, 394, 396, 400, 414, 421, 430, 461, 462, 478, 515, 532);
UPDATE sitio_categoria SET categoria = NULL WHERE sitio_key = 'easy'
    AND origen_id IN (179, 201, 218, 219, 259, 267, 270, 323, 394, 396, 400, 414, 421, 430, 461, 462, 478, 515, 532);
-- <<< rollback:V72
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V73`, antes que el de `V71`. El `DELETE` quita sólo las hojas sembradas que ningún scrape tocó (`padre_id` NULL); ninguna fila de `productos` puede apuntarles. Las filas ya clasificadas conservan su `categoria` hasta el próximo scrape.

---

## `V73` — `idx_productos_rubro_precio`: el filtro por rubro sin seq scan

`/api/data` con `rubro` cuenta y después pagina; sin índice, cada una recorría la tabla entera. La expresión del índice es **exactamente** la de `CatalogQueryRepository.construirWhere`: si una cambia, Postgres deja de usarlo sin avisar y vuelven los seq scans.

| Medido en la copia con Easy (60.931 activas) | Sin índice | Con índice |
|---|---|---|
| `COUNT` + página de 24 por `precio_asc`, 500 pasadas intercaladas por config | 72 ms | 4,4 ms |
| `UPDATE` de precio en 5.000 filas, 40 pasadas intercaladas por config | ~560 ms | ~725 ms |

El costo es de escritura: pesa 7,6 MB y `precio` pasa a estar indexado, así que un cambio de precio deja de ser un `UPDATE` HOT y toca todos los índices de `productos`. Sólo acelera la página de `precio_asc`, que es el orden por defecto; los otros órdenes ganan el `COUNT` y siguen ordenando en memoria.

### Rollback

```sql
-- >>> rollback:V73
DROP INDEX IF EXISTS idx_productos_rubro_precio;
-- <<< rollback:V73
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V74`, antes que el de `V72`. No toca datos.

---

## `V74` — categorías de gaming y coleccionables, y el seed de Hadriatica

Hadriatica (hadriatica.com) vende videojuegos, consolas, figuras, peluches y TCG sobre Tiendanube. Una sola migración, porque
las tres piezas son una unidad: sin las categorías la FK rechaza cada producto (`"0 nuevos"`), y sin el default el catálogo
sin keyword (manga, merch) caería en `indumentaria`.

- **6 filas en `categoria`**: `Videojuego` y `Consola` son de `tecnologia`; `Figura Coleccionable`, `Peluche` y `Juego de Mesa`, de `juguetes`;
  `Libro` (sub-categoría `Manga` por `SubcategoryResolver`), del rubro nuevo `libros` (`CategoryGroups`). Un libro no es un juguete: por eso rubro propio.
- **`chk_productos_rubro_domain`** pasa de 8 a 9 valores (`libros`), re-listando el dominio **completo**. `Peluche` sale de `Juguete`: los peluches de otros sitios cambian de categoría en el próximo scrape o renormalización.
- **`sitio_rubro_por_defecto_check`** pasa a aceptar `juguetes`, re-listando el dominio **completo** (`tecnologia`, `suplementos`, `oficina`,
  `construccion`, `hogar`, `juguetes`); `sitio_rubro_forzado_check` **no se toca** (Hadriatica es mixto: no fuerza rubro).
- **Seed** `('Hadriatica', 'hadriatica', 'tiendanube', false, NULL, 'config')` con `rubro_por_defecto = 'juguetes'`. Revende marcas de
  terceros: sin `monomarca` ni fila en `marca`. La URL y `max_paginas=520` viven en `config.properties`.

### Rollback

```sql
-- >>> rollback:V74
UPDATE productos SET rubro = NULL WHERE rubro = 'libros';
ALTER TABLE productos DROP CONSTRAINT chk_productos_rubro_domain;
ALTER TABLE productos
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos',
                                          'oficina', 'construccion', 'hogar',
                                          'deporte', 'juguetes'));
DELETE FROM sitio s WHERE s.sitio_key = 'hadriatica'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
UPDATE sitio SET rubro_por_defecto = NULL WHERE rubro_por_defecto = 'juguetes';
ALTER TABLE sitio DROP CONSTRAINT sitio_rubro_por_defecto_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_rubro_por_defecto_check
    CHECK (rubro_por_defecto IS NULL
           OR rubro_por_defecto IN ('tecnologia','suplementos','oficina','construccion','hogar'));
UPDATE productos SET categoria = NULL WHERE categoria IN
    ('Videojuego','Consola','Figura Coleccionable','Peluche','Juego de Mesa','Libro');
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN
    ('Videojuego','Consola','Figura Coleccionable','Peluche','Juego de Mesa','Libro');
DELETE FROM categoria_stats WHERE categoria IN
    ('Videojuego','Consola','Figura Coleccionable','Peluche','Juego de Mesa','Libro');
DELETE FROM categoria WHERE nombre IN
    ('Videojuego','Consola','Figura Coleccionable','Peluche','Juego de Mesa','Libro');
-- <<< rollback:V74
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V75`, antes que el de `V73`. Con productos ya scrapeados no borra el
sitio (esas filas lo referencian), pero sí le quita el default `juguetes` para poder angostar el dominio; los productos reclasificados
quedan con `categoria` NULL hasta el próximo scrape.

---

## `V75` — seed de Dellorean

Dellorean (dellorean.com.ar) es un Tiendanube clásico que vende de todo un poco: escritorios eléctricos y sillas,
cámaras, cargadores, auriculares, cafeteras, gazebos. Sólo seed: `'tiendanube'` ya era una `plataforma` válida. Es
un sitio mixto, así que `rubro_forzado` queda en NULL y `RubroResolver` decide por categoría; la cola que ninguna
categoría resuelve cae en `rubro_por_defecto = 'tecnologia'` (`V71`).

### Rollback

```sql
-- >>> rollback:V75
DELETE FROM sitio s WHERE s.sitio_key = 'dellorean'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V75
```

En una cadena de rollbacks corre después del de `V76` y antes que el de `V74`. Con productos ya scrapeados
no borra nada: esas filas referencian el sitio.

---

## `V76` — plataforma `hadriatica`

Hadriatica sigue siendo Tiendanube, pero con page propia (`HadriaticaPage`): su
listado llega renderizado del server, así que se saltea el scroll + 1 s de
espera por página de la base (~2,8 s × ~450 páginas). El dominio de
`sitio_plataforma_check` pasa de 16 a 17 valores re-listando el **completo** de
`V46` más `hadriatica`, y la fila sembrada por `V74` pasa de `tiendanube` a
`hadriatica`. Su rollback va antes que el de `V46` y el de `V44`: sin él, la
fila de Hadriatica rechaza el CHECK angosto.

### Rollback

```sql
-- >>> rollback:V76
UPDATE sitio SET plataforma = 'tiendanube' WHERE sitio_key = 'hadriatica';
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco'));
-- <<< rollback:V76
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V77`, antes que el de `V75`.

---

## `V77` — seed de El Mundo del Juguete

El Mundo del Juguete (elmundodeljuguete.com.ar) es una tienda VTEX de juguetes (~8.300 productos con stock) con una cola
que no es juguete: blanquería, calzado, marroquinería y bazar. Sólo seed: `'vtex'` ya era una `plataforma` válida y
`'juguetes'` ya es un `rubro_por_defecto` válido (`V74`). `rubro_forzado` queda en NULL y `RubroResolver` decide por
categoría; la cola que ninguna categoría resuelve cae en `rubro_por_defecto = 'juguetes'`. El `nombre` es
`Elmundodeljuguete`, el que arma `ScraperFactory` desde la clave de `config.properties`: `sp_upsert_sitio_categoria` y el
upsert de productos buscan el sitio por ese `nombre`.

### Rollback

```sql
-- >>> rollback:V77
DELETE FROM sitio s WHERE s.sitio_key = 'elmundodeljuguete'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V77
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V78`, antes que el de `V76` (plataforma `hadriatica`). Con productos ya
scrapeados no borra nada: esas filas referencian el sitio. Si borra, el `ON DELETE CASCADE` de `sitio_categoria` se lleva el árbol.

---

## `V78` — `sitio_categoria.categoria`: las hojas de El Mundo del Juguete

Sólo datos, con el criterio curado de `V70`: 66 de las 99 hojas del árbol (`/api/catalog_system/pub/category/tree/3`), cada
una a una fila **existente** de `categoria`, sin categorías nuevas (`Juguete` 40, `Juego de Mesa` 6, `Monopatín` 3,
`Bicicleta` 2 y una cada una `Peluche`, `Libro`, `Pelota`, `Mochila`, `Bolso`, `Zapatilla`, `Pantufla`, `Ropa de Cama`,
`Equipamiento Deportivo`, `Consola`, `Auricular`, `Mouse`, `Teclado`, `Joystick`, `Silla`). Los rompecabezas son `Juguete`, no
`Juego de Mesa`, porque así los clasifica el nombre. Las 30 hojas mixtas o sin categoría canónica quedan sin mapear (se
abstienen; las mapea `V79`) y las de gift card y `Bolsas` no se mapean porque `VtexPage` las excluye del scrape
(`ServicioPorNombreDeCategoria`).

### Rollback

```sql
-- >>> rollback:V78
DELETE FROM sitio_categoria WHERE sitio_key = 'elmundodeljuguete' AND padre_id IS NULL AND categoria IS NOT NULL;
UPDATE sitio_categoria SET categoria = NULL WHERE sitio_key = 'elmundodeljuguete';
-- <<< rollback:V78
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V79`, antes que el de `V77`. El orden
importa: `V79` mapea nodos de primer nivel (`Outlet`, `Pilas`, `Combos`, `Muebles y Bazar`), que tienen `padre_id` NULL aunque
un scrape los haya cargado, y este `DELETE` se los llevaría si todavía tuvieran categoría. El `DELETE` quita sólo las hojas
sembradas que ningún scrape tocó (`padre_id` NULL y con categoría); las que un scrape ya cargó conservan el nodo y pierden
`categoria`. Ninguna fila de `productos` puede apuntarles por esa vía antes del primer scrape, y las ya clasificadas
conservan su `categoria` hasta el próximo.

---

## `V79` — `sitio_categoria.categoria`: las 30 hojas restantes de El Mundo del Juguete

Sólo datos, mismo criterio que `V78`: las 30 hojas que `V78` dejó sin mapear, cada una a una fila **existente** de
`categoria`. Curado con la ruta de la hoja y los nombres del primer scrape completo (2026-11-09). Con `V78`, quedan sin fila
sólo las gift cards y `Bolsas`, que `VtexPage` excluye.

| Categoría | Hojas |
|---|---|
| `Juguete` | Indumentaria y Disfraces (de Disfraces y Accesorios), De Paseo, Playa (de Inflables y Piletas), Baño y Cuidado, Outlet |
| `Otros` | Pilas, Pilas y Baterías, Combos, Cartucheras, Útiles Escolares, Accesorios de Viaje |
| `Mueble` | Cunas, Sillas y Mecedores; Muebles y Bazar |
| `Equipamiento Deportivo` | de Precisión, Individuales |
| `Termo y Botella` | Botellas, Vasos y Tuppers; Vasos y Termos |
| Una cada una | `Conservadora` (Luncheras), `Cámara` (Baby Call), `Monopatín` (Rollers y Patines), `Inflable`, `Mueble de Exterior`, `Carpa`, `Pileta`, `Accesorio de Pileta`, `Artículo de Camping` (colchones inflables), `Organización`, `Bazar` (alimentación de bebé), `Bolso` (bolsos maternales) |

- **`Otros` explícito:** esas seis hojas no tienen categoría canónica en ningún sitio (las cartucheras y las pilas de otros
  sitios también caen en `Otros`). La fila deja escrito que se revisaron; el resultado es el mismo que abstenerse.
- **Las mezcladas que van a `Juguete`:** en este sitio una hoja de juguetes le gana al nombre. Outlet y Disfraces son casi
  todo juguete. En Baño y Cuidado la mitad son juguetes de baño y la otra mitad artículos de cuidado (cepillos, manicura,
  reductor de inodoro), que también pasan a `Juguete`: hoy ya estaban mal clasificados (`Cable`, `Conjunto`, `Otros`).

### Rollback

```sql
-- >>> rollback:V79
UPDATE sitio_categoria SET categoria = NULL
 WHERE sitio_key = 'elmundodeljuguete'
   AND origen_id IN (41, 42, 63, 65, 74, 79, 98, 99, 109, 112, 116, 119, 129, 132, 133, 134,
                     135, 136, 137, 138, 144, 145, 146, 147, 153, 156, 157, 160, 161, 166);
-- <<< rollback:V79
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V80` y antes que el de `V78`. No borra nodos: cuatro de estas
hojas son de primer nivel y tienen `padre_id` NULL aunque un scrape las haya cargado, así que el criterio de `V78` no sirve
para distinguirlas. Una fila sembrada que nadie scrapeó queda con `categoria` NULL, el mismo estado que un nodo sin mapear.

---

## `V80` — El Mundo del Juguete: todo es `infantil`

`NormalizerService` ahora resuelve `genero = 'infantil'` para todo producto de El Mundo del Juguete, sin pasar por
`GenderResolver`: una juguetería le vende a chicos. Antes, sus mochilas, pantuflas y vestidos de muñeca quedaban con
`genero` vacío (o `mujer`/`hombre` por el nombre: "Barbie … Falda", "Iron Man") y llenaban los picks de adultos, porque
`EligibilityPolicy` sólo descarta `infantil` (dev, 2026-11-10: 494 de las 969 filas de `Mochila` en indumentaria). `V80`
alinea las filas ya guardadas en vez de esperar al próximo scrape, que sigue siendo la fuente de verdad.

- **Todas las filas del sitio**, activas o no, cualquiera sea su `genero` previo.
- **Una sentencia, idempotente:** una fila tratada ya es `infantil` y deja de cumplir su `WHERE`.
- **Nunca una fila bloqueada a mano** (`bloqueado_por`, `V3`).

### Rollback

```sql
-- >>> rollback:V80
-- No-op a propósito: genero es un derivado y cada scrape lo recalcula. El rollback real es revertir la regla
-- de NormalizerService; el próximo scrape vuelve a resolver con GenderResolver.
SELECT 1;
-- <<< rollback:V80
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V81` y antes que el de `V79`.

---

## `V81` — señales de nombre infantiles sin talle

`GenderResolver` ahora reconoce palabras enteras que no son un talle pero delatan un producto de chicos: `juvenil`/`juveniles`,
`escolar`/`escolares`, la marca infantil `Footy` y una lista corta de personajes que sólo venden a chicos (`minnie`,
`mickey`, `paw patrol`, `peppa`, `frozen`, `toy story`). Las zapatillas Footy, las Crocs Frozen y las mochilas Disney
quedaban con `genero` vacío o de adulto y llenaban los picks (dev, 2026-11-10: 236 filas activas). `V81` alinea las filas
guardadas; el próximo scrape sigue siendo la fuente de verdad.

- **Mismo criterio que el resolver:** nombre sin acentos, puntuación como espacio, palabra entera.
- **`Footy` vale en cualquier rubro; el resto sólo en indumentaria** (rubro NULL/vacío cuenta como indumentaria): "escolar"
  es también papelería y "Peppa Pig" también es un juguete para mascotas.
- **Fuera a propósito:** `Marvel`, `Spider-Man`, `Disney`, `Hello Kitty`, `Stitch`, `Barbie`. Medidos en dev, matchean
  colaboraciones de adulto (Ojotas adidas Marvel Spider-Man, Zapatillas adidas originals Disney), coleccionables de
  Hadriatica y cuero Dr. Martens "stitch".
- **Nunca una fila bloqueada a mano** (`bloqueado_por`, `V3`); activas o no; idempotente.

### Rollback

```sql
-- >>> rollback:V81
-- No-op a propósito: genero es un derivado y cada scrape lo recalcula. El rollback real es revertir la regla
-- de GenderResolver; el próximo scrape vuelve a resolver sin estas señales.
SELECT 1;
-- <<< rollback:V81
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V82` y antes que el de `V80`.

---

## `V82` — categoría `Combo de Actualización`

Un kit "Kit Mother ASUS PRIME A520M-K + Procesador AMD Ryzen 5 5500 + Wraith Stealth Cooler" o "COMBO AMD RYZEN 7
5700X+B550+16GB" son dos piezas vendidas como una. Caían en `Motherboard` (86 filas activas en dev, 2026-11-10), `CPU` (16)
o `Cooler` (5) según qué sustantivo líder ganara: inflaban las medianas de esas piezas (Motherboard 294.999 → 263.830,
CPU 497.013 → 487.300 de mediana) y el armador de PCs podía ver un kit como una pieza. `TechClassifier` ahora los manda a
`Combo de Actualización` (rubro `tecnologia`), y `V82` hace las dos cosas que una categoría nueva exige:

- **El `INSERT` en `categoria`.** Sin la fila, `fk_productos_categoria` (`V13`) rechaza el upsert de todo kit, y como
  `ProductRepository` se traga los errores SQL el síntoma es `"0 nuevos"` en una corrida sana.
  `CategoriaLookupTableTest` exige que la tabla y `CategoryGroups.canonicalCategories()` sean el mismo conjunto.
- **La realineación** de las filas guardadas (151 en dev, activas o no) con la misma regla que el clasificador: marca de
  paquete (`combo`, `kit` o un `+`) **y** señal de CPU **y** señal de motherboard (`mother`, `motherboard`, `placa madre`,
  `mainboard`, `mobo` o un chipset: `a520`, `b550`, `b650`, `h610`, `z890`…), sin `pc gamer`-like ni `gabinete`. Las PCs
  completas (`PC`, `Mini PC`) y las filas bloqueadas a mano (`V3`) no se tocan. Idempotente.
- **Fuera a propósito:** "Combo Ryzen 5 8400f & Cooler Jiushark" (CPU + cooler, sin motherboard) sigue en `Cooler`: es un kit
  de CPU, no una actualización. Y un CPU con su cooler de fábrica ("Procesador … + Wraith Stealth Cooler") sigue en `CPU`.
- **El armador de PCs no la elige:** `PcBuilder` arma los pools por `categoria` explícita (`CPU`, `Motherboard`, …), así que
  `Combo de Actualización` nunca entra a un slot.

### Rollback

```sql
-- >>> rollback:V82
UPDATE productos SET categoria = 'Motherboard' WHERE categoria = 'Combo de Actualización';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Combo de Actualización';
DELETE FROM categoria_stats WHERE categoria = 'Combo de Actualización';
DELETE FROM categoria WHERE nombre = 'Combo de Actualización';
-- <<< rollback:V82
```

**El orden es obligatorio**: `productos.categoria` (`V13`), `sitio_categoria.categoria` y `categoria_stats.categoria` (`V16`)
tienen FK a `categoria`. El destino del `UPDATE` es `'Motherboard'` porque es donde caían 86 de los 107 kits activos; los
otros vuelven ahí en vez de a su categoría exacta, y el próximo scrape los reclasifica con el clasificador que quede.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V83` y antes que el de `V81`.

---

## `V83` — los shorts de baño son `Malla`

`IndumentariaClassifier` ahora archiva los shorts y boxers de baño como `Malla`: `swim short`, `swim trunk`,
`short(s)`/`boxer(s)`/`bermuda(s) de baño` y `trajes de baño` (plural; `KW_MALLA` sólo tenía el singular). Antes "Swim Short
Walker Black" (Harvey) caía en `Short` porque `short` es sustantivo líder, y "Trajes de Baño adidas BÓXERS SOLID SWIM" en
`Calzoncillos` por `boxer`; la regla corre antes que ambos. `V83` alinea las filas guardadas (22 en dev, 2026-11-10) en vez
de esperar al próximo scrape, que sigue siendo la fuente de verdad.

- **Mismo criterio que el clasificador:** nombre sin acentos y en minúsculas, con alguna de esas frases y ninguna de las
  palabras de medida que delatan la malla metálica de Easy (` mts`, ` cm `, ` mm `, ` m2`, ` lts`, ` kg `, ` grs`).
- **Sólo las categorías de origen** `Short`, `Calzoncillos` y `Bermuda`; nunca una fila bloqueada a mano (`V3`); idempotente.
- **Los artículos de baño de Easy** ("Set de Accesorios de Baño", "Cortina de Baño") no son ropa y no se tocan.

### Rollback

```sql
-- >>> rollback:V83
-- No-op a propósito: categoria es un derivado y cada scrape la recalcula. El rollback real es revertir la regla de
-- IndumentariaClassifier; no se puede reconstruir qué filas eran Short y cuáles ya eran Malla antes de la migración.
SELECT 1;
-- <<< rollback:V83
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V84` y antes que el de `V82`.

---

## `V84` — categoría `Bombacha`

`tanga` estaba en `KW_CALZONCILLO`, así que una tanga de mujer terminaba en `Calzoncillos` (ropa interior de hombre).
`IndumentariaClassifier` ahora chequea `KW_BOMBACHA` (`bombacha`, `panty`, `panties`, `culotte`, `colaless`, `cola less`,
`vedetina`, `tanga`) antes que `Calzoncillos`, salvo que aparezca una palabra de `KW_BOMBACHA_VETO` (traje de baño,
pantalón/jean/bermuda/short, bombacha gaucha). `V84` hace las dos cosas que una categoría nueva exige:

- **El `INSERT` en `categoria`.** Sin la fila, `fk_productos_categoria` (`V13`) rechaza el upsert y el síntoma es `"0 nuevos"`.
  `CategoriaLookupTableTest` exige que la tabla y `CategoryGroups.canonicalCategories()` sean el mismo conjunto.
- **La realineación** de las filas guardadas en `Calzoncillos` u `Otros` (sólo indumentaria, nunca una fila bloqueada a mano,
  `V3`) con la misma regla, y `genero = 'mujer'` para las que quedan en `Bombacha` sin señal masculina en el nombre ni `infantil`.

### Rollback

```sql
-- >>> rollback:V84
UPDATE productos SET categoria = 'Calzoncillos' WHERE categoria = 'Bombacha';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Bombacha';
DELETE FROM categoria_stats WHERE categoria = 'Bombacha';
DELETE FROM categoria WHERE nombre = 'Bombacha';
-- <<< rollback:V84
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Las filas vuelven a
`Calzoncillos` porque es de donde salían las tangas; las que venían de `Otros` las reclasifica el próximo scrape. El
`genero = 'mujer'` que puso la migración no se revierte: es un derivado y cada scrape lo recalcula.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V85` y antes que el de `V83`.

---

## `V85` — deporte `snowboard`

Burton Argentina y DC Shoes venden equipo de nieve. `SportTaxonomy` lista `snowboard` (`snowboard`, `snowboards`,
`snowboarding`, `snow`, `ski`, `skis`, `esqui`, `anon`) justo después de `futbol` y **antes** de `natacion`: las antiparras de
nieve de Burton se llaman "Lentes Para Antiparras Anon M5" y `antiparra` es palabra de natación, así que el orden es lo que
las saca de ahí. `V85` inserta la fila en `deporte` y realinea las filas sin deporte **o ya en `natacion`** que nombran esas
palabras (rubro indumentaria o deporte, nunca `Botines`, nunca una fila bloqueada a mano). Una fila con otro deporte lo conserva.

### Rollback

```sql
-- >>> rollback:V85
UPDATE productos SET deporte = NULL WHERE deporte = 'snowboard';
DELETE FROM deporte WHERE codigo = 'snowboard';
-- <<< rollback:V85
```

`productos.deporte` tiene FK a `deporte`, por eso el `UPDATE` va primero. Las antiparras que `V85` sacó de `natacion` quedan
sin deporte (no se puede reconstruir cuáles lo eran); el próximo scrape las vuelve a resolver con la taxonomía que quede.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V86` y antes que el de `V84`.

---

## `V86` — seed de cuatro tiendas de marca propia

Oneplaceworld, Burtonargentina, Kingofthekongo (Tiendanube) y Equus (VTEX). Sólo seed: las dos plataformas ya existen.
`rubro_forzado` queda `NULL` (decide `RubroResolver` por categoría), `monomarca = true` y la fila en `marca` va en la misma
migración (`marca = sitio.nombre`, `V52`). Equus además fija `genero = 'hombre'` en `NormalizerService`, sin dato en la base.

### Rollback

```sql
-- >>> rollback:V86
DELETE FROM sitio WHERE sitio_key IN ('oneplaceworld', 'burtonargentina', 'kingofthekongo', 'equus');
DELETE FROM marca WHERE nombre IN ('Oneplaceworld', 'Burtonargentina', 'Kingofthekongo', 'Equus');
-- <<< rollback:V86
```

Si ya hay productos de esos sitios, `fk_productos_marca` frena el segundo `DELETE`: borrá antes sus filas de `productos`.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V87` y antes que el de `V85`.

---

## `V87` — plataforma `kevingston`

Kevingston es PHP propio (no VTEX): `POST /api/v1/products`, 36 por página, 1577 productos (2026-11-10). `KevingstonPage` lo lee,
así que necesita valor de plataforma propio: `sitio_plataforma_check` (CHECK, no tabla, como `V6`) pasa a 18 valores
y la fila de Kevingston se siembra `monomarca` con su `marca`. Las otras copias del vocabulario viajan en el mismo commit:
`SitiosRepository.PLATAFORMAS_VALIDAS`, `ScraperFactory.PAGINAS`, `PlatformVocabularySyncTest` (puntero) y
`SitioSeedSyncTest`.

### Rollback

```sql
-- >>> rollback:V87
DELETE FROM sitio WHERE sitio_key = 'kevingston';
DELETE FROM marca WHERE nombre = 'Kevingston';
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco','hadriatica'));
-- <<< rollback:V87
```

El orden es obligatorio: mientras la fila `kevingston` viva, el CHECK angosto la rechaza. Si ya hay productos del sitio,
`fk_productos_marca` frena el `DELETE` de `marca`: borrá antes sus filas de `productos`.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V88` y antes que el de `V86`.

---

## `V88` — categorías `Top` y `Top Deportivo`

`KW_MUSCULOSA` contenía `" top "`, `top deportivo`, `sports bra` y `corpino deportivo`: 367 filas activas de `Musculosa` eran tops
deportivos, tops de vestir, un juguete y hasta un inyector de sellante. `IndumentariaClassifier` ahora los parte en tres: `Top
Deportivo` (`KW_TOP_DEPORTIVO`, o un top pelado con señal o marca deportiva), `Corpino` (un top pelado con encaje, lencería,
puntilla, interior o bralette) y `Top` (cualquier otro top pelado, y `croptop`/`crop top` en `AccesoriosClassifier`).
`Musculosa` conserva `musculosa`, `tank top`, `camiseta de tirantes` y `sin mangas`; el sustantivo líder manda ("Top Under
Armour Halo Run Tank" es un top, "Tank Top" es una musculosa, "Top Cuello Alto" es una remera). Además
`CanchaClassifier` manda a `Accesorio Deportivo` todo nombre que arranca con `canillera(s)` (caían en `Otros`, `Botines`,
`Calzoncillos`, `Medias` y `Sneaker`) y `BicicletasClassifier` manda `inyector de sellante` y `sellante … tubeless` a
`Repuesto de Bicicleta`. `V88` hace las dos cosas que una categoría nueva exige:

- **El `INSERT` en `categoria`** de `Top` y `Top Deportivo`. Sin las filas, `fk_productos_categoria` (`V13`) rechaza el upsert y
  el síntoma es `"0 nuevos"`. `CategoriaLookupTableTest` exige que la tabla y `CategoryGroups.canonicalCategories()` sean el mismo conjunto.
- **La realineación** de las filas guardadas con la misma regla que el clasificador (sólo `bloqueado_por IS NULL`, sólo
  indumentaria; el inyector además pasa a `rubro = 'deporte'`, donde viven las categorías de bicicleta). Idempotente.
- **El género** de `Top` y `Top Deportivo` pasa a `mujer` (están en `GenderResolver.FEMININE_CODED_CATEGORIES`: un top pelado
  es de mujer), salvo una señal explícita de hombre en el nombre o una fila `infantil`, igual que `Bombacha` en `V84`. El
  rollback no restaura el género anterior: no se guardó.

### Rollback

```sql
-- >>> rollback:V88
UPDATE productos SET categoria = 'Musculosa' WHERE categoria IN ('Top', 'Top Deportivo');
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN ('Top', 'Top Deportivo');
DELETE FROM categoria_stats WHERE categoria IN ('Top', 'Top Deportivo');
DELETE FROM categoria WHERE nombre IN ('Top', 'Top Deportivo');
-- <<< rollback:V88
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Las filas vuelven a
`Musculosa` porque es de donde salían; los tops que `V88` mandó a `Corpino`, las canilleras y el inyector no se revierten (no se
puede reconstruir de dónde venía cada una): el próximo scrape con el clasificador que quede las vuelve a resolver.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V89` y antes que el de `V87`.

---

## `V89` — índice `idx_productos_marca_precio`

`/api/data` gana un modo por cursor (`?cursor=`, claves `(precio, url)`, sin `OFFSET` ni `COUNT`) para que una marca muestre
TODOS sus productos sin que la página N cueste más que la 1. El filtro de marca es `lower(coalesce(marca,'')) = ?` y ningún índice
lo cubría: cada página, la primera o la 4900, hacía un `Seq Scan` de las ~87 mil filas activas (~34 ms medidos en una copia
de la base de dev, 2026-11-10). `V89` agrega el índice parcial `(lower(coalesce(marca,'')), precio, url) WHERE activo` (misma
forma que `idx_productos_rubro_precio`, `V73`). Una sola marca se filtra ahora con igualdad simple y no con `= ANY(?)`: sólo
esa forma deja que el índice entregue las filas ya ordenadas, y la página pasa a ser un rango de índice (0,17 ms, primera
página y página profunda por igual, `Index Scan` / `Index Scan Backward`). Con varias marcas sigue `= ANY(?)`.

### Rollback

```sql
-- >>> rollback:V89
DROP INDEX IF EXISTS idx_productos_marca_precio;
-- <<< rollback:V89
```

Es sólo un índice: borrarlo no cambia ningún resultado, sólo vuelve al `Seq Scan` por página. Ya no es el bloque más nuevo: en una cadena
de rollbacks corre después del de `V90` y antes que el de `V88`.

---

## `V90` — rubro `perfumeria`

> Desde `V112` el rubro se llama `belleza`; este bloque queda como registro de lo que `V90` hizo.

`Perfume` pasa a tener rubro propio. `chk_productos_rubro_domain` (CHECK, no tabla, como `V6`) se re-lista completo con el valor
nuevo (10 valores). Las otras copias del vocabulario viajan en el mismo commit: `CategoryGroups.esCategoriaPerfumeria`,
`RubroResolver` (rama justo después de los rubros forzados `tecnologia`/`oficina`, que siguen ganando), `frontend/src/lib/rubros.js`
y el color de `PicksPanel.jsx`. `V90` además alinea las filas guardadas, porque `POST /api/ml/renormalizar` NO persiste `rubro`
(sólo `categoria`, `marca`, `genero`, talles y `sub_categoria`): `categoria = 'Perfume'`, sin `bloqueado_por`, de sitios que no estén
forzados a `tecnologia`/`oficina`, y con un nombre que diga fragancia (gemelo SQL de `KW_PERFUME`). Hay `Perfume` guardados que son
juguetes (`Base-X Splash`) o tejas (`Teja Colonial`): `KW_PERFUME` ya no matchea `splash` pelado ni `colonia` como subcadena, pero esas
filas conservan su categoría hasta el próximo scrape del sitio, y hasta entonces el `UPDATE` las deja en su rubro. Idempotente.

### Rollback

```sql
-- >>> rollback:V90
UPDATE productos p SET rubro = COALESCE((SELECT s.rubro_por_defecto FROM sitio s WHERE s.nombre = p.sitio), 'indumentaria')
 WHERE p.rubro = 'perfumeria';
ALTER TABLE productos DROP CONSTRAINT chk_productos_rubro_domain;
ALTER TABLE productos
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos',
                                          'oficina', 'construccion', 'hogar',
                                          'deporte', 'juguetes', 'libros'));
-- <<< rollback:V90
```

**El orden es obligatorio**: mientras haya filas `perfumeria`, el CHECK angosto las rechaza. Las filas vuelven al `rubro_por_defecto` de su sitio
(`juguetes` en Elmundodeljuguete, `construccion` en Easy) o a `indumentaria` si no tiene: no se guardó el rubro anterior, así que
es lo que `RubroResolver` habría devuelto; el próximo scrape las re-resuelve.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V91` y antes que el de `V89`.

---

## `V91` — plataforma `magento` y seed de Las Pepas

Las Pepas (`laspepas.com.ar`) es moda de mujer sobre Magento 2, la primera tienda de esa plataforma. `MagentoPage` lee su listado
renderizado en el server (12 tarjetas por página, `?p=N`), así que necesita valor de plataforma propio: `sitio_plataforma_check`
(CHECK, no tabla, como `V6`) pasa a 19 valores y la fila se siembra `monomarca` (marca propia) con su `marca`, sin `rubro_forzado`
(la tienda también vende perfume, `V90`). Las otras copias del vocabulario viajan en el mismo commit:
`SitiosRepository.PLATAFORMAS_VALIDAS`, `ScraperFactory.PAGINAS`, `PlatformVocabularySyncTest` (puntero) y `SitioSeedSyncTest`.

### Rollback

```sql
-- >>> rollback:V91
DELETE FROM sitio WHERE sitio_key = 'laspepas';
DELETE FROM marca WHERE nombre = 'Laspepas';
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco','hadriatica','kevingston'));
-- <<< rollback:V91
```

El orden es obligatorio: mientras la fila `laspepas` viva, el CHECK angosto la rechaza. Si ya hay productos del sitio,
`fk_productos_marca` frena el `DELETE` de `marca`: borrá antes sus filas de `productos`.

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V92` y antes que el de `V90`.

---

## `V92` — categoría `Bijouterie` y perfumes de auto

Las Pepas dejó 144 filas en `Otros` (aros, collares, chokers, anillos, broches, blusas, tapados...). Las de ropa entran a categorías
que ya existían por **sustantivo líder** (`Blusa` → `Camisa`; `Tapado`/`Trench`/`Parka`/`Kimono` → `Campera`; `Babucha` → `Pantalón`;
`Enteriza` → `Enterito`; `Chatita`/`Guillermina de` → `Zapato`; `Capucha`/`Pañuelo` → `Bufanda`): sólo si el nombre arranca con la
palabra, así que `Remera con Aros` sigue siendo `Remera`. La bijouterie no tenía categoría, así que `V92` hace las dos cosas que una
categoría nueva exige: el `INSERT` de `Bijouterie` en `categoria` (sin la fila, `fk_productos_categoria` rechaza el upsert y el
síntoma es `"0 nuevos"`) y su keyword (`KW_BIJOUTERIE_LIDER`). Además `Perfume para Auto ...` (un aromatizante) deja `Perfume`: va a
`Limpieza de Auto`, como `aromatizante`, y a rubro `hogar`; el `UPDATE` sólo toca nombres que arrancan con esa frase y filas sin
bloqueo. Las filas de `Otros` de la bijouterie las pasa `POST /api/ml/renormalizar` (el rubro ya era `indumentaria`).

### Rollback

```sql
-- >>> rollback:V92
UPDATE productos SET categoria = 'Perfume', rubro = 'perfumeria'
 WHERE categoria = 'Limpieza de Auto'
   AND (' ' || lower(translate(nombre, 'áéíóúüñÁÉÍÓÚÜÑ', 'aeiouunAEIOUUN')) || ' ')
        ~ '^ (perfume para auto|perfumes para auto|perfume de auto|perfume auto )';
UPDATE productos SET categoria = 'Otros' WHERE categoria = 'Bijouterie';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Bijouterie';
DELETE FROM categoria_stats WHERE categoria = 'Bijouterie';
DELETE FROM categoria WHERE nombre = 'Bijouterie';
-- <<< rollback:V92
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Los perfumes de auto vuelven a
`Perfume`/`perfumeria` (el estado que dejaba `V90`); los de `V92` que ya eran `Limpieza de Auto` por `aromatizante` no entran porque
el nombre no empieza con esa frase. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V93` y antes que el de `V91`.

---

## `V93` — categorías `Desodorante` y `Llavero`

Dos categorías nuevas, cada una con sus **dos** cambios (keyword + `INSERT` en `categoria`; sin la fila, `fk_productos_categoria` rechaza el
upsert y el síntoma es `"0 nuevos"`). `Desodorante` (`KW_DESODORANTE`: `desodorante `, `antitranspirante`) se chequea **antes** que
`KW_PERFUME` en `AccesoriosClassifier`, así que "Desodorante ... fragancia X" es desodorante; entra a `CATEGORIAS_PERFUMERIA` y su rubro es
`perfumeria`. `Llavero` (`KW_LLAVERO`: `llavero`, `keychain`) se chequea en `CategoryClassifier` antes que las familias de tiempo libre
(Figura Coleccionable, Juguete, Peluche) y antes de `NonTextileGuard`; un nombre que **arranca** con mochila/bolso/cartera/riñonera sigue
siendo ese bolso. `Llavero` está en el canon pero en ningún grupo de rubro: el rubro lo da el sitio (Hadriatica `juguetes`, Kevingston
`indumentaria`). Además `pin`/`pins` entran a `KW_BIJOUTERIE_LIDER` (sólo líder: "Cable 24 pin" no).

El `UPDATE` mueve las `Perfume` no bloqueadas con `desodorante`/`antitranspirante` a `Desodorante`/`perfumeria` (el rubro se escribe acá porque
`renormalizar` no lo persiste). Un segundo `UPDATE` realinea las `Perfume` **sin ninguna palabra de fragancia** (`perfume`, `colonia`,
`eau de toilette`, `eau de parfum`, `fragancia`, `body splash`, `body mist`, `scent`): `antiparra` → `Lentes`; `inflable`/`tobogan`/`bracitos`
→ `Inflable`; el resto de `juguetes` → `Juguete`; lo demás → `Otros`. No toca el rubro. Las `Otros` de llavero las pasa
`POST /api/ml/renormalizar` (el rubro ya era correcto). Canon 279.

### Rollback

```sql
-- >>> rollback:V93
UPDATE productos SET categoria = 'Perfume' WHERE categoria = 'Desodorante';
UPDATE productos SET categoria = 'Otros' WHERE categoria = 'Llavero';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN ('Desodorante', 'Llavero');
DELETE FROM categoria_stats WHERE categoria IN ('Desodorante', 'Llavero');
DELETE FROM categoria WHERE nombre IN ('Desodorante', 'Llavero');
-- <<< rollback:V93
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). El realineo de las `Perfume` sin
fragancia no se revierte: no se guardó la categoría anterior y esas filas nunca fueron perfumes. Los desodorantes vuelven a `Perfume` con
rubro `perfumeria`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V94` y antes que el de `V92`.

---

## `V94` — categorías `Vincha`, `Bandana` y `Traje Deportivo`; Funko y LEGO

Tres categorías nuevas de indumentaria, cada una con sus **dos** cambios (keyword + `INSERT` en `categoria`). `vincha` y `bandana` salen de
`KW_GORRA` a `KW_VINCHA` / `KW_BANDANA`, que `AccesoriosClassifier` chequea antes que `Gorra` (por eso "Bermuda Bandana" sigue siendo
`Bermuda`: `IndumentariaClassifier` corre antes). `tracksuit`/`catsuit` salen de `KW_TRAJE` (se agregan a `KW_TRAJE_VETO`) y los resuelve
`TrajeDeportivoClassifier`, antes de `ConjuntoClassifier` ("Conjunto Puma Tracksuit" es `Traje Deportivo`, no `Conjunto`); una pieza suelta que
**arranca** con campera/pantalón/buzo/... (`KW_TRAJE_DEPORTIVO_PIEZA_LIDER`) sigue a su sustantivo. Funko (`KW_FUNKO`) se chequea primero en
`CategoryClassifier` y es siempre `Juguete`; `SubcategoryResolver` no le da subcategoría de deporte y da `lego` a las `Juguete` con la palabra
`lego` (tier 1, gana sobre "Futbol"/"Runner"). Canon 282.

El `UPDATE` mueve las `Gorra` con vincha/bandana, parte las `Traje` con `tracksuit`/`catsuit` entre pieza suelta (vuelve a su sustantivo) y
`Traje Deportivo`, pasa las `Conjunto` con `tracksuit` a `Traje Deportivo`, y pone `Juguete`/`juguetes`/sin subcategoría/sin deporte a toda fila
con ` funko ` (el rubro se escribe acá porque `renormalizar` no lo persiste). Después marca `lego` en las `Juguete` con ` lego `. Nunca toca filas
bloqueadas (`bloqueado_por`), y cada `UPDATE` es idempotente.

### Rollback

```sql
-- >>> rollback:V94
UPDATE productos SET categoria = 'Gorra' WHERE categoria IN ('Vincha', 'Bandana');
UPDATE productos SET categoria = 'Traje' WHERE categoria = 'Traje Deportivo';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN ('Vincha', 'Bandana', 'Traje Deportivo');
DELETE FROM categoria_stats WHERE categoria IN ('Vincha', 'Bandana', 'Traje Deportivo');
DELETE FROM categoria WHERE nombre IN ('Vincha', 'Bandana', 'Traje Deportivo');
-- <<< rollback:V94
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). No se revierten los pasos de Funko ni de
LEGO (no se guardó el estado anterior y el clasificador nuevo los volvería a mover); los `Traje Deportivo` vuelven a `Traje` aunque algunos
fueran `Conjunto`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V95` y antes que el de `V93`.

---

## `V95` — seed de Under Armour y Nike

Las tiendas oficiales de Under Armour (394 productos) y Nike (2804), ambas VTEX, medidas el 2026-11-12 con el header `resources`.
Sólo seed: la plataforma ya existe. `rubro_forzado` queda `NULL` (decide `RubroResolver` por categoría) y `monomarca = true`:
`NormalizerService` asigna `marca = sitio.nombre` (`V52`), por eso el `nombre` es `'Under Armour'` / `'Nike'` (la grafía de
`BrandExtractor.MARCAS` y `SiteClassification`) y el `sitio_key` es el nombre normalizado (`underarmour`, `nike`). Las dos filas de
`marca` ya las sembró `V21`; el `INSERT` de la migración es una guarda. Nike está detrás de un WAF de Cloudflare que devuelve 403
a `page.request()` pero no al `fetch` de la página ya cargada; `VtexPage` cae a ese `fetch` sin flag por sitio (ver
[`ADD_SCRAPER.md`](./ADD_SCRAPER.md) Caso 3).

### Rollback

```sql
-- >>> rollback:V95
DELETE FROM sitio WHERE sitio_key IN ('underarmour', 'nike');
-- <<< rollback:V95
```

No se borra de `marca`: `V21` ya traía `'Under Armour'` y `'Nike'` y otras filas las usan. Si ya hay productos de esos sitios,
`fk_productos_sitio` frena el `DELETE`: borrá antes sus filas de `productos`. Ya no es el bloque más nuevo: en una cadena de rollbacks
corre después del de `V96` y antes que el de `V94`.

---

## `V96` — categorías `Camisaco`, `LEGO`, `TCG` y `Wall Panel`; `Saco`, `Top` y gymrat

Cuatro categorías nuevas, cada una con sus **dos** cambios (keyword + `INSERT` en `categoria`): `Camisaco` (`KW_CAMISACO`, antes de `Saco` en
`IndumentariaClassifier`; `saco ` ya no matchea dentro de `camisaco `), `LEGO` (`KW_LEGO` dentro de `JuguetesClassifier`), `TCG`
(`KW_TCG` + franquicia, primero en `ColeccionablesClassifier`; la franquicia es la `sub_categoria`: `pokemon`, `dragon ball`, `magic`,
`yu-gi-oh`, `one piece`, `lorcana`, `digimon`, o vacía) y `Wall Panel` (`KW_WALL_PANEL` en `ConstruccionClassifier`; el panel ranurado de
ferretería no lo es). `blazer` es `Saco` sólo si **lidera** el nombre (`KW_SACO_BLAZER_LIDER`): "Nike Blazer" es zapatilla, "Trailblazer"
es mochila. `KW_TOP_VETO` saca de `Top` los nombres con limpia/cepillo/bcaa/cápsula/proteína/whey/creatina. `GymratTagger` nunca marca `Camisa` ni
`Chomba`. Canon 286.

El `UPDATE` pasa a `Camisaco` las `Saco`/`Camisa` con la palabra; devuelve cada `blazer` no líder a su familia (`Mochila`, `Cinturón`, `Buzo`,
`Zapatilla Skate`/`Urbana`, o `Otros`); manda las `Top` con palabra de limpieza a `Otros` y la de suplemento a `BCAA`/`suplementos`; pone
`gymrat = false` a toda `Camisa`/`Chomba`; mueve las `Juguete` con ` lego ` (sin Funko) a `LEGO`/`juguetes` sin subcategoría; las `Juego de Mesa`/`Conjunto`
de cartas coleccionables a `TCG`/`juguetes` con su franquicia; y las `Placa Decorativa`/`Vinilo Decorativo` con `wall panel` a `Wall Panel`/`construccion`.
El rubro se escribe acá porque `renormalizar` no lo persiste. Nunca toca filas bloqueadas (`bloqueado_por`) y cada `UPDATE` es idempotente.

### Rollback

```sql
-- >>> rollback:V96
UPDATE productos SET categoria = 'Saco' WHERE categoria = 'Camisaco';
UPDATE productos SET categoria = 'Juguete', sub_categoria = 'lego' WHERE categoria = 'LEGO';
UPDATE productos SET categoria = 'Juego de Mesa', sub_categoria = '' WHERE categoria = 'TCG';
UPDATE productos SET categoria = 'Placa Decorativa' WHERE categoria = 'Wall Panel';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN ('Camisaco', 'LEGO', 'TCG', 'Wall Panel');
DELETE FROM categoria_stats WHERE categoria IN ('Camisaco', 'LEGO', 'TCG', 'Wall Panel');
DELETE FROM categoria WHERE nombre IN ('Camisaco', 'LEGO', 'TCG', 'Wall Panel');
-- <<< rollback:V96
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). No se revierten los pasos de `blazer`, `Top` ni
gymrat (no se guardó el estado anterior y el clasificador nuevo los volvería a mover); los `Wall Panel` vuelven a `Placa Decorativa` aunque algunos
fueran `Vinilo Decorativo`, y los `Camisaco` a `Saco` aunque algunos fueran `Camisa`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre
después del de `V97` y antes que el de `V95`.

---

## `V97` — LEGO de Elmundodeljuguete

La hoja curada de Elmundodeljuguete (`V78`: `Lego` y `Sets de Ladrillos y Bloques` → `Juguete`) le gana al clasificador por nombre
(`NormalizerService.hojaJugueteGana`) y se saltaba el corte `LEGO` que `V96` aplicó una vez y `CategoryClassifier.normalizarCategoria`
aplica al resto. El código ahora pasa también esa hoja por `CategoryClassifier.separarLego`; la migración reaplica la regla del paso 6 de `V96`
sobre las filas ya scrapeadas: `Juguete` con ` lego ` / ` lego:` (palabra entera, sin Funko, sin filas bloqueadas) pasa a `LEGO`/`juguetes` sin
subcategoría (también las que traían `fútbol`). Los libros (`Libro Lego …`, hoja `Libros`) no se tocan. Idempotente. No agrega categorías.

### Rollback

```sql
-- >>> rollback:V97
UPDATE productos SET categoria = 'Juguete' WHERE categoria = 'LEGO' AND sitio = 'Elmundodeljuguete';
-- <<< rollback:V97
```

Sólo devuelve las de Elmundodeljuguete (no se guardó qué filas movió la migración); pierden el `fútbol` que algunas traían, que el clasificador
no vuelve a poner. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V98` y antes que el de `V96`.

---

## `V98` — seed de Ayrun

Ayrun es ropa de gym de mujer, marca propia, sobre Tiendanube: sólo seed, `'tiendanube'` ya era válido. Como es monomarca, la misma
migración inserta `'Ayrun'` en `marca` (el upsert no crea filas ahí, ver `V52`). Ni el tag `gymrat` ni el género son dato de la base:
salen de `SiteClassification.GYM_SITIOS` y `NormalizerService.GENERO_FIJO_POR_SITIO` (`ayrun` → `mujer`; sus nombres no dicen género).

### Rollback

```sql
-- >>> rollback:V98
DELETE FROM sitio s WHERE s.sitio_key = 'ayrun'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Ayrun'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre);
-- <<< rollback:V98
```

Con productos ya scrapeados no borra nada: esas filas referencian el sitio y la marca. Ya no es el bloque más nuevo: en una cadena de rollbacks
corre después del de `V99` y antes que el de `V97`.

---

## `V99` — stock por producto

**Decisión**: `productos` gana tres columnas, escritas por `sp_upsert_run` en la **misma transacción** que el precio (sin escrituras
laterales, sin barredor):

| Columna | Tipo | Semántica |
|---|---|---|
| `en_stock` | `BOOLEAN NULL` | `true`/`false` = la plataforma lo informó. **`NULL` = sin señal (desconocido)**; nunca se defaultea a `true` (CODE-5: una abstención no es "hay stock") |
| `visto_en_stock_at` | `TIMESTAMPTZ NULL` | Última corrida que lo vio **con** stock. Sólo avanza cuando `en_stock` es `true`; un `false` o un `NULL` la dejan como estaba |
| `stock_chequeado_at` | `TIMESTAMPTZ NULL` | Última corrida que supo el estado (`true` o `false`). Con ella la lectura juzga la vigencia |

`ck_productos_stock_chequeado CHECK (en_stock IS NULL OR stock_chequeado_at IS NOT NULL)`: un estado conocido siempre trae su fecha de
chequeo. La inversa no se exige (un `NULL` actual puede conservar una fecha vieja).

**Upsert**: en `R__sp_upsert_run.sql` el `INSERT` setea `visto_en_stock_at = now` sólo si `enStock` es `true` y `stock_chequeado_at = now`
si `enStock` vino informado; el `ON CONFLICT DO UPDATE` usa `COALESCE(EXCLUDED.x, productos.x)` en las tres: **una corrida sin señal
(`NULL`) conserva lo que una anterior supo**. Un producto sin stock sigue activo (`activo = true`): "agotado" y "descontinuado" ya no
colapsan en `activo = false`.

**Lectura**: la vigencia no se guarda. `ar.scraper.catalog.EstadoStock.de` degrada a `desconocido` un chequeo más viejo que
`STOCK_VIGENCIA_DIAS` (`stock.vigencia-dias`, 7 por defecto); el filtro SQL `en_stock` espeja la misma regla. Ver
[`docs/API_REFERENCE.md`](./API_REFERENCE.md).

### Rollback

```sql
-- >>> rollback:V99
ALTER TABLE productos DROP CONSTRAINT IF EXISTS ck_productos_stock_chequeado;
ALTER TABLE productos
    DROP COLUMN IF EXISTS en_stock,
    DROP COLUMN IF EXISTS visto_en_stock_at,
    DROP COLUMN IF EXISTS stock_chequeado_at;
-- <<< rollback:V99
```

Pierde el estado de stock guardado (las tres columnas); el precio y el resto de la fila no se tocan. **Este bloque no restaura
`sp_upsert_run`, y acá sí importa**: la versión actual de `R__sp_upsert_run.sql` nombra las tres columnas, así que tras soltarlas
cualquier upsert falla (y el upsert se traga el error: síntoma `"0 nuevos"`). Antes de volver a correr la app hay que devolver el `R__` a
su cuerpo previo al stock (`git show <commit anterior a V99>:scraper/src/main/resources/db/migration/R__sp_upsert_run.sql`); como es
repetible, Flyway lo reaplica solo al cambiar su checksum. Además hay que borrar la fila de `V99` de `flyway_schema_history`
(`DELETE FROM flyway_schema_history WHERE version = '99'`), que ningún otro bloque de este archivo hace: sin eso Flyway cree que la
migración sigue aplicada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V102`, `V101` y `V100` y antes que el de `V98`.

---

## `V100` — índices del filtro de stock

**Decisión**: dos índices parciales sobre `productos`, sin cambio de datos ni de columnas. Medido con 82k filas activas, el filtro
`stock=excluir_sin_stock` costaba +27..33 ms sobre master porque el predicado por fila (`en_stock IS DISTINCT FROM FALSE OR ...`) saca
al `COUNT(*)` del index-only scan de `idx_prod_activo` (4,5 ms → 24 ms de seq scan), y la página por defecto (`ORDER BY precio, url
LIMIT n`) recorría la tabla entera y ordenaba (~20-25 ms).

| Índice | Definición | Sirve a |
|---|---|---|
| `idx_productos_sin_stock` | `(stock_chequeado_at) WHERE activo AND en_stock = false` | El conjunto que el filtro excluye: `CatalogQueryRepository.contarTotal` calcula el total como `COUNT(resto) - COUNT(resto AND en_stock = false AND stock_chequeado_at >= corte)`, exacto porque el filtro sólo saca un "no" confirmado y vigente (las ramas `NULL` se quedan) |
| `idx_productos_activo_precio` | `(precio, url) WHERE activo` | La página por defecto `ORDER BY p.precio ASC, p.url ASC`: `LIMIT n` lee n entradas del índice en vez de ordenar el catálogo |

La consulta de la página conserva el predicado original; sólo el `COUNT` se reescribe. El modo keyset no cuenta.

### Rollback

```sql
-- >>> rollback:V100
DROP INDEX IF EXISTS idx_productos_activo_precio;
DROP INDEX IF EXISTS idx_productos_sin_stock;
-- <<< rollback:V100
```

No pierde datos: sólo vuelven los planes lentos del filtro de stock y de la página por defecto. Hay que borrar la fila de `V100` de
`flyway_schema_history` (`DELETE FROM flyway_schema_history WHERE version = '100'`), que ningún otro bloque de este archivo hace. Ya no es
el bloque más nuevo: en una cadena de rollbacks corre después de los de `V102` y `V101` y antes que el de `V99`.

---

## `V101` — promos de financiación

**Decisión**: tres tablas en 3FN. `medio_pago` es el lookup (nombre canónico `UNIQUE`, `tipo` en
`banco/billetera/tarjeta/pasarela/medio`) y viene sembrado con los medios argentinos comunes; `promo_financiacion` guarda una promo por
`(sitio_key, medio_pago_id, tipo, alcance, cuotas, pct)` sin copiar nombre de sitio, de banco ni de producto;
`promo_financiacion_producto (promo_id, url)` existe sólo para `alcance = 'producto'` y cae en cascada con la promo o el producto.

- La FK de sitio va sobre `sitio_key` (como `productos`, ver `V23`) y la del producto sobre `productos.url` (su PK).
- Los CHECK de fila exigen `cuotas` en `cuotas_sin_interes` y `pct` en `descuento`/`recargo`; `cuotas`/`pct` quedan `NULL` cuando no
  aplican (nunca un `0` centinela). La unicidad es un índice sobre expresiones con `COALESCE(...,0)` sólo como clave.
- `sp_upsert_promos(p_promos jsonb, p_sitios text[])` vive en `R__sp_upsert_promos.sql`, es set-based y corre dentro de la transacción
  del llamador: **no traga errores** (un CHECK o FK violado hace rollback de la corrida). Inserta medios desconocidos por nombre (la
  canonicalización es del lado Java), hace upsert por la clave natural (reactiva y avanza `visto_at`) y vincula sólo las urls que existen.
  Desactiva promos no vistas y borra vínculos no vistos **únicamente de los sitios de `p_sitios`**; un array vacío no toca nada.
- `medio_pago` no está en `PostgresTestBase.truncateAll` (es seed, como `rol`); las otras dos sí.

### Rollback

```sql
-- >>> rollback:V101
DROP FUNCTION IF EXISTS sp_upsert_promos(jsonb, text[]);
DROP TABLE IF EXISTS promo_financiacion_producto;
DROP TABLE IF EXISTS promo_financiacion;
DROP TABLE IF EXISTS medio_pago;
DELETE FROM flyway_schema_history WHERE version = '101';
DELETE FROM flyway_schema_history WHERE version IS NULL AND description = 'sp upsert promos';
-- <<< rollback:V101
```

Pierde todas las promos guardadas. Hay que borrar las dos filas de `flyway_schema_history` (la de `V101` y la de la repetible
`sp_upsert_promos`): sin la segunda, Flyway se queja de una migración aplicada que ya no existe en el jar. Ya no es el bloque más nuevo: en
una cadena de rollbacks corre después del de `V102` y antes que el de `V100`.

---

## `V102` — red de tarjeta en la promo

**Problema**: una promo tiene un solo medio, así que "12 cuotas sin interés con Macro (Visa, Mastercard y American Express)" se guardaba
como una fila de Macro **y** filas de Visa, Mastercard y American Express a secas. Una promo sólo de Macro se leía como válida para
cualquier tarjeta de esas redes (el caso real: planificar con una Santander Visa).

**Decisión**: `promo_financiacion.red_medio_pago_id SMALLINT NULL REFERENCES medio_pago(id)` es la red que la promo exige además del
medio. Entra en la clave natural (`uq_promo_financiacion_natural` se rehace con `COALESCE(red_medio_pago_id, 0)`, como `cuotas` y `pct`):
un banco con tres redes son tres filas. 1FN/3FN intactas: la red es una FK al mismo lookup, sin copiar el nombre.

| La línea dice | Filas |
|---|---|
| banco o billetera con redes entre paréntesis | una por red: `medio` = banco, `red` = la red; **ninguna** fila de la red suelta |
| banco o billetera sin redes | `medio` = banco, `red` NULL |
| sólo redes ("Hasta 12 cuotas sin interés Visa y Mastercard") | `medio` = la red, `red` NULL |
| banco desconocido con redes conocidas ("Banco del Sol (Mastercard)") | ninguna: se descarta la línea (abstención, CODE-5) |
| red desconocida entre paréntesis ("Macro (Visa y Diners)") | se omite esa red; las conocidas siguen |

El banco desconocido se descarta en vez de archivarse sin banco porque la alternativa es la fila de la red suelta o una de "Tarjeta de
crédito": las dos dicen "vale con cualquiera", que es lo falso que esta migración existe para evitar.

- Que `red` sea una `tarjeta` no puede ser un CHECK (lee otra tabla). Lo impone `sp_upsert_promos`, el único escritor: una red que no
  existe en `medio_pago`, que no es de tipo `tarjeta`, hace `RAISE EXCEPTION` y la transacción de la corrida se revierte (no se ignora:
  una promo guardada bajo otra red se leería como válida para tarjetas que no son). Una red `''` o ausente es NULL, nunca una FK.
- `ck_promo_red_no_es_el_medio` impide que un medio sea su propia red. El modelo Java (`PromoFinanciacion`) rechaza además una `tarjeta`
  con otra red.
- La desactivación por corrida, el upsert y el vínculo con productos usan la red en su clave; las promos de producto (VTEX y
  similares) siguen con `red` NULL.
- Límite conocido: `Macro (Diners)`, con una red que no está en el seed y sin ninguna conocida, no se distingue de un paréntesis
  cualquiera y queda como `Macro` con `red` NULL.

### Rollback

```sql
-- >>> rollback:V102
DROP FUNCTION IF EXISTS sp_upsert_promos(jsonb, text[]);
DELETE FROM promo_financiacion WHERE red_medio_pago_id IS NOT NULL;
DROP INDEX IF EXISTS uq_promo_financiacion_natural;
ALTER TABLE promo_financiacion DROP COLUMN red_medio_pago_id;
CREATE UNIQUE INDEX uq_promo_financiacion_natural
    ON promo_financiacion (sitio_key, medio_pago_id, tipo, alcance, COALESCE(cuotas, 0), COALESCE(pct, 0));
DELETE FROM flyway_schema_history WHERE version = '102';
DELETE FROM flyway_schema_history WHERE version IS NULL AND description = 'sp upsert promos';
-- <<< rollback:V102
```

Borra las promos con red (sin la columna, `Macro+Visa 12` y `Macro+Mastercard 12` chocarían en la clave de `V101`) y deja las demás.
La función se tira y se borra la fila de la repetible: sin eso quedaría la versión con `red` apuntando a una columna que ya no existe;
con la fila borrada, el jar anterior la recrea sola al arrancar. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de
`V103` y antes que el de `V101`.

---

## `V103` — plataforma como subcategoría del hardware

**Problema**: `/picks/tecnologia` no podía partir `CPU`, `Motherboard`, `RAM`, `GPU`, `Auricular` ni `PC`: ninguna tenía `sub_categoria`.
Además el tier 2 deportivo de `SubcategoryResolver` corría sobre cualquier categoría sin entrada tier 1, y un `Videojuego` ("Mario Tennis")
quedó con `tenis`. Y mirando las filas apareció otra cosa: 70 nombres con un `RX`, un `Arc` o un `Headphone Jack` estaban en `GPU` o
`Auricular` sin serlo.

**Decisión**: las mismas reglas en dos lugares, porque `POST /api/ml/renormalizar` reescribe `sub_categoria` desde el resolver:
`SubcategoryResolver.hardware` (filas nuevas) y esta migración (filas guardadas). El socket sale de `SocketDeNombre` (`ar.scraper.model`),
que también usan los lectores de `pcs`: vive en `model` porque `aggregator` → `pcs` cerraría un ciclo de paquetes (`pcs` ya depende de
`aggregator.text.AccentStripper`) y `grafoSinCiclos` lo rompería.

| Categoría | Valores (gana el primero) |
|---|---|
| `CPU`, `Motherboard` | `am4`, `am5`, `lga1700`, `lga1851`, `lga1200`, `lga1151`: el token de socket del nombre (`lga1700`, `1700` y el pegado `s1700`); si no está, la generación del modelo (CPU: Core `i3..i9` 10xxx-11xxx → `lga1200`, 6xxx-9xxx → `lga1151`; Pentium/Celeron `G4xxx`, `G5400` → `lga1151`, `G59xx`, `G64xx` → `lga1200`, `G7400` → `lga1700`) o el chipset (mother: `H410 B460 Z490 H510 B560 Z590` → `lga1200`; `H310 B360 B365 Z390 H370 H110 B150 H170 Z170 B250 H270 Z270` → `lga1151`). AM3, LGA2011, Xeon y los handhelds quedan `''` |
| `RAM` | `notebook` (SODIMM), `ddr5`, `ddr4`, `ddr3` (`dddr4`/`dddr5` es el typo del catálogo). Sin token DDR, la velocidad en MHz / MT/s: ≥ 4800 `ddr5`, 2133-3600 `ddr4`, ≤ 1866 `ddr3`. DDR2 queda `''` |
| `GPU` | `nvidia` (geforce/rtx/gtx/quadro, `nvidia`, `GT1030` y `1030GT`), `amd` (radeon, `rx NNNN`, `R5 230`), `intel` (`arc` + modelo) |
| `Auricular` | `in-ear` si dice buds/earbuds/TWS/true wireless (son inalámbricos, pero son buds), `inalámbrico` (también `wireles`, `bluetooh`), `gamer` (gaming/gamer, `quantum`, HyperX, Virtuoso, Redragon, Astro, Razer, Arctis, Fantech, Cougar, Aula, GXT, ROG/TUF, Afterglow/PDP, VSG, Raptor, 7.1/surround/RGB, Corsair `HS##`, Logitech `G###`, Cooler Master `CH###`, Genius `GX`/`HS-G###`), `oficina` (Logitech `H###` y Zone, Genius `HS-###`), `in-ear` por las palabras genéricas (in ear, earphones, intraural). "Con micrófono" solo no alcanza |
| `PC` | `gamer` si el nombre trae una GPU dedicada, `oficina` si no (un `radeon` pelado es la gráfica integrada del CPU) |
| `Gabinete` | sin subcategoría |

El nombre se tokeniza (todo lo que no es `[a-z0-9]` es un espacio): `AM5,`, `(am5)` y `S.1700` son tokens de plataforma. Un `rx` o un `arc`
sueltos no son GPU (el cooler `Titan 240 RX`, el manga `Wraith Arc`): `KW_GPU` pide un modelo (`rx 4..9xx`, `arc a3/a5/a7/b5/pro`).
El paso 2 vacía los deportes de las categorías de tecnología (entonces la lista `TECNOLOGIA_SIN_DEPORTE`, hoy la lista de permitidas de `SubcategoryResolver.admiteDeporte`); `Reloj` queda afuera a propósito.
Nunca toca filas bloqueadas (`bloqueado_por`) y es idempotente (`IS DISTINCT FROM`).
Las reglas son tablas `VALUES` dentro de la migración (`rasgo`, `mover`, `subcat`; gana la de menor `prioridad`), no una escalera de `CASE`: cada
valor se escribe una vez (Sonar `plsql:S1192` marca un literal repetido tres veces) y una regla se lee como una fila. Una sub `NULL` frena la
búsqueda (AM3, DDR2). El cuerpo del rollback de abajo no cambia.

**Recategorización** (mismo `UPDATE`, antes del sub). `TechClassifier` ahora deja que el sustantivo líder gane sobre una palabra de GPU o de
auricular (`KW_NO_GPU_LIDER`, `KW_SOPORTE_LIDER`, `KW_AURICULAR_NO_LIDER`, `KW_AURICULAR_VETO`), y la migración mueve las filas guardadas:

| Origen | Destino | Qué es |
|---|---|---|
| `GPU` | `Cooler` (líder cooler / water cooler / watercooling / aio / pasta) | "Water Cooler Corsair Titan 240 RX", "Pasta Térmica ... Para Cpu / Gpu" |
| `GPU` | `Gabinete`, `Fuente`, `Mouse` (líder) | "Gabinete ... GPU Mount", "Fuente ... Para GPU", "Mouse Cougar Surpassion RX" |
| `GPU`, `Auricular`, `Joystick` | `Otros` (líder soporte / rig / estructura) | "Soporte para GPU", "Rig de minería", "Soporte ... para Auriculares" |
| `GPU` | `Otros` (sin ningún modelo de GPU) | "MADOKA MAGICA WRAITH ARC" |
| `Auricular` | `Consola` | los `My Arcade` (`KW_CONSOLA_ARCADE_LIDER`) |
| `Auricular` | `Mousepad` / `Teclado` / `Mouse` / `Reloj` / `Otros` (líder combo, kit, mouse, teclado, soporte, reloj, o `Headphone Jack`) | el combo cae donde caería sin el auricular |
| `CPU`, `GPU`, `RAM` | `Combo de Actualización` (líder "Combo (de) Actualización") | "Combo Actualización Kingston Ram + SSD" |

Una fila movida recibe la sub que el resolver le da a su categoría nueva (`pasta`, `líquida`, `inalámbrico`...), y la sub vieja (`nvidia` de un
combo con una RTX) se va con ella. `ml_score` y los percentiles por categoría de esas filas se recalculan en la próxima corrida del ML.

### Rollback

```sql
-- >>> rollback:V103
-- 1. Give the rows V103 moved their categoria back. Each branch is a rule of the migration read backwards: "the jar
--    before V103 classifies this name as ...". The old KW_GPU still counted a bare " rx " / " arc " and the old
--    Auricular rule had no leading-noun veto, which is what put these rows there.
WITH base AS (
  SELECT url, categoria,
         regexp_replace(' ' || btrim(regexp_replace(lower(translate(nombre, 'áéíóúüñÁÉÍÓÚÜÑ', 'aeiouunAEIOUUN')),
                                                    '[^a-z0-9]+', ' ', 'g')) || ' ', '^ outlet ', ' ') AS n
    FROM productos
   WHERE rubro = 'tecnologia'
     AND bloqueado_por IS NULL
     AND categoria IN ('Cooler', 'Gabinete', 'Fuente', 'Mouse', 'Otros', 'Consola', 'Mousepad', 'Teclado', 'Reloj',
                       'Combo de Actualización')
), flags AS (
  SELECT url, categoria, n,
         n ~ ('gpu|tarjeta de video|video card|graphics card| rtx | gtx | rx |radeon|geforce| arc |placa de video'
              '|placa video')                                                                     AS gpu_viejo,
         n ~ 'auricular|headset|headphone|earphone|earbud|over ear|in ear|on ear'
           OR (categoria = 'Mouse' AND n ~ 'inalambrico bt')                                      AS kw_auricular,
         n ~ ('gpu|tarjeta de video|video card|graphics card| rtx | gtx | rx [45679]|radeon|geforce'
              '| arc (?:a3|a5|a7|b5|pro )|placa de video|placa video')                            AS gpu_nuevo,
         n ~ ' (?:joystick|joypad|gamepad)'                                                       AS kw_joystick,
         n ~ '^ (?:soporte|soportes|rig|estructura) '                                             AS soporte,
         n ~ ('mother|placa madre|mainboard|mobo| (?:[ab]3[2-7]0|a[56]20|b[3-6]50|b[3-6]60|b[78][3-6]0|h[3-8]10'
              '|z[3-9]90|x[3-8]70)[me]? ')                                                        AS con_mother
    FROM base
), origen AS (
  SELECT url,
         CASE
           WHEN categoria IN ('Cooler', 'Gabinete', 'Fuente', 'Mouse') AND gpu_viejo
                AND n ~ '^ (?:cooler|watercooler|water cooler|water cooling|watercooling|aio|pasta|gabinete|fuente|mouse) '
             THEN 'GPU'
           WHEN categoria = 'Otros' AND gpu_viejo AND (soporte OR NOT gpu_nuevo)        THEN 'GPU'
           WHEN categoria = 'Otros' AND soporte AND kw_joystick                         THEN 'Joystick'
           WHEN categoria = 'Otros' AND soporte AND kw_auricular                        THEN 'Auricular'
           WHEN categoria = 'Consola' AND n ~ '^ my arcade '                            THEN 'Auricular'
           WHEN categoria IN ('Mousepad', 'Teclado', 'Mouse', 'Reloj', 'Otros') AND kw_auricular
                AND (n ~ 'headphones? jack' OR n ~ '^ (?:combo|kit|mouse|teclado|soporte|reloj) ')
             THEN 'Auricular'
           WHEN categoria = 'Combo de Actualización' AND n ~ '^ combo (?:de )?actualizacion ' AND NOT con_mother THEN
             CASE WHEN gpu_viejo THEN 'GPU' WHEN n ~ ' ram |memoria' THEN 'RAM' ELSE 'CPU' END
         END AS categoria
    FROM flags
)
UPDATE productos
   SET categoria = origen.categoria,
       sub_categoria = CASE WHEN origen.categoria = 'Joystick' THEN 'gamepad' ELSE '' END -- the Joystick tier-1 sub
  FROM origen
 WHERE productos.url = origen.url
   AND origen.categoria IS NOT NULL;
-- 2. The platform subs. Before V103 CPU, Motherboard, RAM, GPU, Auricular and PC had none.
UPDATE productos SET sub_categoria = ''
 WHERE rubro = 'tecnologia'
   AND categoria IN ('CPU', 'Motherboard', 'RAM', 'GPU', 'Auricular', 'PC')
   AND sub_categoria IN ('am4', 'am5', 'lga1700', 'lga1851', 'lga1200', 'lga1151', 'notebook', 'ddr5', 'ddr4', 'ddr3',
                         'nvidia', 'amd', 'intel', 'inalámbrico', 'gamer', 'in-ear', 'oficina');
DELETE FROM flyway_schema_history WHERE version = '103';
-- <<< rollback:V103
```

El paso 1 es la regla de arriba al revés ("el jar anterior clasifica este nombre como ..."): usa la `KW_GPU` vieja (con ` rx ` y ` arc `
sueltos) y el `inalambrico bt` del auricular viejo. Medido sobre la copia: aplicar `V103` y su rollback devuelve la categoría de las 11.244
filas activas de tecnología, 0 diferencias. Es aproximado sólo para filas nuevas cuyo nombre lleve la puntuación distinta ("inalambrico - bt").
Los `Combo de Actualización` que ya lo eran antes (traen una mother) no se mueven. Antes de `V103` `CPU`, `Motherboard`, `RAM`, `GPU`, `Auricular`
y `PC` no tenían ninguna subcategoría, así que vaciar sus valores las deja como estaban; los dos `Joystick` recuperan `gamepad`. **No** restaura
los `tenis` que el paso 2 le sacó a los `Videojuego` (eran la fuga que `V103` corrige; el jar anterior los vuelve a producir en el próximo
`renormalizar`). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V105` y `V104` y antes que el de `V102`.

---

## `V104` — seed de Arredo y su mapeo de hojas

Arredo (`www.arredo.com.ar`, VTEX): 589 productos (header `resources`, 2026-11-19), sábanas, toallas, cortinas, bazar y decoración. Sólo seed
(`'vtex'` ya es plataforma válida) con `rubro_por_defecto = 'hogar'`; no es `monomarca`. No usa `rubro_forzado`: los rollbacks documentados de `V24`, `V27` y `V45` angostan ese CHECK y fallarían con un sitio forzado a `hogar`, y el guard textil le gana igual. Las 36 hojas con productos van a `sitio_categoria.categoria`,
curadas a mano sobre categorías que ya existen (sin categorías nuevas). Las hojas mixtas (`Accesorios`, `Bazar`, `Objetos Decorativos`) llevan
su categoría dominante, que sólo se usa si el nombre se abstiene. Quedan sin mapear `Batas` (sin categoría canónica de hogar) y los nodos
`Infantil`. La migración usa CTE de lookup (`cat`, `nom`, `hoja`) para no repetir literales (Sonar S1192). Los nodos `En desuso`, `Packaging` y
`Jardines Verticales` tienen 0 productos (`fq=C:<id>`), así que no hace falta excluirlos.

`NormalizerService.SITIOS_SOLO_HOGAR` (`arredo`): en una tienda de textil de hogar el nombre sólo cuenta si da una categoría de hogar; si no
(`Set x4 Individuales` → `Conjunto`, `Funda de Acolchado` → `Puffer`, `Tejido` → `Sweater`) manda la hoja, y sin hoja mapeada queda `Otros`.
Medido sobre el scrape real, filas activas: `categoria != Otros` 89,0 % → 97,6 % (`Otros` 65 → 14), rubro `indumentaria` 30 → 0.

### Rollback

```sql
-- >>> rollback:V104
DELETE FROM sitio s WHERE s.sitio_key = 'arredo'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V104
```

`sitio_categoria` cae en cascada con el sitio. Con productos ya scrapeados no borra nada (el FK de `productos` los protege). Ya no es el bloque
más nuevo: en una cadena de rollbacks corre después del de `V105` y antes que el de `V103`.

---

## `V105` — seed de Sportline y su mapeo de accesorios

Sportline (`www.sportline.com.ar`, VTEX): 6915 productos en el header, 6918 en un scrape real (11,5 min). Multimarca como Sporting:
`rubro_forzado` y `rubro_por_defecto` en `NULL`, decide `RubroResolver`. El clasificador por nombre ya acierta en indumentaria y calzado; lo que
se abstenía eran las hojas `ACCESORIOS` (protectores bucales, palos de hockey, raquetas, sogas, tapis de yoga, silbatos). V105 mapea 90 hojas
(las mismas hojas bajo cada género) a `Equipamiento Deportivo`, `Pesas`, `Accesorio de Fitness`, `Accesorio Deportivo` y `Bolso`, sin categorías
nuevas. Medido, filas activas: `categoria != Otros` 98,4 % → 99,9 % (`Otros` 110 → 8, los 8 son `ROPA INTERIOR`, sin categoría canónica).

### Rollback

```sql
-- >>> rollback:V105
DELETE FROM sitio s WHERE s.sitio_key = 'sportline'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V105
```

Igual que `V104`: el mapeo cae con el sitio y con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de
rollbacks corre después del de `V106` y antes que el de `V104`.

---

## `V106` — categoría `Celular`

Los teléfonos no tenían categoría: caían en `Otros` o, peor, en `Tablet`/`Reloj`/`Auricular` por la palabra "Galaxy" o "Redmi". `Celular` es de
tecnología (`CategoryGroups.CATEGORIAS_TECH`) y agrupa los teléfonos y los accesorios que el nombre ata a uno ("Funda Magsafe para iPhone 16",
"Soporte para Celular"), con `sub_categoria`: `Smartphone`, `Funda`, `Protector`, `Cargador`, `Cable`, `Soporte` y `Repuesto` (la que aparece primero
en el nombre). Un cargador, un cable o unos auriculares genéricos siguen en su categoría; `Auricular`, `Reloj`, `Tablet` y `Notebook` ganan sobre la
hoja. Es el par de siempre: `CelularClassifier` (+ `SubcategoryResolver`) y la fila de esta migración; sin la fila el upsert dice `"0 nuevos"`. Sin paso
de datos: el próximo scrape es la fuente de verdad.

Medido sobre las 82.654 filas activas de la base de dev (clasificador viejo contra nuevo, 2026-11-19): **19 filas cambian** (0,02 %), todas accesorios
atados a un teléfono (11 `Otros`, 2 `Funda`, 1 `Billetera`, 1 `Accesorio de Auto`, 1 `Herraje`, 1 `Cable`, 1 `Notebook`, 1 `Reloj`); el clasificador
tarda 508 ms contra 559 ms antes. Los puntajes de precio se calculan por (`Celular`, sub): ver `docs/ML_PIPELINE.md`.

### Rollback

```sql
-- >>> rollback:V106
UPDATE productos SET categoria = 'Otros' WHERE categoria = 'Celular';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Celular';
DELETE FROM categoria_stats WHERE categoria = 'Celular';
DELETE FROM categoria WHERE nombre = 'Celular';
-- <<< rollback:V106
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Los productos vuelven a `Otros` y el próximo
scrape los reclasifica. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V107` y antes que el de `V105`.

---

## `V107` — seed de Samsung y su mapeo de hojas

Tienda oficial de Samsung Argentina (VTEX, `shop.samsung.com.ar`): 759 productos en el header, 453 en un scrape real tras excluir `Samsung Care` (169 filas
de garantías y planes, `ServicioPorNombreDeCategoria`). Es `monomarca` (`NormalizerService` asigna `marca = sitio.nombre`), así que la migración inserta
`'Samsung'` en `marca` (no existía y no está en `BrandExtractor.MARCAS`; sin la fila `fk_productos_marca` rechaza todo el sitio, ver `V52`). Mixto, con
`rubro_forzado` en `NULL` y `rubro_por_defecto = 'tecnologia'`: los electrodomésticos salen `hogar` por categoría. Las 87 hojas (CTE de lookup, sin categorías
nuevas) van de teléfonos y accesorios a `Celular`, `Tablet`, `Reloj`, `Auricular`, `Notebook`, `Monitor`, `Mouse`, `TV y Audio`, `Heladera`, `Lavarropas`,
`Cocina y Horno`, `Campana y Extractor`, `Aspiradora` y `Aire Acondicionado`; los repuestos de electrodomésticos y los accesorios de tablet y TV, sin
categoría canónica, van a `Otros` explícito (hojas 137, 150, 166, 184, 186, 193, 258-264 y 274-279). Queda sin mapear la 215 (SmartThings: sensores, hubs y
lámparas Philips Hue en un solo nodo; decide el nombre). Para este sitio **la hoja gana sobre el nombre**, salvo que el nombre diga `Tablet`, `Notebook`,
`Reloj`, `Auricular`, `Monitor`, `TV y Audio`, `PC`, `Mini PC`, `Consola` o `Cámara`: así un TV `Mini LED` no es un `Bolso` ni un cajón de heladera una
`Organización`. `Servicios DA` no se excluye: es un tag sobre electrodomésticos reales.

Medido (filas activas, mismo scrape): `categoria != Otros` 33,0 % (702 filas, clasificador previo) → 43,3 % (con `Celular` y `V106`) → 91,4 % (453 filas, hoja
curada y sin `Samsung Care`); 38 filas en `indumentaria` y 16 en `suplementos` → 0. Muestra de 8 filas por categoría revisada a mano (Celular 179, TV y Audio
73, Reloj 40, Monitor 33, Heladera 24, Lavarropas 18, Tablet 15).

### Rollback

```sql
-- >>> rollback:V107
DELETE FROM sitio s WHERE s.sitio_key = 'samsung'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Samsung'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre);
-- <<< rollback:V107
```

`sitio_categoria` cae en cascada con el sitio. Con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V108` y antes que el de `V106`.

---

## `V108` — seed de Prestigio y su mapeo de hojas

Prestigio (`www.prestigio.com.ar`, VTEX): 2660 productos en el header, 2662 en un scrape real (90 s), **2487** tras excluir el nodo `Colores`
(175 muestras de color de pintura, no productos). Mixto: `rubro_forzado` en `NULL` y `rubro_por_defecto = 'construccion'` (como Easy), así que decide
`RubroResolver` por categoría. Las 97 hojas (CTE de lookup, sin categorías nuevas) van a `Pintura`, `Piso`, `Bazar`, `Mueble`, electrodomésticos, etc.; la
hoja gana sobre el nombre (`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). Sin mapear: `Infantil`, las raíces `Accesorios`, `Pinturas` e `Iluminación`,
`Paletas y Accesorios` (raquetas, pelotas y bolsos de pádel en una hoja) y `Notebooks y Tablets`.

Medido (filas activas, mismo scrape): `categoria != Otros` 75,5 % (2662 filas, clasificador previo) → 93,1 % (hojas curadas, con muestras) → **99,6 %** (2487
filas, sin `Colores`: 9 `Otros`); `suplementos` 9 (67 antes de arreglar los litros) → 0; `indumentaria` 10 (bolsos de pádel).

### Rollback

```sql
-- >>> rollback:V108
DELETE FROM sitio s WHERE s.sitio_key = 'prestigio'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V108
```

`sitio_categoria` cae en cascada con el sitio; con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V109` y antes que el de `V107`.

---

## `V109` — seed de Naldo y su mapeo de hojas

Naldo (`www.naldo.com.ar`, VTEX, tienda por departamentos): 4328 productos en el header, **4307** en un scrape real (187 s). `rubro_forzado` en `NULL` y
`rubro_por_defecto = 'hogar'` (pregunta abierta: las 419 filas sin categoría son neumáticos, motos, cochecitos y cunas, no tecnología). 133 hojas curadas
(CTE de lookup, sin categorías nuevas): cada hoja toma la categoría que domina sus filas (>= 60 %) salvo las curadas a mano; la hoja gana sobre el nombre
(`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). Cochecitos, cunas, butacas, `Bebes y Niños` y motos van a `Otros` explícito; `Aberturas` y la hoja `Accesorios`
(cámaras, routers y e-readers juntos) quedan sin mapear.

Medido (filas activas, mismo scrape): `categoria != Otros` 78,8 % (911 `Otros`, clasificador previo) → 90,3 % (419); `indumentaria` 97 → 70 filas.
Muestra de 36 filas revisada a mano (`Celular`, `Reloj`, `Heladera`, `Accesorio de Auto`, `Aire Acondicionado`, `Puerta`...).

### Rollback

```sql
-- >>> rollback:V109
DELETE FROM sitio s WHERE s.sitio_key = 'naldo'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V109
```

`sitio_categoria` cae en cascada con el sitio; con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V110` y antes que el de `V108`.

---

## `V110` — seed de Cetrogar y su mapeo de hojas

Cetrogar (`www.cetrogar.com.ar`, VTEX): 6270 productos en el header, **6029** en un scrape real (158 s; el nodo `Garantias` se excluye, tiene un producto de prueba a $1000).
`rubro_forzado` en `NULL` y `rubro_por_defecto = 'tecnologia'` (los electrodomésticos y muebles salen `hogar` por categoría: 4314 filas contra 1368 de tecnología).
125 hojas curadas (CTE de lookup, sin categorías nuevas): cada hoja toma la categoría que domina sus filas (>= 60 %) salvo las curadas a mano (celulares y accesorios,
textiles Arredo, cuidado personal, hornitos, accesorios de TV); la hoja gana sobre el nombre (`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). Quedan sin mapear
`Accesorios para PC`, los accesorios gamer, `Indumentaria`, `Cascos` e `Internet Satelital`.

Medido (filas activas, mismo scrape): `categoria != Otros` 89,2 % (654 `Otros`, clasificador previo) → 97,1 % (177); `indumentaria` 122 → 61. Muestra de 32 filas revisada a mano.

### Rollback

```sql
-- >>> rollback:V110
DELETE FROM sitio s WHERE s.sitio_key = 'cetrogar'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V110
```

`sitio_categoria` cae en cascada con el sitio; con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V111` y antes que el de `V109`.

---

## `V111` — ropa interior de Sportline y batas de Arredo

Las 8 filas `ROPA INTERIOR` de Sportline (`Ropa Interior Under Armour Ua Cotton Hombre`) caían en `Otros`: el sustantivo genérico no está en ninguna lista de keywords
(no era un acento, una puntuación ni un veto del guard no textil: simplemente ninguna regla lo nombra). `IndumentariaClassifier` ahora lee un `Ropa Interior` **al frente**
más el género (`hombre` → `Calzoncillos`, `mujer` → `Bombacha`); una bolsa de lavado o un tendedero "de ropa interior" no lideran con esa frase y no cambian. Esta migración
es el respaldo por hoja (hombre `1000177` → `Calzoncillos`, mujer `1000178` → `Bombacha`; unisex, niños y bebés quedan sin mapear). Las 9 batas de Arredo (hoja `15`
y sus hijas `61`, `62`) van a `Toalla` (textil de baño; no hay categoría de pijama) con la sub-categoría `Bata`.

Sub-categorías, sólo donde hay filas que las respaldan: `Medias` gana `invisibles` (14 filas de Sportline), `soquete` (5), `caña alta` y `caña baja` (3 cada una); `Toalla` gana
`Bata` (9). No se crea `tres cuartos` (ninguna fila real lo nombra); `Calzoncillos` y `Bombacha` ya tenían las suyas (`boxer`/`slip`/`brief`, `colaless` y compañía).

### Rollback

```sql
-- >>> rollback:V111
DELETE FROM sitio_categoria WHERE padre_id IS NULL AND categoria IS NOT NULL
  AND ((sitio_key = 'arredo' AND origen_id IN (15, 61, 62)) OR (sitio_key = 'sportline' AND origen_id IN (1000177, 1000178)));
UPDATE sitio_categoria SET categoria = NULL
 WHERE (sitio_key = 'arredo' AND origen_id IN (15, 61, 62)) OR (sitio_key = 'sportline' AND origen_id IN (1000177, 1000178));
-- <<< rollback:V111
```

Un scrape que ya cargó esos nodos les deja `padre_id`: ahí el `UPDATE` sólo borra la categoría. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V112` y antes que el de `V110`.

---

## `V112` — rubro `belleza`

El rubro `perfumeria` pasa a llamarse `belleza`: además de fragancias va a tener maquillaje, cuidado de la piel y del cabello, con `Perfume` y
`Desodorante` como dos de sus categorías (la jerarquía es rubro → categoría → sub-categoría; los tipos de fragancia siguen siendo sub-categorías de
`Perfume`). `productos.rubro` es la **única** columna que enumeraba el valor (`sitio.rubro_forzado` y `rubro_por_defecto` nunca lo listaron), así que la
migración re-lista el CHECK completo con `belleza` y mueve las filas. Orden obligatorio: el CHECK viejo rechaza `belleza` y el nuevo rechaza
`perfumeria`, por eso es `DROP` → `UPDATE` → `ADD`. Las otras copias del vocabulario viajan en el mismo commit: `CategoryGroups.esCategoriaBelleza`,
`RubroResolver`, `config.properties` (comentario), `frontend/src/lib/rubros.js`, `lib/belleza.js`, el color de `PicksPanel.jsx` y la redirección
`/picks/perfumeria/...` → `/picks/belleza/...`. Los tests de `V90`/`V92`/`V93` corren el rollback de `V112` antes de sembrar filas `perfumeria`.

### Rollback

```sql
-- >>> rollback:V112
ALTER TABLE productos DROP CONSTRAINT chk_productos_rubro_domain;
UPDATE productos SET rubro = 'perfumeria' WHERE rubro = 'belleza' AND categoria IN ('Perfume', 'Desodorante');
UPDATE productos p SET rubro = COALESCE((SELECT s.rubro_por_defecto FROM sitio s WHERE s.nombre = p.sitio), 'indumentaria')
 WHERE p.rubro = 'belleza';
ALTER TABLE productos
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos',
                                          'oficina', 'construccion', 'hogar',
                                          'deporte', 'juguetes', 'libros', 'perfumeria'));
-- <<< rollback:V112
```

Las filas `Perfume`/`Desodorante` vuelven a `perfumeria`; cualquier otra fila de `belleza` (categorías posteriores) vuelve al `rubro_por_defecto` de su sitio o a
`indumentaria`, como en el rollback de `V90`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V113` y antes que el de `V111`.

---

## `V113` — categorías de belleza

`Maquillaje`, `Cuidado de la Piel` y `Cuidado del Cabello` entran al rubro `belleza` (`CategoryGroups.CATEGORIAS_BELLEZA`, junto con `Perfume` y `Desodorante`). Es el par
de siempre: `BellezaClassifier` las produce y las filas de esta migración dejan que el FK `fk_productos_categoria` las acepte; sin ellas el upsert dice `"0 nuevos"`.
`BellezaClassifier` corre **antes** de `NonTextileGuard` (que veta `crema`, `gel`, `shampoo` y `protector solar` a propósito para las prendas), así que cada regla parte de
`KW_BELLEZA_VETO` (mascotas, autos, pintura, madera, telas, un `Perfume`/`Desodorante` en el nombre) y `Maquillaje` suma `KW_MAQUILLAJE_VETO` (sets de juguete como
`Mi Primer Set De Maquillaje` o el plural `Set De Maquillajes` de las jugueterías, y los estuches/organizadores). Una hoja curada que ubica la fila **fuera** de belleza
le gana a un nombre de belleza (un `shampoo` de auto o de perro), y también a `Perfume` (un LEGO con un frasco de perfume es `LEGO`).

Sub-categorías (donde hay filas reales que las respaldan, Oncity 2026-11-19): `Maquillaje` = `Labios`, `Uñas`, `Ojos`, `Rostro`; `Cuidado de la Piel` = `Protector Solar`,
`Corporal`, `Facial`; `Cuidado del Cabello` = `Tintura`, `Shampoo`, `Acondicionador`, `Tratamiento`; `Perfume` gana `Extracto` (`extrait`/`extracto`, 14 filas; "Extrait de
Parfum" antecede a `Eau de Parfum`). Las categorías de belleza no reciben sub de deporte. Sin paso de datos: la base de dev no tiene filas que estas palabras muevan.

### Rollback

```sql
-- >>> rollback:V113
UPDATE productos p
   SET categoria = 'Otros', sub_categoria = '',
       rubro = COALESCE((SELECT s.rubro_por_defecto FROM sitio s WHERE s.nombre = p.sitio), 'indumentaria')
 WHERE p.categoria IN ('Maquillaje', 'Cuidado de la Piel', 'Cuidado del Cabello');
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN ('Maquillaje', 'Cuidado de la Piel', 'Cuidado del Cabello');
DELETE FROM categoria_stats WHERE categoria IN ('Maquillaje', 'Cuidado de la Piel', 'Cuidado del Cabello');
DELETE FROM categoria WHERE nombre IN ('Maquillaje', 'Cuidado de la Piel', 'Cuidado del Cabello');
-- <<< rollback:V113
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Los productos vuelven a `Otros` y al rubro por defecto de su sitio; el
próximo scrape los reclasifica. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V114` y antes que el de `V112`.

---

## `V114` — seed de Oncity y su mapeo de hojas

Oncity (`www.oncity.com`, VTEX, tienda por departamentos): **49.854** productos en un scrape completo (1.278 s, 21 min), 20 departamentos y 559 hojas. El nodo `Supermercado`
(2.149 filas) se excluye en `ServicioPorNombreDeCategoria` y espera al rubro `supermercado`: quedan **47.705**. `rubro_forzado` en `NULL` y `rubro_por_defecto = 'hogar'` (los
neumáticos, la librería, los artículos de bebé y el equipamiento médico que ninguna categoría decide; tecnología es ~8 mil de las 47,7 mil). 325 hojas curadas (CTE de lookup,
sin categorías nuevas; las de belleza vienen de `V113`): cada hoja toma la categoría que domina sus filas (>= 60 %) salvo las curadas a mano; la hoja gana sobre el nombre
(`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). Cochecitos, cunas, chupetes, higiene bucal y femenina, espuma de afeitar y repuestos de afeitado van a `Otros` explícito (no hay
categoría y el nombre inventaría una); `Memorias` (RAM y tarjetas SD en la misma hoja), higiene corporal, suplementos, cargadores y accesorios gamer quedan sin mapear.

Medido (47.705 filas del scrape, sin Supermercado): `categoria != Otros` **67,6 %** (clasificador previo, sin curar; 15.445 `Otros`) → **91,9 %** (3.851 `Otros`); el clasificador
nuevo solo (sin hojas) ya da 75,2 %. Muestra al azar de 44 filas revisada a mano (41 bien; las 3 dudosas son del clasificador compartido: una pasta térmica en `Lubricante`, un
booster de auto en `Sillón`, una silla inflable de perro en `Silla`).

### Rollback

```sql
-- >>> rollback:V114
DELETE FROM sitio s WHERE s.sitio_key = 'oncity'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V114
```

`sitio_categoria` cae en cascada con el sitio; con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V115` y antes que el de `V113`.

---

## `V115` — seed de Somos Rex

Somos Rex (`somosrex.com`, Magento 2): ferretería, pinturería, electro, jardín e iluminación. `MagentoPage` lee 13 listados de departamento (24 tarjetas por página, `?p=N`;
`max_paginas = 200`, el departamento de pinturas pasa de 130 páginas) y toma el precio de `data-price-type="defaultPromoPrice"` cuando no hay `finalPrice`: el tema pone el precio
bajo la capa de promoción y, sin esa lectura, **cada tarjeta se descartaba**. Scrape real (2026-11-20, 1.720 s = 29 min) **4.584 productos distintos**; el `sitemap.xml` es de 2022 y
no sirve. Mixto: `rubro_forzado` en `NULL` y `rubro_por_defecto = 'construccion'` (el rubro de las pinturas y herramientas que el clasificador deja en `Otros`). Sin hojas curadas: un
listado de Magento no trae id de categoría, no hay árbol en `sitio_categoria`. El nombre es la única señal, y para esta tienda se endureció en dos puntos: (1) `NormalizerService.SITIOS_SOLO_HOGAR_Y_OBRA`
deja pasar sólo categorías de hogar, obra y deporte (un esmalte de 400 ml o un `Weber 20 Kg` salían como `Alimentos` con rubro `suplementos`, un `Rodillo Lana` como `Sweater`), y (2) las
marcas de pintura que encabezan el nombre (`Cetol`, `Recuplast Frentes`, `Vadex`, `Recufloor`...) y `latex`/`esmalte`/`laca`/`membrana` entran como keywords de las categorías existentes (`Pintura`, `Impermeabilizante`,
`Revestimiento`, `Moldura`), sin categorías nuevas. El género queda vacío (`GENERO_FIJO_POR_SITIO`): `MagentoPage` etiqueta toda tarjeta `mujer` por Las Pepas.

Medido (4.584 filas): `categoria != Otros` **75,3 %** (clasificador previo, con 310 `Alimentos` de pintura y rubros `suplementos` 310 / `oficina` 78 / `indumentaria` 37 / `tecnologia` 17) →
**77,0 %** (1.056 `Otros`; rubros `construccion` 3.939, `hogar` 623, `deporte` 22). Muestra al azar de 50 filas revisada a mano: 33 con la categoría correcta, 16 `Otros` honestos (rodillos de repuesto, escuadras, selladores y herramientas sin nombre de categoría) y 1 dudosa
(un sellador de pileta en `Accesorio de Pileta`). **Pasada de taxonomía (2026-11-20, mismas 4.584 filas):** `categoria != Otros` 77,0 % → **87,9 %** (554 `Otros`). Los grupos que caían a `Otros` se ubicaron en categorías que ya existen,
con *keywords* que **encabezan** el nombre (el espacio es el límite de palabra): pinturas y barnices por marca o producto (`Recuplast`, `Cetol`, `Casablanca`, `Baslac`, `Recufloor`, `Simil Madera`,
`Plastificante`, `Fijador Interior`, `Esmalte Epoxi/Albalux/Aerosol`), `Impermeabilizante` (`Membrana en pasta`, `Albafrent Techos`, `Recuplast Perdura`), `Enduido` (`Enduplast`, `Anclaflex`),
`Adhesivo` (cualquier nombre que empiece con `adhesivo`, más `Poxipol`, `Poxiran`, `La Gotita`, `Poximix`; veto de prótesis, uñas y bebé), `Accesorio de Pintura` (rodillos y pinceles con calificador
`epoxi`/`púas`/`galgo`..., `Repuesto Rodillo`, `Bandeja para rodillo`), `Lija` (`Pack X50 Unidades`, `3M` como prefijo de venta, `Viruta`), `Cinta Adhesiva`, `Herramienta Eléctrica`
(`Generador Eléctrico/Naftero`, `Llave de Impacto`, `Aparejo Eléctrico`, `Cepillo Eléctrico Carpintero`), `Herramienta Manual` (`Juego de Herramientas`, `Juego de Llaves`, `Engrampadora Manual`),
`Pequeño Electrodoméstico` (`Multiprocesadora`, `Mixer Minipimer`, `Purificador de Agua`), `Calefactor` (`Salamandra`), `Termo y Botella` (`Mate Stanley`), `Conservadora` (`Lunchera`),
`Limpieza de Auto` (`Pasta de Pulir`), `Cemento` (`Yeso`), `Iluminación` (la lámpara colgante ya no la veta `NonTextileGuard`) y `Silla`/`TV y Audio`/`Pantalón`/`Camisa` (permitidas en el filtro de la
tienda). Rubros: `construccion` 3.806, `hogar` 683, `oficina` 60 (las sillas: `Silla` es de oficina en todo el catálogo), `deporte` 22, `indumentaria` 8 (ropa de trabajo), `tecnologia` 5 (TVs con rack). Muestra
al azar de 36 filas: 27 con la categoría correcta y 9 `Otros` honestos (cuchillos x12, respirador, sellador híbrido, cantonera, raspador, membrana de marca). **Pregunta abierta:** las sillas de jardín
quedan en rubro `oficina`; moverlas pide un cambio de diseño (`Silla` en el grupo de hogar para todo el catálogo).

### Rollback

```sql
-- >>> rollback:V115
DELETE FROM sitio s WHERE s.sitio_key = 'somosrex'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V115
```

Con productos ya scrapeados no borra nada. No toca el CHECK de plataforma (`magento` viene de `V91`). Ya no es el bloque más nuevo: corre después del de `V116` y antes que el de `V114`.

---

## `V116` — seed de Sommier Center

Sommier Center (`sommiercenter.com`, Magento 2): colchones, sommiers, camas, respaldos, almohadas y sábanas. 10 listados de departamento (25 tarjetas por página, `?p=N`) que se
solapan: `MagentoPage` deduplica por slug. Scrape real (2026-11-20, 193 s) **448 productos distintos**. Mixto en nada: `rubro_forzado` en `NULL` y `rubro_por_defecto = 'hogar'`. Sin hojas curadas
(mismo motivo que `V115`). Los nombres se leen como ropa (`Sommier 1 Plaza y Media` → `Medias`, `Combo ... + Almohadas` → `Organización`), así que `SITIOS_SOLO_HOGAR` (la regla de Arredo)
deja pasar sólo categorías de hogar y manda el resto a `Otros`. Género vacío por `GENERO_FIJO_POR_SITIO`.

Medido (448 filas): `categoria != Otros` **95,3 %** (clasificador previo, pero 24 de esas filas eran `Medias`/`Organización`/`Conjunto` y los rubros `indumentaria` 19 y `oficina` 4 sobraban) →
**90,0 %** (45 `Otros`, todo `hogar`). **Pasada de taxonomía (2026-11-20):** `categoria != Otros` 90,0 % → **97,3 %** (12 `Otros`). `Respaldo` (10, el contexto ahora acepta `plaza`/`plazas`/`king`), `Base Sommier` y `Diván Cama` (`Cama`, 20) y las
almohadas con `cervical` o `gel` (`Ropa de Cama`, 3: una regla antes del `NonTextileGuard` y sin el veto `cervical`, que sigue valiendo para el resto) salen de `Otros`. Quedan **los 12 `Combo ... + Colchón + Respaldo`**:
un combo no es un tipo de producto y no tiene sustantivo líder, así que sigue en `Otros`. Muestra al azar de 36 filas: 36 bien; todo `hogar`.

### Rollback

```sql
-- >>> rollback:V116
DELETE FROM sitio s WHERE s.sitio_key = 'sommiercenter'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V116
```

Con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V117` y antes que el de `V115`.

---

## `V117` — categoría `Pila`

Las pilas no tenían categoría: 57 filas activas de 3 sitios caen en `Otros` (medido 2026-11-20). `Pila` es de hogar (`CategoryGroups.CATEGORIAS_HOGAR`, como los demás consumibles del
hogar): `HogarClassifier` la produce cuando el nombre **empieza** con `pila`/`pilas` (alcalinas, recargables, de botón) y no habla de una pileta de cocina (`KW_PILA_VETO`: `cocina`,
`lavadero`, `inox`, `bacha`...). Es el par de siempre: el keyword y la fila de esta migración; sin la fila el upsert dice `"0 nuevos"`. Sin paso de datos: el próximo scrape es la fuente de verdad.

### Rollback

```sql
-- >>> rollback:V117
UPDATE productos SET categoria = 'Otros' WHERE categoria = 'Pila';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Pila';
DELETE FROM categoria_stats WHERE categoria = 'Pila';
DELETE FROM categoria WHERE nombre = 'Pila';
-- <<< rollback:V117
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Los productos vuelven a `Otros` y el próximo scrape los reclasifica. Ya no es el bloque
más nuevo: en una cadena de rollbacks corre después del de `V118` y antes que el de `V116`.

---

## `V118` — `sub_categoria` y rubro de las sillas

`Silla` es una categoría de oficina (`CategoryGroups.categoriasOficina`), así que las 960 sillas activas de la base de dev eran `oficina` (874) o `tecnologia` (86, los sitios que lo fuerzan): una silla de
comedor, de jardín o de bebé figuraba como mueble de oficina. Ahora `SubcategoryResolver` les da `sub_categoria` por nombre (minúscula, como las de `V103`) con este orden de precedencia (el primero que
coincide gana): `gamer` (`gamer`, `gaming`, `throne`), `oficina` (`oficina`, `ergonómica`, `ejecutiva`, `escritorio`, `giratoria`, `mesh`, `pc`...), `infantil` (`bebé`, `comer`, `niños`, `montessori`,
`maxi cosi`, `booster`...), `exterior` fuerte (`jardín`, `exterior`, `outdoor`, `playa`, `camping`, `director`, `pesca`, `rattan`, `outzen`...), `comedor` (`comedor`, `eames`, `tulip`, `banqueta`, `taburete`,
`bar`, `mecedora`...) y, último, `plegable` suelto (`exterior`): "silla de comedor plegable" es de comedor y "sillón director ejecutivo" de oficina. Sin señal no hay sub (abstención: el comportamiento de hoy).

El rubro sale de una tabla de datos (desde `V138`, `categoria_rubro`; antes `CategoryGroups.rubroDeSubcategoria`): `Silla|comedor`, `Silla|exterior` y `Silla|infantil` son `hogar`; `gamer` y `oficina` no tienen entrada (siguen en `oficina`).
`RubroResolver.resolver(sitio, categoria, rubroPrevio, sub)` la consulta **sólo en un sitio sin `rubro_forzado`**, justo antes de la rama que manda las categorías de oficina a `oficina`: todas las
ramas forzadas (`tecnologia`, `oficina`, `suplementos`, `construccion`, `hogar`) devuelven antes, así que un sitio forzado se comporta exactamente como antes. `NormalizerService` resuelve la sub **antes**
del rubro (la sub sólo depende de nombre y categoría) y `ProductRepository.aplicarReclasificacionAuditada` pasa la sub que recibe.

La migración hace lo mismo sobre las filas guardadas: un blob de una línea (`prioridad|sub|palabras`) y un `position(' palabra ' IN ' nombre ')` con los acentos de `AccentStripper` quitados y la puntuación
conservada, igual que Java (`comedor/jardin` es un solo token). Una transacción, `SET CONSTRAINTS ALL IMMEDIATE` antes del `UPDATE` (trigger diferido de `V40`); activas e inactivas; las bloqueadas
(`bloqueado_por`) no se tocan, como en `V103`.

Copia de la base de dev (1.009 filas `Silla`, 960 activas, `scraper_ownpages`): antes todas sin sub, `oficina` 896 y `tecnologia` 113; después `comedor` 217 (214 `hogar` + 3 `oficina` de un sitio forzado), `exterior` 179,
`infantil` 74 (las tres `hogar`), `gamer` 183 (74 `oficina` + 109 `tecnologia`), `oficina` 157 y 199 sin sub (196 `oficina` + 3 `tecnologia`). La comparación del `UPDATE` contra `SubcategoryResolver` y `RubroResolver` sobre las
1.009 filas da **0 diferencias** (`V118SillaSubcategoriaTest` hace lo mismo sobre filas sintéticas de un sitio libre y dos forzados).

### Rollback

```sql
-- >>> rollback:V118
UPDATE productos p
   SET sub_categoria = '',
       rubro = CASE WHEN COALESCE(s.rubro_forzado, '') = '' THEN 'oficina' ELSE p.rubro END
  FROM sitio s
 WHERE s.sitio_key = p.sitio_key AND p.categoria = 'Silla' AND p.bloqueado_por IS NULL;
-- <<< rollback:V118
```

Las sillas de un sitio libre vuelven a `oficina` y las de un sitio forzado conservan su rubro; el próximo scrape las reclasifica. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V121` y antes
que el de `V117`. No cambia ningún esquema, así que los rollbacks viejos de la plataforma no lo necesitan.

---

## `V121` — plataforma `sfcc`

Dexter (`dexter.com.ar`) y Moov (`moov.com.ar`), del mismo grupo, corren Salesforce Commerce Cloud (Demandware). `SfccPage` lee el controlador `Search-UpdateGrid`, así que
hace falta un valor de plataforma propio: `sitio_plataforma_check` (CHECK, no tabla, como `V6`) pasa a 20 valores. Los sitios se siembran en `V122` (Dexter) y `V123` (Moov). Las otras
copias del vocabulario viajan en el mismo commit: `SitiosRepository.PLATAFORMAS_VALIDAS`, `ScraperFactory.PAGINAS`, `PlatformVocabularySyncTest` (puntero) y `ScraperFactoryPlatformTest`.

### Rollback

```sql
-- >>> rollback:V121
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco','hadriatica','kevingston','magento'));
-- <<< rollback:V121
```

El orden es obligatorio: mientras haya una fila `sfcc` el CHECK angosto la rechaza, así que corren antes los rollbacks de `V123` y `V122` (que borran Moov y Dexter). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V122` y antes que el de `V118` (que no cambia esquema).

---

## `V122` — seed de Dexter y su mapeo de hojas

Dexter (`dexter.com.ar`, Salesforce Commerce Cloud): retail deportivo multimarca (calzado, indumentaria y accesorios de fútbol, running, training, natación, tenis y pádel, hockey, ciclismo, outdoor). `SfccPage` pagina
`Search-UpdateGrid?cgid=root&srule=lowest-price` de a 100 tarjetas (el orden por relevancia perdió ~20 de 9.940 tarjetas por reordenamientos entre pedidos; por precio no). Scrape real (2026-11-20, 77 s) **9.941 productos**,
los 9.941 que anuncia el sitio. Sin `rubro_forzado` ni `rubro_por_defecto` (como Sportline): decide `RubroResolver` por categoría.

La tarjeta no trae categoría, pero su payload de tracking lista hasta cinco ids, mezclados con campañas (`cyberweek`, `marcas-nike`). Los de taxonomía son
`<hombre|mujer|categorias-infantil-nino|-nina>-<calzado|indumentaria|accesorios>[-<hoja>]`: la hoja sin género (`calzado-zapatillas`) es la categoría del sitio y su `origen_id` es un hash de esa clave
(`SfccPage.idDeHoja`, estable porque `String.hashCode()` está especificado), así que una fila sirve a hombre, mujer e infantil. El género sale del prefijo (los dos adultos = `unisex`). 93 % de las tarjetas (9.252) trae un id de
taxonomía; el 7 % restante lo pierde en el corte de cinco ids y queda sin hoja ni género (decide el nombre).

Hojas: sin categorías nuevas. El clasificador por nombre ya acierta en calzado e indumentaria (esas hojas quedan sin mapear, así conserva `Zapatilla Running` vs `Zapatilla Urbana`), pero se abstenía o fallaba en los accesorios:
palos de hockey, raquetas, protectores bucales, silbatos y sogas caían a `Otros`; un pack de medias era `Conjunto` (283 filas); guantes de arquero, `Botines` o `Guante de Trabajo`; antiparras de natación, `Protección Personal`.
La hoja curada le gana al nombre en esta tienda (`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). 115 hojas mapeadas.

Medido (9.941 filas, activas): `categoria != Otros` **96,9 %** (clasificador previo, sin hojas; 307 `Otros`) → **99,8 %** (21 `Otros`, ninguno con hoja); `Conjunto` pasa de 397 a 99 (los packs de medias son `Medias`).
Rubros: `indumentaria` 9.227, `deporte` 599, `hogar` 110 (botellas, toallas, conservadoras y una silla de camping: `Termo y Botella`/`Toalla`/`Conservadora` son categorías de hogar), resto 5. Género: hombre 3.746, mujer 2.487, unisex 2.285,
infantil 1.252, vacío 171. Muestra al azar de 32 filas revisada a mano: 32 con categoría, rubro y género razonables. **Huecos que siguen** (clasificador compartido, pregunta abierta): `Zapatillas Asics Gel ...` (6 filas) queda en `Otros`
aunque el nombre dice zapatillas, y `Ciclista` / `Body` / `Tapabocas` no tienen categoría.

### Rollback

```sql
-- >>> rollback:V122
DELETE FROM sitio s WHERE s.sitio_key = 'dexter'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V122
```

`sitio_categoria` cae en cascada con el sitio; con productos ya scrapeados no borra nada. No toca el CHECK de plataforma (`sfcc` viene de `V121`). Ya no es el bloque más nuevo: corre después del de `V123` y antes que el de `V121`.

---

## `V123` — seed de Moov y su mapeo de hojas

Moov (`moov.com.ar`): mismo grupo y misma tienda SFCC que Dexter, más urbana (zapatillas, indumentaria, mochilas, gorras y medias de Nike, adidas, Puma, Converse, Fila). Scrape real (2026-11-20, 39 s) **3.614 productos**, los 3.614 que anuncia el sitio.
El 95 % de las tarjetas (3.440) trae hoja; los `origen_id` son los mismos hashes que los de Dexter y las filas van por sitio. Sin `rubro_forzado` ni `rubro_por_defecto`. 27 hojas de accesorios mapeadas (packs de medias, cordones, kits de limpieza, morrales).

Medido (3.614 filas): `categoria != Otros` **98,6 %** (50 `Otros`) → **99,8 %** (6 `Otros`); `Conjunto` baja de 111 a 19. Rubros: `indumentaria` 3.597, `hogar` 12, `deporte` 4, `suplementos` 1. Género: hombre 1.492, mujer 1.110, unisex 585,
infantil 378, vacío 49. Muestra al azar de 32 filas revisada a mano: 32 razonables.

### Rollback

```sql
-- >>> rollback:V123
DELETE FROM sitio s WHERE s.sitio_key = 'moov'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V123
```

Con productos ya scrapeados no borra nada. No toca el CHECK de plataforma. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V124` y antes que el de `V122`.

---

## `V124` — plataforma `odoo`

Macstation (`macstation.com.ar`) y Gentech (`gentech.com.ar`) corren Odoo `website_sale`. `OdooPage` lee el listado renderizado en el servidor (`/shop`, `/shop/page/N`), así que hace falta un valor de plataforma propio:
`sitio_plataforma_check` (CHECK, no tabla, como `V6`) pasa a 21 valores. Los sitios se siembran en `V125` (Macstation) y `V126` (Gentech). Las otras copias del vocabulario viajan en el mismo commit:
`SitiosRepository.PLATAFORMAS_VALIDAS`, `ScraperFactory.PAGINAS`, `PlatformVocabularySyncTest` (puntero) y `ScraperFactoryPlatformTest`.

### Rollback

```sql
-- >>> rollback:V124
ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
    CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                          'monkyforce','maximus','fullh4rd','compragamer',
                          'qloud','oscommerce','inpro','morashop','prestashop',
                          'gamerfactory','ambiancedeco','hadriatica','kevingston','magento','sfcc'));
-- <<< rollback:V124
```

El orden es obligatorio: mientras haya una fila `odoo` el CHECK angosto la rechaza, así que corren antes los rollbacks de `V126` y `V125` (que borran Gentech y Macstation). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V126` y `V125`
y antes que el de `V123` (que no cambia esquema).

---

## `V125` — seed de Macstation

Macstation (`macstation.com.ar`, Odoo `website_sale`): revendedor Apple (Mac, iPad, iPhone, Watch, AirPods) con accesorios de terceros (fundas, cables, mochilas de Targus, ItSkins, UAG, Adam Elements, Speck). `OdooPage` pagina
`/shop/page/N` (20 tarjetas, 47 páginas; `?ppg=` se ignora). Scrape real (2026-11-20, 67 s por HTTP plano) **932 tarjetas, 930 productos**: `10% / 20% de descuento tarjeta de crédito` son dos "productos" de $1,21 que `OdooPage` descarta.
`rubro_por_defecto = 'tecnologia'` y no `rubro_forzado` (uno forzado rompería los rollbacks documentados de `V24`/`V27`/`V45`, que angostan ese CHECK). Sin `monomarca`: Apple es la mayoría, pero no todo. Sin hojas: el listado Odoo
no trae id de categoría, así que decide el nombre.

### Rollback

```sql
-- >>> rollback:V125
DELETE FROM sitio s WHERE s.sitio_key = 'macstation'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V125
```

Con productos ya scrapeados no borra nada. No toca el CHECK de plataforma (`odoo` viene de `V124`). Ya no es el bloque más nuevo: corre después del de `V126` y antes que el de `V124`.

---

## `V126` — seed de Gentech

Gentech (`gentech.com.ar`, Odoo `website_sale`, otro tema que Macstation): una sola marca de suplementos (GenTech / AFA). Scrape real (2026-11-20, 3 s por HTTP plano, `Accept-Language: es-AR`) **45 productos** en 3 páginas (21 + 21 + 3):
sin el idioma el sitio redirige a `/en/shop` y formatea los precios como `43,900.00`, y `OdooPage` lee los dos formatos. Tienda de marca propia: `monomarca = true` (`NormalizerService` asigna `marca = sitio.nombre`; los nombres casi nunca dicen
Gentech) y `Gentech` es una fila de `marca`, o `fk_productos_marca` (`V52`) rechaza todos los productos y el scrape dice "0 nuevos". `rubro_por_defecto = 'suplementos'` y no `rubro_forzado` (mismo motivo que `V125`). Sin hojas.

### Rollback

```sql
-- >>> rollback:V126
DELETE FROM sitio s WHERE s.sitio_key = 'gentech'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Gentech'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre);
-- <<< rollback:V126
```

Con productos ya scrapeados no borra nada. No toca el CHECK de plataforma. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V127` y antes que el de `V125`.

---

## `V127` — categoría `Accesorio Apple`

Lo que se vende **para** un equipo de Apple (fundas, correas, protectores de pantalla, soportes, el Apple Pencil) no tenía categoría: caía en `Otros`, en `Reloj` (las correas), en `Tablet` (el Pencil) o, por un color del nombre, en `Jean`, `Botas` o
`Calza`. `Accesorio Apple` es de tecnología (`CategoryGroups.CATEGORIAS_TECH`) y su `sub_categoria` es el equipo que el nombre nombra primero: `iPad` (también el Apple Pencil), `MacBook` (Mac, iMac), `AirPods` y `Apple Watch` (también "para caja de
44 mm"). Un AirTag y sus accesorios no tienen sub: no es cosa de AirPods. Un accesorio que además nombra un iPhone sigue siendo de `Celular` (la convención de siempre), y uno genérico de tablet o notebook que no nombra un equipo de Apple se queda donde
está. Es el par de siempre: `EcosistemaAppleClassifier` (+ `SubcategoryResolver`) y la fila de esta migración; sin la fila el upsert dice `"0 nuevos"`. En la lista de `NormalizerService.OTROS_EQUIPOS_QUE_NO_CEDEN`: el nombre le gana a una hoja `Celular`.

Como `V103` y `V118`, la migración también **reubica las filas ya guardadas** con la misma regla que el clasificador (un solo literal `clave|palabras`, sin salto de línea: Sonar), sin tocar las bloqueadas a mano ni las de
`Llavero`, `Organización`, `Juguete`, `LEGO` y `Figura Coleccionable` (sus reglas de sustantivo líder corren antes). El rubro de una fila movida es el que `RubroResolver` da a una categoría de tecnología (un sitio con rubro forzado lo conserva). Es
idempotente. Probado sobre una copia de la base de dev (`pg_dump`) más las 930 filas de Macstation del scrape del 2026-11-20: el clasificador viejo contra el nuevo cambia **264 filas** (238 de Macstation, 26 de Oncity: correas, fundas y Apple Pencil), todas pasan a `Accesorio Apple` y ninguna cambia otra cosa (de `Otros` 168, `Reloj` 89, `Tablet` 4, `Celular` 3); la migración sobre esa copia deja **264** filas en `Accesorio Apple`, con la misma sub y el mismo rubro que el resolver de Java: 0 diferencias. Dos reglas de Java corren antes (`OrganizacionHogarClassifier`: "Funda Organizadora ... para Cargador MacBook"; la `NonTextileGuard`: una "Pulsera ... para Apple Watch" no llega a la regla), y por eso `organizadora`/`organizador` son del veto y `pulsera` no es líder de correa.

### Rollback

```sql
-- >>> rollback:V127
UPDATE productos SET categoria = 'Otros', sub_categoria = '' WHERE categoria = 'Accesorio Apple';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Accesorio Apple';
DELETE FROM categoria_stats WHERE categoria = 'Accesorio Apple';
DELETE FROM categoria WHERE nombre = 'Accesorio Apple';
-- <<< rollback:V127
```

**El orden es obligatorio** (FK de `productos`, `sitio_categoria` y `categoria_stats` hacia `categoria`). Los productos vuelven a `Otros` y el próximo scrape los reclasifica. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V129` y `V128` y antes que el de `V126`.

---

## `V128` — `sub_categoria` de `Pequeño Electrodoméstico` y `TV y Audio`

Las dos categorías sin subcategoría más grandes (3.225 y 1.854 filas activas, 0 con sub) ahora la tienen, y la decide **el sustantivo líder** del nombre (tras saltear el prefijo de venta de `TextoClasificable.sinPrefijoDeVenta`, más `set`, `kit`, `mini`, `pack` y las marcas `Philips`/`GA.MA`): "Soporte para Smart TV 65" es `Soporte`, "Accesorio / Repuesto / Filtro para cafetera" es `Accesorio y Repuesto` y nunca `Cafetera`. Un nombre que ninguna regla reclama queda con sub vacía: no hay catch-all.

- `Pequeño Electrodoméstico` (13): `Accesorio y Repuesto`, `Afeitadora y Cortadora`, `Batidora y Mixer`, `Cafetera`, `Depiladora`, `Freidora`, `Licuadora y Exprimidor`, `Pava Eléctrica`, `Plancha de Ropa`, `Planchita y Rizador`, `Procesadora`, `Secador de Pelo`, `Tostadora y Sandwichera`. "Plancha" es de ropa solo con una señal de ropa (vapor, seca, vertical) y de pelo con una de cabello (pelo, cabello, GA.MA, titanium...); `Plancha de asar` queda vacía.
- `TV y Audio` (10): `Barra de Sonido`, `Consola y Mixer`, `Equipo de Música`, `Handy`, `Parlante` (también bafle, torre de sonido, sistema portátil, monitores de estudio), `Proyector`, `Radio`, `Soporte` (también trípode y brazo), `Televisor` (`Smart ...`, `TV ...`, `65"...`) y `Tocadiscos`.
- Un combo, un kit o un set se lee por el primer producto que nombra: "Combo Licuadora + Batidora" es `Licuadora y Exprimidor`, "Combo Batidora + Licuadora" es `Batidora y Mixer`.
- En ese momento no había FK ni tabla de subcategorías, así que la migración no insertó nada aparte. Desde `V151` sí las hay: una sub nueva exige su fila en `sub_categoria`.

El vocabulario es **un solo literal** de una línea (filas `cat|sub|líderes|alguna|veto` separadas por `;`, palabras por `,`; sin salto de línea: Sonar), el mismo texto que `ElectroSubcategoryResolver.VOCABULARIO`; las reglas se prueban en orden y gana la primera. La migración lleva `SET CONSTRAINTS ALL IMMEDIATE`, no toca las filas con `bloqueado_por`, cubre activas e inactivas y solo escribe las filas cuya sub cambia (idempotente). Antes de normalizar, el nombre pierde acentos, pasa a minúsculas y cambia `/ : , ; + ( ) [ ]` por espacios, así que `Parlante/Bluetooth` lidera con `parlante`. `V128ElectroTvAudioAgreementTest` corre la migración y el resolver sobre los mismos 601 nombres reales y exige 0 diferencias.

Medido sobre las filas activas (`activo IS NOT FALSE`) de la base de dev, con la misma regla en un `SELECT`: `Pequeño Electrodoméstico` pasa de 0 % a **83,2 %** con sub (2.682 de 3.225) y `TV y Audio` de 0 % a **96,9 %** (1.796 de 1.854). Lo que queda sin sub son familias chicas: molinillos, helados/pan/donas, soda, masajeadores y yogurteras en el electro; antenas, DVR, streaming y grabadoras en audio.

El ML queda desactualizado hasta el próximo `POST /api/ml/aplicar`: con sub, `clave_de_precio` puntúa cada producto contra `<categoría>|<sub>` (con al menos `MIN_GROUP` productos), y una pava ya no se compara con una cafetera.

### Rollback

```sql
-- >>> rollback:V128
UPDATE productos SET sub_categoria = ''
 WHERE categoria IN ('Pequeño Electrodoméstico', 'TV y Audio')
   AND sub_categoria IN ('Accesorio y Repuesto', 'Afeitadora y Cortadora', 'Batidora y Mixer', 'Cafetera', 'Depiladora', 'Freidora',
                         'Licuadora y Exprimidor', 'Pava Eléctrica', 'Plancha de Ropa', 'Planchita y Rizador', 'Procesadora',
                         'Secador de Pelo', 'Tostadora y Sandwichera', 'Barra de Sonido', 'Consola y Mixer', 'Equipo de Música',
                         'Handy', 'Parlante', 'Proyector', 'Radio', 'Soporte', 'Televisor', 'Tocadiscos');
-- <<< rollback:V128
```

Antes de `V128` las dos categorías no tenían subcategoría, así que vaciar estos valores las deja como estaban. No hay FK de por medio: el orden con las otras migraciones no importa. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V130` y `V129` y antes que el de `V127`. Un `renormalizar` posterior vuelve a escribir las subs desde Java.

---

## `V129` — `sub_categoria` de `Iluminación` y `Mueble`

Las dos categorías sin subcategoría que seguían (2.099 y 1.955 filas activas, 0 con sub) ahora la tienen, con el vocabulario del comercio argentino y no el genérico: `Lamparita` (el foco, no `Lámpara`), `Velador`, `Plafón`, `Aplique`, `Alacena`, `Bajo Mesada`, `Despensero`, `Chifonier`, `Rack de TV`. La decide **el sustantivo líder** del nombre, igual que en `V128` (prefijo de venta de `TextoClasificable.sinPrefijoDeVenta`, `set`, `kit`, `mini`, y acá además `hue` y `philips`: "Philips Hue Plafón" lidera con `plafon`). Lo que ninguna regla reclama queda con sub vacía: no hay catch-all.

- `Iluminación` (14): `Aplique` (también `Tortuga`), `Colgante` (también `Lámpara colgante`, `araña`), `Farol y Estaca`, `Guirnalda` (también `Cortina led`), `Lamparita`, `Lámpara de Pie`, `Luz de Emergencia`, `Panel y Listón` (también `Tubo led`), `Plafón`, `Portalámpara` (también `Florón`), `Reflector` (también `Proyector led`), `Spot` (también `Cabezal` y `Riel`), `Tira LED` y `Velador` (también `Lámpara de escritorio / mesa`).
- `Mueble` (13): `Alacena`, `Aparador` (también `Buffet`, `Bahiut`), `Bajo Mesada`, `Biblioteca`, `Chifonier`, `Cocina Modular`, `Cómoda y Cajonera`, `Despensero`, `Mesa de Luz` (también `Mesita de noche`), `Portahorno` (también `Mueble para microondas`), `Rack de TV` (también `Mueble para TV`, `Panel de TV`, `Centro de entretenimiento`), `Vajillero` y `Zapatero` (también `Botinero`).
- `lámpara`, `led` y `luz` no deciden solos: el segundo sustantivo manda. "Lámpara LED E27 9 W", "Led Filamento" y "Luz Led Bulbo" son `Lamparita`; "Lámpara de pie" `Lámpara de Pie`; "Lámpara colgante" `Colgante`; "Lámpara escritorio / mesa" `Velador`; "Led Plafón" `Plafón`. Un `Led ... E27` con la palabra `reflectora` es la lamparita reflectora, no un `Reflector`.
- Un combo, un kit o un set de **cocina** es `Cocina Modular` ("Combo De Cocina Alacena + Bajo Mesada" no es una `Alacena`); un combo de otra cosa se lee por la primera pieza que nombra ("Combo 2 Bajo Mesadas" es `Bajo Mesada`).
- Quedan vacíos a propósito: `Placard` y `Ropero` (62 filas, todas de Naldo, que los manda a `Mueble`; la categoría `Placard` ya existe), `Mesa` ratona, de centro o de comedor, `Esquinero` (sillón o ferretería según la fila), `Respaldo`, `Sillón`, los `bajo consumo`, las llaves y tomacorrientes (48 filas de Macroled que son de `Llave de Luz`; ver `KNOWN_ISSUES.md`) y los proyectores de video o de galaxia.
- No hay FK ni tabla de subcategorías, así que la migración no inserta nada aparte. Ninguna de las dos recibe el tier 2 deportivo.

El vocabulario es **un solo literal** de una línea, el mismo texto que `HogarSubcategoryResolver.VOCABULARIO` (mecanismo en `LeadingNounRules`, compartido con `ElectroSubcategoryResolver`); la migración lo recorre con un `LATERAL` en vez de las CTE de `V128` (misma regla, otra forma, para que Sonar no la cuente como copia). Lleva `SET CONSTRAINTS ALL IMMEDIATE`, no toca las filas con `bloqueado_por`, cubre activas e inactivas y solo escribe las filas cuya sub cambia (idempotente). `V129HogarAgreementTest` corre la migración y el resolver sobre los mismos 738 nombres y exige 0 diferencias.

Medido sobre las filas activas (`activo IS NOT FALSE`) de una copia de la base de dev: `Iluminación` pasa de 0 % a **82,3 %** con sub (1.727 de 2.099) y `Mueble` de 0 % a **86,0 %** (1.681 de 1.955). Sin sub quedan, en `Iluminación`, lámparas decorativas o infantiles, pantallas, aros de luz y fuentes; en `Mueble`, lo de la lista anterior.

### Rollback

```sql
-- >>> rollback:V129
UPDATE productos SET sub_categoria = ''
 WHERE categoria IN ('Iluminación', 'Mueble')
   AND sub_categoria IN ('Aplique', 'Colgante', 'Farol y Estaca', 'Guirnalda', 'Lamparita', 'Lámpara de Pie',
                         'Luz de Emergencia', 'Panel y Listón', 'Plafón', 'Portalámpara', 'Reflector', 'Spot', 'Tira LED', 'Velador',
                         'Alacena', 'Aparador', 'Bajo Mesada', 'Biblioteca', 'Chifonier', 'Cocina Modular', 'Cómoda y Cajonera',
                         'Despensero', 'Mesa de Luz', 'Portahorno', 'Rack de TV', 'Vajillero', 'Zapatero');
-- <<< rollback:V129
```

Antes de `V129` las dos categorías no tenían subcategoría, así que vaciar estos valores las deja como estaban. No hay FK de por medio. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V130` y antes que el de `V128` (que a su vez corre antes que el de `V127`). Un `renormalizar` posterior vuelve a escribir las subs desde Java.

---

## `V130` — `sub_categoria` de `Ropa de Cama` y `Colchón`

`Ropa de Cama` (1.626 filas activas) y `Colchón` (1.456) no tenían subcategoría. La ropa de cama la decide **el sustantivo líder** (igual que `V128` y `V129`); un colchón siempre lidera con `colchón` o `sommier`, así que su sub es **el tamaño en plazas**, como lo vende el comercio argentino. El tamaño no es un sustantivo líder: la regla usa el mismo mecanismo (`LeadingNounRules`, sin cambios), con `colchon`, `sommier`, `conjunto`, `bicama` como líderes y el tamaño en la columna `alguna`.

- `Ropa de Cama` (8): `Acolchado`, `Almohada`, `Cubrecama` (también `Cover` y `Quilt`), `Frazada y Manta` (también `Cobertor`, `Pie de cama`), `Funda` (de almohada, de plumón, nórdica), `Juego de Sábanas` (también `Sábana` suelta y `Juego de cama`; "juego" necesita `sábana`/`cama` detrás), `Plumón` (también `Edredón`, `Nórdico`) y `Protector` (`Cubrecolchón`, `Cubresommier`, funda de colchón).
- `Colchón` (6): `1 Plaza` (80 y 90 x 190/200), `1 1/2 Plaza` (100 x 190/200, "plaza y media"), `2 Plazas` (130 y 140), `2 1/2 Plazas` (150 x 190, "2 plazas y media"), `Queen` (160) y `King` (180 y 200 x 200, "king size", "super king"). El valor se guarda sin `½` porque su slug chocaría con `1 Plaza`. Se leen "1 1/2 plazas", "1.5 plazas", `100x190`, `100 x 190` y las medidas en metros que imprime Inducol (`1.00x0.20x1.90`). La marca `King Koil` y la palabra `king` suelta no deciden: solo cuentan las medidas o `king size`. Sommier, conjunto, bicama y colchón del mismo tamaño llevan la misma sub.
- Quedan vacíos a propósito: los colchones sin medida en el nombre (`Inducol Cardiel`, `King Koil G22`), las cunas (60x120, 75x140), y lo que no es de la categoría: en `Colchón`, `Protector`, `Cama`, `Base` y `Almohada` (15 filas); en `Ropa de Cama`, `Poncho` (de toalla o cambiador), `Bata`, `Almohadón` decorativo, `Bolsa de Dormir` y `Relleno` (unas 55 filas; ver `KNOWN_ISSUES.md`).
- No hay FK ni tabla de subcategorías. Ninguna de las dos categorías recibe el tier 2 deportivo.

El vocabulario es **un solo literal** de una línea, el mismo texto que `CamaSubcategoryResolver.VOCABULARIO`. La migración lleva `SET CONSTRAINTS ALL IMMEDIATE`, no toca las filas con `bloqueado_por`, cubre activas e inactivas y solo escribe las filas cuya sub cambia (idempotente); recorre las reglas con un `LEFT JOIN LATERAL` y `DISTINCT ON`, otra forma que las de `V128` y `V129` para que Sonar no la cuente como copia. `V130CamaAgreementTest` corre la migración y el resolver sobre los mismos 725 nombres y exige 0 diferencias.

Medido sobre las filas activas (`activo IS NOT FALSE`) de una copia de la base de dev: `Ropa de Cama` pasa de 0 % a **95,6 %** con sub (1.555 de 1.626) y `Colchón` de 0 % a **92,7 %** (1.350 de 1.456).

### Rollback

```sql
-- >>> rollback:V130
UPDATE productos SET sub_categoria = ''
 WHERE (categoria = 'Ropa de Cama'
        AND sub_categoria IN ('Acolchado', 'Almohada', 'Cubrecama', 'Frazada y Manta', 'Funda', 'Juego de Sábanas', 'Plumón', 'Protector'))
    OR (categoria = 'Colchón'
        AND sub_categoria IN ('1 Plaza', '1 1/2 Plaza', '2 Plazas', '2 1/2 Plazas', 'Queen', 'King'));
-- <<< rollback:V130
```

Antes de `V130` las dos categorías no tenían subcategoría, así que vaciar estos valores las deja como estaban. No hay FK de por medio. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V131` y antes que el de `V129`. Un `renormalizar` posterior vuelve a escribir las subs desde Java.

---

## `V131` — `sub_categoria` de `Herramienta Manual`

`Herramienta Manual` (1.611 filas activas) no tenía subcategoría. La decide **el sustantivo líder** del nombre, con los nombres de una ferretería argentina; el prefijo de venta que se saltea es el de `V128`, más `juego`, `piezas` y `completo`: "Juego de destornilladores" es `Destornillador y Puntas`, "Juego de bocallaves" es `Llave y Tubo` y "Set de herramientas 100 piezas" es `Juego y Set`.

- Los 12 valores: `Albañilería` (llana, fratacho, cuchara, pala, pico, ventosa de baldosa), `Corte y Limado` (serrucho, arco de sierra, tijera, cutter, hacha, formón, lima, cortafrío, cortavidrio, cepillo de carpintero), `Destornillador y Puntas`, `Engrampadora y Remachadora`, `Espátula y Rasqueta`, `Juego y Set` (herramientas, caja de herramientas, maletín, gabinete), `Llave y Tubo` (llave, bocallave, tubo, dado, crique), `Martillo y Maza`, `Medición` (nivel, cinta métrica, escuadra, medidor, calibre, plomada, tester), `Pinza y Alicate`, `Pistola de Silicona` y `Prensa y Morsa` (también sargento).
- Toda regla veta las palabras de herramienta de potencia (eléctrica, inalámbrica, batería, `18v`, `20v`, neumática, taladro, amoladora): un taladro mal clasificado acá queda sin sub. Las reglas de `Medición` no vetan batería ni inalámbrica, porque un nivel láser a batería sigue siendo un instrumento de medida; una herramienta aislada para electricista (`1000v`, "Electricista") sí lleva sub.
- Quedan vacíos a propósito: `llave de paso` y `llave de luz` (no hay ninguna en esta categoría), la cinta adhesiva o de teflón, el cepillo de alambre, las mechas y puntas sueltas de taladro, el cabo de repuesto, el soplete, la bomba, la engrasadora, el aparejo y la terraja, y las `pistola` de aire o a batería.
- No hay FK ni tabla de subcategorías. La categoría no recibe el tier 2 deportivo.

El vocabulario es **un solo literal** de una línea, el mismo texto que `HerramientaSubcategoryResolver.VOCABULARIO` (mecanismo en `LeadingNounRules`). La migración lleva `SET CONSTRAINTS ALL IMMEDIATE`, no toca las filas con `bloqueado_por`, cubre activas e inactivas y solo escribe las filas cuya sub cambia (idempotente); elige la primera regla con un `array_agg ... ORDER BY` sobre un `JOIN`, otra forma que las de `V128` a `V130`, para que Sonar no la cuente como copia. `V131HerramientaAgreementTest` corre la migración y el resolver sobre los mismos 725 nombres y exige 0 diferencias.

Medido sobre las filas activas (`activo IS NOT FALSE`) de una copia de la base de dev: `Herramienta Manual` pasa de 0 % a **84,4 %** con sub (1.360 de 1.611).

### Rollback

```sql
-- >>> rollback:V131
UPDATE productos SET sub_categoria = ''
 WHERE categoria = 'Herramienta Manual'
   AND sub_categoria IN ('Albañilería', 'Corte y Limado', 'Destornillador y Puntas', 'Engrampadora y Remachadora', 'Espátula y Rasqueta',
                         'Juego y Set', 'Llave y Tubo', 'Martillo y Maza', 'Medición', 'Pinza y Alicate', 'Pistola de Silicona',
                         'Prensa y Morsa');
-- <<< rollback:V131
```

Antes de `V131` la categoría no tenía subcategoría, así que vaciar estos valores la deja como estaba. No hay FK de por medio. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V132` y antes que el de `V130`. Un `renormalizar` posterior vuelve a escribir las subs desde Java.

---

## `V132` — `sub_categoria` de `Bicicleta`

`Bicicleta` (1.287 filas activas: Oncity 960, Naldo 129, Cetrogar 104) casi siempre lidera con `bicicleta`, así que la sub es el **tipo de bici**, con los nombres del comercio argentino. El tipo sale de una palabra explícita del nombre; solo si no hay, decide el **rodado**.

- Los 10 valores: `BMX` (también `freestyle`, `stunt`, `dirt jump`), `Camicleta` (la bici de equilibrio, sin pedales), `Eléctrica`, `Infantil` (`niños`, `nena`, `nene`, `kids`, `rueditas`, y el rodado 12 a 16), `Mountain Bike` (`mtb`, `mountain`, `moutain`, y el rodado 27,5 y 29), `Paseo y Playera` (también `vintage`, `classic`, `city`), `Plegable`, `Ruta` (`carrera`, `gravel`, `700c`), `Triciclo` y `Urbana / Fixie` (`urbana`, `urban`, `fixie`).
- Orden de las reglas (gana la primera): camicleta, triciclo, eléctrica, plegable, BMX, bici fija, infantil por palabra, infantil por rodado 12 a 16, ruta, urbana, mountain bike por palabra, paseo, mountain bike por rodado 27,5 y 29, infantil por rodado 18 y 20 (sin `dama`, `lady`, `mujer`, `adulto`, `hombre`, `varon` ni `plegable`). Por eso "Bicicleta de paseo R16 con cantimplora" es `Infantil` y "Bicicleta Paseo R29" es `Paseo y Playera`.
- El rodado se lee como `R29`, `R 29`, `Rodado 29`, `Rod 29`, `Rod. 29`, `R27.5`, `27,5` y, pegado a la palabra `bicicleta`, "Bicicleta 29 ...". `700c` es `Ruta`. **R26 solo no decide** (la misma medida es playera o mountain bike) ni R28 ni R24 sin tipo, y tampoco un R20 de `dama` (puede ser una plegable de adulto): quedan sin sub.
- **Bici fija:** una bicicleta fija, de spinning, indoor, magnética o recumbent es un equipo de gimnasio, no un tipo de bici. Su regla tiene sub vacía, así que ninguna regla posterior le da una (74 filas). Ver `KNOWN_ISSUES.md`.
- Quedan vacíos además: los accesorios que lideran con otra palabra (`candado`, `inflador`, `casco`, `bolso`, `caramañola`, `kit`, `pedalera`: 17 filas) y los modelos sin ninguna señal ("Bicicleta Vairo Xr3.0", "Trek Precaliber 20").
- No hay FK ni tabla de subcategorías. La categoría no recibe el tier 2 deportivo.

El vocabulario es **un solo literal** de una línea, el mismo texto que `BicicletaSubcategoryResolver.VOCABULARIO`. La migración lleva `SET CONSTRAINTS ALL IMMEDIATE`, no toca las filas con `bloqueado_por`, cubre activas e inactivas y solo escribe las filas cuya sub cambia (idempotente); elige la primera regla con `row_number() OVER (PARTITION BY ...)`. `V132BicicletaAgreementTest` corre la migración y el resolver sobre los mismos 730 nombres y exige 0 diferencias.

Medido sobre las filas activas (`activo IS NOT FALSE`) de una copia de la base de dev: `Bicicleta` pasa de 0 % a **88,6 %** con sub (1.140 de 1.287); sobre las 1.196 que son bicis de verdad (sin fijas ni accesorios) es el 95,3 %.

### Rollback

```sql
-- >>> rollback:V132
UPDATE productos SET sub_categoria = ''
 WHERE categoria = 'Bicicleta'
   AND sub_categoria IN ('BMX', 'Camicleta', 'Eléctrica', 'Infantil', 'Mountain Bike', 'Paseo y Playera', 'Plegable', 'Ruta', 'Triciclo',
                         'Urbana / Fixie');
-- <<< rollback:V132
```

Antes de `V132` la categoría no tenía subcategoría, así que vaciar estos valores la deja como estaba. No hay FK de por medio. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V133` y antes que el de `V131`. Un `renormalizar` posterior vuelve a escribir las subs desde Java.

---

## `V133` — `Zapatilla` por modelo

`Zapatilla` es el fallback de `CalzadoPorModeloClassifier` cuando ninguna palabra de modelo ni de tipo encajó, y los nombres de tienda traen el modelo, no el tipo ("Zapatillas adidas Grand Court", "Puma Caven III"). Decisión del 2026-11-21: **recategorizar** hacia las hermanas (`Zapatilla Skate`, `Zapatilla Running`, `Zapatilla Entrenamiento`, `Zapatilla Urbana`) en vez de agregarle subcategorías de tipo a `Zapatilla`.

- Listas nuevas en `GarmentTaxonomy`: `KW_SKATE_ZAPATILLA`, `KW_RUNNING_ZAPATILLA`, `KW_TRAINING_ZAPATILLA`, `KW_URBANA_ZAPATILLA`. A diferencia de `KW_*_MODELO` **solo se evalúan si el nombre ya trae una palabra de calzado** (`zapatilla`, `sneaker`, `calzado`, ` shoe(s) `, `tenis`, `footwear`): "galaxy", "response" o "quest" solos son otros productos. Van después de todas las listas `MODELO`/`GENERICO` y en el orden skate, running, entrenamiento, urbana.
- Veto deportivo (`KW_ZAPATILLA_DEPORTE_VETO` + `handball`): con `tenis`, `tennis`, `padel`, `basquet`, `basket`, `voley`, `volley`, `hockey`, `futsal`, `trekking`, `hiking`, `outdoor`, `terrex`, `golf`, `ciclismo` o `handball` (salvo `handball spezial`, un modelo lifestyle de adidas, que es `Zapatilla Urbana`) ninguna lista nueva aplica y la fila sigue `Zapatilla`.
- `entrenamiento` entra en `KW_TRAINING_GENERICO` (no tiene veto, como el resto de los genéricos).
- **`gel` va como ` gel-`**: `NonTextileGuard` veta ` gel ` (cosmética) antes de que corra este clasificador, así que solo la forma con guion ("Gel-Excite") llega.
- Un nombre **sin palabra de calzado** ("Puma Caven III") sigue en `Zapatilla`, en Java y en SQL: el clasificador solo lee el nombre.

La migración reproduce la regla con **un solo literal** de una línea (filas `destino|veta|palabras` unidas por `;`), normaliza el nombre como `TextoClasificable` (minúsculas, sin tildes, con espacio a cada lado) y solo mira `categoria = 'Zapatilla'` sin `bloqueado_por`, activas e inactivas. No toca `sub_categoria`. Es idempotente: una fila movida ya no es `Zapatilla`. `V133ZapatillaAgreementTest` corre la migración y `CategoryClassifier` sobre los mismos nombres reales (y casos borde) y exige 0 diferencias.

### Rollback

```sql
-- >>> rollback:V133
WITH reglas AS (
  SELECT split_part(f.fila, '|', 1) AS destino, split_part(f.fila, '|', 2) = '1' AS veta,
         string_to_array(split_part(f.fila, '|', 3), ',') AS palabras, f.orden
    FROM unnest(string_to_array('Zapatilla Entrenamiento|0|entrenamiento;Zapatilla Skate|1| dc shoes , vans , manteca , court graffik , pensford , knu skool , sk8 , old skool ;Zapatilla Running|1| skyrocket , flyer lite , adistar , strong pace , runfalcon , revolution , run defy , cloudrunner , cloudmonster , cloudsurfer , cloudflyer , cloudswift , lightblaze , galaxy , response , downshifter , quest , journey run , ultrarun , aero glide , ultra flow , alphaglide , supernova , nitro , go run , max cushioning , wind 5 , wind iv , tensaur run , winflo , gel-, novablast ;Zapatilla Entrenamiento|1| scend pro , squat , dropset , mc trainer , flex control , disperse ;Zapatilla Urbana|1| grand court , caven , suede , carina , rebound , court vision , vl court , court classic , karmen , ca pro , club c , segovia , acd classic , handball spezial , renno , break start , advantage , breaknet , run 70s , technochaos , killshot , initiator , storm 96 , club ii , shuffle , court lally , r78 , rickie , ca match , bb 4000 , disruptor , court 80 , court 90 , uproot , nova low , john foos , skechers uno , bobs , smash , mayze , palermo , speedcat , court royale , park lifestyle , hoops , lacoste ', ';')) WITH ORDINALITY AS f(fila, orden)
),
textos AS (
  SELECT p.url,
         ' ' || lower(translate(p.nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' AS n
    FROM productos p
   WHERE p.categoria IN ('Zapatilla Skate', 'Zapatilla Running', 'Zapatilla Entrenamiento', 'Zapatilla Urbana')
     AND p.bloqueado_por IS NULL
),
aptas AS (
  SELECT t.url, t.n,
         EXISTS (SELECT 1 FROM unnest(string_to_array(' tenis , tennis , padel , basquet , basket , voley , volley , hockey , futsal , trekking , hiking , outdoor , terrex , golf , ciclismo ', ',')) w WHERE position(w IN t.n) > 0)
           OR (position(' handball ' IN t.n) > 0 AND position(' handball spezial ' IN t.n) = 0) AS deporte
    FROM textos t
   WHERE EXISTS (SELECT 1 FROM unnest(string_to_array('zapatilla,sneaker,calzado, shoe , shoes ,tenis,footwear', ',')) w WHERE position(w IN t.n) > 0)
),
elegidas AS (
  SELECT DISTINCT ON (a.url) a.url, r.destino
    FROM aptas a
    JOIN reglas r
      ON (NOT r.veta OR NOT a.deporte)
     AND EXISTS (SELECT 1 FROM unnest(r.palabras) w WHERE position(w IN a.n) > 0)
   ORDER BY a.url, r.orden
)
UPDATE productos AS pr
   SET categoria = 'Zapatilla'
  FROM elegidas e
 WHERE pr.url = e.url
   AND pr.categoria = e.destino;
-- <<< rollback:V133
```

El rollback **no es exacto**: devuelve a `Zapatilla` toda fila de las cuatro hermanas cuyo nombre cae en la misma regla, incluidas las que ya estaban ahí antes de `V133` (por ejemplo una `Zapatilla Urbana` de `grand court` guardada por una lista anterior). Un `renormalizar` posterior vuelve a mover las filas desde Java. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V134` y antes que el de `V132`.

---

## `V134` — `Zapatilla Trekking` y subs de deporte del calzado

Segunda pasada sobre lo que `V133` dejó en `Zapatilla` (decisión del 2026-11-21): el trekking/outdoor era el bloque identificable más grande y `V133` lo vetaba a propósito. Ahora tiene **categoría propia, hermana** (el tipo vive en la categoría, igual que en `V133`), y la capa de subs de deporte cierra tres huecos.

- **Categoría nueva = dos cambios.** El clasificador la produce y `INSERT INTO categoria` deja que la FK `fk_productos_categoria` (V13) la acepte; sin la fila, el upsert se traga el error y el síntoma es `"0 nuevos"`. `CategoriaLookupTableTest` exige tabla ≡ `CategoryGroups.canonicalCategories()`. También entra en `CATEGORIAS_CALZADO`, en los tres mapas de calzado de `OutfitService` y `KNOWN_CATEGORIAS` (fuera de la regla `gym`, igual que `Zapatilla Skate`), en el grupo Calzado de `OutfitsPanel.jsx` y en los prompts de `ml_embeddings.py`.
- **Regla en `CalzadoPorModeloClassifier`**, siempre junto a una palabra de calzado (así `Mochila Trekking`, `Bastón trekking` o `Pantalón trekking` no cambian): la palabra propia de la tienda (`KW_TREKKING_EXPLICITO`: `trekking`, `hiking`, `senderismo`) gana sobre cualquier lista de modelos ("Zapatillas Trekking Salomon Speedcross" es Trekking); un modelo o marca (`KW_TREKKING_MODELO`: `terrex`, `x ultra`, `x-ultra`, `anylander`, `skychaser`, `columbia`, `merrell`, `outdoor`) solo cuenta **sin señal de running**: ni modelo de running ni palabra de running (`trail` incluido, y por substring: `eastrail`). Así `Pegasus Trail GTX`, `Speedcross` o `Terrex Eastrail` siguen en `Zapatilla Running`. Gore-Tex/GTX/waterproof no son señales. `x-ultra` salió de `KW_RUNNING_MODELO` a `KW_RUNNING_X_ULTRA`: sin palabra de calzado sigue siendo Running, con ella y sin `trail` es Trekking. Los trekking salieron de `KW_ZAPATILLA_DEPORTE_VETO`. `hiking` casi nunca llega: `CalzadoClassifier` (`KW_BORCEGO`) manda todo nombre con `hiking` a `Borcego` antes.
- **Movimiento** de `Zapatilla` y de las cuatro hermanas (`Running`, `Entrenamiento`, `Skate`, `Urbana`) a `Zapatilla Trekking` cuando el clasificador Java lo dice: palabra de calzado, no es un modelo de `Sneaker`, no termina en un peso (`Alimentos`), y palabra propia o modelo sin señal de running. No toca las filas con `bloqueado_por`; activas e inactivas. Un solo `UPDATE`, listas como literales de una línea. Idempotente: una fila movida ya no está en las cinco categorías de origen.
- **Subs de deporte (tier 2 de `SubcategoryResolver`)**: `básquet` suma `basquet` (62 filas "Básquet" quedaban sin sub porque solo estaba `basket`/`basketball`), y entran `handball` y `golf`. El cambio de Java vale para todas las categorías; **el backfill de SQL se limita al calzado** (las seis `Zapatilla*` y `Sneaker`): el tier deportivo se salta belleza, tecnología, TCG, LEGO y Funko, y algunas categorías tienen resolver propio, y replicarlo todo en SQL no vale el riesgo. Las demás categorías toman las palabras nuevas en su próximo `renormalizar`. Solo se llenan filas con `sub_categoria` vacía y solo si la primera coincidencia del orden del tier 2 (natación, hockey, fútbol, pádel, tenis, running, vóley, básquet, handball, golf) es una de las tres nuevas: un nombre que además dice `tenis` o `padel` conserva el deporte anterior, como en Java. `running` se salta en `Zapatilla Running`.

`V134ZapatillaTrekkingTest` corre el SQL y el Java sobre los mismos nombres reales (más bordes) y exige la misma categoría y la misma sub.

### Rollback

```sql
-- >>> rollback:V134
UPDATE productos
   SET sub_categoria = ''
 WHERE bloqueado_por IS NULL
   AND (categoria LIKE 'Zapatilla%' OR categoria = 'Sneaker')
   AND (sub_categoria IN ('handball', 'golf')
        OR (sub_categoria = 'básquet'
            AND position(' basquet ' IN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ') > 0
            AND position(' basket ' IN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ') = 0
            AND position(' basketball ' IN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ') = 0));

UPDATE productos
   SET categoria = 'Zapatilla'
 WHERE categoria = 'Zapatilla Trekking';

DELETE FROM categoria WHERE nombre = 'Zapatilla Trekking';
-- <<< rollback:V134
```

El rollback **no es exacto**: devuelve a `Zapatilla` toda fila de `Zapatilla Trekking`, también las que venían de `Running`, `Skate`, `Entrenamiento` o `Urbana` (el origen no se guarda), y vacía toda sub `handball`/`golf` del calzado y toda `básquet` cuyo nombre solo dice `basquet`. Hay que mover las filas antes de borrar la categoría (la FK); por eso borra al final. Un `renormalizar` posterior las vuelve a clasificar desde Java. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V135` y antes que el de `V133`.

---

## `V135` — `Accesorio Gaming` y subs de `Consola`, `Videojuego` y `Joystick`

Lo que se vende **para** una consola o un control (fundas, estuches, grips, docks y bases de carga, adaptadores, cables AV y de carga, lectores de tarjeta, gift cards de eShop, ventiladores, la unidad de disco de la PS5, PlayStation Portal) caía en `Otros` (233 filas), en `Videojuego`, `Joystick`, `Consola` o, por una palabra suelta del nombre, en `Cable`, `Cooler`, `Almacenamiento` o `Celular`. Ahora tiene **categoría propia** (decisión del 2026-11-21), de tecnología, sin sub. Es el par de siempre: `GamingClassifier` (+ `GamingReglas.esAccesorio`) y la fila de esta migración; sin la fila el upsert dice `"0 nuevos"`. Está en `CategoryGroups.CATEGORIAS_TECH`, en `NormalizerService.OTROS_EQUIPOS_QUE_NO_CEDEN` y fuera de la lista de permitidas del tier 2 deportivo de `SubcategoryResolver` (un `Funda ... Tennis Edition` no es un producto de tenis).

- **Las reglas nuevas leen tokens.** `GamingReglas` normaliza el nombre (minúscula, sin tildes, cada tramo no alfanumérico es un espacio): `(Nintendo Switch)`, `-PS4` y `Joy-Con (L/R)` ya no se escapan de las listas de palabras, que sólo ven `" nintendo switch"` con espacio antes. Cada regex vive en una sola constante y esta migración la repite **igual** (`rx`), así que un cambio en una exige el mismo cambio en la otra; `V135GamingAgreementTest` corre las dos sobre 1.353 nombres reales y exige misma categoría y misma sub.
- **Accesorio** = plataforma + sustantivo de accesorio (`GamingReglas.ACCESORIO`). Los sustantivos débiles (`stand`, `cover`, `camera`, `tarjeta`...) también nombran juegos: un título que termina en `- Nintendo 3DS` es un juego (`Spirit Camera`, `Pikmin 3 - Wii U (Original Cover)`). Una palabra de control **antes** del sustantivo ("Wireless Controller and Slim Case") lo deja como control, salvo que el sustantivo la siga ("Controller Adapter", "Controller Travel Case") o sea un grip/estación de carga ("Joy-Con Charging Grip"). Un switch de red o HDMI, una zapatilla de enchufes, un teclado, un cuaderno o un juguete con una palabra de plataforma no cuentan (`AJENO`). `nsw` ya **no** es plataforma: es Nike Sportswear (22 remeras y buzos pasaban a `Videojuego`).
- **Rescate de `Otros`**: la consola que se nombra al principio (`Consola Retro ...`, `New 3DS XL ...`, `Retron`, `Nintendo Game & Watch`, `Nintendo Switch 2 + ... Bundle`), el control con su plataforma (`Joy-Con`, `Pro Controller`, `Wireless Controller for Switch`; un "bundle" con juego se vende como juego) y el juego con plataforma explícita (`(Nintendo Switch)`, `-PS4`, `Switch` final). También los volantes con plataforma (`Motor Base Fanatec ... Xbox`, 2 `Volante de Carreras` que estaban en `Fuente`).
- **Fuera de gaming**: una gorra (`PlayStation 5 Snapback - Gorra`, ahora `Gorra`), una botella y una pedalera de efectos de guitarra (a `Otros`) salen de `Consola`/`Videojuego`/`Joystick`. En Java, `TechClassifier` ya no manda `pedalera de efectos` a `Joystick`; una fila **guardada** como `Joystick` sólo la mueve el SQL (renormalizar devuelve la categoría guardada cuando el nombre no dice nada).
- **Subs por plataforma** (`GamingReglas.SUBS_*`, la primera regla del grupo que matchea gana, `''` si ninguna): `Consola` = `pc portátil` (Steam Deck, ROG Ally, Legion Go, MSI Claw), `emulador tv` (game stick, TV stick, Retroplay, K8/X8, family), `emulador portátil` (Powkiddy, Anbernic, Miyoo, Retroid, R36S, Rebak, o "portátil" con señal retro), `retro` (mini/classic oficiales, Retron, My Arcade, y lo que no dice si es portátil o de TV), `playstation`, `xbox`, `nintendo switch`, `nintendo` (3DS, Wii, N64...); `Videojuego` = `ps5`, `ps4`, `playstation retro` (PS3/PS2/PS1/Vita/PSP), `switch 2` (también `NS2`), `switch` (también `NSW`), `xbox`, `nintendo 3ds` (3DS/DS), `wii` (Wii/Wii U), `pc`, `retro` (NES/SNES/N64/GameCube/Game Boy/Sega/Atari); `Joystick` = `volante` (suma pedalera, shifter, palanca de cambios, Fanatec, Moza) y `gamepad` (suma `controller`, `joy-con`, `dualsense`, `jostick`, `mando`...). **No hay `arcade stick`**: el documento lo pedía con 20 filas o más y hay 3.
- Las filas **bloqueadas a mano** no se tocan; activas e inactivas por igual. El rubro de una fila movida es el que `RubroResolver` da a una categoría de tecnología (un sitio con rubro forzado lo conserva; los de Hadriatica, que venían como `juguetes`, pasan a `tecnologia`); una gorra es `indumentaria`. Idempotente: la segunda aplicación mueve 0 filas y cambia 0 subs.
- Las **fuentes** de los movimientos son las 15 categorías de las que salieron las filas medidas (`Otros`, `Consola`, `Videojuego`, `Joystick`, `Cable`, `Almacenamiento`, `Cooler`, `Celular`, `Auricular`, `Webcam`, `Red`, `Fuente`, `Organización`, `Bolso`, `Zapatilla Skate`); lo que se scrapee después pasa por Java.

Medido sobre las filas activas (`activo IS NOT FALSE`) de una copia de la base de dev (`pg_dump`, ya en `V134`), aplicando `V135` a mano: se mueven **397 filas activas** (402 con las inactivas; 233 `Otros`, 23 `Joystick`, 21 `Videojuego`, 8 `Cooler`, 7 `Cable`, 6 `Almacenamiento`, 5 `Consola`... a `Accesorio Gaming`; 30 `Otros` a `Joystick`, 26 a `Videojuego`, 5 a `Consola`; 11 `Videojuego` a `Consola`). `Accesorio Gaming` queda con **312** filas activas. `Consola` pasa de 0 a **99,3 %** con sub (141 de 142), `Videojuego` de 0 a **99,1 %** (1.123 de 1.133) y a `Joystick` le quedan **5** sin sub (de 189). Las filas de nombre gaming en `Otros` bajan de **277 a 62**: 59 son mercadería de Nintendo/PlayStation (figuras y dioramas de Mario, autos RC Mario Kart, caramelos PEZ, naipes, libros, un despertador, un felpudo, tazas), una es el falso positivo del regex de la medición (`Foxbox` contiene `xbox`) y una cada una un auricular JBL, un kit de arcade y un playset. Comparado fila por fila con el clasificador Java sobre las 165.585 filas activas, el SQL mueve exactamente las filas en que el Java nuevo difiere del viejo (0 faltantes) y sólo difiere en 2 `pedalera de efectos`, que el SQL manda a `Otros` y el Java, con la categoría guardada como raw, deja en `Joystick`.

### Rollback

```sql
-- >>> rollback:V135
UPDATE productos SET categoria = 'Otros', sub_categoria = '' WHERE categoria = 'Accesorio Gaming';
UPDATE productos SET sub_categoria = '' WHERE categoria IN ('Consola', 'Videojuego');
UPDATE productos
   SET sub_categoria = CASE
         WHEN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' ~ ' (?:volante|racing|driving) ' THEN 'volante'
         WHEN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' ~ ' (?:gamepad|joystick|control) ' THEN 'gamepad'
         ELSE '' END
 WHERE categoria = 'Joystick';
UPDATE sitio_categoria SET categoria = NULL WHERE categoria = 'Accesorio Gaming';
DELETE FROM categoria_stats WHERE categoria = 'Accesorio Gaming';
DELETE FROM categoria WHERE nombre = 'Accesorio Gaming';
-- <<< rollback:V135
```

El rollback **no es exacto**: devuelve a `Otros` toda fila de `Accesorio Gaming` (el origen no se guarda: venían de `Otros`, `Joystick`, `Videojuego`, `Cooler`, `Cable`...), vacía las subs de `Consola` y `Videojuego` (antes de `V135` no tenían) y devuelve las de `Joystick` a la regla vieja (`volante`/`racing`/`driving` y `gamepad`/`joystick`/`control`). **No devuelve** las filas que `V135` rescató de `Otros` hacia `Consola`, `Videojuego` y `Joystick`, ni las dos gorras: seguir en su categoría nueva es lo correcto. Hay que mover las filas antes de borrar la categoría (FK de `productos`, `sitio_categoria` y `categoria_stats`); por eso borra al final. Es el bloque más nuevo: en una cadena de rollbacks corre PRIMERO, antes que el de `V134`; no hay dependencia con él (`V134` sólo toca calzado).

---

## `V136` — gemelas de Tiendanube: una fila por producto

El tema de Tiendanube agrega de dónde vino el visitante (`entry_path`, `entry_category_id`) a los links de un listado de categoría, y `productos.url` es la identidad: el mismo producto se guardaba una vez por categoría en la que aparecía. Medido en la base de dev antes de aplicar: **11.243 filas** de 24 sitios con esos parámetros (10.285 con `?entry_path=category` solo, 958 con `&entry_category_id=N`), y **603** productos con más de una fila activa (Harvey 445, Monkyforce 124). `TiendanubeUrl.canonica` los saca donde se arma el `Product` (una sola puerta para API, JS y todas las subclases); la migración funde las filas ya guardadas.

- **Qué es candidata**: una fila cuya *query* (lo anterior a `#`) trae `entry_path` o `entry_category_id` como parámetro entero. Se sacan sólo esos dos; los demás parámetros, su orden y el fragmento quedan (`?variant=9&entry_path=category#a` es `?variant=9#a`). Una fila sin esos parámetros no se toca, tampoco `?my_entry_path=1` ni un `#...entry_path=...`. La regla está escrita dos veces (Java y SQL) y `V136MergeTiendanubeEntryTwinsTest` corre las dos sobre los mismos casos (`TiendanubeUrlCases`).
- **Grupo y ganadora**: las gemelas más la fila canónica si ya existe. Ganadora = activa primero, después la de `touched_at` más reciente, después la `url` (desempate determinista). La fila canónica se crea si falta y se actualiza si existe, con las columnas de producto de la ganadora; `created_at` = el más viejo, `activo` = alguna activa, `visto_en_stock_at` = el más reciente, `en_stock` y `stock_chequeado_at` viajan juntos desde la ganadora. `producto_key` y `sitio_key` son generadas: no se insertan.
- **La traba viaja con su clasificación**: si alguna gemela tiene `bloqueado_por`, la canónica queda con esa traba y con `categoria`, `genero`, `marca`, `rubro` y `sub_categoria` *de esa misma fila* (si hay varias, la de `bloqueado_at` más nuevo). Una traba sin su clasificación no protegería nada.
- **Hijos con FK a `productos(url)`**: `precio_historico` (único `(url, fecha)`: una fila por fecha, con el precio de la mejor ranqueada que la tenga, o sea el de la ganadora si la tiene; no se pierde ninguna fecha), `precios_externos` (se reubican), `producto_talle` y `producto_badge` (por posición: la lista entera de la ganadora reemplaza a la de la canónica), `producto_tech_specs` (la de la mejor ranqueada que tenga), `favoritos` (uno por `(usuario, producto)` y uno entre los sin dueño, el de `added_at` más viejo), `notificacion_precio` (uno por `(usuario, producto, precio_nuevo)`; una `ENVIADA` gana siempre, si no se reenviaría), `promo_financiacion_producto` (`visto_at` máximo).
- **Tablas con una URL y sin FK**: `image_embeddings` (queda el `computed_at` más nuevo), `saved_outfit_item`, `saved_pc_item`, `outfit_feedback_item` y `agent_reclassify_audit` se reubican.
- **Sólo DML.** Los triggers diferidos de `catalog_version` (`productos`, `producto_talle`, `producto_badge`) hacen fallar cualquier `ALTER` sobre esas tablas mientras tienen eventos pendientes (por eso `V112` necesitó `SET CONSTRAINTS ALL IMMEDIATE`); acá no hay DDL sobre ellas, sólo tablas temporales `ON COMMIT DROP`. Sin `ON CONFLICT DO NOTHING` donde una regla de arriba pide otra cosa.
- **Efecto sobre el catálogo**: los grupos se funden, así que `/api/*` deja de listar el mismo producto varias veces, y los puntajes ML que ya estaban calculados por URL vieja se rehacen en el próximo scrape.

Medido sobre una copia de la base de dev (`pg_dump` de `scraper` a `scraper_identity_copy`), en una transacción, **~5,5 s**: filas con esos parámetros **11.243 → 0**; `productos` 188.142 → 183.527 (= las URL canónicas distintas de antes); activas 170.120 → 169.481; `precio_historico` 378.766 → 378.587 filas, y los pares `(url canónica, fecha)` distintos de antes (378.587) son exactamente las filas de después (ninguna fecha perdida); trabas 0 → 0 (la base de dev no tiene), favoritos 6 → 6, huérfanos 0 en todos los hijos; grupos con más de una fila activa 603 → 0 (Harvey 1.181 → 736 activas, Monkyforce 283 → 124, Morashop 316 → 281). Las trabas, los favoritos, las notificaciones, las promos y los embeddings los cubre el test con datos sembrados, no la copia.

### Rollback

**No es reversible desde los datos.** Las filas gemelas se borran y lo que las distinguía (de qué categoría vino cada link, el precio de una fecha que perdió contra la ganadora, las listas de talles y badges de las perdedoras) no se guarda en ningún lado. El único camino atrás es restaurar el `pg_dump` tomado **antes** de aplicarla:

```bash
pg_dump -U postgres -Fc scraper > scraper_antes_de_V136.dump   # ANTES de arrancar el backend con V136
# volver atrás (con el backend parado): crear una base vacía y restaurar
pg_restore -U postgres -d scraper_restaurada scraper_antes_de_V136.dump
```

El dump trae también `flyway_schema_history`, así que la base restaurada vuelve a estar en `V135`. Restaurarlo descarta **todo** lo escrito después del dump (scrapes, favoritos, corridas), no sólo esta migración; sólo es sano hacerlo enseguida. Con el código de esta rama el scraper vuelve a producir URL canónicas, así que las gemelas no reaparecen salvo que se vuelva también al código anterior.

Composición con las otras: no hay SQL de rollback para ordenar con los demás bloques (`-- >>> rollback:V13x`). Si hay que deshacer varias, el dump previo a `V136` ya contiene el estado de todo lo anterior (`V135` y antes); un rollback por SQL de una migración **posterior** a `V136` (por ejemplo `V137`) corre PRIMERO, sobre la base ya fundida, y recién después se restaura el dump si hace falta volver antes de `V136`.

---

## `V137` — Fursten pasa de Tiendanube a Shopify

`www.fursten.com.ar/productos/` redirige (301) a `fursten.com.ar`, que es Shopify (`cdn.shopify.com`, `Shopify.theme`, cookies `_shopify_*`). La migración cambia **sólo** `sitio.plataforma` de la fila `fursten` (`'shopify'` ya está en `sitio_plataforma_check`); `origen` (`config`), `monomarca`, `rubro_forzado` y `es_premium` quedan como estaban. La URL de `config.properties` pasa a `https://fursten.com.ar/`. Idempotente.

Las filas de productos viejas (URL `www.fursten.com.ar/productos/<slug>/`) **no se mapean** a los productos nuevos (`fursten.com.ar/products/<handle>`): los slugs de Tiendanube traen sufijos al azar, así que cualquier cruce sería adivinar. El barrido de la primera corrida Shopify que traiga productos las desactiva (`sp_soft_delete_ausentes`, acotado al sitio que la corrida miró) y su `precio_historico` se queda en ellas; los productos nuevos arrancan sin historial. Hasta esa corrida, el catálogo sigue mostrando las filas viejas. La línea base de `SiteYieldGuard` (48, de Tiendanube) no bloquea nada: a lo sumo la primera corrida avisa `CAIDA_PARCIAL` si rinde menos de la mitad.

### Rollback

```sql
-- >>> rollback:V137
UPDATE sitio SET plataforma = 'tiendanube' WHERE sitio_key = 'fursten';
-- <<< rollback:V137
```

Sólo devuelve la plataforma; no revive las filas que el barrido desactivó ni borra las de Shopify (hay que reactivarlas a mano o con un scrape Tiendanube, y la URL de `config.properties` vuelve a `https://www.fursten.com.ar/productos/` por git). Es el bloque más nuevo: en una cadena de rollbacks corre PRIMERO, antes que el de `V136`. `V136` no tiene bloque SQL (no es reversible desde los datos, ver arriba), así que la cadena termina ahí: lo anterior a `V136` sólo se alcanza restaurando el `pg_dump` previo.


---

## `V138` — la taxonomía de rubros pasa a tablas

Antes, agregar un rubro tocaba tres CHECK (`chk_productos_rubro_domain`, `sitio_rubro_forzado_check`, `sitio_rubro_por_defecto_check`), la cadena de `if` de `RubroResolver`, `DeflactorPorRubro` y `frontend/src/lib/rubros.js`. `V138` lo vuelve datos, **sin cambiar el rubro ni el índice de ninguna fila**:

| Objeto | Qué guarda |
|---|---|
| `rubro(clave PK, etiqueta, orden UNIQUE, indice FK, peso_forzado, peso_categoria)` | El vocabulario, en el orden de `rubros.js`; el índice de precios con que se deflacta (`tecnologia` USD oficial, el resto IPC); y los dos pesos que deciden un sitio forzado contra una categoría |
| `categoria_rubro(categoria FK, sub_categoria, rubro FK, pisa_forzado, PK(categoria, sub_categoria))` | El rubro de una categoría en un sitio sin rubro forzado ni por defecto. `sub_categoria = ''` es la categoría entera. `Llavero`, `Conjunto` y `Otros` **no tienen fila**: su rubro lo da el sitio |
| `categoria.indice` (nullable, FK a `indice`) | Pisa el índice del rubro para esa categoría. Hoy sólo `TV y Audio` (USD oficial) |
| `fk_productos_rubro`, `fk_sitio_rubro_forzado`, `fk_sitio_rubro_por_defecto` | Reemplazan los tres CHECK; no diferibles. Un rubro nuevo es una fila, no un `ALTER` |

**Los pesos.** Un sitio con `rubro_forzado` se queda con el producto cuando `peso_forzado(rubro forzado) >= peso_categoria(rubro de la categoría)`; si no, gana el rubro de la categoría. Con los datos de hoy reproduce la cadena vieja: `tecnologia` 2 / `oficina` 1 / el resto 0 de `peso_forzado`, e `indumentaria` 3 / `suplementos` 2 / `belleza`, `construccion`, `hogar` 1 / el resto 0 de `peso_categoria`. Una categoría sin fila no compite: el sitio forzado gana. `pisa_forzado = true` hace que una fila gane a un sitio forzado sin mirar los pesos (falso en todas hoy). Una `sub_categoria` con fila (`Silla|comedor`, `Silla|exterior`, `Silla|infantil` → `hogar`) sólo decide en un sitio **sin** rubro forzado.

El orden de las reglas está en `RubroResolver` (lista de `RubroRule`); la instantánea inmutable la carga `JdbcRubroSource` después de Flyway. Una lectura fallida o una taxonomía vacía **hacen fallar el arranque**: a diferencia de `SiteRegistry`, no se traga el error, porque una taxonomía vacía reclasificaría todo en silencio.

No escribe ninguna fila de `productos`: `catalog_version` no se bumpea y no hace falta el `SET CONSTRAINTS ALL IMMEDIATE` de `V112`. `RubroTaxonomiaAgreementTest` falla si las tablas y `CategoryGroups` se desalinean en cualquier sentido, o si `frontend/src/lib/rubros.js` no repite las claves, etiquetas y orden de `rubro` (los íconos y colores son del frontend, por eso el archivo sigue existiendo), y `RubroResolverEquivalenceTest` compara el resolvedor nuevo con una copia literal de la cadena vieja en todas las combinaciones.

**`POST /api/ml/renormalizar` escribe `rubro` y es atómico.** `ProductPort.actualizarNormalizaciones` actualiza `categoria`, `marca`, `genero`, `sub_categoria` y `rubro` de todas las filas cambiadas en UNA transacción (lotes JDBC, `WHERE url = ? AND bloqueado_por IS NULL`); una fila que viola `fk_productos_categoria` o `fk_productos_rubro` deshace todas, talles incluidos. Los talles se reemplazan sólo si cambiaron y sólo en las filas realmente actualizadas: una fila bloqueada no pierde nada.

### Rollback

```sql
-- >>> rollback:V138
ALTER TABLE sitio
    DROP CONSTRAINT fk_sitio_rubro_forzado,
    DROP CONSTRAINT fk_sitio_rubro_por_defecto,
    ADD CONSTRAINT sitio_rubro_forzado_check
        CHECK (rubro_forzado IN ('tecnologia','suplementos','oficina','construccion','hogar')),
    ADD CONSTRAINT sitio_rubro_por_defecto_check
        CHECK (rubro_por_defecto IS NULL
               OR rubro_por_defecto IN ('tecnologia','suplementos','oficina','construccion','hogar','juguetes'));
ALTER TABLE productos
    DROP CONSTRAINT fk_productos_rubro,
    ADD CONSTRAINT chk_productos_rubro_domain
        CHECK (rubro IS NULL OR rubro IN ('indumentaria', 'tecnologia', 'suplementos',
                                          'oficina', 'construccion', 'hogar',
                                          'deporte', 'juguetes', 'libros', 'belleza'));
ALTER TABLE categoria DROP COLUMN indice;
DROP TABLE categoria_rubro;
DROP TABLE rubro;
DELETE FROM flyway_schema_history WHERE version = '138';
-- <<< rollback:V138
```

Restaura los tres CHECK tal como estaban en `V137`. Falla si algún `productos.rubro`, `sitio.rubro_forzado` o `sitio.rubro_por_defecto` usa un rubro que no está en esas listas (por ejemplo uno agregado después de `V138`): hay que moverlo antes. El `DELETE` de `flyway_schema_history` es para que Flyway vuelva a aplicar `V138`. En una cadena de rollbacks corre después de los de `V141`, `V140` y `V139` y antes que el de `V137` y, por lo tanto, antes que el de `V112` (que re-lista el CHECK de `productos`): los tests de `V6`, `V24`, `V27`, `V45`, `V69`, `V71`, `V74`, `V90`, `V92`, `V93` y `V112` corren el de `V141`, el de `V140`, el de `V139` y el de `V138` antes que el suyo.


---

## `V139` — rubro `electrodomesticos`

Una fila nueva de `rubro` (`electrodomesticos`, etiqueta `Electrodomésticos`, orden 11, índice IPC, `peso_forzado` 0, `peso_categoria` 1: pesa como `hogar`) y el resto son filas de `V138`, sin tocar el esquema:

| Qué | Cambio |
|---|---|
| `categoria_rubro`, categoría entera | Salen de `hogar`: `Aire Acondicionado`, `Aspiradora`, `Calefactor`, `Calefón`, `Campana y Extractor`, `Cocina y Horno`, `Heladera`, `Lavarropas`, `Pequeño Electrodoméstico`, `Termotanque`, `Ventilador` |
| `categoria_rubro`, `TV y Audio` por sub | `Televisor`, `Parlante`, `Soporte`, `Barra de Sonido`, `Proyector`, `Radio`, `Tocadiscos` y `Equipo de Música` son `electrodomesticos`. `Handy`, `Consola y Mixer` y la sub vacía siguen en `tecnologia` (la fila `TV y Audio`, sub `''`). La fila de una sub sólo decide en un sitio **sin** rubro forzado: Venex, Fullh4rd y el resto de las tiendas de tecnología se quedan con su TV y su audio |
| `categoria.indice` | No cambia: `TV y Audio` sigue en USD oficial aunque su rubro sea IPC. `Heladera` y compañía deflactan por IPC, como cuando eran `hogar` |
| `sitio.rubro_por_defecto` | Cetrogar: `tecnologia` → `electrodomesticos`. Lo que ninguna categoría decide (`Otros`, `Llavero`, `Conjunto`, categoría vacía) se lee como electrodoméstico. Samsung **sigue** en `tecnologia`: sus fundas de Tab y sus sensores SmartThings son tecnología |
| `sitio_categoria` de Samsung | Las hojas de repuestos (`Accesorios` bajo Linea Hogar, y `Repuesto de heladera`, `de aspiradora`, `de microondas`: `origen_id` 166, 258–264, 274–279) pasan de `Otros` a `Pequeño Electrodoméstico`. Samsung está en `SITIOS_DONDE_LA_HOJA_GANA`, así que la hoja manda sobre el nombre. No hace falta ninguna regla del clasificador |

Las filas guardadas, activas e inactivas, terminan donde `RubroResolver` las pondría; una fila con `bloqueado_por` no se toca:

- las 11 categorías: el rubro forzado del sitio si pesa al menos lo que `electrodomesticos` (`tecnologia` y `oficina`), si no `electrodomesticos`. Es la misma comparación de pesos del resolvedor, leída de la tabla: Fullh4rd conserva su aspiradora en `tecnologia`;
- `TV y Audio` con una de las ocho subs, en un sitio sin rubro forzado;
- en un sitio cuyo rubro por defecto es `electrodomesticos`, las filas cuya categoría no tiene fila en `categoria_rubro`;
- las 37 filas de repuestos de Samsung (estantes, anaqueles, cajones, tapas, fábrica de hielo y tanque de la heladera; carcasa, depósito, filtro y boquilla de la aspiradora; plato y guía del microondas): categoría `Pequeño Electrodoméstico`, rubro `electrodomesticos` y `sub_categoria = 'Accesorio y Repuesto'` cuando el primer sustantivo es uno de los de `ElectroSubcategoryResolver` (`anaquel`, `estante`, `cajon`, `tapa`, `filtro`, `boquilla`, `deposito`, `guia`), vacía en el resto. Quedan en `Otros` las fundas y cubiertas de Tab y Galaxy Book, los controles remotos, los accesorios de The Freestyle y los sensores.

`catalog_version` se bumpea una sola vez, al `COMMIT`, por el trigger de `V40`. Es re-ejecutable y no necesita el `SET CONSTRAINTS ALL IMMEDIATE` de `V112`: no hay `ALTER TABLE` sobre `productos`. El rubro se busca por `orden = 11` y las listas son un literal con `;` partido en SQL, como en `V138` (Sonar S1192).

### Rollback

```sql
-- >>> rollback:V139
UPDATE productos p
   SET categoria = 'Otros', sub_categoria = '', rubro = 'tecnologia'
  FROM sitio_categoria sc
 WHERE sc.id = p.sitio_categoria_id
   AND sc.sitio_key = 'samsung'
   AND sc.origen_id IN (166, 258, 259, 260, 261, 262, 263, 264, 274, 275, 276, 277, 278, 279)
   AND p.categoria = 'Pequeño Electrodoméstico';
UPDATE sitio_categoria SET categoria = 'Otros'
 WHERE sitio_key = 'samsung' AND origen_id IN (166, 258, 259, 260, 261, 262, 263, 264, 274, 275, 276, 277, 278, 279);
UPDATE productos
   SET rubro = CASE WHEN categoria IN ('Aire Acondicionado', 'Aspiradora', 'Calefactor', 'Calefón', 'Campana y Extractor',
                                        'Cocina y Horno', 'Heladera', 'Lavarropas', 'Pequeño Electrodoméstico', 'Termotanque',
                                        'Ventilador')
                    THEN 'hogar' ELSE 'tecnologia' END
 WHERE rubro = 'electrodomesticos';
UPDATE sitio SET rubro_por_defecto = 'tecnologia' WHERE sitio_key = 'cetrogar';
DELETE FROM categoria_rubro WHERE rubro = 'electrodomesticos' AND sub_categoria <> '';
UPDATE categoria_rubro SET rubro = 'hogar' WHERE rubro = 'electrodomesticos';
DELETE FROM rubro WHERE clave = 'electrodomesticos';
DELETE FROM flyway_schema_history WHERE version = '139';
-- <<< rollback:V139
```

Devuelve las 11 categorías a `hogar`, `TV y Audio` y lo que Cetrogar leía por defecto a `tecnologia`, y las partes de Samsung a `Otros`. No distingue lo que `V139` movió de lo que ya era `electrodomesticos` por una corrida posterior: toda fila con ese rubro vuelve por categoría, y la que no sea de las 11 queda en `tecnologia`. Falla en el `DELETE FROM rubro` si otro sitio quedó con `rubro_forzado` o `rubro_por_defecto = 'electrodomesticos'`: hay que moverlo antes. En una cadena de rollbacks corre después de los de `V141` y `V140` y antes que el de `V138`.

---

## `V140` — rubro `celulares`

Una fila nueva de `rubro` (`celulares`, etiqueta `Celulares`, orden 12, índice USD oficial, `peso_forzado` 0, `peso_categoria` 0) y el resto son filas de `V138`, sin tocar el esquema. `peso_categoria` 0 es lo que `tecnologia` tenía como categoría: un sitio con rubro forzado (Venex y el resto de las tiendas de tecnología, la oficina) conserva sus teléfonos, y la mudanza sólo alcanza a las tiendas sin rubro forzado.

| Qué | Cambio |
|---|---|
| `categoria_rubro` | `Celular` pasa de `tecnologia` a `celulares`. `Accesorio Apple`, `Tablet`, `Reloj`, `Auricular` y el resto de la tecnología siguen donde estaban |
| Índice de precio | Dólar, como `tecnologia`: un teléfono se cotiza en USD. El rubro lo trae su fila; `categoria.indice` no cambia |
| Sub `Batería Externa` | Valor nuevo de `Celular`, sacado de `Cargador`: el cargador cuyo nombre es un power bank (`power bank`, `powerbank`, `batería externa`, `batería portátil`, `cargador ... portátil`, `external battery`, `portable charger`, o un cargador que nombra N mAh). La misma regex que `SubcategoryResolver.POWER_BANK`; sólo cuando la sub ganadora hubiera sido `Cargador`: `Soporte para celular y power bank` sigue `Soporte` y `Smartphone ... 5000mAh` sigue `Smartphone` |

Las filas guardadas, activas e inactivas, terminan donde `RubroResolver` las pondría; una fila con `bloqueado_por` no se toca ni en rubro ni en sub:

- `Celular` en un sitio sin rubro forzado: `celulares`;
- `Celular` / `Cargador` cuyo nombre es un power bank: `Batería Externa`. Se lee el nombre como `TextoClasificable`: minúsculas, sin los acentos de `AccentStripper`, un espacio a cada lado y la puntuación intacta.

Los cargadores, power banks, soportes y vidrios de teléfono que hoy están en `Otros` **no** los mueve la migración: los reclasifica `AccesorioDeTelefonoClassifier` (corre en `CategoryClassifier` después de las familias, la hoja y el raw, así que sólo lee lo que ninguna otra reclama) en el próximo scrape o `renormalizar`, y el rubro sigue a la categoría. `ml_pipeline.py` lee `celulares` como `tecnologia` (`RUBROS_TECH`: grupo `tech|`, sin género), así que si el rubro le llega, el grupo de precios de un teléfono no cambia.

`catalog_version` se bumpea una sola vez, al `COMMIT`, por el trigger de `V40`. Es re-ejecutable y no necesita el `SET CONSTRAINTS ALL IMMEDIATE` de `V112`: no hay `ALTER TABLE` sobre `productos`. El rubro se busca por `orden = 12` (Sonar S1192).

### Rollback

```sql
-- >>> rollback:V140
UPDATE productos SET sub_categoria = 'Cargador'
 WHERE categoria = 'Celular' AND sub_categoria = 'Batería Externa';
UPDATE productos SET rubro = 'tecnologia' WHERE rubro = 'celulares';
UPDATE categoria_rubro SET rubro = 'tecnologia' WHERE rubro = 'celulares';
DELETE FROM rubro WHERE clave = 'celulares';
DELETE FROM flyway_schema_history WHERE version = '140';
-- <<< rollback:V140
```

Devuelve las filas de `celulares` a `tecnologia` y las `Batería Externa` a `Cargador`. No distingue lo que `V140` movió de lo que ya era `celulares` por una corrida posterior: toda fila con ese rubro vuelve a `tecnologia`. Falla en el `DELETE FROM rubro` si otro sitio quedó con `rubro_forzado` o `rubro_por_defecto = 'celulares'`: hay que moverlo antes. En una cadena de rollbacks corre después del de `V141` y antes que el de `V139`.


---

## `V141` — categoría `Networking`

`Networking` reemplaza a `Red` en `tecnologia` (misma fila de `categoria_rubro`, mismo `pisa_forzado`, mismo índice de precio) y se lleva los cables de red de `Cable`. `Cable` sigue siendo una categoría (USB, video, audio, poder) y pierde la sub `red`. Es una categoría nueva, así que son **dos** cambios: el clasificador la produce y esta migración inserta la fila de `categoria` que la FK `fk_productos_categoria` exige.

Las referencias se mueven en orden de FK: primero la fila nueva de `categoria` y la de `categoria_rubro`; después `productos` (activos e inactivos), `sitio_categoria` (Oncity y Cetrogar), `categoria_stats` (si ya existía la fila nueva, la vieja se borra; si no, se renombra), `categoria_dismiss` y `saved_outfit_item` (estas dos sin FK); al final se borran las filas viejas. `agent_reclassify_audit` es historia y no se toca.

| Sub | Regla (`NetworkingReglas.SUBS`, la primera que matchea gana) |
|---|---|
| `Conector` | el nombre empieza con ficha, conector, plug, jack, keystone o acoplador |
| `Cable de Red` | empieza con cable, patch cord o UTP, salvo que sea una conversión `USB/Type-C/Thunderbolt a Ethernet` (eso es un adaptador) |
| `Placa y Adaptador` | empieza con placa, adaptador o tarjeta de red; o, más abajo en la lista, lo nombra en cualquier parte (adapter, dongle, receptor, NIC) |
| `Mesh` | `deco`, `velop`, `eero`, `orbi`, o `mesh` salvo `One Mesh` / `Easy Mesh` (un router que sólo soporta mesh sigue `Router`) |
| `Access Point` | `access point`, `AP`, `CPE`, `EAP`, Nanostation, Powerbeam |
| `Repetidor` | repetidor, extensor, range extender |
| `Router` | router, modem, XPON, GPON |
| `Switch` | `switch` sin la palabra `hub` (un hub USB "con switch" no es un switch de red) |

Una sub vacía es un nombre que no dice qué es. `Mesh` le gana a `Router` y a `Access Point`; `Access Point` le gana a `Router`; `Repetidor` le gana a `Router` (un "Router Repetidor" se vende como repetidor). Las regex son el mismo texto que `NetworkingReglas` sobre los mismos tokens (minúsculas, sin acentos, cada corrida de no `[a-z0-9]` es un espacio, con un espacio a cada lado: `Cat.5e` es ` cat 5e `); los keywords de `GarmentTaxonomy.KW_RED` se leen sobre el nombre con su puntuación, como los lee el clasificador. `V141NetworkingAgreementTest` corre este SQL y el Java sobre nombres reales.

Filas guardadas:

- `Red`: todas pasan a `Networking` (es un renombre), con la sub nueva. Una fila con `bloqueado_por` también se renombra, porque la fila vieja no puede quedar referenciada, y conserva su elección: la sub vieja en minúscula pasa a su etiqueta (`router` a `Router`, `adaptador` a `Placa y Adaptador`).
- `Cable`: la fila que el clasificador ahora manda a `Networking` (un keyword de `KW_RED`, un mesh o extensor, o un cable, ficha o adaptador que abre el nombre y dice RJ45, UTP, patch cord, Cat5 a Cat8 o Ethernet, salvo que nombre HDMI, VGA, telefonía o audio, o sea un hub o dock multipuerto) se mueve con su sub nueva. Un hub o dock multipuerto que lista un RJ45 **se queda en `Cable`** y, si su sub era `red`, toma la que dan las reglas que le quedan (`video`, `usb`, `poder`) o queda vacía. Una fila con `bloqueado_por` no se toca.

El rubro no cambia. Lo que hoy está en `Otros` y el clasificador nuevo reclama (conectores RJ45 sueltos, un mesh sin la palabra `router`) lo mueve el próximo scrape o `renormalizar`, no la migración. `catalog_version` se bumpea una sola vez, al `COMMIT`, por el trigger de `V40`. Es re-ejecutable y vive en un bloque `DO` para escribir los nombres y las regex una sola vez (Sonar S1192).

### Rollback

```sql
-- >>> rollback:V141
INSERT INTO categoria (nombre, indice)
SELECT 'Red', indice FROM categoria WHERE nombre = 'Networking'
ON CONFLICT (nombre) DO NOTHING;
INSERT INTO categoria_rubro (categoria, sub_categoria, rubro, pisa_forzado)
SELECT 'Red', sub_categoria, rubro, pisa_forzado FROM categoria_rubro WHERE categoria = 'Networking'
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
UPDATE productos SET categoria = 'Cable', sub_categoria = 'red'
 WHERE categoria = 'Networking' AND sub_categoria IN ('Cable de Red', 'Conector');
UPDATE productos
   SET categoria = 'Red',
       sub_categoria = CASE
         WHEN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' ~ ' router ' THEN 'router'
         WHEN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' ~ ' switch ' THEN 'switch'
         WHEN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' ~ ' (?:repetidor|extensor) ' THEN 'repetidor'
         WHEN ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' ~ ' (?:adaptador|placa|antena) ' THEN 'adaptador'
         ELSE '' END
 WHERE categoria = 'Networking';
UPDATE sitio_categoria SET categoria = 'Red' WHERE categoria = 'Networking';
DELETE FROM categoria_stats WHERE categoria = 'Networking' AND EXISTS (SELECT 1 FROM categoria_stats WHERE categoria = 'Red');
UPDATE categoria_stats SET categoria = 'Red' WHERE categoria = 'Networking';
UPDATE categoria_dismiss SET categoria = 'Red' WHERE categoria = 'Networking';
UPDATE saved_outfit_item SET categoria = 'Red' WHERE categoria = 'Networking';
DELETE FROM categoria_rubro WHERE categoria = 'Networking';
DELETE FROM categoria WHERE nombre = 'Networking';
DELETE FROM flyway_schema_history WHERE version = '141';
-- <<< rollback:V141
```

Devuelve a `Cable` (sub `red`) las filas `Cable de Red` y `Conector`, y el resto de `Networking` a `Red` con las subs viejas en minúscula (`router`, `switch`, `repetidor`, `adaptador`, vacía si ninguna palabra aparece; las mismas reglas de palabra suelta de antes de `V141`). No es exacto: no guarda qué filas venían de `Cable`, así que un adaptador USB a Ethernet que estaba en `Cable` vuelve a `Red` con sub `adaptador`, y las filas con `bloqueado_por` recalculan su sub por nombre. Es el bloque más nuevo: en una cadena de rollbacks corre PRIMERO, antes que el de `V140`.


---

## `V142` — categoría `Mousepad y Mat` y la sub `Motorizado`

`Mousepad y Mat` reemplaza a `Mousepad` (`tecnologia`) y a `Mat Escritorio` (`oficina`): un pad y un mat de escritorio son un solo estante. Su fila de `categoria_rubro` es `oficina` con `pisa_forzado = true` (la columna existe desde `V138`; hasta hoy nunca estuvo en `true`), así que el rubro gana aunque la tienda esté forzada a `tecnologia` (Rockethard, Fullh4rd, Venex, Compragamer). El precio sigue al dólar porque `categoria.indice` se copia del rubro `tecnologia` (`USD_OFICIAL`); el resto de `oficina` deflacta por IPC. `Escritorio` suma una segunda fila de `categoria_rubro`, sub `Motorizado`, también `oficina` con `pisa_forzado = true`. Es una categoría nueva, así que son **dos** cambios: el clasificador la produce y esta migración inserta la fila de `categoria` que la FK `fk_productos_categoria` exige.

Las referencias se mueven en orden de FK: primero las filas nuevas de `categoria` y `categoria_rubro`; después `productos` (activos e inactivos), `sitio_categoria`, `categoria_stats` (si ya existe la fila nueva o la de la otra categoría vieja, la sobrante se borra; si no, se renombra), `categoria_dismiss` y `saved_outfit_item` (estas dos sin FK); al final se borran las filas viejas. `agent_reclassify_audit` es historia y no se toca.

| Sub | Regla (`MousepadReglas.SUBS`, la primera que matchea gana) |
|---|---|
| `Antifatiga` | `antifatiga` o `anti fatiga` |
| `Apoyamuñecas` | `apoyamuñecas`, `reposamuñecas`, `descansamuñecas`, `wrist rest`, `wrist pad` |
| `Mousepad Ergonómico` | `ergonómico` |
| `Mat de Escritorio` | `mat de/para escritorio`, `desk mat`, `desk pad`, `alfombrilla de/para escritorio`, `mat board` |
| `Mousepad RGB` | `rgb`, `chroma`, `led`, `iluminado` |
| `Mousepad XL` | `xl`, `xxl`, `3xl`, `extended`, `extendido`, `extra grande`, `gigante` |
| `Mousepad` | `mouse pad`, `mousepad`, `pad mouse`, `alfombrilla mouse`, `mouse mat` o `pad` suelto |

Una sub vacía es un nombre que no dice qué es. Las regex son el mismo texto que `MousepadReglas` sobre los mismos tokens (minúsculas, sin acentos, cada corrida de no `[a-z0-9]` es un espacio, con un espacio a cada lado). `Escritorio` toma `Motorizado` sólo si el nombre dice `motor`, `motores`, `motorizado` o `eléctrico` y no dice `sin motor` ni `manual` (`EscritorioReglas`): "regulable", "ajustable" o "elevable" solos son altura regulable, que también hace una manivela o un pistón. `V142MousepadYMatAgreementTest` corre este SQL y el Java sobre los 727 nombres reales de las tres categorías y exige 0 diferencias en categoría, sub y rubro (el rubro esperado sale de `RubroResolver` en una tienda forzada a `tecnologia`).

Filas guardadas:

- `Mousepad` y `Mat Escritorio`: todas pasan a `Mousepad y Mat`, con su sub y rubro `oficina`. Una fila con `bloqueado_por` también se renombra, porque la fila vieja no puede quedar referenciada, y conserva su sub.
- `Escritorio`: la fila con motor probado toma la sub `Motorizado` y rubro `oficina` (sólo cambia el rubro en una tienda forzada a `tecnologia`). Una fila con `bloqueado_por` no se toca.

Lo que el clasificador nuevo reclama y vive en otra categoría (apoyamuñecas en `Teclado`, `Otros`, `Silla` o `Puffer`; un desk mat en `Videojuego` u `Otros`) lo mueve el próximo scrape o `renormalizar`, no la migración. Tampoco la migración saca de `Mousepad y Mat` a los kits de teclado, mouse y pad: la regla nueva (`MousepadReglas.esPaquete`: un `+` o una palabra de venta junto a otro periférico) los manda a `Teclado`, `Mouse` o `Auricular` en el próximo `renormalizar`. Mientras tanto esas filas están en `oficina`. `catalog_version` se bumpea una sola vez, al `COMMIT`, por el trigger de `V40`. Es re-ejecutable y vive en un bloque `DO` para escribir los nombres, las regex y la lista de acentos una sola vez (Sonar S1192).

### Rollback

```sql
-- >>> rollback:V142
INSERT INTO categoria (nombre, indice) VALUES ('Mousepad', NULL), ('Mat Escritorio', NULL)
ON CONFLICT (nombre) DO NOTHING;
INSERT INTO categoria_rubro (categoria, sub_categoria, rubro, pisa_forzado)
VALUES ('Mousepad', '', 'tecnologia', false), ('Mat Escritorio', '', 'oficina', false)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
UPDATE productos p
   SET sub_categoria = '',
       rubro = COALESCE((SELECT NULLIF(btrim(s.rubro_forzado), '') FROM sitio s WHERE s.sitio_key = p.sitio_key), 'oficina')
 WHERE p.categoria = 'Escritorio' AND p.sub_categoria = 'Motorizado';
UPDATE productos p
   SET categoria = CASE WHEN p.sub_categoria IN ('Antifatiga', 'Mat de Escritorio') THEN 'Mat Escritorio' ELSE 'Mousepad' END,
       rubro = COALESCE((SELECT NULLIF(btrim(s.rubro_forzado), '') FROM sitio s WHERE s.sitio_key = p.sitio_key),
                        CASE WHEN p.sub_categoria IN ('Antifatiga', 'Mat de Escritorio') THEN 'oficina' ELSE 'tecnologia' END),
       sub_categoria = ''
 WHERE p.categoria = 'Mousepad y Mat';
UPDATE sitio_categoria SET categoria = 'Mousepad' WHERE categoria = 'Mousepad y Mat';
DELETE FROM categoria_stats WHERE categoria = 'Mousepad y Mat' AND EXISTS (SELECT 1 FROM categoria_stats WHERE categoria = 'Mousepad');
UPDATE categoria_stats SET categoria = 'Mousepad' WHERE categoria = 'Mousepad y Mat';
UPDATE categoria_dismiss SET categoria = 'Mousepad' WHERE categoria = 'Mousepad y Mat';
UPDATE saved_outfit_item SET categoria = 'Mousepad' WHERE categoria = 'Mousepad y Mat';
DELETE FROM categoria_rubro WHERE categoria = 'Mousepad y Mat' OR (categoria = 'Escritorio' AND sub_categoria = 'Motorizado');
DELETE FROM categoria WHERE nombre = 'Mousepad y Mat';
DELETE FROM flyway_schema_history WHERE version = '142';
-- <<< rollback:V142
```

Devuelve a `Mat Escritorio` las filas `Antifatiga` y `Mat de Escritorio`, y el resto de `Mousepad y Mat` a `Mousepad`, con la sub vacía que tenían antes; limpia `Motorizado`. El rubro vuelve a ser el de la tienda si está forzada (gana siempre, porque ambas categorías pesan 0) y, si no, `oficina` para `Mat Escritorio` y `tecnologia` para `Mousepad`. No es exacto: no guarda cuáles pads eran `Mat Escritorio` (un `mousepad xl` lo era y vuelve a `Mousepad`), y toda referencia (`sitio_categoria`, `categoria_stats`, `categoria_dismiss`, `saved_outfit_item`) vuelve a `Mousepad`. En una cadena de rollbacks corre **antes** que el de `V141`; las filas de `Networking` no dependen de él.

---

## `V143` — subs `malla` y `analógico` de `Reloj`

`Reloj` tenía dos subs, `smartwatch` y `deportivo`, y 837 de 1.552 filas activas sin ninguna: 477 son correas y 57 son relojes comunes (Casio, Gadnic, los retro de Hadriatica). Esta migración agrega **`malla`** (una correa: sigue en `tecnologia`, es un accesorio) y **`analógico`** (un reloj que no dice nada de inteligente ni deportivo), y una fila de `categoria_rubro` `('Reloj', 'analógico') -> indumentaria` para que un reloj común sea indumentaria en las tiendas sin rubro forzado (en una forzada gana el rubro de la tienda, como siempre). Las subs van en minúscula porque las dos que la categoría ya tenía lo son (`subcategorias.js` pone la etiqueta de cada chip); mezclar casos en una categoría deja chips que no se parecen. Es un cambio de datos, no una categoría nueva: no toca la tabla `categoria`.

| Sub | Regla (`RelojReglas`) |
|---|---|
| `malla` | el nombre EMPIEZA con `malla`, `correa` o `strap` (tras `pack`, `kit`, `set`, `x`, `de`, `outlet` o un número), o con `pulsera ... para` ("Pulsera Ocean para Apple Watch"). Gana sobre `smartwatch`: "Malla Para Reloj Xiaomi Mi Smart Band" es una correa |
| `analógico` | empieza con `reloj` (o dice `casio`), trae una de `casio`, `g shock`, `analogico`, `cuarzo`, `digital`, `gadnic`, `sumergible`, `vintage`, `hombre`, `mujer`, `unisex`, y ninguna de `smart`, `smartwatch`, `inteligente`, `band`, `gps`, `deportivo`, `running`, `watch`, los fabricantes de relojes inteligentes (Garmin, Suunto, Polar, Fitbit, Amazfit, Huawei, Xiaomi, Samsung, Apple, Galaxy, Redmi) ni las que sólo comparten el sustantivo (`radio`, `despertador`, `comparador`, `cargador`, `carga`, `programador`, `horario`, `reparacion`, `perfume`, `clock`, `localizador`, `proyector`). Sólo si la sub era vacía: `smartwatch` y `deportivo` salen primero del vocabulario de `SubcategoryResolver` |

Las regex son el mismo texto que `RelojReglas` sobre los mismos tokens (minúsculas, sin acentos, cada corrida de no `[a-z0-9]` es un espacio, con un espacio a cada lado); `V143RelojAgreementTest` corre este SQL y el Java sobre los nombres reales de `Reloj` y exige 0 diferencias.

Filas guardadas (`Reloj`, activas e inactivas; una con `bloqueado_por` no se toca): la correa toma `malla` sea cual fuere su sub anterior; el reloj común con sub vacía toma `analógico`; y una fila `analógico` en una tienda sin rubro forzado pasa a `indumentaria`. Los cargadores y fundas de reloj (`Cargador Para Reloj ...`, `Funda Para Reloj ...`) no se mueven acá: `RelojReglas.esAccesorio` los manda a `Celular` y `renormalizar` los muda, igual que cualquier cambio de categoría (no hay categoría de accesorio de reloj; los de Apple Watch siguen en `Accesorio Apple`). `catalog_version` se bumpea una vez, al `COMMIT`, por el trigger de `V40`. Es re-ejecutable y vive en un bloque `DO` (Sonar S1192).

### Rollback

```sql
-- >>> rollback:V143
UPDATE productos p
   SET sub_categoria = '',
       rubro = CASE WHEN p.rubro = 'indumentaria' AND COALESCE((SELECT NULLIF(btrim(s.rubro_forzado), '') FROM sitio s WHERE s.sitio_key = p.sitio_key), '') = ''
                    THEN 'tecnologia' ELSE p.rubro END
 WHERE p.categoria = 'Reloj' AND p.sub_categoria = 'analógico';
UPDATE productos
   SET sub_categoria = CASE
         WHEN (' ' || btrim(regexp_replace(' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñ', 'aaaeeeiiiooouuun')) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ') ~ ' (?:smartwatch|smart|inteligente) '
              THEN 'smartwatch'
         WHEN (' ' || btrim(regexp_replace(' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñ', 'aaaeeeiiiooouuun')) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ') ~ ' (?:deportivo|running|gps) '
              THEN 'deportivo'
         ELSE '' END
 WHERE categoria = 'Reloj' AND sub_categoria = 'malla';
DELETE FROM categoria_rubro WHERE categoria = 'Reloj' AND sub_categoria = 'analógico';
DELETE FROM flyway_schema_history WHERE version = '143';
-- <<< rollback:V143
```

Vacía la sub de los relojes comunes y devuelve a `tecnologia` los que `V143` mandó a `indumentaria` (una tienda forzada no se tocó, así que no hay nada que restaurar ahí). Las correas vuelven a `smartwatch` si el nombre lo dice, a `deportivo` si dice `deportivo`, `running` o `gps`, y a vacía si no. No es exacto: el vocabulario de `SubcategoryResolver` busca palabras sueltas sobre el nombre con su puntuación y esto las busca sobre los tokens, y una correa que ya era vacía y decía `smart-band` vuelve a `smartwatch`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V144` y antes que el de `V142`.

---

## `V144` — categorías `Artículo de Bebé`, `Salud` y `Librería`, subs de cinco electrodomésticos y `sitio_categoria.sub_categoria`

Tres categorías que hasta hoy eran `Otros` (más lo que los clasificadores de ropa y de tecnología leían mal): un cochecito se leía como camisa ("Oxford"), un monitor de bebé como `Monitor`, una carpeta escolar quedaba sin categoría porque `aros` vetaba el nombre. Cada una pesa lo que su rubro y deflacta por IPC (`categoria.indice` queda en `NULL`).

| Categoría | Rubro | Qué entra (por sustantivo líder; `BebeClassifier`, `SaludClassifier`, `LibreriaClassifier`) |
|---|---|---|
| `Artículo de Bebé` | `juguetes` | cochecitos, practicunas, cunas, mamaderas, chupetes, baberos, pañales, andadores, sacaleches, esterilizadores, butacas y boosters de auto, monitores y baby calls; también lo que sólo nombra un artículo de bebé (`tetinas`, `lactancia`, `set de alimentación`) o una marca de puericultura (`Bebesit`, `Maxi-Cosi`, `Avent`, `Lansinoh`...) en una fila que ninguna familia reclamó. Un bebote o una muñeca es `Juguete`; el moisés de una mascota, de la mascota |
| `Salud` | `belleza` | termómetros clínicos, tensiómetros, oxímetros, nebulizadores, glucómetros, balanzas de baño y corporales, masajeadores y pistolas masajeadoras, almohadillas térmicas, pañales de adulto, preservativos, plantillas ortopédicas, correctores posturales, barbijos, botiquín, apósitos. Las rodilleras, tobilleras y muñequeras siguen en `Accesorio Deportivo`; la balanza de cocina, de precisión o comercial, en el electrodoméstico o `Otros` |
| `Librería` | `oficina` | cuadernos, carpetas, cartucheras, resmas, agendas, libretas, biblioratos, lapiceras, marcadores, calculadoras, abrochadoras, sobres, témperas y papel de oficina. `carpeta`, `block`, `clips`, `lápiz` y `regla` necesitan una palabra de librería al lado (`escolar`, `oficio`, `A4`, `solapas`...) |

Es una categoría nueva, así que son **dos** cambios: los clasificadores la producen y esta migración inserta la fila de `categoria` que la FK `fk_productos_categoria` exige y la de `categoria_rubro` que lee `RubroResolver`. La migración **no** mueve filas: lo que hoy es `Otros` pasa a la categoría nueva en el próximo scrape o `renormalizar`. Los clasificadores corren al final de las familias (sólo nombran lo que ninguna reclamó) salvo tres excepciones: el monitor de bebé y el nombre que *empieza* con cochecito, mamadera, chupete, pañal, andador o cuna (que leen la ropa y `Monitor`/`Cámara`), `Salud` justo antes del electrodoméstico (para que la balanza de baño no sea un `Pequeño Electrodoméstico`) y `Librería` también donde el guard de no-textil se abstiene. En una tienda cuyo árbol curado pisa al nombre (Oncity, Naldo, Cetrogar...) una hoja curada como `Otros`, `Cámara` o `Monitor` cede ante estas tres categorías (`NormalizerService.CATEGORIAS_QUE_PISAN_LA_HOJA`).

### Subs de electrodomésticos

`Lavarropas`, `Cocina y Horno`, `Heladera`, `Calefactor` y `Termotanque` no tenían sub: 100 % vacías. Van en Title Case (como `V141` y `V142`: `V143` quedó en minúscula sólo porque `Reloj` ya tenía dos subs en minúscula). La categoría ya está decidida, así que casi todas las reglas buscan el sustantivo en **cualquier** parte del nombre (el líder `" "` matchea todo): "Carga Superior Lavarropas Digital Inverter" y "Bespoke AI Freezer Inferior Heladera" no empiezan con él. La primera regla que dispara gana, así que el orden es la precedencia.

| Categoría | Subs, en orden de precedencia |
|---|---|
| `Lavarropas` | `Secarropas` (si el nombre *empieza* con `secarropas`, `secadora` o `centrífuga`), `Lavavajillas`, `Lavarropas` (también `lavasecarropas`, `lavadora`, `carga frontal/superior`, `semiautomático`), `Secarropas` |
| `Cocina y Horno` | `Microondas`, `Anafe` (líder), `Cocina` (líder), `Horno`, `Anafe`, `Cocina` |
| `Heladera` | `Exhibidora`, `Cava` (también `vinoteca`), `Heladera` (también `frigobar`, `side by side`, `combi`: "Heladera con freezer" es `Heladera`), `Freezer` |
| `Calefactor` | `Tiro Balanceado` (`tiro/tiraje balanceado`, `tbu`, `tb`), `Sin Salida` (`s/salida`, `ss`), `Caloventor`, `Convector` ("Panel Convector" es `Convector`), `Panel`, `Radiador`, `Estufa` (también `cuarzo`, `infrarroja`, `exterior`) |
| `Termotanque` | `A Gas` (`gas`, `multigas`, `kcal`, `gn`, `ge`: un multigas "con encendido eléctrico" es `A Gas`), `Eléctrico` |

Un nombre que ninguna regla reclama (una chimenea, una salamandra, un calefactor de tiro natural o a leña) queda con la sub vacía. El texto es el mismo de `GrandesElectroSubcategoryResolver.VOCABULARIO` y se normaliza como en `V128` a `V132` (minúsculas, sin acentos, `/:,;+()[]` como espacio, prefijo de venta fuera); `V144GrandesElectroAgreementTest` corre este SQL y el Java sobre los 3.279 nombres reales de las cinco categorías y exige 0 diferencias. Las filas con `bloqueado_por` no se tocan; las inactivas sí; sólo se escribe la fila cuya sub cambia.

### `sitio_categoria.sub_categoria`

Columna `text` nullable: la sub que una hoja curada aporta. `NormalizerService` la lee **sólo** cuando la fila terminó en la categoría de la hoja y el nombre no dio ninguna sub: una sub que sale del nombre gana siempre, y una hoja "Heladera / Freezer" no tiene nada que decir de una fila que el nombre mandó a otra categoría. `renormalizar` recarga la hoja de cada fila, así que la sub sobrevive. `NULL` es "ninguna" (sin centinela), y una sub sin categoría no es una fila válida: `chk_sitio_categoria_sub_con_categoria` exige `categoria IS NOT NULL` y una sub no vacía. La migración no escribe ninguna: las hojas de Frávega serán la primera.

La migración es re-ejecutable (`ADD COLUMN IF NOT EXISTS`, `ON CONFLICT`, las subs sólo si cambian), vive en un bloque `DO` para escribir los nombres y el texto una vez (Sonar S1192) y empieza con `SET CONSTRAINTS ALL IMMEDIATE` para vaciar el trigger diferido de `V40` antes del DDL. `catalog_version` se bumpea una vez, al `COMMIT`.

### Rollback

```sql
-- >>> rollback:V144
UPDATE productos
   SET sub_categoria = ''
 WHERE categoria IN ('Lavarropas', 'Cocina y Horno', 'Heladera', 'Calefactor', 'Termotanque')
   AND sub_categoria <> '' AND bloqueado_por IS NULL;
UPDATE productos p
   SET categoria = 'Otros', sub_categoria = '',
       rubro = COALESCE((SELECT COALESCE(NULLIF(btrim(s.rubro_forzado), ''), NULLIF(btrim(s.rubro_por_defecto), ''))
                           FROM sitio s WHERE s.sitio_key = p.sitio_key), 'indumentaria')
 WHERE p.categoria IN ('Artículo de Bebé', 'Salud', 'Librería');
UPDATE sitio_categoria SET categoria = NULL, sub_categoria = NULL WHERE categoria IN ('Artículo de Bebé', 'Salud', 'Librería');
DELETE FROM categoria_stats WHERE categoria IN ('Artículo de Bebé', 'Salud', 'Librería');
DELETE FROM categoria_dismiss WHERE categoria IN ('Artículo de Bebé', 'Salud', 'Librería');
UPDATE saved_outfit_item SET categoria = 'Otros' WHERE categoria IN ('Artículo de Bebé', 'Salud', 'Librería');
SET CONSTRAINTS ALL IMMEDIATE;
ALTER TABLE sitio_categoria DROP COLUMN IF EXISTS sub_categoria;
DELETE FROM categoria_rubro WHERE categoria IN ('Artículo de Bebé', 'Salud', 'Librería');
DELETE FROM categoria WHERE nombre IN ('Artículo de Bebé', 'Salud', 'Librería');
DELETE FROM flyway_schema_history WHERE version = '144';
-- <<< rollback:V144
```

Vacía las subs de los cinco electrodomésticos (no tenían ninguna antes) y devuelve a `Otros` todo lo que tenga una de las tres categorías, con el rubro de la tienda si está forzada, si no el que tiene por defecto y si no `indumentaria`, que es lo que `RubroResolver` hace con una categoría sin fila. No es exacto: no recuerda de qué categoría venía cada fila (un monitor de bebé era `Monitor` o `Cámara`, una balanza de baño `Pequeño Electrodoméstico`, un cochecito leído como camisa); el siguiente `renormalizar` con el clasificador anterior las reparte otra vez. `categoria_stats` y `categoria_dismiss` de las tres se borran (se regeneran), `saved_outfit_item` pasa a `Otros` y `sitio_categoria.categoria` vuelve a `NULL`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V145` y antes que el de `V143`, y no depende de él. El de `V145` va antes porque borra las filas de `sitio_categoria` que usan la columna `sub_categoria` que este quita.

---

## `V145` — seed de Fravega y su mapeo de hojas

Fravega (`www.fravega.com`, VTEX, electro y tecnología): sólo se lee lo que vende Fravega mismo. La API legacy lista 409 mil filas (marketplace) y 46.702 son `Servicios > Plan Canje`; con `sellerId = 1` (`AjustesVtex`), sin los nodos de servicio ni de prueba y con el precio mínimo, quedan unos **3.480 productos** en **366 hojas** con filas. `rubro_forzado` en `NULL` y `rubro_por_defecto = 'electrodomesticos'`, como Cetrogar desde `V139`: lo que ninguna categoría decide (repuestos, accesorios sueltos) es electro y no tecnología. 360 de las 366 hojas van curadas (el mapa se revisó a mano: 198 hojas donde el nombre y la hoja discrepan, 13 corregidas), en un solo texto `sitio_key|origen_id|nombre|categoria|sub` partido por el `INSERT` (Sonar S1192 y CPD), sin categorías nuevas (`V144` agregó `Artículo de Bebé`, `Salud` y `Librería`); la hoja gana sobre el nombre (`NormalizerService.SITIOS_DONDE_LA_HOJA_GANA`). Las seis hojas sin categoría (`PC Gamer`, `Accesorios de jardín`, `Porteros eléctricos`, `Accesorios de camping`, `Linternas y faroles` y la hoja `NO USAR`) no tienen fila: decide el nombre.

`sitio_categoria.sub_categoria` (`V144`) lleva la sub de la hoja en 123 hojas: Fravega abrevia ("FREI.", "LAV."), así que el nombre sólo da sub en ~26 % de las filas y la hoja completa el resto (una sub del nombre gana siempre). Una sub en blanco es `NULL`, nunca un centinela. La simulación con el mapa curado da `categoria != Otros` **96,2 %** (el nombre solo, 47,9 %).

### Rollback

```sql
-- >>> rollback:V145
DELETE FROM sitio s WHERE s.sitio_key = 'fravega'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key);
-- <<< rollback:V145
```

`sitio_categoria` cae en cascada con el sitio; con productos ya scrapeados no borra nada. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V146` y **antes** que el de `V144`, que quita la columna `sub_categoria`.

## `V146` — subs de profundidad: `Webcam`, `Impresión`, `Librería`, `Combo de Actualización` y `Silla`

Más profundidad en `/picks` de `tecnologia` y `oficina`. Cada sub sale del Java (`SubsPorNombre`, `HardwareSubcategoryResolver.combo` y la última entrada de `Silla` en `SubcategoryResolver`) y esta migración escribe **las mismas reglas** sobre lo guardado, así que un `renormalizar` posterior escribe lo mismo. Sólo se llena una sub **vacía** (en `Impresión` también se reasignan las `impresora` que en verdad son impresoras 3D o sus insumos); una fila con otra sub, o con `bloqueado_por`, no se toca. Activas e inactivas. No hace falta fila nueva en `categoria_rubro`: `RubroResolver` cae a la fila de la categoría para una sub que no tiene la suya.

| Categoría | Subs (valor guardado) | Regla |
|---|---|---|
| `Webcam` | `4k`, `2k`, `full hd`, `hd` | La resolución que dice el nombre, de mayor a menor (`1080p/30 720p/60` es Full HD); al final, modelos cuya spec es un hecho (`c920`, `c922`, `brio 100/300/500`, `streamcam` Full HD; `c270`, `c505` HD) |
| `Impresión` | `filamento`, `impresora 3d` | El nombre que *empieza* con filamento, resina, pla, petg, abs, tpu o ecofila es `filamento`; `impresora 3d` / `3d printer` es `impresora 3d`; un material (`pla`, `petg`, `tpu`) en cualquier lugar es `filamento`; marca 3D + modelo sin sustantivo ("Creality K1 Max") es `impresora 3d`. Las subs `impresora`, `tinta` y `toner` siguen en el tier de palabras clave |
| `Librería` | `Cartuchera`, `Carpeta`, `Cuaderno`, `Agenda`, `Arte`, `Marcador y Lápiz` | Gana el primer sustantivo en ese orden (`bibliorato` es `Carpeta`; `libreta` y `anotador` son `Cuaderno`) |
| `Combo de Actualización` | `am4`, `am5`, `lga1700`, `lga1851` | Los mismos valores y regex que `V103`: el socket en el nombre, si no el modelo del CPU, si no el chipset; un socket fuera de los cuatro (`am3`, `lga1200`, `lga1151`) corta la búsqueda y la sub queda vacía |
| `Silla` | `comedor` | Una silla sin sub cuyo nombre trae un material o un artículo de comedor (`plástica`, `polipropileno`, `madera`, `tapizada`, `apilable`, `nórdica`, `tolix`, `metal`, `sillas`, `1 cuerpo`...). Esas palabras van **después** de todas las entradas viejas, así que ninguna silla que ya tenía sub cambia. En un sitio sin `rubro_forzado` pasa a `hogar` (como `V118`); un sitio forzado conserva su rubro |

Las reglas son un solo texto `categoria~prioridad~sub~regex` unido por `;` (Sonar S1192 y CPD) y el primer match de la categoría gana por `prioridad`; `*` es un corte. Las regex son el mismo texto que el Java sobre los mismos tokens (minúsculas, sin acentos, cada corrida de no `[a-z0-9]` un espacio, con un espacio a cada lado); las palabras de `Silla` se buscan como `' palabra '` con la puntuación, como el tier del Java. Re-ejecutable: una segunda corrida no encuentra nada que cambiar. Medido sobre una copia de la base de dev (filas activas): `Webcam` 68 sin sub -> 63 con (35 `full hd`, 13 `4k`, 11 `hd`, 4 `2k`); `Impresión` 167 sin sub y 363 `impresora` -> 56 `impresora 3d`, 99 `filamento`, 279 `impresora`, 96 sin sub; `Librería` 519 sin sub -> 454 con (223 `Cartuchera`, 68 `Cuaderno`, 63 `Carpeta`, 50 `Marcador y Lápiz`, 28 `Agenda`, 22 `Arte`); `Combo de Actualización` 120 sin sub -> 114 con (40 `lga1851`, 38 `am4`, 31 `am5`, 5 `lga1700`); `Silla` 196 sin sub -> 100, y 96 pasan a `hogar`/`comedor` (322). Corriendo el Java sobre las 2.901 filas de las cinco categorías después de la migración, `Webcam` y `Combo de Actualización` dan 0 diferencias; `Impresión` 2, `Silla` 8 y `Librería` 9, todas previas (subs que puso una hoja curada, y nueve `Cartuchera`/`Carpeta` guardadas con sub deportiva (`básquet`/`fútbol`) que el próximo `renormalizar` corrige).

### Rollback

```sql
-- >>> rollback:V146
UPDATE productos
   SET sub_categoria = ''
 WHERE (categoria = 'Webcam' AND sub_categoria IN ('4k', '2k', 'full hd', 'hd'))
    OR (categoria = 'Librería' AND sub_categoria IN ('Cartuchera', 'Carpeta', 'Cuaderno', 'Agenda', 'Arte', 'Marcador y Lápiz'))
    OR (categoria = 'Combo de Actualización' AND sub_categoria IN ('am4', 'am5', 'lga1700', 'lga1851'));
UPDATE productos
   SET sub_categoria = CASE
         WHEN (' ' || translate(lower(nombre), 'áàäéèëíìïóòöúùüñ', 'aaaeeeiiiooouuun') || ' ') ~ ' (?:impresora|multifuncion) ' THEN 'impresora'
         WHEN (' ' || translate(lower(nombre), 'áàäéèëíìïóòöúùüñ', 'aaaeeeiiiooouuun') || ' ') ~ ' toner ' THEN 'toner'
         WHEN (' ' || translate(lower(nombre), 'áàäéèëíìïóòöúùüñ', 'aaaeeeiiiooouuun') || ' ') ~ ' (?:tinta|cartucho) ' THEN 'tinta'
         ELSE '' END
 WHERE categoria = 'Impresión' AND sub_categoria IN ('impresora 3d', 'filamento');
UPDATE productos p
   SET sub_categoria = '',
       rubro = CASE WHEN COALESCE((SELECT NULLIF(btrim(s.rubro_forzado), '') FROM sitio s WHERE s.sitio_key = p.sitio_key), '') = ''
                    THEN 'oficina' ELSE p.rubro END
 WHERE p.categoria = 'Silla' AND p.sub_categoria = 'comedor'
   AND (' ' || translate(lower(p.nombre), 'áàäéèëíìïóòöúùüñ', 'aaaeeeiiiooouuun') || ' ')
       !~ ' (?:comedor|cocina|eames|eams|tulip|banqueta|banquetas|banquito|taburete|taburetes|stool|bar|mecedora|desayunadora|barra|comedor/jardin) ';
DELETE FROM flyway_schema_history WHERE version = '146';
-- <<< rollback:V146
```

No es exacto: no recuerda qué fila tenía qué. Una `impresora 3d` o un `filamento` vuelve a la sub que le daba el tier de palabras clave (`impresora`, `toner`, `tinta` o vacía); una `comedor` cuyo nombre no trae ninguna palabra vieja de comedor vuelve a vacía y, en un sitio sin rubro forzado, a `oficina` (una `comedor` que puso una hoja curada y no dice comedor también vuelve a vacía). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V147` y **antes** que el de `V145`, y no depende de ninguno.

## `V147` — fugas y subs de `tecnologia`, lote 2

Dos pasos sobre lo guardado, con **las mismas reglas** que el Java (`AccesorioDeEquipoReglas` para las fugas, `SubsPorNombre` para las subs), así que un `renormalizar` posterior escribe lo mismo. Una fila con `bloqueado_por` no se toca; activas e inactivas.

**1. Fugas.** `Tablet`, `Notebook` y `Micrófono` guardaban lo que se vende *para* el equipo o que sólo lo nombra. Decide el sustantivo que **abre** el nombre (el contexto es el equipo del que habla; gana la primera regla que calza, en el orden del texto de la migración). No se inventó ninguna categoría: `Otros` es donde el clasificador ya dejaba lo que no sabe ubicar.

| Desde | Sustantivo líder | Va a |
|---|---|---|
| `Tablet` | funda, estuche, protector, lápiz, soporte, base, atril, cargador, cable, adaptador, accesorio, cepillo | `Otros` (un accesorio de tablet no es de celular: `CelularClassifierTest`) |
| cualquiera | e-reader, Kindle, Kobo, Boox; `Tablet`: tableta gráfica o de escritura | `Otros` |
| `Tablet` | `Teclado ...`, o una funda que nombra su teclado | `Teclado` (como ya pasa con el iPad) |
| `Tablet` | `Joystick ...` | `Joystick` |
| `Notebook` | soporte, base, cooler, enfriador, elevador, stand, brazo | `Soporte Laptop` (rubro `oficina`) |
| `Notebook` | funda, bolso, morral, maletín, sleeve | `Mochila`, sub `notebook` (rubro `indumentaria`) |
| `Notebook` | cuaderno, diario, journal, libreta (o "hojas rayadas", "espiralado") | `Librería`, sub `Cuaderno` (rubro `oficina`) |
| `Notebook` | cargador, fuente, caddy, cepillo | `Otros` |
| `Notebook` | `Mesa ...`; `Soporte ... celular` | `Mesa`; `Celular` (sub `Soporte`), lo que las familias anteriores ya dicen |
| `Micrófono` | webcam o cámara web que nombra su micrófono | `Webcam` (con la sub de resolución de `V146`) |
| `Micrófono` | bocina, parlante, altavoz | `TV y Audio`, sub `Parlante` (rubro `electrodomesticos`) |
| `Micrófono` | soporte, brazo, pie, clamp, filtro (pop), receptor, accesorio | `Otros` |

La sub de una fila movida es la que daría el resolver de su categoría nueva, y el rubro el que da `RubroResolver`: un sitio con `rubro_forzado` conserva el suyo; cualquier otro toma la fila de `categoria_rubro` (sub y después categoría) y, si no hay (`Otros`), conserva el guardado. Un kit de micrófono (`Kit Pie + Micrófono`) sigue siendo micrófono: `kit` y `combo` no son palabras de venta de esta regla.

**2. Subs** (sólo donde la sub está vacía; gana la primera regla de la categoría por `prioridad`):

| Categoría | Subs (valor guardado) | Regla |
|---|---|---|
| `Micrófono` | `Corbatero`, `Inalámbrico`, `USB`, `Condensador`, `Dinámico` | En ese orden: un lavalier inalámbrico es `Corbatero`, un condensador USB es `USB` (el enchufe decide el uso). Sobre los micrófonos con sub, 17 nombran dos (corbatero e inalámbrico) y 11 son inalámbricos con receptor USB. Los modelos cuyo tipo es un hecho valen por la palabra (`yeti`, `quadcast`, `seiren`, `sm57/sm58`, `at2020`, `dji mic`...). Un XLR que no dice condensador ni dinámico queda vacío |
| `UPS` | `UPS`, `Estabilizador` | `UPS` (la palabra, `no break`, o un modelo que lo es: `apc back/easy/connect`, `trv neo`, `lyonn ctb`) antes que `Estabilizador`: "UPS Estabilizador" tiene batería. Un protector de tensión o una zapatilla queda vacío; un nombre que abre con `batería` no es ninguno |
| `Tablet` | `Kids`, `iPad`, `Samsung`, `Lenovo` | `Kids` gana a la marca (una Galaxy Tab infantil es de chicos). Xiaomi (8 filas, menos de las ~15 que justifican un chip) y las demás marcas quedan vacías; no hay un "Otras": ninguna categoría del repo lo usa |
| `Notebook` | `gamer`, `oficina` (las palabras del tier de palabras clave), `macbook`, `core ultra`, `básica`, `ryzen`, `intel core` | Ese orden: `Core Ultra` antes que `Intel Core`; `básica` es Celeron, Pentium, Athlon y la serie N (`n100`, `n150`, `n305`, `n4020`...), que le gana a las dos familias porque es el estante de "uso básico" |
| `Accesorio Gaming` | `pc portátil`, `playstation`, `xbox`, `nintendo switch`, `nintendo`, `retro` | Los mismos valores y el mismo orden que las reglas de `Consola` (`GamingReglas.SUBS_CONSOLA`) |
| `Webcam`, `Librería` | las de `V146` | Se repiten sólo para llenar las filas que el paso 1 acaba de traer |

Los dos textos son `...~prioridad~...~regex` unidos por `;` (Sonar S1192 y CPD). Re-ejecutable: una segunda corrida no encuentra nada que mover ni sub vacía que llenar. Medido sobre una copia de la base de dev (`scraper_lote2g`, filas activas; entre paréntesis lo que había antes):

- Fugas (178 activas movidas): `Tablet` 356 -> 300 (47 a `Otros`, 8 a `Teclado`, 1 a `Joystick`), `Notebook` 1.082 -> 1.002 (37 a `Soporte Laptop`, 26 a `Mochila`, 10 a `Librería`, 5 a `Otros`, 2 a `Mesa`), `Micrófono` 258 -> 216 (25 a `Webcam`, 15 a `Otros`, 2 a `TV y Audio`).
- `Micrófono`: 73 `USB`, 46 `Inalámbrico`, 20 `Corbatero`, 20 `Dinámico`, 11 `Condensador`, 46 sin sub (258 sin sub antes).
- `UPS`: 61 `UPS`, 18 `Estabilizador`, 16 sin sub (95 sin sub): protectores de tensión, zapatillas y dos baterías de gel.
- `Tablet`: 61 `Lenovo`, 60 `Samsung`, 36 `Kids`, 35 `iPad`, 108 sin sub (356 sin sub).
- `Notebook`: 332 `ryzen`, 325 `intel core`, 108 `gamer`, 56 `core ultra`, 51 `macbook`, 48 `básica`, 1 `oficina`, 81 sin sub (971 sin sub y 109 `gamer`); casi todas las 81 no nombran el procesador.
- `Accesorio Gaming`: 159 `nintendo switch`, 66 `nintendo`, 64 `playstation`, 11 `retro`, 5 `xbox`, 3 `pc portátil` (308 sin sub, todas cubiertas).
- `Webcam` con sub 63 -> 88 (de 68 -> 93 activas), `Soporte Laptop` 4 -> 41, `Mochila`/`notebook` 158 -> 183.

Corriendo el Java sobre las 186 filas movidas (clasificador y resolver) y sobre las filas de las categorías con sub nueva, no hay diferencias nuevas: `Accesorio Gaming`, `Micrófono`, `Notebook`, `Tablet`, `UPS`, `Webcam`, `Soporte Laptop`, `Mesa` y `Otros` dan 0; `Librería` 9, `Celular` 13, `TV y Audio` 58 y `Mochila` 1 son previas (subs de hoja curada o deportivas). Quedan fuera, y se corrigen con el próximo scrape: en `Notebook`, periféricos que nombran la notebook sin abrir con el sustantivo (mouse, parlantes, hub, monitor, disco) y accesorios que abren con la marca (`Tucano Mochila ...`, `Dehuka Adaptador ...`), unas 25 filas; en `Tablet`, `NotePaper Screen para Galaxy Tab` (el clasificador lo lee como tablet por `Galaxy Tab`); en `Micrófono`, `Elgato Wave Stand` (no dice micrófono) y `Kit de Micrófonos inalámbricos Sony ULTMIC1`, que el clasificador ya manda a `Joystick`.

### Rollback

```sql
-- >>> rollback:V147
UPDATE productos
   SET sub_categoria = ''
 WHERE (categoria = 'Micrófono' AND sub_categoria IN ('Corbatero', 'Inalámbrico', 'USB', 'Condensador', 'Dinámico'))
    OR (categoria = 'UPS' AND sub_categoria IN ('UPS', 'Estabilizador'))
    OR (categoria = 'Tablet' AND sub_categoria IN ('Kids', 'iPad', 'Samsung', 'Lenovo'))
    OR (categoria = 'Notebook' AND sub_categoria IN ('macbook', 'core ultra', 'intel core', 'ryzen', 'básica'))
    OR (categoria = 'Accesorio Gaming' AND sub_categoria IN ('pc portátil', 'playstation', 'xbox', 'nintendo switch', 'nintendo', 'retro'));
DELETE FROM flyway_schema_history WHERE version = '147';
-- <<< rollback:V147
```

No es exacto, y no devuelve las filas movidas: no recuerda de qué categoría venía cada una (un `Soporte Laptop` que era `Notebook` es indistinguible de uno que ya lo era), así que sólo vacía las subs nuevas. `gamer` y `oficina` de `Notebook` no se tocan: eran valores viejos y no se sabe cuáles llenó esta migración. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V148` y **antes** que el de `V146`, y no depende de ninguno.

## `V148` — fugas y subs de `tecnologia` y `oficina`, lote 3

Dos pasos sobre lo guardado, con **las mismas reglas** que el Java (`AccesorioDeEquipoReglas` para las fugas; `SubsPorNombre`, `EscritorioReglas` y el tier de palabras clave de `SubcategoryResolver` para las subs), así que un `renormalizar` posterior escribe lo mismo. Una fila con `bloqueado_por` no se toca; activas e inactivas. Los textos de reglas son `...~regex` unidos por `;` (Sonar S1192 y CPD), las regex son las del Java sobre los mismos tokens, y cada regla de fuga sólo mueve filas guardadas en **su** categoría de origen.

**1. Fugas.** Decide el sustantivo que **abre** el nombre; el contexto es de qué habla. No se inventó ninguna categoría.

| Desde | Sustantivo líder | Va a |
|---|---|---|
| `Teclado` | un teclado musical o su soporte (`Yamaha`, `Casio`, "teclado musical", piano u órgano + teclado; sin palabras de PC ni de juguete) | `Otros`, donde ya vivían los instrumentos |
| `Fuente` | fuente conmutada, LED, CCTV, 12/24/48 V, riel, dimerizable, Philips Hue | `Iluminación` (rubro `construccion`) |
| `Fuente` | inyector PoE (`Ubiquiti`) | `Networking` |
| `Fuente` | cargador, puerto USB / PD | `Celular` (sub `Cargador`) |
| `Fuente` | bebedero; amplificador (de auricular); moldes de silicona, tazas medidoras | `Accesorio para Mascota`; `TV y Audio`; `Bazar` |
| `Notebook` | parlantes, auriculares, discos (SSD/HDD), monitor, mouse, teclado y combos, micrófono, con o sin marca antes (`Dehuka`, `Tucano`, `Macally`, `Tecknet`, `Genius`, `Netmak`, `TP-Link`) | `TV y Audio` (sub `Parlante`), `Auricular`, `Almacenamiento`, `Monitor`, `Mouse`, `Teclado`, `Micrófono` |
| `Notebook` | hub, adaptador, convertidor, dock (no inalámbricos: esos los sigue ubicando `Networking`) | `Cable` |
| `Notebook` | funda, mochila, bolso con marca primero (`Tucano Mochila ...`) | `Mochila`, sub `notebook` |
| `Notebook` | "Soporte para Portátiles" | `Soporte Laptop` |
| `Notebook` | un nombre que abre con `Tablet` (la regla de notebook había leído su "128GB SSD 11 pulgadas") | `Tablet` |

La sub de una fila movida es la que daría el resolver de su categoría nueva (las reglas del paso 2 para `Mouse`, `Teclado`, `Micrófono`, `Tablet`, `Almacenamiento`, `Monitor` y `Cable`; `Parlante`, `notebook` y `Cargador` a mano) y el rubro el que da `RubroResolver`, como en `V147`.

**2. Subs** (gana la primera regla de la categoría por prioridad; sólo se llena una sub vacía, salvo que un combo de teclado y un mouse ergonómico pisan la sub a la que le ganan):

| Categoría | Subs (valor guardado) | Regla |
|---|---|---|
| `Teclado` | `Combo teclado + mouse` (primero), `mecánico`, `inalámbrico`, `gamer` | Nombra teclado **y** mouse; un pad o un soporte que nombra los dos no lo es |
| `Mouse` | `ergonómico`, `inalámbrico`, `gamer` | Vertical, trackball, Logitech Lift / MX Ergo, o "ergonómico" sin gamer, gaming, Razer ni RGB (un mouse gamer que dice ergonómico sigue `gamer`) |
| `Cooler` | `líquida` > `gabinete` > `pasta` > `Cooler de aire` > `Ventilador` | `líquida` suma `watercooler`, `líquido`, `coreliquid`, `masterliquid` a las palabras viejas y nunca es pasta ni pad; `Cooler de aire` nombra CPU, un socket, torre o una línea (Hyper, Astria, UX...); `Ventilador`, un fan o un token de 80 a 200 mm. Pasta, pads y soportes no son ninguno de los dos |
| `Mini PC` | `Barebone` > `AMD Ryzen` > `Intel` | Barebone es el que se vende sin memoria ni disco; el Mac mini no nombra procesador y queda vacío |
| `Escritorio` | `Motorizado` (V142) > `Gamer` | Gamer: sin motor, dice gamer, gaming, RGB o es el `GD160` |

El tercer nivel de `Cooler` (`NivelLiquida`, radiador en mm: `120mm` = 120/140, `240mm`, `280mm`, `360mm` = 360 o más) no toca la base: `TechSpecsParser` ya lee `radiadorMm` del nombre (`CoolerSpecsReader`) y el índice de `/picks` lo calcula en memoria; para que lo lea de un `watercooler` o un `líquido` el parser suma esas palabras a los tokens de líquida.

Re-ejecutable: una segunda corrida no encuentra nada que mover ni sub vacía que llenar. Medido sobre una copia de la base de dev (`scraper_lote3`, filas activas): fugas 53 movidas (`Fuente` 26: 10 `Iluminación`, 10 `Celular` (`Cargador`), 3 `Bazar`, 1 `Networking`, 1 `TV y Audio`, 1 `Accesorio para Mascota`; `Teclado` 8 a `Otros`; `Notebook` 19: 4 `Mouse`, 3 `TV y Audio`, 3 `Teclado`, 2 `Cable`, 2 `Monitor`, 1 `Almacenamiento`, 1 `Auricular`, 1 `Micrófono`, 1 `Mochila`, 1 `Soporte Laptop`, 1 `Tablet`). Subs: `Teclado` 221 `Combo teclado + mouse` (72 de vacías, 116 de `inalámbrico`, 25 de `gamer`, 8 de `mecánico`); `Mouse` 32 `ergonómico`; `Cooler` `líquida` 281 -> 417, 109 `Cooler de aire`, 123 `Ventilador` y 26 sin sub (alfombras, mouse y teclados de la marca, kits con CPU); `Mini PC` 16 `Barebone`, 15 `Intel`, 12 `AMD Ryzen`, 1 sin sub (Mac mini); `Escritorio` 39 `Gamer`.

Corriendo el Java sobre todas las filas activas de la copia no hay diferencias nuevas de categoría ni de sub: las 4 filas que difieren son previas (el clasificador ya las mandaba a otra categoría; cambia sólo el texto de la sub que daría). Quedan fuera, y se corrigen con el próximo scrape: `Conectores Corsair iCue Link` y `Fuente Fanatec Boost Kit` en `Fuente`; periféricos de `Notebook` cuyo nombre no nombra la notebook (`Genius Hub`, `Hub TP-Link`, `Disipador Marvo`); `Set Matero ... con Mochila Porta Notebook`; las fundas de notebook siguen en `Mochila` (rubro `indumentaria`, decisión previa de `V147`).

### Rollback

```sql
-- >>> rollback:V148
UPDATE productos p
   SET sub_categoria = CASE
           WHEN p.categoria = 'Teclado' AND x.n ~ ' (?:mecanico|mechanical) ' THEN 'mecánico'
           WHEN x.n ~ ' (?:inalambrico|wireless|bluetooth) ' THEN 'inalámbrico'
           WHEN x.n ~ ' (?:gamer|gaming) ' THEN 'gamer'
           ELSE '' END
  FROM (SELECT url, ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' AS n FROM productos) x
 WHERE p.url = x.url
   AND ((p.categoria = 'Teclado' AND p.sub_categoria = 'Combo teclado + mouse')
     OR (p.categoria = 'Mouse' AND p.sub_categoria = 'ergonómico'));
UPDATE productos
   SET sub_categoria = ''
 WHERE (categoria = 'Cooler' AND sub_categoria IN ('Cooler de aire', 'Ventilador'))
    OR (categoria = 'Mini PC' AND sub_categoria IN ('Barebone', 'AMD Ryzen', 'Intel'))
    OR (categoria = 'Escritorio' AND sub_categoria = 'Gamer')
    OR (categoria = 'Cooler' AND sub_categoria = 'líquida'
        AND ' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ' !~ ' (?:water|aio|liquida|watercooling) ');
DELETE FROM flyway_schema_history WHERE version = '148';
-- <<< rollback:V148
```

Devuelve las subs que escribió la migración a lo que daba el tier de palabras clave (`Teclado` y `Mouse`: `mecánico`, `inalámbrico`, `gamer` o vacía) y vacía las nuevas; probado sobre una copia (`scraper_lote3_rb`): después del rollback no queda ninguna sub distinta de la base original. **No devuelve las filas movidas** (59 con las inactivas): no recuerda de qué categoría venía cada una (un `Mouse` que era `Notebook` es indistinguible de uno que ya lo era); para eso hace falta un `pg_dump` previo. Una `Combo teclado + mouse` que antes estaba vacía y cuyo nombre dice `inalámbrico` vuelve con esa sub, no vacía. Es el bloque más nuevo: en una cadena de rollbacks corre **primero**, antes que el de `V147`, y no depende de él.

## `V149` — subs de `Gabinete`

Dos pasos sobre lo guardado, con **las mismas reglas** que el Java (`AccesorioDeEquipoReglas` para la fuga, `SubsPorNombre` para las subs), así que un `renormalizar` posterior escribe lo mismo. Una fila con `bloqueado_por` no se toca; activas e inactivas. Las regex son las del Java sobre los mismos tokens (nombre en minúsculas, sin acentos, cada tramo no `[a-z0-9]` un espacio, con espacios a los lados).

**1. Fuga.** Una fila guardada en `Gabinete` cuyo nombre abre con `ventilador` / `fan` (o `cooler fan`, tras las palabras de venta) y lleva el token `gabinete` es un ventilador, no un gabinete: pasa a `Cooler`, sub `gabinete` (la regla de `Cooler` que lee ese token), salvo que diga `water`, `aio`, `líquido`... (la regla `líquida` lo leería primero). El rubro lo da `RubroResolver`, como en `V148`.

**2. Subs** (gana la primera regla por prioridad; sólo se llena una sub vacía, sobre filas que siguen en `Gabinete`):

| Prioridad | Sub (valor guardado) | Regla |
|---|---|---|
| 1 | `Con fuente` | nombra `fuente`, `psu` o una potencia de 3-4 cifras en W; no si dice `S/Fuente`, `sin fuente`, `solo fuente` o `SFX` delante |
| 2 | `Panorámico` | `panoramic*`, `panorama`, `pano`, `pecera`, `dual chamber`, `doble cámara`, `vista`, `view` (las líneas Thermaltake View, MSI Pano / Vista y Gamemax Vista son panorámicas por diseño) |
| 3 | `Mini / Micro` | `mini-itx`, `itx`, `micro-atx`, `matx`, `m-atx`, `mini tower`, `mini`; no si el nombre trae teclado (un combo con "K70 PRO MINI") |
| 4 | `Full Tower` | `full tower`, `e-atx`, `eatx` |
| 5 | `Airflow / Mesh` | `mesh`, `airflow` |

Un gabinete que no nombra ninguno queda vacío: su tamaño solo (ATX, "mid tower") no es un tipo y no se adivina.

Re-ejecutable: una segunda corrida no encuentra nada que mover ni sub vacía que llenar (mismo hash de `(url, categoria, sub_categoria, rubro)` tras una y dos corridas). Medido sobre copias de la base de dev (`scraper_gabinete`, `scraper_gabinete2`; filas activas): `Gabinete` 855 -> 849 (6 ventiladores a `Cooler`); `Panorámico` 73, `Airflow / Mesh` 63, `Mini / Micro` 46, `Con fuente` 39, `Full Tower` 24 (245 con sub, 604 vacías). Con las inactivas se llenan 404 filas. Corriendo el Java (`SubcategoryResolver` y `CategoryClassifier`) sobre las 1.377 filas de `Gabinete` y `Cooler` con "gabinete" de la copia no hay diferencias: sólo `Cooler Fan Para Gabinete Havit F2095` (ya estaba en `Cooler`) difería en la categoría y la regla nueva lo ubica donde estaba.

Quedan fuera, y se corrigen con el próximo scrape o una migración propia: `Kit Herramientas Corsair Diy Pc`, `CONTROLADORA ARGB COOLERMASTER INTERNA USB`, `ACCESORIOS NZXT HUE 2 RGB UNDERGLOW` y `Centro de Planchado Ricchezze` siguen en `Gabinete` (no hay categoría clara para ellos).

### Rollback

```sql
-- >>> rollback:V149
UPDATE productos
   SET sub_categoria = ''
 WHERE categoria = 'Gabinete'
   AND sub_categoria IN ('Con fuente', 'Panorámico', 'Mini / Micro', 'Full Tower', 'Airflow / Mesh');
UPDATE productos p
   SET categoria = 'Gabinete', sub_categoria = ''
  FROM (SELECT url, ' ' || btrim(regexp_replace(' ' || lower(translate(nombre, 'áàäéèëíìïóòöúùüñÁÀÄÉÈËÍÌÏÓÒÖÚÙÜÑ', 'aaaeeeiiiooouuunAAAEEEIIIOOOUUUN')) || ' ', '[^a-z0-9]+', ' ', 'g')) || ' ' AS t FROM productos) x
 WHERE p.url = x.url AND p.categoria = 'Cooler' AND p.sub_categoria = 'gabinete' AND p.bloqueado_por IS NULL
   AND x.t ~ ' gabinete '
   AND x.t ~ '^(?!.* (?:water|aio|liquida|liquido|liquid|watercooling|watercooler|coreliquid|masterliquid|ryuo|ryujin) ) (?:(?:pack|set|nuevo|mini|outlet|x|[0-9]+) )*(?:ventiladores|ventilador|fans|fan) ';
DELETE FROM flyway_schema_history WHERE version = '149';
-- <<< rollback:V149
```

Vacía las subs nuevas y devuelve a `Gabinete` los ventiladores movidos; probado sobre una copia (`scraper_gabinete2_rb`): después del rollback el hash de `(url, categoria, sub_categoria, rubro)` es el de la base original. Un `Cooler Fan Para Gabinete ...` que ya estaba en `Cooler` antes de la migración no vuelve (la regex del rollback no lee `cooler fan`). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V150`, antes que el de `V148`, y no depende de él.

---

## `V150` — `recomendacion_evento`

Captura de señales implícitas de `/recomendados`: nada puede aprender ni evaluarse sin ellas. Esta migración no cambia el ranking; sólo guarda.

| Columna | Qué guarda |
|---|---|
| `id` | `BIGINT GENERATED ALWAYS AS IDENTITY`, clave primaria |
| `usuario_id` | FK a `usuario`, `ON DELETE CASCADE`: las señales mueren con la cuenta |
| `producto_url` | URL del producto, `TEXT NOT NULL`. **Sin FK a `productos`**: el catálogo se purga y se reescribe, y una señal vieja sobre un producto que ya no está sigue siendo una señal válida |
| `tipo` | `impresion`, `detalle`, `ver`, `favorito`, `like` o `dislike` (CHECK) |
| `dwell_ms` | Milisegundos visible (`impresion`); `NULL` en el resto; `>= 0` |
| `posicion` | Índice en la lista renderizada; `NULL` si no aplica; `>= 0` |
| `ocurrido_en` | `TIMESTAMPTZ NOT NULL DEFAULT now()` |

`idx_recomendacion_evento_usuario` sobre `(usuario_id, ocurrido_en DESC)` sirve la lectura de "lo último de este usuario". 3FN: cada columna depende sólo de `id`. La inserta `FeedbackPort.guardarRecomendacionEventos` con un `batchUpdate` en una transacción; un fallo de SQL sube como excepción, no se traga. No hay purga por retención (ver [`KNOWN_ISSUES.md`](./KNOWN_ISSUES.md)). Agregada a `PostgresTestBase.truncateAll`.

### Rollback

```sql
-- >>> rollback:V150
DROP INDEX idx_recomendacion_evento_usuario;
DROP TABLE recomendacion_evento;
DELETE FROM flyway_schema_history WHERE version = '150';
-- <<< rollback:V150
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V151` y antes que el de `V149`, y no depende de él ni nada depende de la tabla.

---

## `V151` — `sub_categoria` como vocabulario cerrado

`productos.sub_categoria` era texto libre con el centinela `''` y sin FK; `categoria_rubro` listaba pares válidos pero nada los referenciaba. `V151` hace con la sub lo que `V13` hizo con `categoria`.

| Tabla | Qué guarda |
|---|---|
| `sub_categoria` | El vocabulario: `nombre TEXT PRIMARY KEY` (`CHECK` no vacío). Respeta la mayúscula exacta (`lego`, `smartwatch`, `Juego de Sábanas`) |
| `sub_categoria_chip` | Los chips de `/picks` de cada categoría: `(categoria, sub_categoria)` PK, `etiqueta`, `orden`, `UNIQUE (categoria, orden)`. Sólo las subs que merecen chip tienen fila; reemplaza las listas a mano de `frontend/src/lib/subcategorias.js` |

**Por qué clave natural y por qué no por categoría.** Un id sustituto obligaría a un `JOIN` en cada lectura del catálogo por nada, como en `V13`. Y la FK no es `(categoria, sub)`: `SubcategoryResolver` le daba los deportes del tier 2 (`fútbol`, `tenis`...) a cualquier categoría fuera de sus listas de exclusión (hoy sólo a indumentaria, calzado, deporte y `Otros`), y 40 migraciones congeladas mueven `categoria` sin tocar la sub (igual que `actualizarCategoria` de `ProductRepository`), así que una FK compuesta rechazaría escrituras que hoy son válidas. Lo que sí depende de la categoría —qué subs son chip, con qué etiqueta y en qué orden— está en `sub_categoria_chip`, que ahí sí lleva `categoria`. 3FN: `etiqueta` y `orden` dependen de la clave completa `(categoria, sub_categoria)`.

**Qué referencia a qué.** `fk_productos_sub_categoria` y `fk_sitio_categoria_sub_categoria` apuntan a `sub_categoria(nombre)` con `ON UPDATE CASCADE` (renombrar una sub es un `UPDATE` de una fila). `categoria_rubro.sub_categoria` **no** referencia el vocabulario: su `''` es parte de la clave (la categoría entera) y pasarlo a `NULL` rompería la PK. Las subs que nombra están en el vocabulario y `V151SubCategoriaLookupTest` lo verifica.

**`''` pasa a `NULL`.** La migración reescribe las filas con sub vacía, quita el `DEFAULT ''` de la columna y crea `trg_productos_sub_categoria_vacia`: un `BEFORE INSERT OR UPDATE OF sub_categoria` que convierte un `''` posterior (un backfill congelado, un `UPDATE` a mano) en `NULL`. Las lecturas siguen viendo `""`: `ProductRowMapper` mapea `NULL` a `""` y `Product.subCategoria()` es siempre `String`. Los filtros SQL ya usaban `coalesce(sub_categoria, '')` o `btrim(...)` más `isBlank`.

**Sembrado.** Un solo literal con `;` partido en SQL (sin salto de línea ni literal repetido, por Sonar S1192 y CPD) con las 329 subs que los resolvers pueden emitir (`SubcategoryResolver.subsPosibles`) más las que tenían las tablas vivas; un `INSERT ... SELECT` agrega lo que la base ya guarde en `productos`, `sitio_categoria` y `categoria_rubro`, así que la FK no puede fallar sobre filas existentes y una base vacía (tests, Docker) recibe todo el vocabulario sin depender de filas. Los chips son un segundo literal `categoria|sub|etiqueta|orden`. El `UPDATE` encola el trigger diferido de `V40`, por eso el `SET CONSTRAINTS ALL IMMEDIATE` antes de los `ALTER TABLE` (como `V112`). Ninguna de las dos tablas va en `PostgresTestBase.truncateAll`: son vocabulario sembrado por la migración, como `categoria`, `rubro` o `indice`.

**Una sub nueva son dos cambios**, igual que una categoría: el resolver la produce y una migración inserta su fila en `sub_categoria` (y en `sub_categoria_chip` si va chip). `V151SubCategoriaLookupTest.resolversVocabularyIsSeeded` recorre cada categoría y `subsPosibles` y falla en el test, no en producción.

**Qué hace el upsert con una sub desconocida.** `sp_upsert_run` busca la sub en `sub_categoria`; si no está, guarda `NULL` y emite un `WARNING` con las parejas `categoria/sub` (hasta 500 caracteres), en vez de dejar que la FK tire el lote entero. Una categoría desconocida sigue tirando el lote (FK `fk_productos_categoria`, el síntoma `"0 nuevos"`); la sub no, porque perder una sub es perder una faceta y perder el lote es perder el catálogo de una corrida. `actualizarNormalizaciones` (renormalizar, por lote) hace lo mismo con una subconsulta; `aplicarReclasificacionAuditada` (un producto, por decisión humana o del agente) deja la FK fallar y hace rollback: no se descarta en silencio lo que alguien eligió.

### Rollback

```sql
-- >>> rollback:V151
SET CONSTRAINTS ALL IMMEDIATE;
DROP TABLE sub_categoria_chip;
DROP TRIGGER trg_productos_sub_categoria_vacia ON productos;
DROP FUNCTION productos_sub_categoria_vacia_a_null();
ALTER TABLE sitio_categoria DROP CONSTRAINT fk_sitio_categoria_sub_categoria;
ALTER TABLE productos DROP CONSTRAINT fk_productos_sub_categoria;
UPDATE productos SET sub_categoria = '' WHERE sub_categoria IS NULL;
SET CONSTRAINTS ALL IMMEDIATE;
ALTER TABLE productos ALTER COLUMN sub_categoria SET DEFAULT '';
DROP TABLE sub_categoria;
DELETE FROM flyway_schema_history WHERE version = '151';
-- <<< rollback:V151
```

Devuelve el `''` y su `DEFAULT` a `productos` y quita las dos tablas, el trigger y las dos FK. El trigger se quita **antes** del `UPDATE`: si no, volvería a convertir el `''` en `NULL`. El primer `SET CONSTRAINTS` es para que el `ALTER TABLE` no choque con el trigger diferido de `V40` si la transacción ya escribió `productos`. No recupera las subs que `sp_upsert_run` guardó como `NULL` por estar fuera del vocabulario: ya no existen en ninguna parte. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V152` y antes que el de `V150`. Las pruebas de rollback de migraciones viejas (`V24`, `V45`, `V112`...) lo corren primero, junto con los de `V152` en adelante, mediante `DocumentedRollback.sqlWithNewer`: sobre una base con `V151` aplicada, borrar una `categoria` choca con `sub_categoria_chip`.

---

## `V152` — atributos de tecnología: una tabla por familia

`producto_tech_specs` era una tabla ancha de once lookups y enteros donde cada fila sólo llenaba las columnas de su categoría, y **nadie la leía**: el armador, las capacidades y los rasgos del recomendador volvían a parsear el nombre. `V152` la reemplaza por una tabla por familia, 1:1 con los records `AtributosCpu`, `AtributosMotherboard`, `AtributosRam`, `AtributosGpu`, `AtributosFuente`, `AtributosGabinete`, `AtributosCooler`, `AtributosAlmacenamiento` y `AtributosMiniPc` de `ar.scraper.model.atributos`, y esas tablas **sí se leen**.

| Tabla | Columnas (además de `url`, `actualizado_at`) |
|---|---|
| `producto_attr_cpu` | `socket_id`, `gama_id`, `marca_chip_id`, `generacion`, `nivel`, `modelo` |
| `producto_attr_motherboard` | `socket_id`, `ddr_id`, `form_factor_id`, `marca_chip_id`, `chipset_tier_id`, `wifi` (`NOT NULL`), `anio_chipset` |
| `producto_attr_ram` | `ddr_id`, `capacidad_gb`, `tipo_memoria_id`, `velocidad_mhz`, `modulos`, `latencia_cl` |
| `producto_attr_gpu` | `marca_chip_id`, `gama_id`, `generacion`, `capacidad_gb`, `nivel`, `modelo` |
| `producto_attr_fuente` | `watts`, `certificacion_id` |
| `producto_attr_gabinete` | `form_factor_id`, `tamanio_gabinete_id` |
| `producto_attr_cooler` | `tipo_cooler_id`, `radiador_mm`, `clase_disipador_id`, `heatpipes` |
| `producto_attr_cooler_socket` | `(url, socket_id)` PK; los sockets que soporta un cooler (hijo de `producto_attr_cooler`, `ON DELETE CASCADE`) |
| `producto_attr_almacenamiento` | `capacidad_gb`, `tipo_almacenamiento_id` |
| `producto_attr_minipc` | `gama_id`, `marca_chip_id`, `nivel`, `capacidad_gb` |

Todas con `url` PK que referencia a `productos(url) ON DELETE CASCADE`. **Una fila existe cuando el extractor corrió**, aunque no haya podido leer nada: todas las columnas `NULL` es una fila válida y es lo que distingue "no se leyó" de "todavía no se extrajo" (la reposición busca esto último).

**Abstención.** Los centinelas de Java (`0`, `""`, `DESCONOCIDO`, `NINGUNA`, `DESCONOCIDA`) se guardan como `NULL` y la base los rechaza si llegan como valor: todo entero lleva `CHECK (col IS NULL OR col > 0)` y `modelo` no puede ser vacío. `AtributosSql` hace la traducción en un solo lugar (`ColumnaDeAtributo`): ida y vuelta, el record que sale de la base es el que entró. El único `NOT NULL` es `producto_attr_motherboard.wifi`: sólo una placa afirma `false`, y por eso la fila existe sólo para placas.

**Lo que `producto_tech_specs` no persistía y ahora sí:** `nivel`, `modelo`, `latencia_cl`, `anio_chipset`, `clase_disipador` y `heatpipes`, más los sockets de un cooler (`socketsSoportados`, el único campo multivaluado, a una tabla hija por 1FN). Sin ellos el armador, leyendo de la base, habría perdido el puntaje de rendimiento y la regla socket-cooler.

**Lookups.** Reusa los de `V35`/`V36`/`V37` y suma `clase_disipador` (`DOBLE_TORRE`, `TORRE`, mismo molde). Además **amplía `socket`** con `AM3`, `LGA1151` y `LGA1200`: los lectores de motherboard y cooler ya los emitían y la tabla vieja los descartaba en silencio (el `SELECT id FROM socket WHERE nombre = ?` daba `NULL`), pero ahora que el armador lee de acá perder `LGA1200` de una placa cambiaría qué cooler se le compara. El CHECK `chk_socket_nombre_domain` se dropea y se recrea con los siete valores; el de `V35` no se edita.

**3FN.** Cada columna depende de la clave `url` de su familia y de nada más no-clave. `rendimiento` y `rendimiento_gaming` **no se persisten**: son función de `modelo` a través de una tabla de benchmarks (un CSV del classpath), una dependencia transitiva. Se resuelven al leer, en `EspecificacionesDeProducto` (`pcs`), con `TablaDeRendimiento` sobre `modelo`; cambiar el CSV cambia el ranking sin migración ni reescritura de filas.

**Migración de datos: ninguna, a propósito.** `producto_tech_specs` se descarta **sin copiar** sus filas. Esas filas no tienen `nivel`, `modelo`, `latencia_cl`..., y una fila copiada incompleta contaría como "ya extraída" y la reposición nunca la completaría. Todo se deriva del nombre con los mismos extractores de Java: al arrancar, `ReposicionDeAtributosAlArrancar` (un `ApplicationReadyEvent`, no `@PostConstruct`, que corre antes que Flyway) busca los productos activos de las nueve categorías sin fila y los extrae en lotes de 2000; si no falta ninguno cuesta una consulta. Si escribió algo, recarga el catálogo en memoria. Entre el arranque y el fin de la reposición el armador ve specs vacías de lo que aún no tiene fila.

**Quién escribe y quién lee.** Escribe `AtributosPort.guardar` (`AtributosRepository`, un `INSERT ... SELECT ... FROM productos WHERE url = ?` por familia, en una transacción: una url que no está en `productos` no escribe ni envenena el lote; cada llamada borra además las filas de familias a las que el producto ya no pertenece, comparando contra `productos.categoria`). Lo llaman el cierre de cada corrida (`ScraperService`, con lo que `ResultAggregator` ya extrajo después de aplicar los bloqueos), `POST /api/ml/renormalizar` (que re-extrae, escribe sólo lo que cambió y lo informa como `atributosEscritos`) y la reposición. Un error de SQL se loguea con `ERROR` y los conteos y sube como `PersistenciaException`; no se traga. Lee `ProductRepository` (`cargarProductos`, `cargarProductosPorUrl`, `obtenerProducto`): una consulta por familia con `url = ANY(?)`, como `producto_talle`, limitada a las familias presentes en las categorías del lote. `CatalogQueryRepository` no hidrata atributos en las páginas del catálogo: usa `SinAtributos.INSTANCIA`, cuya serialización en `ProductoRow` es idéntica, y evita esas consultas en `/api/data`.

Agregadas a `PostgresTestBase.truncateAll` (y `producto_tech_specs` quitada); `clase_disipador` no: es vocabulario sembrado.

### Rollback

```sql
-- >>> rollback:V152
CREATE TABLE producto_tech_specs (
    url                    text PRIMARY KEY REFERENCES productos(url) ON DELETE CASCADE,
    socket_id              smallint REFERENCES socket(id),
    ddr_id                 smallint REFERENCES ddr(id),
    form_factor_id         smallint REFERENCES form_factor(id),
    tipo_memoria_id        smallint REFERENCES tipo_memoria(id),
    certificacion_id       smallint REFERENCES certificacion(id),
    gama_id                smallint REFERENCES gama(id),
    tipo_almacenamiento_id smallint REFERENCES tipo_almacenamiento(id),
    watts                  integer,
    capacidad_gb           integer,
    velocidad_mhz          integer,
    actualizado_at         timestamptz NOT NULL DEFAULT now(),
    marca_chip_id          smallint REFERENCES marca_chip(id),
    chipset_tier_id        smallint REFERENCES chipset_tier(id),
    tipo_cooler_id         smallint REFERENCES tipo_cooler(id),
    generacion             smallint,
    modulos                smallint,
    wifi                   boolean,
    tamanio_gabinete_id    smallint REFERENCES tamanio_gabinete(id),
    radiador_mm            integer,
    CONSTRAINT chk_producto_tech_specs_enteros_positivos CHECK (
        (watts IS NULL OR watts > 0)
        AND (capacidad_gb IS NULL OR capacidad_gb > 0)
        AND (velocidad_mhz IS NULL OR velocidad_mhz > 0)
        AND (radiador_mm IS NULL OR radiador_mm > 0)
    )
);
INSERT INTO producto_tech_specs (url, socket_id, gama_id, marca_chip_id, generacion)
    SELECT a.url, s.id, a.gama_id, a.marca_chip_id, a.generacion
    FROM producto_attr_cpu a LEFT JOIN socket s
        ON s.id = a.socket_id AND s.nombre IN ('AM4', 'AM5', 'LGA1700', 'LGA1851');
INSERT INTO producto_tech_specs (url, socket_id, ddr_id, form_factor_id, marca_chip_id, chipset_tier_id, wifi)
    SELECT a.url, s.id, a.ddr_id, a.form_factor_id, a.marca_chip_id, a.chipset_tier_id, a.wifi
    FROM producto_attr_motherboard a LEFT JOIN socket s
        ON s.id = a.socket_id AND s.nombre IN ('AM4', 'AM5', 'LGA1700', 'LGA1851');
INSERT INTO producto_tech_specs (url, ddr_id, capacidad_gb, tipo_memoria_id, velocidad_mhz, modulos)
    SELECT a.url, d.id, a.capacidad_gb, a.tipo_memoria_id, a.velocidad_mhz, a.modulos
    FROM producto_attr_ram a LEFT JOIN ddr d
        ON d.id = a.ddr_id AND d.nombre IN ('DDR3', 'DDR4', 'DDR5');
INSERT INTO producto_tech_specs (url, marca_chip_id, gama_id, generacion, capacidad_gb)
    SELECT url, marca_chip_id, gama_id, generacion, capacidad_gb FROM producto_attr_gpu;
INSERT INTO producto_tech_specs (url, watts, certificacion_id)
    SELECT url, watts, certificacion_id FROM producto_attr_fuente;
INSERT INTO producto_tech_specs (url, form_factor_id, tamanio_gabinete_id)
    SELECT url, form_factor_id, tamanio_gabinete_id FROM producto_attr_gabinete;
INSERT INTO producto_tech_specs (url, tipo_cooler_id, radiador_mm)
    SELECT url, tipo_cooler_id, radiador_mm FROM producto_attr_cooler;
INSERT INTO producto_tech_specs (url, capacidad_gb, tipo_almacenamiento_id)
    SELECT url, capacidad_gb, tipo_almacenamiento_id FROM producto_attr_almacenamiento;
INSERT INTO producto_tech_specs (url, gama_id, marca_chip_id, capacidad_gb)
    SELECT url, gama_id, marca_chip_id, capacidad_gb FROM producto_attr_minipc;
DROP TABLE producto_attr_cooler_socket;
DROP TABLE producto_attr_cooler;
DROP TABLE producto_attr_cpu;
DROP TABLE producto_attr_motherboard;
DROP TABLE producto_attr_ram;
DROP TABLE producto_attr_gpu;
DROP TABLE producto_attr_fuente;
DROP TABLE producto_attr_gabinete;
DROP TABLE producto_attr_almacenamiento;
DROP TABLE producto_attr_minipc;
DROP TABLE clase_disipador;
DELETE FROM socket WHERE nombre IN ('AM3', 'LGA1151', 'LGA1200', 'LGA2011-3');
ALTER TABLE socket DROP CONSTRAINT chk_socket_nombre_domain;
ALTER TABLE socket ADD CONSTRAINT chk_socket_nombre_domain
    CHECK (nombre IN ('AM4', 'AM5', 'LGA1700', 'LGA1851'));
DELETE FROM ddr WHERE nombre = 'DDR2';
ALTER TABLE ddr DROP CONSTRAINT chk_ddr_nombre_domain;
ALTER TABLE ddr ADD CONSTRAINT chk_ddr_nombre_domain
    CHECK (nombre IN ('DDR3', 'DDR4', 'DDR5'));
DELETE FROM flyway_schema_history WHERE version = '152';
-- <<< rollback:V152
```

Recrea `producto_tech_specs` con la forma que le dejó `V37` y la llena desde las tablas de familia con las once columnas que ella persistía (`wifi` sólo de las placas); lo que `V152` suma (`nivel`, `modelo`, `latencia_cl`, `anio_chipset`, `clase_disipador`, `heatpipes` y los sockets del cooler) se pierde, y un socket fuera de los cuatro de `V35` o un `DDR2` queda como `NULL`, igual que lo guardaba la tabla vieja. El orden importa: la tabla vieja se crea y se llena **antes** de soltar las de familia, `producto_attr_cooler_socket` se suelta antes que `producto_attr_cooler` y `clase_disipador` después de él, y las cuatro filas nuevas de `socket` y la de `ddr` se borran sólo cuando ninguna tabla las referencia, antes de restaurar los CHECK de `V35`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V153` y **antes** que el de `V151`, y los de `V35`, `V36` y `V37` corren después de él (`V35RollbackRoundTripTest`, `V36RollbackRoundTripTest` y `V37RollbackRoundTripTest` lo ejecutan antes que el suyo para tener la tabla que esos tres bloques esperan).


---

## `V153` — atributos visuales: `producto_visual` y cuatro lookups

`fit`, `estampado`, `escote` y `color_dominante` eran cuatro columnas de texto de `productos` con el centinela `''` por defecto y sin vocabulario cerrado: lo que escribía `ml_embeddings.py` y lo que leía Java coincidían por costumbre. Son atributos de la prenda, no de una familia de categorías (`estampado` y `escote` aplican sólo a las prendas de ciertas categorías, `color` a todo lo que tiene foto), así que no entran en una tabla `producto_attr_*` de `V152`: viven en una tabla propia.

| Tabla | Columnas |
|---|---|
| `fit` | `id` (`smallint`, identidad), `nombre` `UNIQUE`: `oversize`, `entallado`, `regular` |
| `estampado` | `estampado`, `liso` |
| `escote` | `cuello redondo`, `en v`, `capucha`, `con cuello` |
| `color` | los trece colores de `COLOR_PALETTE`: `negro`, `blanco`, `gris`, `rojo`, `rosa`, `naranja`, `amarillo`, `verde`, `azul`, `celeste`, `violeta`, `marron`, `beige` |
| `producto_visual` | `url` PK que referencia a `productos(url) ON DELETE CASCADE`, y `fit_id`, `estampado_id`, `escote_id`, `color_id`, todas `NULL`ables y con FK a su lookup |

**Una fila existe cuando al menos un atributo se conoce.** `chk_producto_visual_alguno_conocido` rechaza la fila con los cuatro `NULL`: "no se conoce nada" es la ausencia de fila, no una fila vacía. Es lo opuesto a `V152`, donde una fila con todo `NULL` significa "el extractor corrió"; acá no hay extractor que registrar, hay un clasificador de imagen que se abstiene casi siempre (`fit` en el 100%, `escote` en el 70% de las prendas).

**Abstención.** El `''` de `productos` pasa a `NULL` (columna ausente de la fila) y la base no admite el nombre vacío (`CHECK (length(btrim(nombre)) > 0)`). Un nombre que no está en el lookup se guarda como `NULL`, igual que lo hace `sp_upsert_run` con una sub fuera de `sub_categoria` desde `V151`, pero **sin `WARNING`**: el clasificador sólo emite etiquetas de su vocabulario y un valor ajeno no es un dato que haya que rescatar.

**Vocabularios: la fuente es Python, la base es su copia.** Los nombres salen de `PROMPTS["fit"|"estampado"|"escote"]` y de `COLOR_PALETTE` en `ml_embeddings.py`; la migración los siembra y `test_ml_embeddings_visual_vocabulary.py` falla si dejan de coincidir. Java **no** tiene un enum duplicado: `VisualAttrs` sigue siendo cuatro `String` y sus consumidores leen el valor tal cual. Las reglas de gusto de `VisualCoherence` (`NEUTROS`, `RUEDA_CROMATICA`, `FITS_EXTREMOS`) no son el vocabulario sino criterio de armado de outfits, y se quedan donde están. Un valor nuevo del clasificador son dos cambios, igual que una categoría: el label en Python y una migración que lo inserte en el lookup; sin la fila, el valor se guarda como `NULL` y no se ve en ningún filtro.

**Migración de datos.** Siembra los lookups con el vocabulario, suma cualquier valor distinto que la base ya tuviera fuera de él (en la base de desarrollo no había ninguno: `fit` vacío en las 197.190 filas, `estampado` sólo `liso` y `estampado`, `escote` los cuatro y `color_dominante` los trece, sin variantes de mayúsculas ni espacios), copia las filas con algún atributo no vacío a `producto_visual` y suelta las cuatro columnas. No hace falta `SET CONSTRAINTS ALL IMMEDIATE`: no escribe en `productos`.

**Quién escribe y quién lee.**
- **Escriben** `sp_upsert_run` (sólo con `p_include_visual`: un `INSERT ... SELECT` contra los cuatro lookups, `ON CONFLICT (url) DO UPDATE` con `COALESCE(EXCLUDED.x_id, producto_visual.x_id)`, así que un valor vacío o desconocido nunca pisa uno conocido) y `ml_embeddings.py` (`_persist_visual_attrs`, misma sentencia con los parámetros de siempre). El JSON del upsert (`ProductRepository`) no cambia. `MlEnricher` tampoco: sigue conservando el valor previo cuando el scorer no emite uno.
- **Leen** `VisualSql.cargar` (una consulta por lote de URLs con los cuatro `LEFT JOIN`, como `producto_talle` y las tablas de familia; sin fila, `VisualAttrs.EMPTY`; `NULL` sale como `""`) desde la carga completa del catálogo, `obtenerProducto` y la página del catálogo; las facetas (`CatalogQueryRepository.FACET_EXPRS`) con cuatro `LEFT JOIN` en el mismo barrido de `GROUPING SETS`; y el filtro por `fit`/`estampado`/`escote`/`colorDominante` con un `EXISTS` por clave primaria. Por qué no un `JOIN` en `COLUMNAS`: tres llamadores comparten esa lista, dos usan `url` sin alias, y la carga completa recorre las filas activas con cinco joins para atributos que la mayoría no tiene.

**Versión del catálogo.** `producto_visual` lleva los mismos disparadores `trg_catalog_version_*` que `productos`, `producto_talle` y `producto_badge`: las facetas de fit/estampado/escote/color salen de esta tabla, y el backfill visual ya no toca `productos`, así que sin ellos el caché de facetas no se enteraría de una corrida del clasificador.

Agregada a `PostgresTestBase.truncateAll`; los lookups no: son vocabulario sembrado.

### Rollback

```sql
-- >>> rollback:V153
SET CONSTRAINTS ALL IMMEDIATE;
ALTER TABLE productos
    ADD COLUMN fit text DEFAULT '',
    ADD COLUMN estampado text DEFAULT '',
    ADD COLUMN escote text DEFAULT '',
    ADD COLUMN color_dominante text DEFAULT '';
UPDATE productos p SET
    fit = coalesce(f.nombre, ''),
    estampado = coalesce(e.nombre, ''),
    escote = coalesce(s.nombre, ''),
    color_dominante = coalesce(c.nombre, '')
FROM producto_visual v
LEFT JOIN fit f ON f.id = v.fit_id
LEFT JOIN estampado e ON e.id = v.estampado_id
LEFT JOIN escote s ON s.id = v.escote_id
LEFT JOIN color c ON c.id = v.color_id
WHERE v.url = p.url;
DROP TABLE producto_visual;
DROP TABLE fit;
DROP TABLE estampado;
DROP TABLE escote;
DROP TABLE color;
DELETE FROM flyway_schema_history WHERE version = '153';
-- <<< rollback:V153
```

Devuelve a `productos` las cuatro columnas `text DEFAULT ''` que dejó `V1` y las llena desde `producto_visual`; una fila sin atributos conserva el `''` del `DEFAULT`. Los disparadores de versión del catálogo caen con la tabla. Las columnas se agregan **antes** del `UPDATE`, la tabla se suelta **después** y los lookups al final, cuando nada los referencia; el `SET CONSTRAINTS` inicial es para que el `ALTER TABLE` no choque con los eventos diferidos de `V40` si la transacción ya escribió `productos` o `producto_visual`. **Después de aplicarlo hay que volver a la versión anterior de `R__sp_upsert_run.sql` y de `ml_embeddings.py`**: las versiones nuevas escriben `producto_visual`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V154` y antes que el de `V152`.

## `V154` — atributos de suplemento: `producto_attr_suplemento` y el lookup de subtipos

El armador de suplementos (`SupplementCombo`) derivaba el subtipo y el tamaño de cada producto desde el nombre en cada armado, con una taxonomía de keywords propia. `V154` persiste lo que decide el extractor `ExtractorDeAtributosSuplemento`, 1:1 con el record `AtributosSuplemento`, para las dieciséis categorías de `AtributosSuplemento.CATEGORIAS` y, desde `V178`, las filas `Otros` de rubro `suplementos`; el armador lee `Product.atributos()` y ya no re-parsea.

| Tabla | Columnas |
|---|---|
| `suplemento_subtipo` | `id` (`smallint`, identidad), `nombre` `UNIQUE` con `chk_suplemento_subtipo_nombre_domain`: los subtipos de `TaxonomiaDeSuplementos.SUPLEMENTO_SUBTIPOS` (33 en `V154`, 43 desde `V178`) |
| `producto_attr_suplemento` | `url` PK que referencia a `productos(url) ON DELETE CASCADE`, `subtipo_id` (FK, `NULL`able), `tamanio_familia` (`MASA`/`VOLUMEN`/`CONTEO`, `NULL`able), `tamanio_valor` (`double precision`, `NULL`able), `actualizado_at` |

**La familia del tamaño es un `CHECK`, no un lookup.** Son tres valores cerrados sin atributos propios que `FamiliaDeTamanio` ya fija en Java; el subtipo sí es lookup porque su vocabulario crece y se cita desde la API. `chk_producto_attr_suplemento_tamanio_par` obliga a que familia y valor sean ambos `NULL` o ambos presentes, y `tamanio_valor > 0`. El valor está normalizado a gramos, mililitros o unidades y es `double precision` para que lo leído sea idéntico a lo calculado (libras y onzas dan fracciones y el armador compara $/unidad).

**Abstención.** `''` (sin subtipo) y `DESCONOCIDA` (sin tamaño) se guardan como `NULL`; una fila con todo `NULL` significa "el extractor corrió y no decidió", como en `V152`. El orden de decisión del subtipo es el que ya tenía el armador: keywords por precedencia (con sus vetos) y, si ninguna matchea, la categoría canónica.

**Dos copias del vocabulario.** El `CHECK` y la semilla de `suplemento_subtipo` repiten la lista de Java: un subtipo nuevo es un cambio en `TaxonomiaDeSuplementos` **y** una migración. `V178SuplementoSubtiposTest` falla si divergen.

### Rollback

```sql
-- >>> rollback:V154
DROP TABLE producto_attr_suplemento;
DROP TABLE suplemento_subtipo;
DELETE FROM flyway_schema_history WHERE version = '154';
-- <<< rollback:V154
```

La tabla de atributos se quita antes que el lookup que referencia, y no se pierde nada que no se pueda recalcular: la reposición la vuelve a llenar desde los nombres. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V155` y antes que el de `V153`. Después de aplicarlo hay que volver a la versión anterior de `SupplementCombo`, que leía el nombre.

## `V155` — atributos de perfume y desodorante

`Perfume` (1.961 filas activas) y `Desodorante` (253) nombran casi siempre el volumen ("100 ml") y, el perfume, la concentración ("EDP", "Eau de Toilette", "Extrait"), pero nada de eso se guardaba. `V155` lo persiste desde `ExtractorDeAtributosBelleza`, un record por categoría: `AtributosPerfume` y `AtributosDesodorante`.

| Tabla | Columnas |
|---|---|
| `concentracion_perfume` | `id` (`smallint`, identidad), `nombre` `UNIQUE` con `chk_concentracion_perfume_nombre_domain`: `Extracto`, `Eau de Parfum`, `Eau de Toilette`, `Colonia`, `Body Splash` |
| `producto_attr_perfume` | `url` PK que referencia a `productos(url) ON DELETE CASCADE`, `volumen_ml` (`NULL`able, `> 0`), `concentracion_id` (FK, `NULL`able), `actualizado_at` |
| `producto_attr_desodorante` | `url` PK igual, `volumen_ml` (`NULL`able, `> 0`), `actualizado_at` |

**Dos tablas, no una con `concentracion` nullable.** La concentración no existe para un desodorante (1 de 253 nombres la menciona); una columna que una categoría entera deja siempre `NULL` es un atributo de la otra familia.

**Sinónimos.** `ConcentracionDePerfume` decide por precedencia y palabra completa: `Body Splash` (`splash`, `body mist`, `mist`, `bruma`), `Eau de Parfum` (`edp`, `eau de parfum`), `Eau de Toilette` (`edt`, `eau de toilette`), `Colonia` (`edc`, `eau de cologne`, `agua de colonia`, `cologne`, `colonia`) y por último `Extracto` (`extrait`, `extracto`, `parfum` suelto). `Eau de Parfum` va antes que `Extracto` a propósito: contiene la palabra `parfum`.

**Volumen.** `VolumenEnMl` usa la tabla de unidades de `ar.scraper.medidas` (`ml`, `cc`, `l`, `oz` fluida) y toma la **primera** medida de volumen del nombre ("Combo Perfume 100ml + Desodorante 150ml" es 100); más de 5000 ml se considera ruido. Sin medida o sin concentración: `NULL`; una fila con todo `NULL` significa "el extractor corrió".

**Dos copias del vocabulario.** El `CHECK`, la semilla y el enum `Concentracion` repiten la lista: `V155BellezaSchemaTest` falla si divergen.

### Rollback

```sql
-- >>> rollback:V155
DROP TABLE producto_attr_perfume;
DROP TABLE producto_attr_desodorante;
DROP TABLE concentracion_perfume;
DELETE FROM flyway_schema_history WHERE version = '155';
-- <<< rollback:V155
```

Las tablas de atributos se quitan antes que el lookup que referencia `producto_attr_perfume`; lo perdido se recalcula con la reposición. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V156` y antes que el de `V154`.

## `V156` — atributos de calzado

`Zapatilla` (4.592 filas activas) y sus divisiones (`Zapatilla Urbana`, `Running`, `Skate`, `Entrenamiento`, `Trekking`) más `Sneaker` ya se separan por categoría, pero el modelo que decidió esa división se perdía. `V156` persiste el **modelo** desde `ExtractorDeAtributosCalzado` (`AtributosCalzado(uso, modelo)`). La marca sigue siendo `Product.marca`.

| Tabla | Columnas |
|---|---|
| `modelo_calzado` | `id` (`smallint`, identidad), `nombre` `UNIQUE`: los 186 modelos canónicos, sin `CHECK` (la lista es de `ModeloDeCalzado` y cambia con ella) |
| `producto_attr_calzado` | `url` PK que referencia a `productos(url) ON DELETE CASCADE`, `modelo_id` (FK, `NULL`able), `actualizado_at` |

**El uso no se guarda.** `uso` es función de `productos.categoria` (`Zapatilla Running` es `Running`, etc.; la `Zapatilla` sin división no tiene uso): guardarlo duplicaría un hecho que queda viejo al reclasificar. `AtributosCalzado.uso()` se deriva de la categoría en Java, al extraer y al cargar (`ColumnaDeAtributo.deProducto("categoria")` suma `productos.categoria` al `SELECT` sin escribirla). Una fila con `modelo_id` `NULL` significa "el extractor corrió".

**Un valor canónico por modelo.** `GarmentTaxonomy` sigue siendo la única fuente de keywords (listas `*_MODELO` y `*_ZAPATILLA` del uso de la categoría); `ModeloDeCalzado` agrega la única data nueva: alias → canónico y las keywords que no son modelos. Sinónimos y variantes colapsan (`af1`, `air force one` y `air force 1` son `Air Force 1`; `chuck taylor` y `all star`, `Chuck Taylor All Star`; `990`/`new balance 990`, `New Balance 990`; `1080`/`1080v`, `New Balance 1080`; `x ultra`/`x-ultra`, `X Ultra`; `mach 4/5/6`, `Hoka Mach`; `wind iv` es `Wind 4`). El resto va con mayúsculas por palabra. Entre las keywords que matchean gana el modelo canónico más largo (`Air Jordan 1` antes que `Air Jordan`). No son modelo y nunca se guardan como tal: marcas (`vans`, `dc shoes`, `etnies`, `emerica`, `columbia`, `merrell`, `lacoste`, `converse`), colorways (`chicago`, `bred`, `royal`, `university blue`), colaboraciones (`travis scott`, `off-white`, `fragment`, `union la`) y descriptores (`outdoor`, `max cushioning`); esas keywords siguen decidiendo la categoría. `V156CalzadoSchemaTest` falla si la semilla de `modelo_calzado` diverge de `ModeloDeCalzado.vocabularioCompleto()`: agregar un modelo exige una migración nueva, porque una fila con un modelo fuera del lookup guarda `NULL`.

**Cobertura estimada** (réplica en Python de las keywords sobre filas activas, no medida con el extractor): modelo en 5.814 de 12.653 (46 %), 158 modelos distintos.

### Rollback

```sql
-- >>> rollback:V156
DROP TABLE producto_attr_calzado;
DROP TABLE modelo_calzado;
DELETE FROM flyway_schema_history WHERE version = '156';
-- <<< rollback:V156
```

La tabla de atributos se quita antes que el lookup que referencia; lo perdido se recalcula con la reposición. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V158` y antes que el de `V155`.

## `V157` — marcas de juguetes

7.058 de las 7.165 filas activas de `Juguete` y `LEGO` no tenían marca: `BrandExtractor.MARCAS` no conocía ninguna marca de juguetes. `V157` siembra las 26 que se suman a la lista, elegidas de nombres reales (palabra completa, sobre `Juguete`, `LEGO`, `Peluche`, `Figura Coleccionable`, `Juego de Mesa` y `TCG` activos): Funko 1.024, LEGO 222, Hot Wheels 166, Barbie 148, Ditoys 119, Dolce Bambino 74, Ruibal 74, Squishmallows 72, Sanei 72, Pinypon 57, Banpresto 50, Hasbro 47, Zuru 42, LOL Surprise 41, Duravit 41, Rasti 40, Nerf 39, Play Doh 19, Bandai 29, Cry Babies 24, Fisher Price 22, Good Smile 23, Tiny Love 22, Top Toys 20, Matchbox 18, Mattel 15.

**Dos copias del vocabulario.** `BrandExtractor.MARCAS` y la tabla `marca` repiten la lista: una marca que está en la primera y no en la segunda hace que el upsert rechace el producto. `V157V158JugueteSchemaTest` falla si alguna entrada de `MARCAS` no tiene fila.

**El orden de la lista manda.** Las marcas de juguete van al final: un nombre que ya matcheaba una marca anterior conserva esa marca (`Zapatilla Nike x Lego` sigue siendo `Nike`). Quedan fuera `Tomy` (también es el nombre de una muñeca), `Monopoly` (un título, no una marca) y las de menos de 15 filas. `Fisher Price` y `Play Doh` van sin guion porque la extracción compara el texto literal y los nombres lo escriben así.

**Sólo en juguetes.** Las 26 marcas se buscan únicamente cuando el rubro es `juguetes` o la categoría es de `CategoryGroups.esCategoriaJuguetes`: `NormalizerService` ya conoce ambos al llamar a `BrandExtractor.extraer(nombre, sitio, categoria, rubro)`. Sin esa condición una remera, una mochila o una zapatilla de licencia "Barbie", "LEGO" o "Hot Wheels" quedaba con esa marca aunque no la fabrique (195 filas activas). La sobrecarga de dos argumentos sólo conoce las marcas generales.

**Estimación** (SQL sobre filas activas de las seis categorías de juguete, 10.436): con marca 122 antes, 2.569 después (1,2 % a 24,6 %). Filas activas que matchean una marca de juguete fuera de juguetes: 195 sin la condición, 0 con ella. El cambio llega a la base con el próximo scrape o `renormalizar`; `MarcaSeeder` también siembra `marca` al arrancar, pero la migración cubre a los tests y a un arranque sin ese runner.

### Rollback

```sql
-- >>> rollback:V157
UPDATE productos SET marca = NULL WHERE marca IN ('Funko', 'LEGO', 'Hot Wheels', 'Barbie', 'Ditoys', 'Dolce Bambino', 'Ruibal', 'Squishmallows', 'Sanei', 'Pinypon', 'Hasbro', 'Banpresto', 'Zuru', 'LOL Surprise', 'Duravit', 'Rasti', 'Nerf', 'Play Doh', 'Bandai', 'Cry Babies', 'Fisher Price', 'Good Smile', 'Tiny Love', 'Top Toys', 'Matchbox', 'Mattel');
DELETE FROM marca WHERE nombre IN ('Funko', 'LEGO', 'Hot Wheels', 'Barbie', 'Ditoys', 'Dolce Bambino', 'Ruibal', 'Squishmallows', 'Sanei', 'Pinypon', 'Hasbro', 'Banpresto', 'Zuru', 'LOL Surprise', 'Duravit', 'Rasti', 'Nerf', 'Play Doh', 'Bandai', 'Cry Babies', 'Fisher Price', 'Good Smile', 'Tiny Love', 'Top Toys', 'Matchbox', 'Mattel');
DELETE FROM flyway_schema_history WHERE version = '157';
-- <<< rollback:V157
```

Las filas de `productos` que ya llevaban una de estas marcas se limpian antes de borrar la fila de `marca` que referencian (`fk_productos_marca`). Después de aplicarlo hay que volver a la versión anterior de `BrandExtractor`, o el próximo scrape vuelve a rechazar esos productos.

## `V158` — atributos de juguete

`Juguete`, `LEGO`, `Peluche`, `Figura Coleccionable`, `Juego de Mesa` y `TCG` (10.436 filas activas) nombran muchas veces la licencia ("Funko Pop Star Wars", "Peluche Stitch"), pero sólo el TCG la usaba para clasificar y ninguna la guardaba. `V158` persiste la **franquicia** desde `ExtractorDeAtributosJuguete` (`AtributosJuguete(franquicia)`). La edad mínima no se guarda: 8 de 6.973 nombres la traen.

| Tabla | Columnas |
|---|---|
| `franquicia_juguete` | `id` (`smallint`, identidad), `nombre` `UNIQUE`: las 39 franquicias, sin `CHECK` (la lista vive en `FranquiciaDeJuguete`) |
| `producto_attr_juguete` | `url` PK que referencia a `productos(url) ON DELETE CASCADE`, `franquicia_id` (FK, `NULL`able), `actualizado_at` |

**Una sola fuente.** Las franquicias de TCG salen de `GarmentTaxonomy.KW_TCG_FRANQUICIA` (cada keyword de esa lista tiene un nombre canónico en `FranquiciaDeJuguete`; una keyword sin nombre rompe el arranque) y las licencias nuevas (Marvel, DC Comics, Star Wars, Disney, Super Mario, Sanrio, Paw Patrol, Harry Potter…) viven sólo ahí. No se agregaron a `KW_TCG_FRANQUICIA` porque esa lista también decide qué es un TCG: sumar Marvel la haría reclasificar productos.

**Granularidad: la licencia, no el personaje.** Un personaje mapea a su licencia sólo si el nombre lo dice y la licencia tiene un único dueño (Spiderman y Avengers son `Marvel`, Batman es `DC Comics`, Stitch, Mickey y Frozen son `Disney`). `Elsa` sola o `Woody` solo no se adivinan. Gana la primera franquicia de la lista que matchea: primero las de TCG, después las licencias.

**Cobertura estimada** (réplica en Python de las keywords sobre las 10.436 filas activas, no medida con el extractor): franquicia en 3.310 (32 %). Disney 585, Pokémon 473, Marvel 447, Super Mario 263, Sanrio 137, DC Comics 131, Star Wars 130.

### Rollback

```sql
-- >>> rollback:V158
DROP TABLE producto_attr_juguete;
DROP TABLE franquicia_juguete;
DELETE FROM flyway_schema_history WHERE version = '158';
-- <<< rollback:V158
```

La tabla de atributos se quita antes que el lookup que referencia; lo perdido se recalcula con la reposición. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V159` y antes que el de `V157`.

## `V159` — atributos de celular, televisor, heladera, lavarropas y electro

Los nombres de estas categorías traen la medida que decide la compra (`256GB 12GB RAM`, `55"`, `397L`, `7kg`, `2200W`) y ninguna columna la guardaba. `V159` crea cinco tablas, una por familia, que se llenan desde `ExtractorDeAtributosCelular` y `ExtractorDeAtributosElectrodomesticos` (`ar.scraper.atributos`, sobre `ar.scraper.medidas`).

| Tabla | Categorías | Columnas (todas `NULL`ables) |
|---|---|---|
| `producto_attr_celular` | `Celular` | `almacenamiento_gb`, `ram_gb`, `pulgadas` `numeric(5,2)` |
| `producto_attr_televisor` | `TV y Audio` | `pulgadas` `numeric(5,2)` |
| `producto_attr_heladera` | `Heladera` | `litros` |
| `producto_attr_lavarropas` | `Lavarropas` | `carga_kg` `numeric(5,2)` |
| `producto_attr_electro` | `Pequeño Electrodoméstico`, `Calefactor`, `Aspiradora`, `Cocina y Horno` | `watts`, `litros` `numeric(7,3)` |

Todas llevan `url` PK que referencia a `productos(url) ON DELETE CASCADE` y `actualizado_at`. Un `CHECK` por columna sólo exige `> 0`: los rangos de cordura viven en el extractor, en un solo lugar.

**La fila existe para toda la categoría, la medida sólo para lo que la tiene.** El registro de extractores y la reposición se indexan por `categoria`, no por subcategoría. `Celular` incluye fundas, cargadores y cables, y `TV y Audio` parlantes y soportes: el extractor les devuelve el record vacío, que se guarda como una fila de `NULL`. Así un cargador nunca tiene almacenamiento ni un parlante pulgadas de televisor, y la reposición no vuelve a levantarlo en cada arranque. Sólo `sub_categoria = 'Smartphone'` (celular) y `'Televisor'` (TV y Audio) leen el nombre. Por eso `productosSinAtributos` ahora trae también `sub_categoria`.

**Abstención.** Cada medida tiene un rango y fuera de él es `NULL`: almacenamiento 32 a 2048 GB (sólo valores que un teléfono trae: 32, 64, 128, 256, 512, 1000, 1024, 2048), RAM 1 a 24 GB, pantalla de teléfono 4 a 8", televisor 15 a 100", heladera 30 a 1500 L, lavarropas 2 a 30 kg, electro 5 a 6000 W y 0,1 a 300 L. Un `Celular` con un solo `8GB` sin la palabra RAM no le inventa ninguna de las dos.

**Formas que lee.** `4/128gb`, `12/512` y `4gb+64gb` (RAM primero); `512gb/12gb` y `256GB 12GB RAM` (por valor: lo habitual de almacenamiento es storage, lo chico es RAM); `75”`, `43"NOBLEX` (unidad pegada a la marca) y, en televisores, un tamaño suelto (`Smart Tv 32 Phd6910/77`) sólo si es un tamaño que existe; `13+8Kg` de un lavasecarropas toma el lavado (13); los `ml` y `oz` se pasan a litros. `kcal/h` no se convierte a watts.

**Cobertura medida con los extractores sobre las filas activas:** Smartphone (1.017): almacenamiento 857 (84 %), RAM 731 (72 %), pulgadas 314 (31 %); el resto de las filas son accesorios sin ninguna medida. Televisor (575): pulgadas 575 (100 %). Heladera (794): litros 692 (87 %). Lavarropas (767): kg 588 (77 %). Electro: Aspiradora (566) 35 % W y 26 % L, Calefactor (876) 26 % W, Cocina y Horno (1.029) 8 % W y 30 % L, Pequeño Electrodoméstico (4.118) 20 % W y 19 % L.

### Rollback

```sql
-- >>> rollback:V159
DROP TABLE producto_attr_electro;
DROP TABLE producto_attr_lavarropas;
DROP TABLE producto_attr_heladera;
DROP TABLE producto_attr_televisor;
DROP TABLE producto_attr_celular;
DELETE FROM flyway_schema_history WHERE version = '159';
-- <<< rollback:V159
```

Ninguna tabla tiene dependientes; lo perdido se recalcula con la reposición. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V160` y antes que el de `V158`.

## `V160` — atributos de colchón, pintura e iluminación

`Colchón` (1.527 filas activas), `Pintura` (3.840) e `Iluminación` (2.278) nombran la medida que las distingue. `V160` crea una tabla por familia, llenada desde `ExtractorDeAtributosHogar` (`ar.scraper.atributos`).

| Tabla | Columnas (todas `NULL`ables) |
|---|---|
| `producto_attr_colchon` | `ancho_cm`, `largo_cm`, `alto_cm` |
| `producto_attr_pintura` | `litros` `numeric(7,3)` |
| `producto_attr_iluminacion` | `watts` `numeric(7,2)` |

Todas llevan `url` PK que referencia a `productos(url) ON DELETE CASCADE`, `actualizado_at` y un `CHECK > 0` por columna; los rangos viven en el extractor.

**Colchón: la clase es la `sub_categoria`, las medidas son los números.** `1 Plaza`, `2 Plazas`, `Queen` y `King` ya están en `sub_categoria` y el extractor no las lee del nombre ni las repite: la tabla guarda sólo lo medido. Las medidas salen de `Dimensiones.encontrar`, que devuelve los números crudos de `AxB` o `AxBxC` con su unidad (la hoja `ar.scraper.medidas` no ganó otro parser: `Dimensiones.extraer` sigue igual, la nueva entrada comparte su patrón). Se pasan a cm (`m` por 100, `mm` entre 10; sin unidad, un número menor a 10 es metros: `0.80X0.20X1.90`) y se **ordenan**: con tres números el menor es el alto y los otros dos son ancho y largo, en cualquier orden de aparición; con dos, el menor es el ancho y el mayor el largo. Un par en metros cuyo lado chico es un espesor (`0.80X0.18`, `1.00X0.24`, de Inducol) es ancho y alto, sin largo. Rangos: ancho 30 a 260 cm, largo 60 a 260, alto 3 a 80; una terna con alto fuera de rango no es un colchón y se ignora, y se prueba la siguiente medida del nombre.

**Pintura: sólo volumen.** `ml`, `cc`, `cm3` (se normaliza a `cc` antes de parsear: `Cantidades` no acepta una unidad con dígito y agregarla a la tabla compartida cambiaría el agrupador) y litros, de 0,01 a 250 L. Una pintura en `kg` o `g` queda con `litros` `NULL`: no se convierte con una densidad inventada.

**Iluminación: watts con decimales** (un velador de `2.5 W` no se redondea a 3), de 0,1 a 2.000 W. Un código de modelo que termina en `W` (`AR11W`) no es una potencia: `Cantidades` exige que el número no venga pegado a una letra.

**Cobertura medida con los extractores sobre las filas activas:** Colchón ancho 1.435 (94 %), largo 1.423 (93 %), alto 188 (12 %); Pintura litros 3.571 (93 %, el resto viene en kg o g); Iluminación watts 957 (42 %).

### Rollback

```sql
-- >>> rollback:V160
DROP TABLE producto_attr_iluminacion;
DROP TABLE producto_attr_pintura;
DROP TABLE producto_attr_colchon;
DELETE FROM flyway_schema_history WHERE version = '160';
-- <<< rollback:V160
```

Ninguna tabla tiene dependientes; lo perdido se recalcula con la reposición. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V161` y antes que el de `V159`.

## `V161` — categorías partidas: `Accesorio de Celular`, `Insumo de Impresión`, `Correa de Reloj`, `Pasta Térmica`, `Repuesto de Electrodoméstico` y `Soporte TV`

`/picks` agrupa por `categoria` (`MarcasPicksView`), así que una categoría que mezcla cosas distintas rankea un celular junto a su funda. Seis categorías se parten por la sub que sus filas ya traen (medido sobre filas activas, 2026-12-08):

| Sale de | Condición (`CorteDeCategoria`) | Va a | Rubro | Sub | Filas |
|---|---|---|---|---|---|
| `Celular` | sub distinta de `Smartphone` (incluye vacía) | `Accesorio de Celular` | `celulares` | conserva `Funda`, `Cargador`, `Soporte`, `Batería Externa`, `Protector`, `Cable`, `Repuesto` | 1.191 |
| `Impresión` | sub `tinta`, `toner` o `filamento` | `Insumo de Impresión` | `tecnologia` | conserva | 453 |
| `Reloj` | sub `malla` | `Correa de Reloj` | `tecnologia` | vacía | 75 |
| `Cooler` | sub `pasta` | `Pasta Térmica` | `tecnologia` | vacía | 40 |
| `Pequeño Electrodoméstico` | sub `Accesorio y Repuesto` | `Repuesto de Electrodoméstico` | `electrodomesticos` | vacía | 252 |
| `TV y Audio` | sub `Soporte` **y** el nombre dice TV/televisor | `Soporte TV` | `electrodomesticos` | vacía | 151 de 216 |

El corte es **posterior** a la sub: `NormalizerService` calcula categoría y sub como siempre y después `CorteDeCategoria.aplicar` decide el destino, de modo que `CategoryClassifier` y `SubcategoryResolver` no cambian y sus tests siguen valiendo. Los nombres de las etiquetas son los que usa el comercio argentino: *accesorios para celulares*, *insumos de impresión*, *correa de reloj* (la categoría `Malla` ya es la de baño), *pasta térmica*, *repuestos para electrodomésticos*, *soportes para TV*. Los 65 `Soporte` de `TV y Audio` que no dicen TV (brazos de micrófono, trípodes, antenas Starlink, soportes de proyector, monitor y notebook) siguen donde estaban: la regla de la sub los mete ahí y es otra tarea sacarlos.

La migración **sólo siembra vocabulario**: inserta las seis filas de `categoria` (que la FK `fk_productos_categoria` exige; `Soporte TV` hereda `indice = USD_OFICIAL` de `TV y Audio`, las otras cinco no tienen índice) y de `categoria_rubro` (que lee `RubroResolver`; `('TV y Audio', 'Soporte')` queda para las filas que no se movieron), saca de `sub_categoria_chip` los chips que cambian de categoría (`Celular` queda sólo con `Smartphone`; `Impresión` pierde `Filamento`, `Tinta` y `Tóner`; `Reloj` pierde `Malla`; `Cooler` pierde `Pasta térmica`) y siembra los de `Accesorio de Celular` (siete) e `Insumo de Impresión` (tres). No crea ninguna sub: todas existen en `sub_categoria` porque las filas ya las usan. Las filas existentes se mueven con el normalizador de Java (`POST /api/ml/renormalizar`, o el próximo scrape), nunca con una copia en SQL de las reglas.

**Guard de ML.** `MlEnricher` reemplaza la categoría por `categoriaML` con confianza >= 0,80 y el modelo de texto se entrenó con los accesorios rotulados `Celular` (y los demás con su categoría madre). `CategoriasPartidas.volveriaAlOrigen` impide que una fila de una de las seis categorías vuelva a su madre; el modelo reentrenado aprende las etiquetas nuevas con la próxima corrida y la dirección contraria (madre → hija) no está bloqueada.

### Rollback

```sql
-- >>> rollback:V161
UPDATE productos p
   SET categoria = m.origen, sub_categoria = COALESCE(m.sub, p.sub_categoria)
  FROM (VALUES ('Accesorio de Celular', 'Celular', NULL), ('Insumo de Impresión', 'Impresión', NULL),
               ('Correa de Reloj', 'Reloj', 'malla'), ('Pasta Térmica', 'Cooler', 'pasta'),
               ('Repuesto de Electrodoméstico', 'Pequeño Electrodoméstico', 'Accesorio y Repuesto'),
               ('Soporte TV', 'TV y Audio', 'Soporte')) AS m(destino, origen, sub)
 WHERE p.categoria = m.destino;
UPDATE sitio_categoria s SET categoria = m.origen
  FROM (VALUES ('Accesorio de Celular', 'Celular'), ('Insumo de Impresión', 'Impresión'), ('Correa de Reloj', 'Reloj'),
               ('Pasta Térmica', 'Cooler'), ('Repuesto de Electrodoméstico', 'Pequeño Electrodoméstico'),
               ('Soporte TV', 'TV y Audio')) AS m(destino, origen)
 WHERE s.categoria = m.destino;
UPDATE categoria_dismiss d SET categoria = m.origen
  FROM (VALUES ('Accesorio de Celular', 'Celular'), ('Insumo de Impresión', 'Impresión'), ('Correa de Reloj', 'Reloj'),
               ('Pasta Térmica', 'Cooler'), ('Repuesto de Electrodoméstico', 'Pequeño Electrodoméstico'),
               ('Soporte TV', 'TV y Audio')) AS m(destino, origen)
 WHERE d.categoria = m.destino;
UPDATE saved_outfit_item i SET categoria = m.origen
  FROM (VALUES ('Accesorio de Celular', 'Celular'), ('Insumo de Impresión', 'Impresión'), ('Correa de Reloj', 'Reloj'),
               ('Pasta Térmica', 'Cooler'), ('Repuesto de Electrodoméstico', 'Pequeño Electrodoméstico'),
               ('Soporte TV', 'TV y Audio')) AS m(destino, origen)
 WHERE i.categoria = m.destino;
DELETE FROM categoria_stats
 WHERE categoria IN ('Accesorio de Celular', 'Insumo de Impresión', 'Correa de Reloj', 'Pasta Térmica',
                     'Repuesto de Electrodoméstico', 'Soporte TV');
DELETE FROM sub_categoria_chip
 WHERE categoria IN ('Accesorio de Celular', 'Insumo de Impresión');
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden) VALUES
    ('Celular', 'Funda', 'Funda', 2), ('Celular', 'Protector', 'Protector', 3), ('Celular', 'Cargador', 'Cargador', 4),
    ('Celular', 'Batería Externa', 'Batería Externa', 5), ('Celular', 'Cable', 'Cable', 6),
    ('Celular', 'Soporte', 'Soporte', 7), ('Celular', 'Repuesto', 'Repuesto', 8),
    ('Impresión', 'filamento', 'Filamento', 3), ('Impresión', 'tinta', 'Tinta', 4), ('Impresión', 'toner', 'Tóner', 5),
    ('Reloj', 'malla', 'Malla', 2), ('Cooler', 'pasta', 'Pasta térmica', 5)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
DELETE FROM categoria_rubro
 WHERE categoria IN ('Accesorio de Celular', 'Insumo de Impresión', 'Correa de Reloj', 'Pasta Térmica',
                     'Repuesto de Electrodoméstico', 'Soporte TV');
DELETE FROM categoria
 WHERE nombre IN ('Accesorio de Celular', 'Insumo de Impresión', 'Correa de Reloj', 'Pasta Térmica',
                  'Repuesto de Electrodoméstico', 'Soporte TV');
DELETE FROM flyway_schema_history WHERE version = '161';
-- <<< rollback:V161
```

Devuelve cada fila a su categoría madre (con la sub vieja `malla`, `pasta`, `Accesorio y Repuesto` o `Soporte` donde el corte la había vaciado), mueve las referencias de `sitio_categoria`, `categoria_dismiss` y `saved_outfit_item`, borra las estadísticas de las seis (se recalculan con el próximo ML) y repone los chips. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V162` y antes que el de `V160`. Las filas que `Celular` conserva siguen con su sub; los productos no se tocan si todavía no se renormalizaron.

## `V162` — `sub_categoria` de diez categorías de hogar: `Bazar`, `Decoración`, `Termo y Botella`, `Mesa`, `Cortina`, `Caja y Canasto`, `Sillón`, `Cama`, `Grifería` y `Maceta`

Diez categorías de hogar (unas 10.500 filas activas) no tenían sub. La decide **el sustantivo líder** (`MenajeSubcategoryResolver`, mismo mecanismo `LeadingNounRules` que `V129`/`V130`), con los nombres que usa el comercio argentino. La migración **solo siembra vocabulario**: las filas de `sub_categoria` (sin su fila, `productos.sub_categoria` y `sp_upsert_run` guardan `NULL` en silencio, `V151`) y los 64 chips. No toca ningún producto: las filas toman la sub en el próximo scrape o `POST /api/ml/renormalizar`, que corren el mismo código Java.

El vocabulario es **un solo literal** de una línea (`categoria|sub` unidos por `;`, en orden de chip), no una lista `VALUES`: Sonar cuenta una lista larga de `VALUES` como duplicación. Una sub que ya existe (`Cocina`) se conserva; todos los inserts son `ON CONFLICT`.

### Rollback

```sql
-- >>> rollback:V162
UPDATE productos p SET sub_categoria = NULL
  FROM unnest(string_to_array('Bazar|Vaso y Copa;Bazar|Vajilla y Servicio;Bazar|Utensilio de Cocina;Bazar|Mate y Accesorios;Bazar|Molde y Asadera;Bazar|Sartén y Wok;Bazar|Contenedor y Frasco;Bazar|Olla y Cacerola;Bazar|Cuchillo;Bazar|Cubiertos;Bazar|Taza y Jarro;Bazar|Jarra y Botella;Decoración|Vela y Difusor;Decoración|Adorno Navideño;Decoración|Cuadro y Lámina;Decoración|Florero y Jarrón;Decoración|Portarretrato y Marco;Decoración|Reloj;Decoración|Adorno y Figura;Termo y Botella|Botella;Termo y Botella|Vaso y Taza;Termo y Botella|Termo;Termo y Botella|Bidón y Cantimplora;Mesa|Juego de Comedor;Mesa|Mesa de Comedor;Mesa|Mesa Plegable y de Exterior;Mesa|Mesa Ratona;Mesa|Mesada;Mesa|Mesa Auxiliar;Mesa|Mesa Infantil;Cortina|Cortina Roller;Cortina|Barral y Accesorio;Cortina|Cortina de Baño;Cortina|Cortina de Tela;Cortina|Persiana;Caja y Canasto|Canasto;Caja y Canasto|Caja Organizadora;Caja y Canasto|Cesto y Tacho;Caja y Canasto|Organizador y Carro;Sillón|Butaca y Sillón Individual;Sillón|Sofá;Sillón|Sillón de Exterior;Sillón|Futón y Sofá Cama;Sillón|Puff;Sillón|Sillón Esquinero;Cama|Sommier y Colchón;Cama|Cama y Plataforma;Cama|Cama Nido y Box;Cama|Base de Sommier;Cama|Cama Infantil;Grifería|Lavatorio y Bañera;Grifería|Cocina;Grifería|Ducha;Grifería|Bidet;Grifería|Repuesto de Grifería;Grifería|Canilla de Riego;Maceta|Plástico;Maceta|Cerámica;Maceta|Fibrocemento;Maceta|Barro y Terracota;Maceta|Metal;Maceta|Fibra de Vidrio;Maceta|Fibra Natural y Ratán;Maceta|Madera', ';')) AS f(fila)
 WHERE p.categoria = split_part(f.fila, '|', 1) AND p.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria_chip k
 USING unnest(string_to_array('Bazar|Vaso y Copa;Bazar|Vajilla y Servicio;Bazar|Utensilio de Cocina;Bazar|Mate y Accesorios;Bazar|Molde y Asadera;Bazar|Sartén y Wok;Bazar|Contenedor y Frasco;Bazar|Olla y Cacerola;Bazar|Cuchillo;Bazar|Cubiertos;Bazar|Taza y Jarro;Bazar|Jarra y Botella;Decoración|Vela y Difusor;Decoración|Adorno Navideño;Decoración|Cuadro y Lámina;Decoración|Florero y Jarrón;Decoración|Portarretrato y Marco;Decoración|Reloj;Decoración|Adorno y Figura;Termo y Botella|Botella;Termo y Botella|Vaso y Taza;Termo y Botella|Termo;Termo y Botella|Bidón y Cantimplora;Mesa|Juego de Comedor;Mesa|Mesa de Comedor;Mesa|Mesa Plegable y de Exterior;Mesa|Mesa Ratona;Mesa|Mesada;Mesa|Mesa Auxiliar;Mesa|Mesa Infantil;Cortina|Cortina Roller;Cortina|Barral y Accesorio;Cortina|Cortina de Baño;Cortina|Cortina de Tela;Cortina|Persiana;Caja y Canasto|Canasto;Caja y Canasto|Caja Organizadora;Caja y Canasto|Cesto y Tacho;Caja y Canasto|Organizador y Carro;Sillón|Butaca y Sillón Individual;Sillón|Sofá;Sillón|Sillón de Exterior;Sillón|Futón y Sofá Cama;Sillón|Puff;Sillón|Sillón Esquinero;Cama|Sommier y Colchón;Cama|Cama y Plataforma;Cama|Cama Nido y Box;Cama|Base de Sommier;Cama|Cama Infantil;Grifería|Lavatorio y Bañera;Grifería|Cocina;Grifería|Ducha;Grifería|Bidet;Grifería|Repuesto de Grifería;Grifería|Canilla de Riego;Maceta|Plástico;Maceta|Cerámica;Maceta|Fibrocemento;Maceta|Barro y Terracota;Maceta|Metal;Maceta|Fibra de Vidrio;Maceta|Fibra Natural y Ratán;Maceta|Madera', ';')) AS f(fila)
 WHERE k.categoria = split_part(f.fila, '|', 1) AND k.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria s
 WHERE s.nombre IN (SELECT split_part(f.fila, '|', 2) FROM unnest(string_to_array('Bazar|Vaso y Copa;Bazar|Vajilla y Servicio;Bazar|Utensilio de Cocina;Bazar|Mate y Accesorios;Bazar|Molde y Asadera;Bazar|Sartén y Wok;Bazar|Contenedor y Frasco;Bazar|Olla y Cacerola;Bazar|Cuchillo;Bazar|Cubiertos;Bazar|Taza y Jarro;Bazar|Jarra y Botella;Decoración|Vela y Difusor;Decoración|Adorno Navideño;Decoración|Cuadro y Lámina;Decoración|Florero y Jarrón;Decoración|Portarretrato y Marco;Decoración|Reloj;Decoración|Adorno y Figura;Termo y Botella|Botella;Termo y Botella|Vaso y Taza;Termo y Botella|Termo;Termo y Botella|Bidón y Cantimplora;Mesa|Juego de Comedor;Mesa|Mesa de Comedor;Mesa|Mesa Plegable y de Exterior;Mesa|Mesa Ratona;Mesa|Mesada;Mesa|Mesa Auxiliar;Mesa|Mesa Infantil;Cortina|Cortina Roller;Cortina|Barral y Accesorio;Cortina|Cortina de Baño;Cortina|Cortina de Tela;Cortina|Persiana;Caja y Canasto|Canasto;Caja y Canasto|Caja Organizadora;Caja y Canasto|Cesto y Tacho;Caja y Canasto|Organizador y Carro;Sillón|Butaca y Sillón Individual;Sillón|Sofá;Sillón|Sillón de Exterior;Sillón|Futón y Sofá Cama;Sillón|Puff;Sillón|Sillón Esquinero;Cama|Sommier y Colchón;Cama|Cama y Plataforma;Cama|Cama Nido y Box;Cama|Base de Sommier;Cama|Cama Infantil;Grifería|Lavatorio y Bañera;Grifería|Cocina;Grifería|Ducha;Grifería|Bidet;Grifería|Repuesto de Grifería;Grifería|Canilla de Riego;Maceta|Plástico;Maceta|Cerámica;Maceta|Fibrocemento;Maceta|Barro y Terracota;Maceta|Metal;Maceta|Fibra de Vidrio;Maceta|Fibra Natural y Ratán;Maceta|Madera', ';')) AS f(fila))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '162';
-- <<< rollback:V162
```

Vacía las subs que el normalizador escribió en esas diez categorías, borra sus chips y las filas de `sub_categoria` que ya nadie usa (una sub compartida, como `Cocina`, se queda). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V163` y antes que el de `V161`.

## `V163` — `sub_categoria` de nueve categorías de hogar más: `Toalla`, `Artículo de Limpieza`, `Accesorio de Auto`, `Estantería`, `Accesorio de Baño`, `Parrilla`, `Accesorio para Mascota`, `Cama para Mascota` y `Máquina de Jardín`

Diez categorías de hogar más (unas 5.300 filas activas) no tenían sub (`Toalla` sólo `Bata`). La decide **el sustantivo líder** (`CasaYMascotaSubcategoryResolver`, mismo mecanismo `LeadingNounRules` que `V162`), con los nombres que usa el comercio argentino. La migración **solo siembra vocabulario**: las filas de `sub_categoria` (sin su fila, `productos.sub_categoria` y `sp_upsert_run` guardan `NULL` en silencio, `V151`) y los 71 chips. No toca ningún producto: las filas toman la sub en el próximo scrape o `POST /api/ml/renormalizar`, que corren el mismo código Java. `Alimento para Mascota` no se siembra: tiene dos ejes que superan el piso (animal o seco/húmedo/snack) y la elección es del dueño.

Mismo literal de una línea que `V162` (`categoria|sub` unidos por `;`, en orden de chip) y todos los inserts `ON CONFLICT` (`Bata` ya existía).

### Rollback

```sql
-- >>> rollback:V163
UPDATE productos p SET sub_categoria = NULL
  FROM unnest(string_to_array('Toalla|Juego de Toallas;Toalla|Toalla de Baño;Toalla|Toalla de Playa y Microfibra;Toalla|Toallón;Toalla|Toalla de Mano y Rostro;Toalla|Bata;Toalla|Poncho;Toalla|Toalla de Piso y Alfombra de Baño;Artículo de Limpieza|Limpiador y Desinfectante;Artículo de Limpieza|Escoba y Cepillo;Artículo de Limpieza|Mopa y Trapeador;Artículo de Limpieza|Esponja y Paño;Artículo de Limpieza|Bolsas;Artículo de Limpieza|Balde y Secador;Artículo de Limpieza|Cabezal y Cabo;Artículo de Limpieza|Papel y Descartables;Artículo de Limpieza|Aromatizante y Ambiente;Artículo de Limpieza|Set de Limpieza;Artículo de Limpieza|Guantes;Artículo de Limpieza|Soporte y Organizador;Accesorio de Auto|Neumático y Rueda;Accesorio de Auto|Funda y Cubreasiento;Accesorio de Auto|Electrónica e Iluminación;Accesorio de Auto|Pulido y Carrocería;Accesorio de Auto|Inflador y Compresor;Accesorio de Auto|Limpieza y Aromatizante;Accesorio de Auto|Accesorio de Moto;Accesorio de Auto|Seguridad y Emergencia;Accesorio de Auto|Organizador y Portaequipaje;Accesorio de Auto|Soporte de Celular;Accesorio de Auto|Herramienta y Taller;Estantería|Repisa y Estante Flotante;Estantería|Cubos;Estantería|Estantería y Biblioteca;Estantería|Módulo y Rack;Estantería|Organizador y Carro;Estantería|Perchero;Accesorio de Baño|Set de Baño;Accesorio de Baño|Jabonera y Dispenser;Accesorio de Baño|Organizador y Repisa;Accesorio de Baño|Portacepillos y Vaso;Accesorio de Baño|Toallero y Perchero;Accesorio de Baño|Escobilla y Sopapa;Accesorio de Baño|Agarradera y Barra de Seguridad;Parrilla|Accesorio de Asado;Parrilla|Parrilla a Carbón y Leña;Parrilla|Fogón y Brasero;Parrilla|Kamado y Ahumador;Parrilla|Combustible y Ahumado;Parrilla|Parrilla Eléctrica;Parrilla|Parrilla a Gas;Accesorio para Mascota|Juguete;Accesorio para Mascota|Collar;Accesorio para Mascota|Arnés y Pretal;Accesorio para Mascota|Comedero y Bebedero;Accesorio para Mascota|Correa;Accesorio para Mascota|Transportadora y Mochila;Accesorio para Mascota|Higiene y Limpieza;Accesorio para Mascota|Ropa y Abrigo;Accesorio para Mascota|Contenedor de Alimento;Accesorio para Mascota|Adiestramiento y Seguridad;Cama para Mascota|Cama y Almohadón;Cama para Mascota|Colchoneta y Manta;Cama para Mascota|Cucha y Casa;Cama para Mascota|Moisés y Catre;Máquina de Jardín|Cortadora de Césped;Máquina de Jardín|Bordeadora y Desmalezadora;Máquina de Jardín|Motosierra y Electrosierra;Máquina de Jardín|Soplador y Aspiradora;Máquina de Jardín|Cortacerco y Podadora;Máquina de Jardín|Repuesto y Accesorio', ';')) AS f(fila)
 WHERE p.categoria = split_part(f.fila, '|', 1) AND p.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria_chip k
 USING unnest(string_to_array('Toalla|Juego de Toallas;Toalla|Toalla de Baño;Toalla|Toalla de Playa y Microfibra;Toalla|Toallón;Toalla|Toalla de Mano y Rostro;Toalla|Bata;Toalla|Poncho;Toalla|Toalla de Piso y Alfombra de Baño;Artículo de Limpieza|Limpiador y Desinfectante;Artículo de Limpieza|Escoba y Cepillo;Artículo de Limpieza|Mopa y Trapeador;Artículo de Limpieza|Esponja y Paño;Artículo de Limpieza|Bolsas;Artículo de Limpieza|Balde y Secador;Artículo de Limpieza|Cabezal y Cabo;Artículo de Limpieza|Papel y Descartables;Artículo de Limpieza|Aromatizante y Ambiente;Artículo de Limpieza|Set de Limpieza;Artículo de Limpieza|Guantes;Artículo de Limpieza|Soporte y Organizador;Accesorio de Auto|Neumático y Rueda;Accesorio de Auto|Funda y Cubreasiento;Accesorio de Auto|Electrónica e Iluminación;Accesorio de Auto|Pulido y Carrocería;Accesorio de Auto|Inflador y Compresor;Accesorio de Auto|Limpieza y Aromatizante;Accesorio de Auto|Accesorio de Moto;Accesorio de Auto|Seguridad y Emergencia;Accesorio de Auto|Organizador y Portaequipaje;Accesorio de Auto|Soporte de Celular;Accesorio de Auto|Herramienta y Taller;Estantería|Repisa y Estante Flotante;Estantería|Cubos;Estantería|Estantería y Biblioteca;Estantería|Módulo y Rack;Estantería|Organizador y Carro;Estantería|Perchero;Accesorio de Baño|Set de Baño;Accesorio de Baño|Jabonera y Dispenser;Accesorio de Baño|Organizador y Repisa;Accesorio de Baño|Portacepillos y Vaso;Accesorio de Baño|Toallero y Perchero;Accesorio de Baño|Escobilla y Sopapa;Accesorio de Baño|Agarradera y Barra de Seguridad;Parrilla|Accesorio de Asado;Parrilla|Parrilla a Carbón y Leña;Parrilla|Fogón y Brasero;Parrilla|Kamado y Ahumador;Parrilla|Combustible y Ahumado;Parrilla|Parrilla Eléctrica;Parrilla|Parrilla a Gas;Accesorio para Mascota|Juguete;Accesorio para Mascota|Collar;Accesorio para Mascota|Arnés y Pretal;Accesorio para Mascota|Comedero y Bebedero;Accesorio para Mascota|Correa;Accesorio para Mascota|Transportadora y Mochila;Accesorio para Mascota|Higiene y Limpieza;Accesorio para Mascota|Ropa y Abrigo;Accesorio para Mascota|Contenedor de Alimento;Accesorio para Mascota|Adiestramiento y Seguridad;Cama para Mascota|Cama y Almohadón;Cama para Mascota|Colchoneta y Manta;Cama para Mascota|Cucha y Casa;Cama para Mascota|Moisés y Catre;Máquina de Jardín|Cortadora de Césped;Máquina de Jardín|Bordeadora y Desmalezadora;Máquina de Jardín|Motosierra y Electrosierra;Máquina de Jardín|Soplador y Aspiradora;Máquina de Jardín|Cortacerco y Podadora;Máquina de Jardín|Repuesto y Accesorio', ';')) AS f(fila)
 WHERE k.categoria = split_part(f.fila, '|', 1) AND k.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria s
 WHERE s.nombre <> 'Bata' AND s.nombre IN (SELECT split_part(f.fila, '|', 2) FROM unnest(string_to_array('Toalla|Juego de Toallas;Toalla|Toalla de Baño;Toalla|Toalla de Playa y Microfibra;Toalla|Toallón;Toalla|Toalla de Mano y Rostro;Toalla|Bata;Toalla|Poncho;Toalla|Toalla de Piso y Alfombra de Baño;Artículo de Limpieza|Limpiador y Desinfectante;Artículo de Limpieza|Escoba y Cepillo;Artículo de Limpieza|Mopa y Trapeador;Artículo de Limpieza|Esponja y Paño;Artículo de Limpieza|Bolsas;Artículo de Limpieza|Balde y Secador;Artículo de Limpieza|Cabezal y Cabo;Artículo de Limpieza|Papel y Descartables;Artículo de Limpieza|Aromatizante y Ambiente;Artículo de Limpieza|Set de Limpieza;Artículo de Limpieza|Guantes;Artículo de Limpieza|Soporte y Organizador;Accesorio de Auto|Neumático y Rueda;Accesorio de Auto|Funda y Cubreasiento;Accesorio de Auto|Electrónica e Iluminación;Accesorio de Auto|Pulido y Carrocería;Accesorio de Auto|Inflador y Compresor;Accesorio de Auto|Limpieza y Aromatizante;Accesorio de Auto|Accesorio de Moto;Accesorio de Auto|Seguridad y Emergencia;Accesorio de Auto|Organizador y Portaequipaje;Accesorio de Auto|Soporte de Celular;Accesorio de Auto|Herramienta y Taller;Estantería|Repisa y Estante Flotante;Estantería|Cubos;Estantería|Estantería y Biblioteca;Estantería|Módulo y Rack;Estantería|Organizador y Carro;Estantería|Perchero;Accesorio de Baño|Set de Baño;Accesorio de Baño|Jabonera y Dispenser;Accesorio de Baño|Organizador y Repisa;Accesorio de Baño|Portacepillos y Vaso;Accesorio de Baño|Toallero y Perchero;Accesorio de Baño|Escobilla y Sopapa;Accesorio de Baño|Agarradera y Barra de Seguridad;Parrilla|Accesorio de Asado;Parrilla|Parrilla a Carbón y Leña;Parrilla|Fogón y Brasero;Parrilla|Kamado y Ahumador;Parrilla|Combustible y Ahumado;Parrilla|Parrilla Eléctrica;Parrilla|Parrilla a Gas;Accesorio para Mascota|Juguete;Accesorio para Mascota|Collar;Accesorio para Mascota|Arnés y Pretal;Accesorio para Mascota|Comedero y Bebedero;Accesorio para Mascota|Correa;Accesorio para Mascota|Transportadora y Mochila;Accesorio para Mascota|Higiene y Limpieza;Accesorio para Mascota|Ropa y Abrigo;Accesorio para Mascota|Contenedor de Alimento;Accesorio para Mascota|Adiestramiento y Seguridad;Cama para Mascota|Cama y Almohadón;Cama para Mascota|Colchoneta y Manta;Cama para Mascota|Cucha y Casa;Cama para Mascota|Moisés y Catre;Máquina de Jardín|Cortadora de Césped;Máquina de Jardín|Bordeadora y Desmalezadora;Máquina de Jardín|Motosierra y Electrosierra;Máquina de Jardín|Soplador y Aspiradora;Máquina de Jardín|Cortacerco y Podadora;Máquina de Jardín|Repuesto y Accesorio', ';')) AS f(fila))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '163';
-- <<< rollback:V163
```

Vacía las subs que el normalizador escribió en esas diez categorías (también `Bata` de `Toalla`), borra sus chips y las filas de `sub_categoria` que ya nadie usa (`Bata` se queda: existía antes de `V163`). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V164` y antes que el de `V162`.

## `V164` — `sub_categoria` de `Alimento para Mascota`, por animal: `Perro` y `Gato`

`V163` dejó `Alimento para Mascota` sin sembrar porque tenía dos ejes que alcanzaban el piso (animal, o seco y húmedo) y la elección era del dueño. Decisión de Santi 2026-12-08: **por animal**. `CasaYMascotaSubcategoryResolver` lo saca de la palabra (perro, gato, kitten, cachorro, puppy) o de una marca o línea que sólo come un animal (Whiskas, Cat Chow, Pedigree, Golocan, Indoor). Un nombre sin animal, o con los dos, queda sin sub: no hay comodín. `Cachorro` y `Gatito` no son subs (un cachorro es un `Perro`, un gatito un `Gato`) y ningún otro animal pesa en los datos. La migración **solo siembra vocabulario**; mismo literal de una línea que `V163`.

### Rollback

```sql
-- >>> rollback:V164
UPDATE productos SET sub_categoria = NULL
 WHERE categoria = 'Alimento para Mascota' AND sub_categoria IN ('Perro', 'Gato');
DELETE FROM sub_categoria_chip WHERE categoria = 'Alimento para Mascota' AND sub_categoria IN ('Perro', 'Gato');
DELETE FROM sub_categoria s
 WHERE s.nombre IN ('Perro', 'Gato')
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '164';
-- <<< rollback:V164
```

Vacía las subs `Perro` y `Gato` de `Alimento para Mascota`, borra sus chips y las filas de `sub_categoria` que ya nadie usa. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V165` y antes que el de `V163`.

## `V165` — `sub_categoria` de nueve categorías de construcción: `Pintura`, `Impermeabilizante`, `Accesorio de Caño`, `Herraje`, `Herramienta Eléctrica`, `Revestimiento`, `Tornillo`, `Llave de Luz` y `Fijación`

Nueve categorías de construcción (unas 8.500 filas activas) no tenían sub. La decide **el sustantivo líder** (`ConstruccionSubcategoryResolver`, mismo mecanismo `LeadingNounRules` que `V162`/`V163`), con los nombres que usa la ferretería y el corralón argentino (`Látex`, `Esmalte Sintético`, `Membrana Líquida`, `Cupla y Unión`, `Línea Armada`, `Tirafondo`...). El eje es el tipo de producto. La migración **solo siembra vocabulario**: las filas de `sub_categoria` (sin su fila, `productos.sub_categoria` y `sp_upsert_run` guardan `NULL` en silencio, `V151`) y los 74 chips. No toca ningún producto: las filas toman la sub en el próximo scrape o `POST /api/ml/renormalizar`, que corren el mismo código Java. `Accesorio de Pintura`, `Taladro` y `Accesorio de Herramienta` no se siembran: no llegan al piso del 80 % desde el nombre (`docs/KNOWN_ISSUES.md`).

Mismo literal de una línea que `V162` y `V163` (`categoria|sub` unidos por `;`, en orden de chip) y todos los inserts `ON CONFLICT`.

### Rollback

```sql
-- >>> rollback:V165
UPDATE productos p SET sub_categoria = NULL
  FROM unnest(string_to_array('Pintura|Esmalte Sintético;Pintura|Látex;Pintura|Impregnante y Protector de Madera;Pintura|Aerosol;Pintura|Entonador y Tinta;Pintura|Barniz y Laca;Pintura|Fondo y Sellador;Pintura|Pintura para Pisos y Demarcación;Pintura|Esmalte al Agua;Pintura|Antióxido y Convertidor;Pintura|Pintura para Pileta;Pintura|Acrílico Decorativo;Pintura|Enduido y Masilla;Pintura|Diluyente y Removedor;Impermeabilizante|Membrana Líquida y Acrílico;Impermeabilizante|Impermeabilizante de Frentes y Ladrillo;Impermeabilizante|Hidrófugo y Cementicio;Impermeabilizante|Membrana Asfáltica;Impermeabilizante|Pintura Asfáltica y Emulsión;Impermeabilizante|Venda y Manta;Accesorio de Caño|Codo y Curva;Accesorio de Caño|Cupla y Unión;Accesorio de Caño|Tee y Ramal;Accesorio de Caño|Tapa y Tapón;Accesorio de Caño|Buje y Reducción;Accesorio de Caño|Pileta y Rejilla;Accesorio de Caño|Niple;Accesorio de Caño|Grampa y Soporte;Accesorio de Caño|Rosca, Tuerca y Teflón;Herraje|Tirador y Manija;Herraje|Ménsula y Soporte;Herraje|Pata y Rueda;Herraje|Tapacanto y Perfil;Herraje|Pasador y Cierre;Herraje|Corredera y Riel;Herraje|Número y Letrero;Herramienta Eléctrica|Lijadora y Pulidora;Herramienta Eléctrica|Compresor;Herramienta Eléctrica|Generador y Grupo Electrógeno;Herramienta Eléctrica|Atornillador y Llave de Impacto;Herramienta Eléctrica|Pistola de Pintar;Herramienta Eléctrica|Fresadora y Minitorno;Herramienta Eléctrica|Pistola de Calor;Herramienta Eléctrica|Cepilladora y Garlopa;Herramienta Eléctrica|Engrampadora y Clavadora;Herramienta Eléctrica|Termofusora;Herramienta Eléctrica|Aparejo y Polipasto;Herramienta Eléctrica|Pistola Encoladora y de Silicona;Herramienta Eléctrica|Detector y Medidor;Herramienta Eléctrica|Mezclador y Hormigonera;Herramienta Eléctrica|Martillo y Rotomartillo;Herramienta Eléctrica|Amoladora y Cortadora;Revestimiento|Texturado y Acrílico;Revestimiento|Placa y Panel;Revestimiento|Efecto Piedra y Decorativo;Revestimiento|Base para Revestimiento;Revestimiento|Guarda y Cenefa;Revestimiento|Acústico y Varillado;Tornillo|Tornillo para Madera;Tornillo|Tornillo para Drywall y Steel Framing;Tornillo|Bulón y Perno;Tornillo|Tornillo para Chapa;Tornillo|Tirafondo;Tornillo|Kit de Tornillos y Tarugos;Llave de Luz|Línea Armada;Llave de Luz|Tapa y Placa;Llave de Luz|Tomacorriente;Llave de Luz|Interruptor y Pulsador;Fijación|Tuerca y Arandela;Fijación|Precinto y Abrazadera;Fijación|Pitón y Gancho;Fijación|Soporte, Grampa y Caja;Fijación|Alambre y Cable;Fijación|Remache', ';')) AS f(fila)
 WHERE p.categoria = split_part(f.fila, '|', 1) AND p.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria_chip k
 USING unnest(string_to_array('Pintura|Esmalte Sintético;Pintura|Látex;Pintura|Impregnante y Protector de Madera;Pintura|Aerosol;Pintura|Entonador y Tinta;Pintura|Barniz y Laca;Pintura|Fondo y Sellador;Pintura|Pintura para Pisos y Demarcación;Pintura|Esmalte al Agua;Pintura|Antióxido y Convertidor;Pintura|Pintura para Pileta;Pintura|Acrílico Decorativo;Pintura|Enduido y Masilla;Pintura|Diluyente y Removedor;Impermeabilizante|Membrana Líquida y Acrílico;Impermeabilizante|Impermeabilizante de Frentes y Ladrillo;Impermeabilizante|Hidrófugo y Cementicio;Impermeabilizante|Membrana Asfáltica;Impermeabilizante|Pintura Asfáltica y Emulsión;Impermeabilizante|Venda y Manta;Accesorio de Caño|Codo y Curva;Accesorio de Caño|Cupla y Unión;Accesorio de Caño|Tee y Ramal;Accesorio de Caño|Tapa y Tapón;Accesorio de Caño|Buje y Reducción;Accesorio de Caño|Pileta y Rejilla;Accesorio de Caño|Niple;Accesorio de Caño|Grampa y Soporte;Accesorio de Caño|Rosca, Tuerca y Teflón;Herraje|Tirador y Manija;Herraje|Ménsula y Soporte;Herraje|Pata y Rueda;Herraje|Tapacanto y Perfil;Herraje|Pasador y Cierre;Herraje|Corredera y Riel;Herraje|Número y Letrero;Herramienta Eléctrica|Lijadora y Pulidora;Herramienta Eléctrica|Compresor;Herramienta Eléctrica|Generador y Grupo Electrógeno;Herramienta Eléctrica|Atornillador y Llave de Impacto;Herramienta Eléctrica|Pistola de Pintar;Herramienta Eléctrica|Fresadora y Minitorno;Herramienta Eléctrica|Pistola de Calor;Herramienta Eléctrica|Cepilladora y Garlopa;Herramienta Eléctrica|Engrampadora y Clavadora;Herramienta Eléctrica|Termofusora;Herramienta Eléctrica|Aparejo y Polipasto;Herramienta Eléctrica|Pistola Encoladora y de Silicona;Herramienta Eléctrica|Detector y Medidor;Herramienta Eléctrica|Mezclador y Hormigonera;Herramienta Eléctrica|Martillo y Rotomartillo;Herramienta Eléctrica|Amoladora y Cortadora;Revestimiento|Texturado y Acrílico;Revestimiento|Placa y Panel;Revestimiento|Efecto Piedra y Decorativo;Revestimiento|Base para Revestimiento;Revestimiento|Guarda y Cenefa;Revestimiento|Acústico y Varillado;Tornillo|Tornillo para Madera;Tornillo|Tornillo para Drywall y Steel Framing;Tornillo|Bulón y Perno;Tornillo|Tornillo para Chapa;Tornillo|Tirafondo;Tornillo|Kit de Tornillos y Tarugos;Llave de Luz|Línea Armada;Llave de Luz|Tapa y Placa;Llave de Luz|Tomacorriente;Llave de Luz|Interruptor y Pulsador;Fijación|Tuerca y Arandela;Fijación|Precinto y Abrazadera;Fijación|Pitón y Gancho;Fijación|Soporte, Grampa y Caja;Fijación|Alambre y Cable;Fijación|Remache', ';')) AS f(fila)
 WHERE k.categoria = split_part(f.fila, '|', 1) AND k.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria s
 WHERE s.nombre IN (SELECT split_part(f.fila, '|', 2) FROM unnest(string_to_array('Pintura|Esmalte Sintético;Pintura|Látex;Pintura|Impregnante y Protector de Madera;Pintura|Aerosol;Pintura|Entonador y Tinta;Pintura|Barniz y Laca;Pintura|Fondo y Sellador;Pintura|Pintura para Pisos y Demarcación;Pintura|Esmalte al Agua;Pintura|Antióxido y Convertidor;Pintura|Pintura para Pileta;Pintura|Acrílico Decorativo;Pintura|Enduido y Masilla;Pintura|Diluyente y Removedor;Impermeabilizante|Membrana Líquida y Acrílico;Impermeabilizante|Impermeabilizante de Frentes y Ladrillo;Impermeabilizante|Hidrófugo y Cementicio;Impermeabilizante|Membrana Asfáltica;Impermeabilizante|Pintura Asfáltica y Emulsión;Impermeabilizante|Venda y Manta;Accesorio de Caño|Codo y Curva;Accesorio de Caño|Cupla y Unión;Accesorio de Caño|Tee y Ramal;Accesorio de Caño|Tapa y Tapón;Accesorio de Caño|Buje y Reducción;Accesorio de Caño|Pileta y Rejilla;Accesorio de Caño|Niple;Accesorio de Caño|Grampa y Soporte;Accesorio de Caño|Rosca, Tuerca y Teflón;Herraje|Tirador y Manija;Herraje|Ménsula y Soporte;Herraje|Pata y Rueda;Herraje|Tapacanto y Perfil;Herraje|Pasador y Cierre;Herraje|Corredera y Riel;Herraje|Número y Letrero;Herramienta Eléctrica|Lijadora y Pulidora;Herramienta Eléctrica|Compresor;Herramienta Eléctrica|Generador y Grupo Electrógeno;Herramienta Eléctrica|Atornillador y Llave de Impacto;Herramienta Eléctrica|Pistola de Pintar;Herramienta Eléctrica|Fresadora y Minitorno;Herramienta Eléctrica|Pistola de Calor;Herramienta Eléctrica|Cepilladora y Garlopa;Herramienta Eléctrica|Engrampadora y Clavadora;Herramienta Eléctrica|Termofusora;Herramienta Eléctrica|Aparejo y Polipasto;Herramienta Eléctrica|Pistola Encoladora y de Silicona;Herramienta Eléctrica|Detector y Medidor;Herramienta Eléctrica|Mezclador y Hormigonera;Herramienta Eléctrica|Martillo y Rotomartillo;Herramienta Eléctrica|Amoladora y Cortadora;Revestimiento|Texturado y Acrílico;Revestimiento|Placa y Panel;Revestimiento|Efecto Piedra y Decorativo;Revestimiento|Base para Revestimiento;Revestimiento|Guarda y Cenefa;Revestimiento|Acústico y Varillado;Tornillo|Tornillo para Madera;Tornillo|Tornillo para Drywall y Steel Framing;Tornillo|Bulón y Perno;Tornillo|Tornillo para Chapa;Tornillo|Tirafondo;Tornillo|Kit de Tornillos y Tarugos;Llave de Luz|Línea Armada;Llave de Luz|Tapa y Placa;Llave de Luz|Tomacorriente;Llave de Luz|Interruptor y Pulsador;Fijación|Tuerca y Arandela;Fijación|Precinto y Abrazadera;Fijación|Pitón y Gancho;Fijación|Soporte, Grampa y Caja;Fijación|Alambre y Cable;Fijación|Remache', ';')) AS f(fila))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '165';
DROP FUNCTION IF EXISTS sembrar_subcategorias(text);
-- <<< rollback:V165
```

Vacía las subs que el normalizador escribió en esas nueve categorías, borra sus chips y las filas de `sub_categoria` que ya nadie usa. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V166` y antes que el de `V164`.


## `V166` — `sub_categoria` de `Artículo de Bebé` y `Figura Coleccionable`

Dos categorías de juguetes (663 y 658 filas activas) no tenían sub. La decide **el sustantivo líder** (`ArticuloDeBebeSubcategoryResolver` y `FiguraColeccionableSubcategoryResolver`, mismo mecanismo `LeadingNounRules` que `V165`). El eje es el tipo de producto: `Artículo de Bebé` = `Cochecito y Coche`, `Cuna y Corralito`, `Chupete y Tetina`, `Andador y Caminador`...; `Figura Coleccionable` = `Amiibo`, `Blind Box y Miniatura`, `Estatua y Diorama`... La franquicia y la marca viven en `producto_attr_juguete` (F7), no en la sub. La migración **solo siembra vocabulario** (filas de `sub_categoria`, sin las cuales `productos.sub_categoria` y `sp_upsert_run` guardan `NULL` en silencio, `V151`, y 20 chips); no toca ningún producto. `Juguete`, `Peluche` y `Juego de Mesa` no se siembran: ninguna llega al 80 % desde el nombre (`docs/KNOWN_ISSUES.md`).

Mismo literal de una línea que `V165` y todos los inserts `ON CONFLICT`.

### Rollback

```sql
-- >>> rollback:V166
UPDATE productos p SET sub_categoria = NULL
  FROM unnest(string_to_array('Artículo de Bebé|Cochecito y Coche;Artículo de Bebé|Cuna y Corralito;Artículo de Bebé|Chupete y Tetina;Artículo de Bebé|Andador y Caminador;Artículo de Bebé|Mamadera y Alimentación;Artículo de Bebé|Lactancia;Artículo de Bebé|Pañales y Cambiador;Artículo de Bebé|Monitor y Baby Call;Artículo de Bebé|Gimnasio y Juego;Artículo de Bebé|Higiene y Cuidado;Artículo de Bebé|Huevito y Silla de Auto;Artículo de Bebé|Seguridad del Hogar;Artículo de Bebé|Accesorio de Cochecito;Artículo de Bebé|Mecedora y Hamaca;Figura Coleccionable|Amiibo;Figura Coleccionable|Figura Mini de Videojuego;Figura Coleccionable|Blind Box y Miniatura;Figura Coleccionable|Figura Articulada;Figura Coleccionable|Figura de Premio;Figura Coleccionable|Estatua y Diorama', ';')) AS f(fila)
 WHERE p.categoria = split_part(f.fila, '|', 1) AND p.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria_chip k
 USING unnest(string_to_array('Artículo de Bebé|Cochecito y Coche;Artículo de Bebé|Cuna y Corralito;Artículo de Bebé|Chupete y Tetina;Artículo de Bebé|Andador y Caminador;Artículo de Bebé|Mamadera y Alimentación;Artículo de Bebé|Lactancia;Artículo de Bebé|Pañales y Cambiador;Artículo de Bebé|Monitor y Baby Call;Artículo de Bebé|Gimnasio y Juego;Artículo de Bebé|Higiene y Cuidado;Artículo de Bebé|Huevito y Silla de Auto;Artículo de Bebé|Seguridad del Hogar;Artículo de Bebé|Accesorio de Cochecito;Artículo de Bebé|Mecedora y Hamaca;Figura Coleccionable|Amiibo;Figura Coleccionable|Figura Mini de Videojuego;Figura Coleccionable|Blind Box y Miniatura;Figura Coleccionable|Figura Articulada;Figura Coleccionable|Figura de Premio;Figura Coleccionable|Estatua y Diorama', ';')) AS f(fila)
 WHERE k.categoria = split_part(f.fila, '|', 1) AND k.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria s
 WHERE s.nombre IN (SELECT split_part(f.fila, '|', 2) FROM unnest(string_to_array('Artículo de Bebé|Cochecito y Coche;Artículo de Bebé|Cuna y Corralito;Artículo de Bebé|Chupete y Tetina;Artículo de Bebé|Andador y Caminador;Artículo de Bebé|Mamadera y Alimentación;Artículo de Bebé|Lactancia;Artículo de Bebé|Pañales y Cambiador;Artículo de Bebé|Monitor y Baby Call;Artículo de Bebé|Gimnasio y Juego;Artículo de Bebé|Higiene y Cuidado;Artículo de Bebé|Huevito y Silla de Auto;Artículo de Bebé|Seguridad del Hogar;Artículo de Bebé|Accesorio de Cochecito;Artículo de Bebé|Mecedora y Hamaca;Figura Coleccionable|Amiibo;Figura Coleccionable|Figura Mini de Videojuego;Figura Coleccionable|Blind Box y Miniatura;Figura Coleccionable|Figura Articulada;Figura Coleccionable|Figura de Premio;Figura Coleccionable|Estatua y Diorama', ';')) AS f(fila))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '166';
-- <<< rollback:V166
```

Vacía las subs que el normalizador escribió en esas dos categorías, borra sus chips y las filas de `sub_categoria` que ya nadie usa. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V167` y antes que el de `V165`.

## `V167` — `sub_categoria` de `Aspiradora`, `Ventilador` y `Aire Acondicionado`, y subs nuevas en `Cámara` y `Cable`

Nueve categorías anchas de electro y tecnología tenían la sub vacía en una parte grande de las filas activas (`Aspiradora` 581 y `Ventilador` 566, 100 % sin sub; `Aire Acondicionado` 423, 100 %; `Monitor` 878 con 41 % sin sub; `Gabinete` 848 con 72 %; `Cámara` 660 con 47 %; `Cable` 583 con 48 %). Las tres primeras reciben un árbol por tipo de producto que decide **el sustantivo líder** (`AireVentiladorAspiradoraSubcategoryResolver`, mismo mecanismo `LeadingNounRules` que `V165` y `V166`). Otras dos ya tenían subs que solo describían una característica (`wifi`, `exterior`, `usb`...): se **agregan** subs de tipo en `SubsDeAmpliacion`, que corre después de la regla vieja de cada categoría, así que una fila que ya tenía sub la conserva. La migración **solo siembra vocabulario** (filas de `sub_categoria`, sin las cuales `productos.sub_categoria` y `sp_upsert_run` guardan `NULL` en silencio, `V151`, y 23 chips); no toca ningún producto. `Organización` (66,2 % en el mejor eje), `Libro` (57,8 %), `Monitor` (62 %) y `Gabinete` (34 %) no se siembran: ninguna llega al 80 % con subs que sean un TIPO de producto (la resolución, el vidrio y el RGB son specs, no tipos) (`docs/KNOWN_ISSUES.md`).

El orden de un chip nuevo es el máximo que ya tenía su categoría más su posición, por la restricción `UNIQUE (categoria, orden)`. Mismo literal de una línea (`categoria|sub|etiqueta`) que `V166` y todos los inserts `ON CONFLICT`.

### Rollback

```sql
-- >>> rollback:V167
UPDATE productos p SET sub_categoria = NULL
  FROM unnest(string_to_array('Aspiradora|Vertical e Inalámbrica|Vertical e Inalámbrica;Aspiradora|Robot|Robot;Aspiradora|Polvo y Agua e Industrial|Polvo y Agua e Industrial;Aspiradora|Trineo y Ciclónica|Trineo y Ciclónica;Aspiradora|De Mano y Portátil|De Mano y Portátil;Aspiradora|Limpia Tapizados|Limpia Tapizados;Ventilador|De Techo|De Techo;Ventilador|De Pie|De Pie;Ventilador|Turbo e Industrial|Turbo e Industrial;Ventilador|De Mesa y Escritorio|De Mesa y Escritorio;Ventilador|De Pared|De Pared;Ventilador|Portátil y USB|Portátil y USB;Aire Acondicionado|Split|Split;Aire Acondicionado|Ventana|Ventana;Aire Acondicionado|Portátil|Portátil;Cámara|Seguridad|Seguridad;Cámara|Acción y 360|Acción y 360;Cámara|Digital y Fotográfica|Digital y Fotográfica;Cámara|Instantánea|Instantánea;Cable|audio|Audio;Cable|Tipo C y Lightning|Tipo C y Lightning;Cable|Cable de Red|Cable de Red;Cable|Interno de PC|Interno de PC', ';')) AS f(fila)
 WHERE p.categoria = split_part(f.fila, '|', 1) AND p.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria_chip k
 USING unnest(string_to_array('Aspiradora|Vertical e Inalámbrica|Vertical e Inalámbrica;Aspiradora|Robot|Robot;Aspiradora|Polvo y Agua e Industrial|Polvo y Agua e Industrial;Aspiradora|Trineo y Ciclónica|Trineo y Ciclónica;Aspiradora|De Mano y Portátil|De Mano y Portátil;Aspiradora|Limpia Tapizados|Limpia Tapizados;Ventilador|De Techo|De Techo;Ventilador|De Pie|De Pie;Ventilador|Turbo e Industrial|Turbo e Industrial;Ventilador|De Mesa y Escritorio|De Mesa y Escritorio;Ventilador|De Pared|De Pared;Ventilador|Portátil y USB|Portátil y USB;Aire Acondicionado|Split|Split;Aire Acondicionado|Ventana|Ventana;Aire Acondicionado|Portátil|Portátil;Cámara|Seguridad|Seguridad;Cámara|Acción y 360|Acción y 360;Cámara|Digital y Fotográfica|Digital y Fotográfica;Cámara|Instantánea|Instantánea;Cable|audio|Audio;Cable|Tipo C y Lightning|Tipo C y Lightning;Cable|Cable de Red|Cable de Red;Cable|Interno de PC|Interno de PC', ';')) AS f(fila)
 WHERE k.categoria = split_part(f.fila, '|', 1) AND k.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria s
 WHERE s.nombre IN (SELECT split_part(f.fila, '|', 2) FROM unnest(string_to_array('Aspiradora|Vertical e Inalámbrica|Vertical e Inalámbrica;Aspiradora|Robot|Robot;Aspiradora|Polvo y Agua e Industrial|Polvo y Agua e Industrial;Aspiradora|Trineo y Ciclónica|Trineo y Ciclónica;Aspiradora|De Mano y Portátil|De Mano y Portátil;Aspiradora|Limpia Tapizados|Limpia Tapizados;Ventilador|De Techo|De Techo;Ventilador|De Pie|De Pie;Ventilador|Turbo e Industrial|Turbo e Industrial;Ventilador|De Mesa y Escritorio|De Mesa y Escritorio;Ventilador|De Pared|De Pared;Ventilador|Portátil y USB|Portátil y USB;Aire Acondicionado|Split|Split;Aire Acondicionado|Ventana|Ventana;Aire Acondicionado|Portátil|Portátil;Cámara|Seguridad|Seguridad;Cámara|Acción y 360|Acción y 360;Cámara|Digital y Fotográfica|Digital y Fotográfica;Cámara|Instantánea|Instantánea;Cable|audio|Audio;Cable|Tipo C y Lightning|Tipo C y Lightning;Cable|Cable de Red|Cable de Red;Cable|Interno de PC|Interno de PC', ';')) AS f(fila))
   AND s.nombre NOT IN ('2k', 'full hd', 'hd', 'Cable de Red')
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '167';
-- <<< rollback:V167
```

Vacía las subs que el normalizador escribió con esas filas, borra sus chips (los que las dos categorías ya tenían quedan) y las filas de `sub_categoria` que ya nadie usa, salvo `2k`, `full hd`, `hd` y `Cable de Red`, que siembra `V151`. Las filas que ya tenían `wifi`, `exterior`, `poder` y el resto de las subs viejas no se tocan. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V168` y antes que el de `V166`.

## `V168` — `deporte`: `running`, `handball` y `escalada`

En indumentaria y calzado la `sub_categoria` es solo el TIPO de prenda (manga larga, oversize, compresión, cargo, hoodie, polar...): el deporte (`running`, `fútbol`, `pádel`, `tenis`, `básquet`, `natación`, `hockey`, `golf`, `ciclismo`, `vóley`, `handball`, `escalada`, `snowboarding`) sale de la sub y vive solo en `productos.deporte`, que se filtra en el catálogo y en `/picks`. La columna no conocía tres de esos deportes: sobre la base de dev, 677 filas activas con sub `running`, 67 con `handball` y 1 con `escalada` no tenían ningún valor en `deporte` (el resto de los deportes ya coincidía, `pádel` entra en `tenis`). La migración **solo siembra vocabulario**: las tres filas de la tabla de dominio `deporte`, sin las cuales el upsert rompe la FK y se ve como `"0 nuevos"`. No toca ningún producto: `SportTaxonomy` (Java) tiene las palabras nuevas (`running`/`runner`/`runners`, `handball`, `escalada`/`climbing`, después de todos los deportes que ya existían, así que no le quitan nada a una fila que ya tenía deporte) y las filas toman su `deporte` en el próximo scrape o con `POST /ml/renormalizar`.

### Rollback

```sql
-- >>> rollback:V168
UPDATE productos SET deporte = NULL WHERE deporte IN ('running', 'handball', 'escalada');
DELETE FROM deporte WHERE codigo IN ('running', 'handball', 'escalada');
DELETE FROM flyway_schema_history WHERE version = '168';
-- <<< rollback:V168
```

Vacía el deporte de las filas que lo tomaron con esas palabras y borra las tres filas de dominio (la FK obliga a ese orden). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V169` y antes que el de `V167`.

## `V169` — `sub_categoria` de `Botines` y `Ojotas`

Dos categorías de calzado cuyo nombre trae el TIPO de producto en al menos el 80 % de sus filas activas: `Botines` por el terreno para el que está hecho el taco (`campo`, `césped sintético`, `futsal`) y `Ojotas` por tipo (`ojota`, `slide`, `sandalia`, `clog`). El deporte no es sub (vive en `productos.deporte`) y la línea de modelo (`Phantom`, `Predator`, `Havaianas`) es un atributo. Las reglas viven en `CalzadoSubcategoryResolver` (Java); `Botines` sale de `SUBCATEG_TIER1` y pasa a él, de modo que las filas de césped artificial que la regla vieja mandaba a `campo` pasan a `césped sintético`. La migración **solo siembra vocabulario** (filas de `sub_categoria`, sin las cuales `productos.sub_categoria` y `sp_upsert_run` guardan `NULL` en silencio, `V151`, y 7 chips); no toca ningún producto. `Pantalón`, `Short`, `Calza`, `Bermuda`, `Malla`, `Medias`, las cuatro `Zapatilla*`, `Sneaker`, `Mochila`, `Bolso`, `Gorra`, `Guantes`, `Lentes` y `Accesorio Deportivo` no se siembran (< 80 %, `docs/KNOWN_ISSUES.md`).

Mismo literal de una línea (`categoria|sub|etiqueta`) que `V166` y `V167`; los inserts son `ON CONFLICT` y `campo` y `futsal` ya existían.

### Rollback

```sql
-- >>> rollback:V169
UPDATE productos p SET sub_categoria = NULL
  FROM unnest(string_to_array('Botines|campo|Campo;Botines|césped sintético|Césped sintético;Botines|futsal|Futsal;Ojotas|ojota|Ojota;Ojotas|slide|Slide;Ojotas|sandalia|Sandalia;Ojotas|clog|Clog y zueco', ';')) AS f(fila)
 WHERE p.categoria = split_part(f.fila, '|', 1) AND p.sub_categoria = split_part(f.fila, '|', 2)
   AND NOT (p.categoria = 'Botines' AND p.sub_categoria IN ('campo', 'futsal'));
DELETE FROM sub_categoria_chip k
 USING unnest(string_to_array('Botines|campo|Campo;Botines|césped sintético|Césped sintético;Botines|futsal|Futsal;Ojotas|ojota|Ojota;Ojotas|slide|Slide;Ojotas|sandalia|Sandalia;Ojotas|clog|Clog y zueco', ';')) AS f(fila)
 WHERE k.categoria = split_part(f.fila, '|', 1) AND k.sub_categoria = split_part(f.fila, '|', 2);
DELETE FROM sub_categoria s
 WHERE s.nombre IN (SELECT split_part(f.fila, '|', 2) FROM unnest(string_to_array('Botines|campo|Campo;Botines|césped sintético|Césped sintético;Botines|futsal|Futsal;Ojotas|ojota|Ojota;Ojotas|slide|Slide;Ojotas|sandalia|Sandalia;Ojotas|clog|Clog y zueco', ';')) AS f(fila))
   AND s.nombre NOT IN ('campo', 'futsal')
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '169';
-- <<< rollback:V169
```

Vacía las subs que el normalizador escribió con esas filas (salvo `campo` y `futsal` de `Botines`, que la regla vieja ya escribía), borra sus chips y las filas de `sub_categoria` que ya nadie usa, salvo `campo` y `futsal`, que ya existían. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V170` y antes que el de `V168`.


## `V170` — `grupo_precio_stats` y `productos.ml_grupo`

El pipeline ML puntúa cada producto (`pctil`, `zScore`) contra su grupo de precio: la subcategoría (con género) cuando tiene al menos `MIN_GROUP` filas, si no la categoría (con género), si no la categoría padre. Pero solo se persistían las stats por categoría (`categoria_stats`, máximo 20), así que el panel de detalle comparaba contra "la mediana de Remera" a un producto cuyo percentil se calculó contra "remeras de compresión". La migración persiste la población que el pipeline realmente usó:

- `grupo_precio_stats`: una fila por clave de grupo (`remera|compresion|Hombre`, `tech|celular|smartphone`), con `etiqueta` legible (`Remera · Compresión · Hombre`) y las mismas 12 columnas y tipos que `categoria_stats`. La clave es la normalizada del pipeline, no un nombre de `categoria`, por eso no hay FK. Cumple 1FN/3FN: cada columna depende solo de la clave.
- `productos.ml_grupo`: la clave con la que se puntuó el producto. `NULL` es "todavía no puntuado desde V170" y el lector cae a `categoria_stats`. Un grupo vacío del pipeline se guarda como `NULL`, no como centinela.

Retirada por `V174`: `sp_upsert_run` y `ProductRepository.actualizarMl` dejaron de escribir `ml_grupo`, y nadie lee ya `grupo_precio_stats` (el detalle y `meta` usan `segmento_precio_stats`).

### Rollback

```sql
-- >>> rollback:V170
SET CONSTRAINTS ALL IMMEDIATE;
ALTER TABLE productos DROP COLUMN ml_grupo;
DROP TABLE grupo_precio_stats;
DELETE FROM flyway_schema_history WHERE version = '170';
-- <<< rollback:V170
```

`SET CONSTRAINTS ALL IMMEDIATE` va primero porque Postgres rechaza un `ALTER TABLE productos` dentro de una transacción con eventos de FK diferidos pendientes (la cadena de rollbacks de los tests corre este bloque después de insertar filas). Antes de correr el rollback hay que volver a una versión de `R__sp_upsert_run` que no nombre `ml_grupo` (la función falla al ejecutarse sin la columna). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V176`, `V174`, `V173`, `V172` y `V171`, y antes que el de `V169`. El rollback de `V174` vuelve a crear la tabla y la columna que este bloque borra, así que la cadena sigue corriendo de arriba abajo.

## `V171` — `segmento`, `segmento_cubeta` y `productos.segmento_id`

Cada producto tiene **un** segmento: la hoja de /picks `categoría › sub › capacidad`. Hasta acá /picks la recortaba en Java en cada request (sub por igualdad exacta, capacidad por cubeta sobre `producto_attr_*`) y el pipeline ML armaba su propia clave en Python, así que las tres vistas de "los mismos productos" no coincidían. `SegmentoResolver` (Java, `ar.scraper.segmento`) es la única definición de la hoja; V171 es el esquema donde se escribe.

- `segmento`: un árbol. Nodo de categoría (`sub` y `capacidad` NULL, raíz), nodo de sub (cuelga del de categoría) y nodo de capacidad (cuelga del de sub, o del de categoría cuando el producto no tiene sub). `padre_id` es NULL exactamente en las raíces (`ck_segmento_padre`). `categoria` referencia `categoria(nombre)`; `sub` referencia `sub_categoria(nombre)` con el mismo `ON UPDATE CASCADE` que `productos.sub_categoria`; `(categoria, capacidad)` referencia `segmento_cubeta`. `UNIQUE NULLS NOT DISTINCT (categoria, sub, capacidad)` (PG 15+) hace que NULL cuente como valor: una hoja, una fila. `slug` es único, en minúsculas, sin acentos y separado por `/` (`almacenamiento/nvme/1tb`); `etiqueta` es el camino legible (`Almacenamiento · NVMe · 1 TB`), con la etiqueta del chip de la sub cuando existe.
- `segmento_cubeta`: el único lugar del lado SQL con los rangos de `pcs/capacidad/*` (RAM, GPU, Almacenamiento, Fuente, Cooler). `max_valor` NULL es "sin tope". Un valor fuera de todas las cubetas no tiene nodo de capacidad. Es seed de la migración, igual que `rol` e `indice`: `truncateAll` no la nombra.
- `productos.segmento_id`: FK nullable, con índice parcial. En blanco es NULL, nunca un centinela.
- `segmento_asegurar(categoria, sub, capacidad)` crea los nodos que faltan (categoría → sub → capacidad) y devuelve el id de la hoja. Una capacidad que no es cubeta de la categoría, o un `slug` que choca con otra hoja, no abortan el lote: se emite un `WARNING` y el producto queda en el último nodo ancestro que sí se pudo resolver (sin segmento sólo si choca la raíz). `segmento_capacidad_de(url, categoria)` es el gemelo SQL de `CatalogoDeCapacidades.valor` + `cubetaDe`; `segmento_slug` es el de `SegmentoResolver.slugDe`.
- `sp_upsert_run` (`R__sp_upsert_run.sql`) recibe `segmentoCapacidad` en el JSON (la calcula `SegmentoResolver` desde los atributos del producto en memoria), toma la categoría y la sub ya validadas contra el vocabulario y asigna `segmento_id` en la misma transacción que la fila; detrás del lock manual, igual que `categoria` y `sub_categoria`.
- El trigger `trg_productos_segmento` recalcula `segmento_id` cuando cambian `categoria` o `sub_categoria` sin que cambie `segmento_id`: `actualizarCategoria`, `actualizarNormalizaciones`, `aplicarReclasificacionAuditada` y el refinamiento de `/api/ml/aplicar` quedan consistentes sin saber de segmentos. `AtributosSql.guardar` reasigna el segmento de las filas que escribe, en la misma transacción, porque la capacidad sale de esas tablas.

Un `INSERT` directo en `productos` (fuera de `sp_upsert_run`) deja `segmento_id` NULL; y si el vocabulario de una sub se renombra (`ON UPDATE CASCADE`), el nodo viejo se renombra con ella pero su `slug` y su `etiqueta` quedan con el nombre anterior.

### Rollback

```sql
-- >>> rollback:V171
SET CONSTRAINTS ALL IMMEDIATE;
DROP TRIGGER trg_productos_segmento ON productos;
DROP FUNCTION productos_segmento_sincronizar();
ALTER TABLE productos DROP COLUMN segmento_id;
DROP FUNCTION segmento_asegurar(text, text, text);
DROP FUNCTION segmento_nodo(text, text, text, integer, text, text);
DROP FUNCTION segmento_capacidad_de(text, text);
DROP FUNCTION segmento_slug(text);
DROP TABLE segmento;
DROP TABLE segmento_cubeta;
DELETE FROM flyway_schema_history WHERE version = '171';
-- <<< rollback:V171
```

Antes de correr el rollback hay que volver a una versión de `R__sp_upsert_run` que no nombre `segmento_id` ni `segmento_asegurar` (la función falla al ejecutarse sin ellos) y a un `AtributosSql` que no llame a `segmento_asegurar`. En una cadena de rollbacks corre después del de `V173` y del de `V172`, y antes que el de `V170`.

## `V172` — backfill de `productos.segmento_id`

Asigna `segmento_id` a las filas anteriores a V171 con el gemelo SQL de `SegmentoResolver`: la categoría y la sub guardadas, más la cubeta de capacidad de la fila `producto_attr_*` del producto (RAM, GPU y Almacenamiento por `capacidad_gb`, Fuente por `watts`, Cooler por `radiador_mm`). Una fila sin categoría queda NULL. Es idempotente: una segunda corrida encuentra cada fila ya apuntando a su hoja y no actualiza nada. Va separada de V171 porque es un paso de datos (con ~200 mil productos tarda del orden de 100 s) y para que su rollback sea independiente. `V172SegmentoAgreementTest` verifica que SQL y `SegmentoResolver` asignan la misma hoja, incluyendo todos los bordes de cada cubeta.

### Rollback

```sql
-- >>> rollback:V172
UPDATE productos SET segmento_id = NULL WHERE segmento_id IS NOT NULL;
DELETE FROM flyway_schema_history WHERE version = '172';
-- <<< rollback:V172
```

No borra nodos de `segmento`: los borra el rollback de `V171`, que cae después. Corre después del de `V173` y antes que el de `V171`.

## `V173` — `segmento_precio_stats` y `productos.ml_segmento_id`

El pipeline ML puntúa el precio de cada producto contra su segmento (`V171`), subiendo por `padre_id` mientras el nodo tenga menos de `MIN_GROUP` (10) productos con precio (`docs/ML_PIPELINE.md`). V173 guarda las stats que usó y el nodo con el que puntuó cada producto.

- `segmento_precio_stats`: una fila por nodo de `segmento`, con las mismas doce columnas que `grupo_precio_stats` (`n`, `mean`, `median`, `mode`, `std`, `cv`, `q1`, `q3`, `iqr`, `mad`, `fence_low`, `fence_high`) y `updated_at`. La PK `segmento_id` es la FK a `segmento(id)`; no hay etiqueta (es `segmento.etiqueta`). 1FN y 3FN: cada columna depende sólo del nodo.
- `productos.ml_segmento_id`: FK a `segmento_precio_stats(segmento_id)`, no a `segmento`. Un producto no puede nombrar un nodo cuyas stats no existen, y una fila de stats que algún producto referencia no se puede borrar. NULL es "todavía no puntuado contra un segmento" (sin segmento, o puntuado antes de V173). Índice parcial `idx_productos_ml_segmento`.
- Quién escribe: `ProductRepository`, en **una** transacción, en este orden: (1) upsert de las filas de `segmentosStats` (el slug se traduce a id por `segmento.slug`; un slug que no es un segmento se omite con un log y no aborta), (2) las filas de producto, con `ml_segmento_id` resuelto por slug **a través de la fila de stats** (`sp_upsert_run` lo hace con el `mlSegmento` del JSON; `actualizarMl` con un subselect), así que un nodo sin stats deja NULL en vez de violar la FK, (3) la poda: se borran las stats de nodos que esta corrida no usó **y** que ningún producto referencia (por eso es seguro tras una corrida parcial: lo que sigue referenciado se conserva), y sólo si la corrida trajo stats. Lo hacen el scrape (`ResultAggregator` -> `upsertProductos(..., segmentosStats)`) y `/api/ml/aplicar` (`actualizarMl(productos, segmentosStats)`); si algo falla, rueda todo junto.
- Un nodo de segmento creado por primera vez en esa misma corrida no tiene fila en `segmento` cuando se escriben las stats (los nodos los crea `sp_upsert_run` al insertar el primer producto): esa corrida omite sus stats y sus productos quedan con `ml_segmento_id` NULL hasta el próximo scoring.
- Las filas de `segmento_precio_stats` reflejan lo que **esa corrida** puntuó: una corrida parcial arma poblaciones más chicas y pisa las stats de la completa.

`V174` retiró `V170` (`grupo_precio_stats`, `ml_grupo`): los lectores usan `segmento_precio_stats`.

### Rollback

```sql
-- >>> rollback:V173
SET CONSTRAINTS ALL IMMEDIATE;
ALTER TABLE productos DROP COLUMN ml_segmento_id;
DROP TABLE segmento_precio_stats;
DELETE FROM flyway_schema_history WHERE version = '173';
-- <<< rollback:V173
```

Antes de correr el rollback hay que volver a una versión de `R__sp_upsert_run` que no nombre `ml_segmento_id` ni `segmento_precio_stats` (la función falla al ejecutarse sin ellos). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después de los de `V176` y `V174`, y antes que los de `V172`, `V171` y `V170`.

## `V174` — retiro de `grupo_precio_stats` y `productos.ml_grupo`

`V170` persistía el grupo de precio con el que el ML puntuó (clave de texto armada por el pipeline, sin FK). `V173` lo reemplazó por `segmento_precio_stats` + `productos.ml_segmento_id`, con la población ligada por FK al nodo de `segmento` y escrita en la misma transacción que los productos que la referencian. F3 movió a todos los lectores (filas, detalle, tarjetas, gráfico de historial) al segmento, el pipeline dejó de emitir `grupo`/`gruposStats` y `sp_upsert_run` dejó de escribir `ml_grupo`, así que la migración borra lo que quedó sin lector: la tabla `grupo_precio_stats` (sólo tenía su PK; ninguna función ni vista la usa) y la columna `productos.ml_grupo`.

`R__sp_upsert_run.sql` se editó en su archivo repetible (sin `ml_grupo` ni en el INSERT ni en el `ON CONFLICT`). Las filas sin segmento se puntúan contra `categoria_stats` (la categoría de la fila, `Otros` si no tiene) en vez de contra el grupo `base|género`.

### Rollback

```sql
-- >>> rollback:V174
SET CONSTRAINTS ALL IMMEDIATE;
CREATE TABLE grupo_precio_stats (
    grupo      TEXT             PRIMARY KEY,
    etiqueta   TEXT             NOT NULL,
    n          INTEGER          NOT NULL DEFAULT 0,
    mean       BIGINT           NOT NULL DEFAULT 0,
    median     BIGINT           NOT NULL DEFAULT 0,
    mode       BIGINT           NOT NULL DEFAULT 0,
    std        BIGINT           NOT NULL DEFAULT 0,
    cv         DOUBLE PRECISION NOT NULL DEFAULT 0,
    q1         BIGINT           NOT NULL DEFAULT 0,
    q3         BIGINT           NOT NULL DEFAULT 0,
    iqr        BIGINT           NOT NULL DEFAULT 0,
    mad        BIGINT           NOT NULL DEFAULT 0,
    fence_low  BIGINT           NOT NULL DEFAULT 0,
    fence_high BIGINT           NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ      NOT NULL DEFAULT now()
);
ALTER TABLE productos ADD COLUMN ml_grupo TEXT;
DELETE FROM flyway_schema_history WHERE version = '174';
-- <<< rollback:V174
```

El rollback devuelve la tabla vacía y la columna en `NULL`: los datos de grupo no se recuperan. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V175` y antes que el de `V173`, `V172`, `V171` y `V170`, y el de `V170` vuelve a encontrar la tabla y la columna que borra.

## `V175` — categorías `Corbata` y `Body`

Prendas con sustantivo claro que terminaban en `Otros` porque no había categoría: 73 corbatas y corbatines de Equus y 24 bodys de Kevingston, Batuk, Dexter, Moov, Sporting, Vaypol y Kingofthekongo. `Corbata` suma además los 46 moños de Equus, que estaban en `Enterito`: sin acentos `moño` queda igual que `mono`.

La migración siembra vocabulario: la fila de `categoria` (sin ella `fk_productos_categoria` rechaza el upsert y el síntoma es `"0 nuevos"`) y la de `categoria_rubro`. No mueve productos; la regla vive en `PrendaLider` (ver [`ML_PIPELINE.md`](./ML_PIPELINE.md)).

### Rollback

```sql
-- >>> rollback:V175
SET CONSTRAINTS ALL IMMEDIATE;
UPDATE productos SET categoria = 'Otros', ml_segmento_id = NULL, segmento_id = segmento_asegurar('Otros', sub_categoria, NULL)
 WHERE categoria IN ('Corbata', 'Body');
UPDATE sitio_categoria SET categoria = NULL WHERE categoria IN ('Corbata', 'Body');
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmento WHERE categoria IN ('Corbata', 'Body'));
DELETE FROM segmento WHERE categoria IN ('Corbata', 'Body');
DELETE FROM categoria_stats WHERE categoria IN ('Corbata', 'Body');
DELETE FROM categoria_rubro WHERE categoria IN ('Corbata', 'Body');
DELETE FROM categoria WHERE nombre IN ('Corbata', 'Body');
DELETE FROM flyway_schema_history WHERE version = '175';
-- <<< rollback:V175
```

**El orden es obligatorio** (todas esas tablas tienen FK hacia `categoria` o `segmento`). Las filas vuelven a `Otros`, también los moños que venían de `Enterito`: las reclasifica el próximo scrape con el clasificador anterior. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V176` y antes que el de `V174`.

## `V176` — `tipo_producto` y `productos.tipo_producto_id`

`/api/grupos` agrupaba por similitud de nombres en cada lectura, así que dos tiendas que venden el mismo Kingston NV3 de 1 TB podían caer en grupos distintos y un grupo no tenía nombre, ni se podía contar o unir en SQL. `tipo_producto` persiste esa identidad: una fila por artículo vendible, sea cual sea la tienda. Qué es una clave, qué familias la tienen y cuándo se abstiene el resolutor está en [`GROUPING.md`](./GROUPING.md#tipo-de-producto).

- `tipo_producto(id, categoria, marca, modelo, clave, etiqueta)`: `categoria` es FK a `categoria(nombre)`, así que un typo no crea una entidad en una categoría que no existe. `UNIQUE (categoria, clave)`: la clave es exacta, no hay comparación difusa. `marca` y `modelo` son opcionales (NULL si están en blanco, nunca un centinela); `clave` y `etiqueta` son `NOT NULL` y no pueden ser blancos. 1FN y 3FN: `marca`, `modelo` y `etiqueta` son datos del artículo que la clave identifica, no de otra cosa.
- `productos.tipo_producto_id`: FK a `tipo_producto(id)`. NULL significa "sin entidad": el nombre no declaró una parte obligatoria de la clave de su familia, o la familia no tiene resolutor. Dos ofertas son el mismo artículo exactamente cuando comparten el id. Índice parcial `idx_productos_tipo_producto`.
- `tipo_producto_asegurar(categoria, marca, modelo, clave, etiqueta)` es el get-or-create: devuelve el id de `(categoria, clave)` y crea la fila si falta, con `ON CONFLICT DO NOTHING` y una segunda lectura, así que dos upserts concurrentes de la misma clave convergen en una fila. Una categoría que no existe devuelve NULL en vez de abortar el lote.
- Quién escribe el id: `sp_upsert_run`, con el objeto `tipoProducto` que arma `ProductRepository` desde el resolutor de Java, en la misma transacción que la fila de producto y respetando `bloqueado_por` igual que `segmento_id` (una fila bloqueada conserva su entidad). Una fila cuya clave desaparece vuelve a NULL. `actualizarCategoria`, `actualizarNormalizaciones` y `aplicarReclasificacionAuditada` (los caminos de `renormalizar`, `reclasificar` y el refinado del ML) recalculan el id de las filas que escribieron, dentro de su misma transacción, con `TiposSql.reponerDe`.
- El trigger `trg_productos_tipo_producto` pone `tipo_producto_id` en NULL cuando cambia `categoria` sin que cambie el id (cualquier escritura que no pase por Java): la fila nunca conserva la entidad de una categoría que ya no tiene. No mira `nombre`: el único escritor de `nombre` es `sp_upsert_run`, que recalcula el id con él.
- No hay gemelo SQL del resolutor. El backfill lo calcula Java: `ReposicionDeTipos` recorre por keyset (`url`, lotes de 2000) las filas de las categorías con resolutor, o con entidad, y escribe sólo las que difieren; `web.ReposicionDeTiposAlArrancar` la corre al terminar de arrancar. Es idempotente: la segunda corrida encuentra cada fila ya apuntando a su entidad y no escribe nada.
- Un `INSERT` directo en `productos` (fuera de `sp_upsert_run`) deja `tipo_producto_id` NULL hasta la próxima reposición.

### Rollback

```sql
-- >>> rollback:V176
SET CONSTRAINTS ALL IMMEDIATE;
DROP TRIGGER trg_productos_tipo_producto ON productos;
DROP FUNCTION productos_tipo_producto_invalidar();
ALTER TABLE productos DROP COLUMN tipo_producto_id;
DROP FUNCTION tipo_producto_asegurar(text, text, text, text, text);
DROP TABLE tipo_producto;
DELETE FROM flyway_schema_history WHERE version = '176';
-- <<< rollback:V176
```

Antes de correr el rollback hay que volver a una versión de `R__sp_upsert_run` que no nombre `tipo_producto_id` ni `tipo_producto_asegurar` (la función falla al ejecutarse sin ellos). No depende del contenido de `V175`. Es el bloque más nuevo: en una cadena de rollbacks corre **primero**, antes que el de `V175` y el de `V174`.


---

## `V177` — plataforma Empretienda y seed de Tazas Rayuela

Tazas Rayuela (`tazasrayuela.com.ar`) vende mates, tazas, cerámica y accesorios materos de marca propia sobre Empretienda. `sitio_plataforma_check` suma `empretienda`; la fila de `sitio` fuerza `hogar` y `monomarca`, y la fila `Tazas Rayuela` en `marca` permite el upsert de sus productos. También mapea 16 hojas de la tienda en `sitio_categoria` (categoría y sub); `Escarapelas` y el nodo padre `Productos de madera` quedan sin fila y decide el nombre. La lectura de catálogo y las reglas de stock están en [`ADD_SCRAPER.md`](./ADD_SCRAPER.md#caso-13-sitio-empretienda).

### Rollback

```sql
-- >>> rollback:V177
DELETE FROM sitio s WHERE s.sitio_key = 'tazasrayuela'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM scrape_run_site r WHERE r.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM promo_financiacion f WHERE f.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Tazas Rayuela'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre)
  AND NOT EXISTS (SELECT 1 FROM sitio s WHERE s.sitio_key = 'tazasrayuela');
DO $rollback$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM sitio WHERE plataforma = 'empretienda') THEN
    ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
    ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
        CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                              'monkyforce','maximus','fullh4rd','compragamer',
                              'qloud','oscommerce','inpro','morashop','prestashop',
                              'gamerfactory','ambiancedeco','hadriatica','kevingston','magento','sfcc','odoo'));
  END IF;
END
$rollback$;
DELETE FROM flyway_schema_history WHERE version = '177';
-- <<< rollback:V177
```

Sin referencias, revierte el seed, la marca y el vocabulario; las hojas de `sitio_categoria` caen en cascada con el sitio. Con productos, corridas registradas o promos de financiación conserva el sitio, la marca y `empretienda` en el CHECK para no romper sus FK ni dejar una fila fuera de dominio. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V178` y antes que el de `V176`.

---

## `V178` — subtipos de suplemento del armador

El armador pasa a ofrecer 43 subtipos en 9 grupos. `V178` reemplaza el dominio cerrado de `suplemento_subtipo` (`CHECK` y filas) y vacía `producto_attr_suplemento`, que es dato derivado.

**El vaciado es obligatorio.** La reposición al arrancar (`ReposicionDeAtributos`) sólo calcula las filas activas que **no tienen** fila de atributos; nunca recalcula una existente. Sin el borrado, el catálogo conservaría los subtipos viejos hasta el próximo scrape o renormalización. Con la tabla vacía, el primer arranque después del deploy escribe todas las filas activas y recarga el catálogo. Las inactivas se escriben cuando vuelven.

**`Otros` de rubro `suplementos`.** Esas filas entran en la familia de suplemento sin cambiar de categoría; el resto de `Otros` no tiene atributos.

### Rollback

```sql
-- >>> rollback:V178
DELETE FROM producto_attr_suplemento;
DELETE FROM suplemento_subtipo;
ALTER TABLE suplemento_subtipo DROP CONSTRAINT chk_suplemento_subtipo_nombre_domain;
ALTER TABLE suplemento_subtipo ADD CONSTRAINT chk_suplemento_subtipo_nombre_domain
    CHECK (nombre IN ('Proteína en Polvo', 'Barra Proteica', 'Pancake / Waffle', 'Snack Proteico', 'Creatina', 'BCAA', 'Pre-Workout', 'Gainer', 'Colágeno', 'Quemador', 'Vitamina C', 'Multivitamínico', 'Vitamina D', 'Omega 3', 'Complejo B', 'Zinc', 'Magnesio', 'Mayonesa', 'Ketchup / Salsa', 'Mostaza', 'Maple / Sirope', 'Mermelada / Dulce', 'Miel / Endulzante', 'Postre Proteico', 'Bebida Proteica', 'Infusiones', 'Pasta de Maní', 'Avena / Harina', 'Granola / Cereal', 'Galletas / Tostadas', 'Fideos / Arroz', 'Snack Salado', 'Frutos Secos'));
INSERT INTO suplemento_subtipo (nombre) VALUES ('Proteína en Polvo'), ('Barra Proteica'), ('Pancake / Waffle'), ('Snack Proteico'), ('Creatina'), ('BCAA'), ('Pre-Workout'), ('Gainer'), ('Colágeno'), ('Quemador'), ('Vitamina C'), ('Multivitamínico'), ('Vitamina D'), ('Omega 3'), ('Complejo B'), ('Zinc'), ('Magnesio'), ('Mayonesa'), ('Ketchup / Salsa'), ('Mostaza'), ('Maple / Sirope'), ('Mermelada / Dulce'), ('Miel / Endulzante'), ('Postre Proteico'), ('Bebida Proteica'), ('Infusiones'), ('Pasta de Maní'), ('Avena / Harina'), ('Granola / Cereal'), ('Galletas / Tostadas'), ('Fideos / Arroz'), ('Snack Salado'), ('Frutos Secos');
DELETE FROM flyway_schema_history WHERE version = '178';
-- <<< rollback:V178
```

Antes de correrlo hay que volver a la versión anterior de `TaxonomiaDeSuplementos`: la actual emite nombres que el `CHECK` viejo no tiene. La tabla queda vacía y la reposición de esa versión la recalcula. No depende de `V177` y no borra ninguna tabla, así que el rollback de `V154` sigue corriendo después. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V179`.

---

## `V179` — plataforma `flint`

Flint es Tiendanube, pero su tema reescribe nombres y fotos por JavaScript y necesita `FlintPage` (ver [`SITES.md`](./SITES.md)), así que `sitio_plataforma_check` suma `flint`. El sitio se siembra en `V180`.

### Rollback

```sql
-- >>> rollback:V179
DO $rollback$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM sitio WHERE plataforma = 'flint') THEN
    ALTER TABLE sitio DROP CONSTRAINT sitio_plataforma_check;
    ALTER TABLE sitio ADD CONSTRAINT sitio_plataforma_check
        CHECK (plataforma IN ('tiendanube','shopify','vtex','vaypol','woocommerce',
                              'monkyforce','maximus','fullh4rd','compragamer',
                              'qloud','oscommerce','inpro','morashop','prestashop',
                              'gamerfactory','ambiancedeco','hadriatica','kevingston','magento','sfcc','odoo',
                              'empretienda'));
  END IF;
END
$rollback$;
DELETE FROM flyway_schema_history WHERE version = '179';
-- <<< rollback:V179
```

Si queda una fila con plataforma `flint` (el rollback de `V180` la conserva cuando tiene historia), el CHECK no se angosta. En una cadena de rollbacks corre después del de `V180` y antes que el de `V178`.

---

## `V180` — seed de Flint y ENA

Flint (`flint.com.ar`) y ENA (`enasport.com`, Shopify) venden su propia marca de suplementos, así que las dos son `monomarca`. ENA lleva como `nombre` la grafía que ya existe en `marca` desde `V21` y que `SupplementCombo` tiene entre las preferidas; `Flint` es una fila nueva.
`rubro_por_defecto = 'suplementos'` y no `rubro_forzado`: ENA también vende calzas, shorts, remeras y tops, que van a `indumentaria` por su categoría, y los combos sin sustantivo ("Combo Elite") quedan en `Otros` dentro de `suplementos`.

### Rollback

```sql
-- >>> rollback:V180
DELETE FROM sitio s WHERE s.sitio_key IN ('flint', 'ena')
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM scrape_run_site r WHERE r.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM promo_financiacion f WHERE f.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Flint'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre)
  AND NOT EXISTS (SELECT 1 FROM sitio s WHERE s.sitio_key = 'flint');
DELETE FROM flyway_schema_history WHERE version = '180';
-- <<< rollback:V180
```

Un sitio con productos, corridas o promos se conserva junto con su marca. La fila `ENA` de `marca` no se toca: es de `V21`. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V181` y antes que el de `V179`.

---

## `V181` — seed de Lufit

Lufit (`lufit.com.ar`) es ropa de gym de mujer, marca propia, sobre Tiendanube: sólo seed, igual que Ayrun (`V98`). El tag `gymrat` y el género no son dato de la base: salen de `SiteClassification.GYM_SITIOS` y `NormalizerService.GENERO_FIJO_POR_SITIO` (`lufit` → `mujer`).

### Rollback

```sql
-- >>> rollback:V181
DELETE FROM sitio s WHERE s.sitio_key = 'lufit'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM scrape_run_site r WHERE r.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM promo_financiacion f WHERE f.sitio_key = s.sitio_key);
DELETE FROM marca m WHERE m.nombre = 'Lufit'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.marca = m.nombre)
  AND NOT EXISTS (SELECT 1 FROM sitio s WHERE s.sitio_key = 'lufit');
DELETE FROM flyway_schema_history WHERE version = '181';
-- <<< rollback:V181
```

Un sitio con productos, corridas o promos se conserva junto con su marca. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V182` y antes que el de `V180`.

---

## `V182` — seed de Blinktrash, marcas de juguetes y `Model Kit`

Blinktrash (`blinktrashh.com.ar`, con doble `h`) vende figuras, model kits, Playmobil, autos a escala y TCG de muchas marcas sobre Tiendanube: `rubro_por_defecto = 'juguetes'`, sin `monomarca`. Las 18 marcas van con `BrandExtractor.MARCAS_DE_JUGUETES` (FK de `productos.marca`) y la sub `Model Kit` con `FiguraColeccionableSubcategoryResolver`.

### Rollback

```sql
-- >>> rollback:V182
UPDATE productos SET sub_categoria = NULL WHERE categoria = 'Figura Coleccionable' AND sub_categoria = 'Model Kit';
DELETE FROM sub_categoria_chip WHERE categoria = 'Figura Coleccionable' AND sub_categoria = 'Model Kit';
DELETE FROM sub_categoria s WHERE s.nombre = 'Model Kit'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
  AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
  AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre)
  AND NOT EXISTS (SELECT 1 FROM categoria_rubro r WHERE r.sub_categoria = s.nombre);
UPDATE productos SET marca = NULL WHERE marca IN ('Playmobil', 'Blokees', 'McFarlane', 'Jada', 'Hot Toys', 'Iron Studios', 'Mezco', 'Jazwares', 'Kotobukiya', 'Kaiyodo', 'Joytoy', 'Kenner', 'Sideshow', 'Max Factory', 'Ultra Pro', 'Dragon Shield', 'Devir', 'Konami');
DELETE FROM marca WHERE nombre IN ('Playmobil', 'Blokees', 'McFarlane', 'Jada', 'Hot Toys', 'Iron Studios', 'Mezco', 'Jazwares', 'Kotobukiya', 'Kaiyodo', 'Joytoy', 'Kenner', 'Sideshow', 'Max Factory', 'Ultra Pro', 'Dragon Shield', 'Devir', 'Konami');
DELETE FROM sitio s WHERE s.sitio_key = 'blinktrash'
  AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM scrape_run_site r WHERE r.sitio_key = s.sitio_key)
  AND NOT EXISTS (SELECT 1 FROM promo_financiacion f WHERE f.sitio_key = s.sitio_key);
DELETE FROM flyway_schema_history WHERE version = '182';
-- <<< rollback:V182
```

Un sitio con productos, corridas o promos se conserva. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V183` y antes que el de `V181`.

---

## `V183` — `sitio.creado_en`

`GET /api/sitios` marca `nuevo` en los sitios agregados al scraper que todavía no se scrapearon. "Nunca scrapeado" sólo no alcanza: una primera corrida sobre tres sitios dejaría a todos los demás como nuevos. Por eso `ScrapeRunRepository.sitiosNuevos()` pide las tres cosas: `creado_en` posterior a la primera corrida `COMPLETED`, ninguna fila `DONE` en `scrape_run_site` y ningún producto. En una instalación nueva no hay corrida completa y la lista sale vacía.

Las filas que ya existían toman el `started_at` de la primera corrida que las incluyó; las que nunca corrieron quedan con la fecha de la migración.

### Rollback

```sql
-- >>> rollback:V183
ALTER TABLE sitio DROP COLUMN creado_en;
DELETE FROM flyway_schema_history WHERE version = '183';
-- <<< rollback:V183
```

Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V184` y antes que el de `V182`.

---

## `V184` — muebles de interior y de exterior

Los muebles de exterior vivían en `Silla`, `Mesa` y `Sillón` junto a los de interior, y 321 de 537 filas lo decían sólo en la ruta del sitio. `AmbienteDeMuebles` corta después de `CorteDeCategoria`, con la categoría, la sub, el nombre y la ruta de la hoja:

| Señal | Regla |
|---|---|
| Ruta | Los niveles **debajo** de la raíz (`Jardín` y `Exterior` sí cuentan como raíz). Una ruta de exterior gana siempre |
| Nombre fuerte | `exterior`, `outdoor`, `jardín`, `camping`, `playa`, `patio` |
| Nombre débil | `rattan`, `plegable`, `director`, `hamaca`… y las subs de exterior del resolver: sólo sin ruta de interior |

`Juego de Comedor` sale de `Mesa`; las banquetas de interior van a `Silla`/`Banqueta y Taburete`; los bancos de trabajo a `Caja de Herramientas` y los bancos escalera a `Escalera`. `Mueble de Exterior` se queda con bancos, barras y el resto de exterior. Las sillas `oficina` y `gamer` no se tocan. `CategoriasPartidas.volveriaAlOrigen` impide que el ML deshaga el corte. La migración **sólo siembra vocabulario**.

### Rollback

```sql
-- >>> rollback:V184
UPDATE productos p SET categoria = m.origen, sub_categoria = m.sub, rubro = 'hogar'
  FROM (VALUES ('Mesa de Exterior', 'Mesa', 'Mesa Plegable y de Exterior'), ('Silla de Exterior', 'Silla', 'exterior'),
               ('Sillón de Exterior', 'Sillón', 'Sillón de Exterior'), ('Juego de Jardín', 'Mueble de Exterior', NULL),
               ('Juego de Comedor', 'Mesa', 'Juego de Comedor')) AS m(destino, origen, sub)
 WHERE p.categoria = m.destino;
UPDATE productos SET sub_categoria = 'comedor' WHERE categoria = 'Silla' AND sub_categoria = 'Banqueta y Taburete';
UPDATE sitio_categoria s SET categoria = m.origen
  FROM (VALUES ('Mesa de Exterior', 'Mesa'), ('Silla de Exterior', 'Silla'), ('Sillón de Exterior', 'Sillón'),
               ('Juego de Jardín', 'Mueble de Exterior'), ('Juego de Comedor', 'Mesa')) AS m(destino, origen)
 WHERE s.categoria = m.destino;
UPDATE categoria_dismiss d SET categoria = m.origen
  FROM (VALUES ('Mesa de Exterior', 'Mesa'), ('Silla de Exterior', 'Silla'), ('Sillón de Exterior', 'Sillón'),
               ('Juego de Jardín', 'Mueble de Exterior'), ('Juego de Comedor', 'Mesa')) AS m(destino, origen)
 WHERE d.categoria = m.destino;
UPDATE saved_outfit_item i SET categoria = m.origen
  FROM (VALUES ('Mesa de Exterior', 'Mesa'), ('Silla de Exterior', 'Silla'), ('Sillón de Exterior', 'Sillón'),
               ('Juego de Jardín', 'Mueble de Exterior'), ('Juego de Comedor', 'Mesa')) AS m(destino, origen)
 WHERE i.categoria = m.destino;
CREATE TEMP TABLE segmentos_v184 ON COMMIT DROP AS
SELECT id, padre_id FROM segmento
 WHERE categoria = ANY (string_to_array('Mesa de Exterior;Silla de Exterior;Sillón de Exterior;Juego de Jardín;Juego de Comedor', ';'))
    OR sub = 'Banqueta y Taburete';
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v184);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v184);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v184);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v184 WHERE padre_id IS NOT NULL);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v184);
DELETE FROM tipo_producto
 WHERE categoria = ANY (string_to_array('Mesa de Exterior;Silla de Exterior;Sillón de Exterior;Juego de Jardín;Juego de Comedor', ';'));
DELETE FROM categoria_stats
 WHERE categoria = ANY (string_to_array('Mesa de Exterior;Silla de Exterior;Sillón de Exterior;Juego de Jardín;Juego de Comedor', ';'));
DELETE FROM sub_categoria_chip
 WHERE categoria = 'Juego de Jardín' OR (categoria = 'Silla' AND sub_categoria IN ('Banqueta y Taburete', 'infantil'));
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden) VALUES
    ('Mesa', 'Juego de Comedor', 'Juego de Comedor', 1),
    ('Mesa', 'Mesa Plegable y de Exterior', 'Mesa Plegable y de Exterior', 3),
    ('Sillón', 'Sillón de Exterior', 'Sillón de Exterior', 3)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
DELETE FROM categoria_rubro
 WHERE categoria = ANY (string_to_array('Mesa de Exterior;Silla de Exterior;Sillón de Exterior;Juego de Jardín;Juego de Comedor', ';'))
    OR (categoria = 'Silla' AND sub_categoria = 'Banqueta y Taburete');
DELETE FROM categoria
 WHERE nombre = ANY (string_to_array('Mesa de Exterior;Silla de Exterior;Sillón de Exterior;Juego de Jardín;Juego de Comedor', ';'));
DELETE FROM sub_categoria s
 WHERE s.nombre = ANY (string_to_array('Comedor;Living;Bistró;Banqueta y Taburete', ';'))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM segmento g WHERE g.sub = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '184';
-- <<< rollback:V184
```

Las filas vuelven a su categoría anterior con la sub de exterior vieja; las que venían de `Mueble de Exterior` y eran sillas, sillones o mesas vuelven a `Silla`, `Sillón` o `Mesa`, y las banquetas quedan en `Silla`: el origen exacto de cada fila no se guarda y lo repone un `renormalizar` con el código anterior. Se borran los segmentos, las estadísticas y los tipos de producto de las categorías nuevas (se recalculan). Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V185` y antes que el de `V183`.

---

## `V185` — `Mueble` partido

`Mueble` juntaba cocina, racks de TV, mesas de luz, cómodas, bibliotecas, vajilleros y zapateros, y la tarjeta de `/picks` los comparaba entre sí. `UbicacionDeMuebles` corrige filas mal puestas (roperos, mesadas, camas, butacas de auto…) antes del resolver de subs, y `CorteDeCategoria` parte `Mueble` por sub. `Mueble` queda con el resto. La migración **sólo siembra vocabulario**.

### Rollback

```sql
-- >>> rollback:V185
UPDATE productos SET categoria = 'Mesa', rubro = 'hogar' WHERE categoria = 'Mueble de Cocina' AND sub_categoria = 'Mesada';
UPDATE productos p SET categoria = 'Mueble', sub_categoria = coalesce(m.sub, p.sub_categoria), rubro = 'hogar'
  FROM (VALUES ('Mueble de Cocina', NULL), ('Rack de TV', 'Rack de TV'), ('Mesa de Luz', 'Mesa de Luz'),
               ('Cómoda y Chifonier', 'Cómoda y Cajonera'), ('Biblioteca', 'Biblioteca'), ('Vajillero y Aparador', 'Aparador'),
               ('Zapatero', 'Zapatero')) AS m(destino, sub)
 WHERE p.categoria = m.destino;
UPDATE sitio_categoria SET categoria = 'Mueble'
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
UPDATE categoria_dismiss SET categoria = 'Mueble'
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
UPDATE saved_outfit_item SET categoria = 'Mueble'
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
CREATE TEMP TABLE segmentos_v185 ON COMMIT DROP AS
SELECT id, padre_id FROM segmento
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v185);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v185);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v185);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v185 WHERE padre_id IS NOT NULL);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v185);
DELETE FROM tipo_producto
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
DELETE FROM categoria_stats
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
DELETE FROM sub_categoria_chip WHERE categoria = 'Mueble de Cocina';
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
SELECT 'Mueble', s.sub, s.sub, s.orden
  FROM unnest(string_to_array(
      'Alacena;Aparador;Bajo Mesada;Biblioteca;Chifonier;Cocina Modular;Cómoda y Cajonera;Despensero;Mesa de Luz;Portahorno;Rack de TV;Vajillero;Zapatero', ';'))
       WITH ORDINALITY AS s (sub, orden)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden) VALUES ('Mesa', 'Mesada', 'Mesada', 5)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
DELETE FROM categoria_rubro
 WHERE categoria = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
DELETE FROM categoria
 WHERE nombre = ANY (string_to_array('Mueble de Cocina;Rack de TV;Mesa de Luz;Cómoda y Chifonier;Biblioteca;Vajillero y Aparador;Zapatero', ';'));
DELETE FROM flyway_schema_history WHERE version = '185';
-- <<< rollback:V185
```

Las filas de las siete categorías vuelven a `Mueble` con su sub (las mesadas a `Mesa`). Las reubicadas en otras categorías no guardan el origen y las repone un `renormalizar` con el código anterior. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V186` y antes que el de `V184`.

---

## `V186` — electrodomésticos partidos

`Pequeño Electrodoméstico`, `Cocina y Horno`, `Heladera`, `Lavarropas` y `Campana y Extractor` juntaban productos distintos. `CorteDeElectro` corre después de `CorteDeCategoria` y decide por la sub del resolver y el nombre; la categoría original queda con el resto. `Cuidado Personal` va a `belleza`, el resto a `electrodomesticos`. `Freezer`, `Cava y Exhibidora`, `Secarropas` y `Lavavajillas` conservan los atributos tipados de su familia. La migración **sólo siembra vocabulario**.

### Rollback

```sql
-- >>> rollback:V186
UPDATE productos p SET categoria = m.origen, sub_categoria = CASE WHEN m.conserva THEN p.sub_categoria ELSE m.sub END,
       rubro = 'electrodomesticos'
  FROM (VALUES ('Cafetera', 'Pequeño Electrodoméstico', 'Cafetera', false),
               ('Licuadora y Procesadora', 'Pequeño Electrodoméstico', 'Licuadora y Exprimidor', false),
               ('Batidora y Mixer', 'Pequeño Electrodoméstico', 'Batidora y Mixer', false),
               ('Freidora de Aire', 'Pequeño Electrodoméstico', 'Freidora', false),
               ('Pava Eléctrica', 'Pequeño Electrodoméstico', 'Pava Eléctrica', false),
               ('Tostadora y Sandwichera', 'Pequeño Electrodoméstico', 'Tostadora y Sandwichera', false),
               ('Cuidado Personal', 'Pequeño Electrodoméstico', NULL, true),
               ('Plancha y Costura', 'Pequeño Electrodoméstico', 'Plancha de Ropa', false),
               ('Balanza', 'Pequeño Electrodoméstico', NULL, false),
               ('Cocina', 'Cocina y Horno', 'Cocina', false), ('Horno', 'Cocina y Horno', 'Horno', false),
               ('Anafe', 'Cocina y Horno', 'Anafe', false), ('Microondas', 'Cocina y Horno', 'Microondas', false),
               ('Freezer', 'Heladera', 'Freezer', false), ('Cava y Exhibidora', 'Heladera', NULL, true),
               ('Secarropas', 'Lavarropas', 'Secarropas', false), ('Lavavajillas', 'Lavarropas', 'Lavavajillas', false),
               ('Campana', 'Campana y Extractor', NULL, false), ('Purificador de Cocina', 'Campana y Extractor', NULL, false),
               ('Extractor', 'Campana y Extractor', NULL, false)) AS m(destino, origen, sub, conserva)
 WHERE p.categoria = m.destino;
UPDATE productos SET sub_categoria = 'Lavarropas' WHERE categoria = 'Lavarropas' AND sub_categoria = 'Lavasecarropas';
UPDATE productos SET sub_categoria = NULL
 WHERE categoria = 'Calefactor' AND sub_categoria = ANY (string_to_array('Salamandra y Leña;Hogar a Gas;Tiro Natural;Toallero;Eléctrico', ';'));
UPDATE sitio_categoria d SET categoria = m.origen
  FROM (VALUES ('Cafetera', 'Pequeño Electrodoméstico', 'Cafetera', false),
               ('Licuadora y Procesadora', 'Pequeño Electrodoméstico', 'Licuadora y Exprimidor', false),
               ('Batidora y Mixer', 'Pequeño Electrodoméstico', 'Batidora y Mixer', false),
               ('Freidora de Aire', 'Pequeño Electrodoméstico', 'Freidora', false),
               ('Pava Eléctrica', 'Pequeño Electrodoméstico', 'Pava Eléctrica', false),
               ('Tostadora y Sandwichera', 'Pequeño Electrodoméstico', 'Tostadora y Sandwichera', false),
               ('Cuidado Personal', 'Pequeño Electrodoméstico', NULL, true),
               ('Plancha y Costura', 'Pequeño Electrodoméstico', 'Plancha de Ropa', false),
               ('Balanza', 'Pequeño Electrodoméstico', NULL, false),
               ('Cocina', 'Cocina y Horno', 'Cocina', false), ('Horno', 'Cocina y Horno', 'Horno', false),
               ('Anafe', 'Cocina y Horno', 'Anafe', false), ('Microondas', 'Cocina y Horno', 'Microondas', false),
               ('Freezer', 'Heladera', 'Freezer', false), ('Cava y Exhibidora', 'Heladera', NULL, true),
               ('Secarropas', 'Lavarropas', 'Secarropas', false), ('Lavavajillas', 'Lavarropas', 'Lavavajillas', false),
               ('Campana', 'Campana y Extractor', NULL, false), ('Purificador de Cocina', 'Campana y Extractor', NULL, false),
               ('Extractor', 'Campana y Extractor', NULL, false)) AS m(destino, origen, sub, conserva)
 WHERE d.categoria = m.destino;
UPDATE categoria_dismiss d SET categoria = m.origen
  FROM (VALUES ('Cafetera', 'Pequeño Electrodoméstico', 'Cafetera', false),
               ('Licuadora y Procesadora', 'Pequeño Electrodoméstico', 'Licuadora y Exprimidor', false),
               ('Batidora y Mixer', 'Pequeño Electrodoméstico', 'Batidora y Mixer', false),
               ('Freidora de Aire', 'Pequeño Electrodoméstico', 'Freidora', false),
               ('Pava Eléctrica', 'Pequeño Electrodoméstico', 'Pava Eléctrica', false),
               ('Tostadora y Sandwichera', 'Pequeño Electrodoméstico', 'Tostadora y Sandwichera', false),
               ('Cuidado Personal', 'Pequeño Electrodoméstico', NULL, true),
               ('Plancha y Costura', 'Pequeño Electrodoméstico', 'Plancha de Ropa', false),
               ('Balanza', 'Pequeño Electrodoméstico', NULL, false),
               ('Cocina', 'Cocina y Horno', 'Cocina', false), ('Horno', 'Cocina y Horno', 'Horno', false),
               ('Anafe', 'Cocina y Horno', 'Anafe', false), ('Microondas', 'Cocina y Horno', 'Microondas', false),
               ('Freezer', 'Heladera', 'Freezer', false), ('Cava y Exhibidora', 'Heladera', NULL, true),
               ('Secarropas', 'Lavarropas', 'Secarropas', false), ('Lavavajillas', 'Lavarropas', 'Lavavajillas', false),
               ('Campana', 'Campana y Extractor', NULL, false), ('Purificador de Cocina', 'Campana y Extractor', NULL, false),
               ('Extractor', 'Campana y Extractor', NULL, false)) AS m(destino, origen, sub, conserva)
 WHERE d.categoria = m.destino;
UPDATE saved_outfit_item d SET categoria = m.origen
  FROM (VALUES ('Cafetera', 'Pequeño Electrodoméstico', 'Cafetera', false),
               ('Licuadora y Procesadora', 'Pequeño Electrodoméstico', 'Licuadora y Exprimidor', false),
               ('Batidora y Mixer', 'Pequeño Electrodoméstico', 'Batidora y Mixer', false),
               ('Freidora de Aire', 'Pequeño Electrodoméstico', 'Freidora', false),
               ('Pava Eléctrica', 'Pequeño Electrodoméstico', 'Pava Eléctrica', false),
               ('Tostadora y Sandwichera', 'Pequeño Electrodoméstico', 'Tostadora y Sandwichera', false),
               ('Cuidado Personal', 'Pequeño Electrodoméstico', NULL, true),
               ('Plancha y Costura', 'Pequeño Electrodoméstico', 'Plancha de Ropa', false),
               ('Balanza', 'Pequeño Electrodoméstico', NULL, false),
               ('Cocina', 'Cocina y Horno', 'Cocina', false), ('Horno', 'Cocina y Horno', 'Horno', false),
               ('Anafe', 'Cocina y Horno', 'Anafe', false), ('Microondas', 'Cocina y Horno', 'Microondas', false),
               ('Freezer', 'Heladera', 'Freezer', false), ('Cava y Exhibidora', 'Heladera', NULL, true),
               ('Secarropas', 'Lavarropas', 'Secarropas', false), ('Lavavajillas', 'Lavarropas', 'Lavavajillas', false),
               ('Campana', 'Campana y Extractor', NULL, false), ('Purificador de Cocina', 'Campana y Extractor', NULL, false),
               ('Extractor', 'Campana y Extractor', NULL, false)) AS m(destino, origen, sub, conserva)
 WHERE d.categoria = m.destino;
CREATE TEMP TABLE segmentos_v186 ON COMMIT DROP AS
SELECT id, padre_id FROM segmento
 WHERE categoria = ANY (string_to_array('Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;Purificador de Cocina;Extractor', ';'))
    OR (categoria = 'Lavarropas' AND sub = 'Lavasecarropas')
    OR (categoria = 'Calefactor' AND sub = ANY (string_to_array('Salamandra y Leña;Hogar a Gas;Tiro Natural;Toallero;Eléctrico', ';')));
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v186);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v186);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v186);
DELETE FROM segmento WHERE padre_id IN (SELECT id FROM segmentos_v186);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v186 WHERE padre_id IS NOT NULL);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v186);
DELETE FROM tipo_producto
 WHERE categoria = ANY (string_to_array('Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;Purificador de Cocina;Extractor', ';'));
DELETE FROM categoria_stats
 WHERE categoria = ANY (string_to_array('Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;Purificador de Cocina;Extractor', ';'));
DELETE FROM sub_categoria_chip
 WHERE categoria = ANY (string_to_array('Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;Purificador de Cocina;Extractor', ';'))
    OR categoria = 'Lavarropas'
    OR (categoria = 'Calefactor' AND sub_categoria = ANY (string_to_array('Salamandra y Leña;Hogar a Gas;Tiro Natural;Toallero;Eléctrico', ';')));
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
SELECT 'Pequeño Electrodoméstico', s.sub, s.sub, s.orden + 1 FROM unnest(string_to_array('Afeitadora y Cortadora;Batidora y Mixer;Cafetera;Depiladora;Freidora;Licuadora y Exprimidor;Pava Eléctrica;Plancha de Ropa;Planchita y Rizador;Procesadora;Secador de Pelo;Tostadora y Sandwichera', ';')) WITH ORDINALITY AS s (sub, orden)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
SELECT 'Cocina y Horno', s.sub, s.sub, s.orden + 0 FROM unnest(string_to_array('Cocina;Horno;Microondas;Anafe', ';')) WITH ORDINALITY AS s (sub, orden)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
SELECT 'Heladera', s.sub, s.sub, s.orden + 0 FROM unnest(string_to_array('Heladera;Freezer;Cava;Exhibidora', ';')) WITH ORDINALITY AS s (sub, orden)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
SELECT 'Lavarropas', s.sub, s.sub, s.orden + 0 FROM unnest(string_to_array('Lavarropas;Lavavajillas;Secarropas', ';')) WITH ORDINALITY AS s (sub, orden)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
DELETE FROM categoria_rubro
 WHERE categoria = ANY (string_to_array('Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;Purificador de Cocina;Extractor', ';'));
DELETE FROM categoria
 WHERE nombre = ANY (string_to_array('Cafetera;Licuadora y Procesadora;Batidora y Mixer;Freidora de Aire;Pava Eléctrica;Tostadora y Sandwichera;Cuidado Personal;Plancha y Costura;Balanza;Cocina;Horno;Anafe;Microondas;Freezer;Cava y Exhibidora;Secarropas;Lavavajillas;Campana;Purificador de Cocina;Extractor', ';'));
DELETE FROM sub_categoria s
 WHERE s.nombre = ANY (string_to_array('Express;Cápsulas;Filtro;Molinillo;Espumador;Licuadora;Exprimidor y Juguera;Picadora;Batidora de Mano;Batidora de Pie;Mixer;Tostadora;Sandwichera;Waflera;Máquina de Coser;Personal;Comercial;Lavasecarropas;Salamandra y Leña;Hogar a Gas;Tiro Natural;Toallero', ';'))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip c WHERE c.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM segmento g WHERE g.sub = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '186';
-- <<< rollback:V186
```

Las filas de las categorías nuevas vuelven a su categoría anterior con la sub que la representa. Las reubicadas en `Repuesto de Electrodoméstico`, `Bazar`, `Conservadora` o `Accesorio de Pileta` no guardan el origen y las repone un `renormalizar` con el código anterior. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V187` y antes que el de `V185`.

---

## `V187` — obra y auto

`Iluminación` se parte en `Lámpara y Aplique`, `Lamparita`, `Reflector`, `Iluminación de Exterior` y `Tira LED y Accesorio de Iluminación`; `Accesorio de Auto` pierde `Neumático`. `Accesorio de Pintura`, `Sanitario` y `Artículo de Camping` suman subs. Las filas mal ubicadas de batería, pintura, vinilo y herramientas las mueve `ReubicacionPorNombre`. La migración **sólo siembra vocabulario**.

### Rollback

```sql
-- >>> rollback:V187
UPDATE productos p SET categoria = m.origen,
       sub_categoria = CASE p.categoria WHEN 'Lamparita' THEN 'Lamparita' WHEN 'Reflector' THEN 'Reflector'
                                        WHEN 'Neumático' THEN 'Neumático y Rueda' ELSE p.sub_categoria END,
       rubro = CASE m.origen WHEN 'Accesorio de Auto' THEN 'hogar' ELSE p.rubro END
  FROM (VALUES ('Lámpara y Aplique', 'Iluminación'), ('Lamparita', 'Iluminación'), ('Reflector', 'Iluminación'),
               ('Iluminación de Exterior', 'Iluminación'), ('Tira LED y Accesorio de Iluminación', 'Iluminación'),
               ('Neumático', 'Accesorio de Auto')) AS m(destino, origen)
 WHERE p.categoria = m.destino;
UPDATE productos SET sub_categoria = CASE sub_categoria WHEN 'Tira' THEN 'Tira LED' WHEN 'Estaca' THEN 'Farol y Estaca'
                                                        WHEN 'Farol' THEN 'Farol y Estaca' WHEN 'Tortuga' THEN 'Aplique'
                                                        WHEN 'Solar' THEN NULL WHEN 'Fuente y Driver' THEN NULL WHEN 'Riel' THEN NULL
                                                        ELSE sub_categoria END
 WHERE categoria = 'Iluminación';
UPDATE productos SET sub_categoria = NULL
 WHERE categoria = ANY (string_to_array('Accesorio de Pintura;Sanitario;Artículo de Camping', ';'));
UPDATE sitio_categoria d SET categoria = m.origen
  FROM (VALUES ('Lámpara y Aplique', 'Iluminación'), ('Lamparita', 'Iluminación'), ('Reflector', 'Iluminación'),
               ('Iluminación de Exterior', 'Iluminación'), ('Tira LED y Accesorio de Iluminación', 'Iluminación'),
               ('Neumático', 'Accesorio de Auto')) AS m(destino, origen)
 WHERE d.categoria = m.destino;
UPDATE categoria_dismiss d SET categoria = m.origen
  FROM (VALUES ('Lámpara y Aplique', 'Iluminación'), ('Lamparita', 'Iluminación'), ('Reflector', 'Iluminación'),
               ('Iluminación de Exterior', 'Iluminación'), ('Tira LED y Accesorio de Iluminación', 'Iluminación'),
               ('Neumático', 'Accesorio de Auto')) AS m(destino, origen)
 WHERE d.categoria = m.destino;
UPDATE saved_outfit_item d SET categoria = m.origen
  FROM (VALUES ('Lámpara y Aplique', 'Iluminación'), ('Lamparita', 'Iluminación'), ('Reflector', 'Iluminación'),
               ('Iluminación de Exterior', 'Iluminación'), ('Tira LED y Accesorio de Iluminación', 'Iluminación'),
               ('Neumático', 'Accesorio de Auto')) AS m(destino, origen)
 WHERE d.categoria = m.destino;
CREATE TEMP TABLE segmentos_v187 ON COMMIT DROP AS
SELECT id, padre_id FROM segmento
 WHERE categoria = ANY (string_to_array('Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';'))
    OR categoria = ANY (string_to_array('Accesorio de Pintura;Sanitario;Artículo de Camping', ';')) AND sub <> '';
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v187);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v187);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v187);
DELETE FROM segmento WHERE padre_id IN (SELECT id FROM segmentos_v187);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v187 WHERE padre_id IS NOT NULL);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v187);
DELETE FROM tipo_producto
 WHERE categoria = ANY (string_to_array('Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';'));
DELETE FROM categoria_stats
 WHERE categoria = ANY (string_to_array('Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';'));
DELETE FROM sub_categoria_chip
 WHERE categoria = ANY (string_to_array('Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';'))
    OR categoria = ANY (string_to_array('Accesorio de Pintura;Sanitario;Artículo de Camping', ';'));
INSERT INTO sub_categoria_chip (categoria, sub_categoria, etiqueta, orden)
SELECT 'Iluminación', s.sub, s.sub, s.orden
  FROM unnest(string_to_array('Aplique;Colgante;Farol y Estaca;Guirnalda;Lamparita;Lámpara de Pie;Luz de Emergencia;Panel y Listón;Plafón;Portalámpara;Reflector;Spot;Tira LED;Velador', ';'))
       WITH ORDINALITY AS s (sub, orden)
ON CONFLICT (categoria, sub_categoria) DO NOTHING;
DELETE FROM categoria_rubro
 WHERE categoria = ANY (string_to_array('Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';'));
DELETE FROM categoria
 WHERE nombre = ANY (string_to_array('Lámpara y Aplique;Lamparita;Reflector;Iluminación de Exterior;Tira LED y Accesorio de Iluminación;Neumático', ';'));
DELETE FROM sub_categoria s
 WHERE s.nombre = ANY (string_to_array('Estaca;Farol;Solar;Tortuga;Tira;Fuente y Driver;Riel;Cubierta;Cámara;Llanta y Rueda;Pincel y Pinceleta;Rodillo;Bandeja y Kit;Cinta y Protección;Stencil;Inodoro y Bidet;Lavatorio;Asiento y Tapa;Repuesto de Depósito;Válvula y Cabezal;Linterna;Colchón y Colchoneta;Cocina de Camping;Hamaca;Pesca;Herramienta', ';'))
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip c WHERE c.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM segmento g WHERE g.sub = s.nombre);
DELETE FROM flyway_schema_history WHERE version = '187';
-- <<< rollback:V187
```

Las categorías nuevas vuelven a su categoría anterior. Las filas reubicadas a categorías que ya existían (`Llave de Luz`, `Pintura`, `Lija`, `Cuidado Personal`…) no guardan el origen y las repone un `renormalizar` con el código anterior. Ya no es el bloque más nuevo: en una cadena de rollbacks corre después del de `V188` y antes que el de `V186`.

---

## `V188` — hojas de `Otros`

Mapea hojas homogéneas de Easy, Oncity, Cetrogar y Naldo y crea `Higiene Personal`, `Seguridad del Hogar`, `Soga y Cadena`, `Burlete` y `Rejilla y Desagüe`. Las hojas mezcladas las resuelve `RescateDeOtros` por ruta y nombre, sólo sobre filas en `Otros`. La migración no toca `productos`.

### Rollback

```sql
-- >>> rollback:V188
UPDATE sitio_categoria s SET categoria = NULLIF(f.antes, ''), sub_categoria = NULL
  FROM (SELECT split_part(h, '|', 1) AS sitio_key, split_part(h, '|', 2)::int AS origen_id, split_part(h, '|', 3) AS antes
          FROM unnest(string_to_array('easy|397|;easy|522|;easy|524|;easy|479|;easy|115|;easy|426|;easy|490|;easy|504|;easy|537|;easy|497|;easy|531|;easy|481|;'
                                      || 'easy|525|;easy|398|;easy|570|;easy|356|;easy|590|;easy|48|;easy|464|;easy|422|;oncity|210|;oncity|401|;oncity|404|;'
                                      || 'oncity|373|;oncity|339|;oncity|342|;oncity|352|;oncity|371|;oncity|389|;oncity|388|;oncity|589|;oncity|230|;oncity|236|;'
                                      || 'oncity|243|;oncity|229|;oncity|324|;oncity|552|;oncity|288|;oncity|80|;oncity|79|;cetrogar|91|;cetrogar|165|;'
                                      || 'cetrogar|205|;naldo|32|;naldo|78|;naldo|900035|;oncity|208|Otros;oncity|209|Otros;oncity|195|Otros;oncity|164|Otros', ';')) AS h) AS f
 WHERE s.sitio_key = f.sitio_key AND s.origen_id = f.origen_id;
UPDATE productos SET categoria = 'Otros', sub_categoria = NULL, rubro = CASE categoria WHEN 'Higiene Personal' THEN 'hogar' ELSE rubro END
 WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
UPDATE sitio_categoria SET categoria = 'Otros' WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
UPDATE categoria_dismiss SET categoria = 'Otros' WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
UPDATE saved_outfit_item SET categoria = 'Otros' WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
CREATE TEMP TABLE segmentos_v188 ON COMMIT DROP AS
SELECT id, padre_id FROM segmento
 WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v188);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v188);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v188);
DELETE FROM segmento WHERE padre_id IN (SELECT id FROM segmentos_v188);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v188);
DELETE FROM tipo_producto
 WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
DELETE FROM categoria_stats
 WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
DELETE FROM categoria_rubro
 WHERE categoria = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
DELETE FROM categoria
 WHERE nombre = ANY (string_to_array('Higiene Personal;Seguridad del Hogar;Soga y Cadena;Burlete;Rejilla y Desagüe', ';'));
DELETE FROM flyway_schema_history WHERE version = '188';
-- <<< rollback:V188
```

Las filas de las categorías nuevas vuelven a `Otros`. Las movidas a categorías que ya existían no guardan el origen y las repone un `renormalizar` con el código anterior. En una cadena de rollbacks corre después del de `V189` y antes que el de `V187`.

---

## `V189` — `Bebida` y `Patineta y Skate`

`Bebida` (`suplementos`) es lo listo para tomar, en lata o botella: `BebidaReglas` pide un tipo de bebida y un volumen en ml. Lo que viene en polvo sigue en su categoría de suplemento. `Patineta y Skate` (`deporte`) sale de `Monopatín`, `Otros` y `Juguete`; el hoverboard eléctrico sigue en `Monopatín` y el skate de dedo en `Juguete`. La migración no toca `productos`: las filas se mueven en el próximo scrape o `renormalizar`.

### Rollback

```sql
-- >>> rollback:V189
UPDATE productos SET categoria = CASE categoria WHEN 'Bebida' THEN 'Suplemento' ELSE 'Monopatín' END, sub_categoria = NULL
 WHERE categoria IN ('Bebida', 'Patineta y Skate');
UPDATE sitio_categoria SET categoria = CASE categoria WHEN 'Bebida' THEN 'Suplemento' ELSE 'Monopatín' END, sub_categoria = NULL
 WHERE categoria IN ('Bebida', 'Patineta y Skate');
UPDATE categoria_dismiss SET categoria = 'Otros' WHERE categoria IN ('Bebida', 'Patineta y Skate');
UPDATE saved_outfit_item SET categoria = 'Otros' WHERE categoria IN ('Bebida', 'Patineta y Skate');
CREATE TEMP TABLE segmentos_v189 ON COMMIT DROP AS
SELECT id FROM segmento WHERE categoria IN ('Bebida', 'Patineta y Skate');
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v189);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v189);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v189);
DELETE FROM segmento WHERE padre_id IN (SELECT id FROM segmentos_v189);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v189);
DELETE FROM tipo_producto WHERE categoria IN ('Bebida', 'Patineta y Skate');
DELETE FROM categoria_stats WHERE categoria IN ('Bebida', 'Patineta y Skate');
DELETE FROM categoria_rubro WHERE categoria IN ('Bebida', 'Patineta y Skate');
DELETE FROM sub_categoria WHERE nombre IN ('Bebidas Proteicas', 'Energizantes');
DELETE FROM categoria WHERE nombre IN ('Bebida', 'Patineta y Skate');
DELETE FROM flyway_schema_history WHERE version = '189';
-- <<< rollback:V189
```

Las filas vuelven a `Suplemento` y `Monopatín`, no a su categoría exacta anterior; eso lo repone un `renormalizar` con el código anterior. En una cadena de rollbacks corre después del de `V190` y antes que el de `V188`.

---

## `V190` — `Mate`, `Valija`, `Casco` y `Dock y Hub`

`ObjetosPropiosReglas` las reconoce por el sustantivo que abre el nombre, antes que el resto del clasificador, y le ganan a la hoja de la tienda salvo que la hoja sea de juguetes. `Mate` (`hogar`) junta mates, bombillas, yerberas y materas, y recibe lo que era `Bazar` con sub `Mate y Accesorios` (menos los sorbetes). `Valija` (`indumentaria`) sale de `Bolso`; las de juguete siguen en `Juguete`. `Casco` (`deporte`) es de moto, bici o nieve: el de obra sigue en `Protección Personal` y el de rugby o boxeo en `Accesorio Deportivo`. `Dock y Hub` (`tecnologia`) son docks, hubs USB y adaptadores multipuerto: los docks de disco, de consola y los hubs domóticos o de ventiladores no entran. Los productos se mueven en el próximo scrape o `renormalizar`.

### Rollback

```sql
-- >>> rollback:V190
UPDATE sitio_categoria s SET categoria = h.origen, sub_categoria = h.sub
  FROM (VALUES ('oncity', 535, 'Bolso', NULL), ('fravega', 1000636, 'Bolso', NULL),
               ('dexter', 203832457, 'Bolso', NULL), ('fravega', 1001211, 'Otros', NULL),
               ('cetrogar', 205, 'Accesorio de Auto', 'Accesorio de Moto'), ('fravega', 1000870, NULL, NULL), ('samsung', 137, 'Otros', NULL),
               ('tazasrayuela', 4406548, 'Bazar', 'Mate y Accesorios')) AS h (sitio_key, origen_id, origen, sub)
 WHERE s.sitio_key = h.sitio_key AND s.origen_id = h.origen_id;
UPDATE productos SET categoria = CASE categoria WHEN 'Mate' THEN 'Bazar' WHEN 'Valija' THEN 'Bolso' WHEN 'Casco' THEN 'Accesorio Deportivo' ELSE 'Otros' END,
       sub_categoria = CASE categoria WHEN 'Mate' THEN 'Mate y Accesorios' END
 WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
UPDATE sitio_categoria SET categoria = NULL, sub_categoria = NULL WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
UPDATE categoria_dismiss SET categoria = 'Otros' WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
UPDATE saved_outfit_item SET categoria = 'Otros' WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
CREATE TEMP TABLE segmentos_v190 ON COMMIT DROP AS
SELECT id FROM segmento WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v190);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v190);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v190);
DELETE FROM segmento WHERE padre_id IN (SELECT id FROM segmentos_v190);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v190);
DELETE FROM tipo_producto WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
DELETE FROM categoria_stats WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
DELETE FROM categoria_rubro WHERE categoria IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
DELETE FROM categoria WHERE nombre IN ('Mate', 'Valija', 'Casco', 'Dock y Hub');
DELETE FROM flyway_schema_history WHERE version = '190';
-- <<< rollback:V190
```

Las filas vuelven a la categoría de la que salió la mayoría, no a la exacta; eso lo repone un `renormalizar` con el código anterior. En una cadena de rollbacks corre después del de `V191` y antes que el de `V189`.

---

## `V191` — `Rompecabezas`, `Golosinas` y las subs de `Juego de Mesa` y `Libro`

`Rompecabezas` (`juguetes`) sale de `Juego de Mesa` y `Juguete` y se divide por cantidad de piezas; sin cantidad en el nombre queda sin sub. `Juego de Mesa` recibe doce subs por tipo (con `Adultos`), `Libro` nueve y `Alimentos` una, `Golosinas`, que va a `juguetes` mientras el resto de `Alimentos` sigue en `suplementos`. Decide `JuegosYLibrosSubcategoryResolver`, en orden: la primera regla que coincide gana. Si el nombre no dice nada, vale la sub de la hoja de la tienda.

### Rollback

```sql
-- >>> rollback:V191
CREATE TEMP TABLE subs_v191 ON COMMIT DROP AS
SELECT split_part(fila, '|', 1) AS categoria, split_part(fila, '|', 2) AS sub
  FROM unnest(string_to_array('Rompecabezas|Hasta 100 Piezas;Rompecabezas|101 a 500 Piezas;Rompecabezas|501 a 1000 Piezas;Rompecabezas|1001 a 2000 Piezas;Rompecabezas|Más de 2000 Piezas;Rompecabezas|Rompecabezas 3D|3D;Juego de Mesa|Cartas;Juego de Mesa|Clásicos;Juego de Mesa|Estrategia;Juego de Mesa|Destreza;Juego de Mesa|Ingenio;Juego de Mesa|Preguntas y Trivia;Juego de Mesa|Dibujo y Palabras;Juego de Mesa|Infantil y Memoria;Juego de Mesa|Adultos;Juego de Mesa|Mesa de Juego;Juego de Mesa|Naipes y Póker;Juego de Mesa|Expansiones;Libro|Manga;Libro|Cómic;Libro|Novela;Libro|Autoayuda;Libro|Negocios y Finanzas;Libro|Filosofía;Libro|Salud;Libro|Arte y Guías;Libro|Infantil y Actividades;Alimentos|Golosinas', ';')) AS f(fila);
UPDATE sitio_categoria SET categoria = 'Juguete', sub_categoria = NULL WHERE categoria = 'Rompecabezas';
UPDATE sitio_categoria s SET sub_categoria = NULL FROM subs_v191 v WHERE s.categoria = v.categoria AND s.sub_categoria = v.sub;
UPDATE productos p SET rubro = 'suplementos' WHERE p.categoria = 'Alimentos' AND p.sub_categoria = 'Golosinas';
UPDATE productos p SET sub_categoria = NULL FROM subs_v191 v WHERE p.categoria = v.categoria AND p.sub_categoria = v.sub AND v.sub <> 'Manga';
UPDATE productos SET categoria = 'Juego de Mesa' WHERE categoria = 'Rompecabezas';
UPDATE categoria_dismiss SET categoria = 'Otros' WHERE categoria = 'Rompecabezas';
UPDATE saved_outfit_item SET categoria = 'Otros' WHERE categoria = 'Rompecabezas';
CREATE TEMP TABLE segmentos_v191 ON COMMIT DROP AS
SELECT s.id FROM segmento s WHERE s.categoria = 'Rompecabezas'
    OR EXISTS (SELECT 1 FROM subs_v191 v WHERE v.categoria = s.categoria AND v.sub = s.sub AND v.sub <> 'Manga');
UPDATE productos SET ml_segmento_id = NULL WHERE ml_segmento_id IN (SELECT id FROM segmentos_v191);
UPDATE productos SET segmento_id = NULL WHERE segmento_id IN (SELECT id FROM segmentos_v191);
DELETE FROM segmento_precio_stats WHERE segmento_id IN (SELECT id FROM segmentos_v191);
DELETE FROM segmento WHERE padre_id IN (SELECT id FROM segmentos_v191);
DELETE FROM segmento WHERE id IN (SELECT id FROM segmentos_v191);
DELETE FROM sub_categoria_chip k USING subs_v191 v WHERE k.categoria = v.categoria AND k.sub_categoria = v.sub;
DELETE FROM tipo_producto WHERE categoria = 'Rompecabezas';
DELETE FROM categoria_stats WHERE categoria = 'Rompecabezas';
DELETE FROM categoria_rubro WHERE categoria = 'Rompecabezas' OR (categoria = 'Alimentos' AND sub_categoria = 'Golosinas');
DELETE FROM sub_categoria s USING subs_v191 v
 WHERE s.nombre = v.sub AND s.nombre <> 'Manga'
   AND NOT EXISTS (SELECT 1 FROM productos p WHERE p.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sitio_categoria sc WHERE sc.sub_categoria = s.nombre)
   AND NOT EXISTS (SELECT 1 FROM sub_categoria_chip k WHERE k.sub_categoria = s.nombre);
DELETE FROM categoria WHERE nombre = 'Rompecabezas';
DELETE FROM flyway_schema_history WHERE version = '191';
-- <<< rollback:V191
```

Los rompecabezas vuelven todos a `Juego de Mesa`, aunque una parte era `Juguete`; eso lo repone un `renormalizar` con el código anterior. Es el bloque más nuevo: en una cadena de rollbacks corre antes que el de `V190`.
