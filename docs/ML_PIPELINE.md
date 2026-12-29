# Pipeline ML

## Flujo completo

```
Java: ResultAggregator.agregar()
    ↓ MlEnricher.productosParaMl() + PythonRunner.ejecutarEscribiendo()
        → escribe ml_productos.json con un JsonGenerator, ya con el slot de scoring reservado
          (nunca existe como String ni como árbol)
        → extrae ml_pipeline.py del JAR (si no existe)
        → PrecioHistoricoExporter lee las URLs de ml_productos.json con un parser y escribe
          ml_historial.json desde la tabla
        → subprocess: python ml_pipeline.py ml_productos.json ml_output.json ml_historial.json
        → borra ml_historial.json al terminar
    ↓ MlEnricher.enriquecer() → Product.MlScore populated
    ↓ MlOutputLiviano.aligerar(): los `scores` por producto ya se aplicaron, se sueltan
    ↓ DatabaseService.guardarMlOutput(<output liviano>)
```

El output completo (`ml_output.json`, ~150.000 entradas de `scores`) se lee a un árbol
Jackson sólo mientras `enriquecer` lo consume: era lo más grande que vivía en el cierre de
una corrida. Después de eso lo que se retiene en memoria (`ResultAggregator.getLastMlOutput`) y lo
que se guarda en `ml_output.payload` es el mismo documento sin los `scores`: cada campo igual,
salvo `"scores": {"total": N}` (sigue siendo un objeto no vacío si hubo scores, que es lo único
que `/api/tendencias` mira de él, además de `tendencias`). Nadie lee los scores por producto
desde ahí: lo que importa de cada uno (score, badges, categoría) se persiste en `productos` y
`producto_badge`. Un payload viejo, con todos los scores, se lee igual y sale en la misma forma
(`MlOutputLiviano.leer` los recorre sin armar el árbol). Si algún día un lector necesita los scores
por producto, tiene que leerlos de `productos`, no de `ml_output`.

---

## Archivos generados en el directorio del .jar

| Archivo | Descripción |
|---------|-------------|
| `ml_pipeline.py` | Script extraído del JAR (no editar aquí, editar en `src/main/resources/ml/`) |
| `ml_productos.json` | Input: lista de productos normalizados |
| `ml_output.json` | Output: scores por URL + tendencias globales |
| `ml_historial.json` | Input efímero: Java lo arma desde la tabla `precio_historico` antes de cada corrida y lo borra al terminar. El ML sólo lo lee |

---

## Estructura de `ml_output.json`

```json
{
  "scores": {
    "https://producto-url": {
      "pctil": 23,
      "composite": 28,
      "zScore": -0.82,
      "mzScore": -0.70,
      "segment": "budget",
      "badge": "below_market",
      "badges": ["below_market", "trending"],
      "ofertaReal": true,
      "descuentoSig": true,
      "descuentoPct": 27.5,
      "tendenciaPrecio": "bajando",
      "histLow": true,
      "priceVelocity": -0.03,
      "rubro": "moda"
    }
  },
  "tendencias": {
    "categoriaStats": [
      {"categoria": "Zapatillas", "count": 1173, "avgPrecio": 129837}
    ],
    "topProductos": [
      {"url": "...", "nombre": "...", "precio": 2999, "img": "...", "marca": "Nike"}
    ],
    "trendingClusters": [
      {"cluster": 5, "label": "Remera Nike", "size": 183}
    ],
    "totalProductos": 3034,
    "fecha": "2026-05-29"
  }
}
```

---

## Badges disponibles

> Actualizado por `badges-oportunidades-revamp`. Los badges son **multi-badge, no
> exclusivos**: cada producto puede calificar para varios a la vez (condiciones
> independientes, no una cadena `elif`). Se persisten en `productos.ml_badge` como
> TEXT comma-delimited, **principal primero** (p.ej. `verified_deal,trending`). El
> orden de prioridad de abajo define cuál es el "principal" (`badge`) y el resto va
> en el set completo (`badges[]`). Las keys viejas (`precio_bajo`, `oferta_real`,
> `tendencia`, `descuento_cosmetico`, `precio_alto`) **ya no existen**.

Orden de prioridad (principal = primero del set), tal como `assign_badges()` en
`ml_pipeline.py` (~línea 454):

| Badge | Label UI | Condición (resumen) |
|-------|----------|---------------------|
| `all_time_low` | Mínimo histórico | precio actual = mínimo histórico propio del producto **y el precio se movió**: algún precio anterior es estrictamente mayor. Un historial plano (nunca cambió de precio) no es un mínimo, es sólo un precio |
| `below_market` | Por debajo del mercado | precio unitario claramente bajo el mercado de su categoría (pctil/z-score modificado) **y** corroborado por un movimiento real de precio: `all_time_low`, `verified_deal` o `price_dropping`. Sin eso el extremo barato lo dominan los mal clasificados (funda como Billetera, gorra de natación como Gorra) |
| `verified_deal` | Descuento verificado | descuento significativo Y precio en la mitad inferior del mercado Y, con ≥3 puntos de historial propio, el producto está en su mínimo histórico (mismo criterio que `all_time_low`). Un tachado que nunca cambió —oferta perpetua— no se verifica: en el catálogo del 2026-11-02 eso sacó 646 de 2111 |
| `trending` | En demanda | pertenece a un cluster TF-IDF con demanda alta |
| `price_dropping` | Bajando de precio | tendencia de precio a la baja (`priceVelocity` negativa) |
| `above_market` | Caro vs. mercado | precio unitario por encima del mercado de su categoría |
| `fake_discount` | Descuento dudoso | descuento cosmético / no verificado contra historial propio |

`ofertaReal` es un **boolean aparte e independiente** del set de badges (spec
"ofertaReal Boolean Independence") — nunca se deriva del badge mostrado, aunque en
la práctica un producto con `ofertaReal=true` normalmente también tiene
`verified_deal` en su set.

---

## Los thresholds no tienen escala — y eso es una invariante, no una casualidad

**Ninguna condición de `assign_badges` está denominada en pesos.** Todas son
posiciones sobre una distribución que se recalcula en cada corrida, por
categoría + género:

| Condición | Unidad |
|---|---|
| `comp <= 35 / 20 / 65 / 40`, `comp >= 80` | score compuesto 0-100 (40% percentil + 35% z-score modificado + 25% distancia a mediana/IQR) |
| `mz <= -1.5` / `mz >= 1.5` | z-score modificado sobre MAD |
| `cheap` / `exp` | cercos de Tukey, `q1 - 1.5*IQR` / `q3 + 1.5*IQR` |
| `desc_pct < 12` | porcentaje |
| `ratio > 1.0` | ratio |

**La consecuencia práctica**: cambiar qué productos entran al catálogo —subir
`precio.maximo`, agregar un sitio caro, sumar un rubro nuevo— corre las
distribuciones, y los badges se acomodan solos. **No hay recalibración.**

Se verificó ejercitando `PriceStats` y `assign_badges` reales sobre los precios
de INPRO medidos en vivo, escalando las distribuciones ×10, ×100, ×1000 y
×0,01: **352 combinaciones, cero cambios de badge** (88 sin corroboración y 264 con
ella: `below_market` sólo se asigna con mínimo histórico, oferta real o baja, y el barrido exige
que aparezca).
`ml-tests/test_ml_pipeline_scale_invariance.py` lo fija.

> ⚠️ **Al agregar un badge, mantené la propiedad.** Una condición como
> "`below_market` si está $50.000 por debajo de la mediana" parece razonable y
> rompe el pipeline en silencio: una remera de $30.000 y un standing desk de
> $2.400.000 conviven en la misma base, y un umbral en pesos significa cosas
> opuestas en cada una. Si necesitás una magnitud, expresala **relativa** —
> fracción del IQR, puntos de percentil, porcentaje de la mediana.

La única constante en pesos del archivo es el piso de `bin_size` en
`_calc_mode` (`max(5000, iqr/5)`). Es la excepción y está acotada: `mode` se
reporta en `to_dict()` y **no lo lee ningún score ni ningún badge**. Si algún
día entra al scoring, ese es el lugar a revisar.

---

## Cómo agregar un nuevo badge

Los badges son un **set independiente**, no una cadena `elif`. Cada condición se
evalúa por separado y se hace `append` al set; el orden de `BADGE_PRIORITY` define
el principal.

### 1. Definir la condición en `ml_pipeline.py`

```python
# En assign_badges() (~línea 464): agregá un append INDEPENDIENTE, no un elif.
# La posición dentro de la función no importa para la prioridad — eso lo fija
# BADGE_PRIORITY (~línea 460); reordená ahí si querés cambiar cuál es principal.
def assign_badges(hist, comp, mz, cheap, alta, trend, exp, ratio, desc_pct, es_oferta_real):
    badges = []
    # ... condiciones existentes ...
    if mi_condicion:
        badges.append('mi_badge')
    return badges
```

Sumá `'mi_badge'` a `BADGE_PRIORITY` en la posición de prioridad que quieras.
El campo se propaga solo: `scores[pid]['badges']` (set completo) y
`scores[pid]['badge']` (principal = `badges[0]`), persistido en
`productos.ml_badge` comma-delimited.

### 2. Agregar el label en el frontend (React/Vite)

El frontend es React en `frontend/`, **no** `index.html`. Los labels y estilos de
badge viven en los componentes/constantes de `frontend/src/` (buscá el mapa de
labels de badge y la clase/variante correspondiente). Agregá tu key `mi_badge`
ahí con su label y color; `/api/data?badge=mi_badge` ya filtra por pertenencia al
set sin cambios de backend.

---

## Cómo agregar un nuevo modelo

### Agregar campo al `scores` dict en `ml_pipeline.py`

```python
# En el main(), después del paso de clustering:

# ─── 6b. Mi nuevo modelo ──────────────
print("[ML] Mi modelo...", file=sys.stderr)
for p in productos:
    pid = p.get('url','') or p.get('nombre','')
    # Tu lógica aquí
    scores[pid]['mi_campo'] = True/False/valor
```

### Consumir en Java (`MlEnricher.java`)

```java
Product.MlScore ml = new Product.MlScore(
    s.path("pctil").asInt(50),
    s.path("badge").asText(""),
    s.path("ofertaReal").asBoolean(false),
    s.path("tendenciaPrecio").asText("estable"),
    s.path("pctil").asInt(50)
    // Para campos extra, agregar al record Product.MlScore primero
);
```

---

## Cómo mejorar el clustering

El clustering actual es TF-IDF greedy con threshold de similitud 0.25. Para mejorarlo:

```python
# En cluster_productos(), cambiar threshold:
def cluster_productos(nombres, threshold=0.30):  # más alto = clusters más pequeños/precisos
```

```python
# Para usar bigrams más agresivamente, ajustar stop_label en el labeling:
stop_label = {'de','la',...}  # agregar más palabras irrelevantes
```

El clustering NO usa dependencias externas para mantener la instalación simple. Si en el futuro se quiere sklearn, agregar al `.bat`:
```bat
python -m pip install scikit-learn
```

---

## Precio por unidad (pack/combo pricing detection)

Desde `pack-pricing-detection`, cada producto trae un campo `cantidadUnidades`
(detectado por `ar.scraper.aggregator.normalize.PackQuantityDetector.detectar(nombre, categoria)`,
invocado por `NormalizerService` como parte de su orquestación de normalización;
default `1` si no es un pack/combo). `ml_pipeline.py` calcula:

```python
def precio_unitario(p):
    unidades = max(1, int(p.get('cantidadUnidades', 1) or 1))
    precio   = p.get('precio', 0)
    return precio / unidades if unidades > 1 else precio
```

`precio_unitario(p)` sustituye a `precio` en **todo** el agrupamiento y scoring
por producto: `grupos_precios`, `cats_precios`, y los cálculos de
`percentile_rank` / `z_score` / `z_score_modified` / `composite_score` /
`price_segment` / outliers de Tukey por producto. Esto evita que un "Pack x3
Remeras $15000" se compare contra remeras individuales como si costara $15000
cada una — se compara correctamente como ~$5000 por unidad.

**Lo que NO cambia** (sigue usando precio de estantería, no precio unitario):
- Display (`precio` crudo en el output, lo que ve el usuario).
- Cálculo de descuento (`precioOriginal` / `precio`, `descuentoPct`, `descuentoSig`).
- Historial de precios (tabla `precio_historico`) — trackea el precio de
  estantería del producto, no el precio por unidad.
- `tendencias.categoriaStats` (panel de tendencias) — usa `cat_prices`/`cat_stats_output`,
  una agregación separada de `cats_precios`, intencionalmente en precio crudo.

Cuando `cantidadUnidades` está ausente o es `1` (caso default, la inmensa
mayoría del catálogo), `precio_unitario(p) == precio` exactamente — sin cambio
de comportamiento para productos de unidad simple.

### Riesgo conocido — monitorear distribución por categoría

Sustituir precio por precio-unitario desplaza la posición de un pack dentro de
la distribución de su categoría. Si una categoría tiene **alta densidad de
packs** (muchos productos multi-unidad sobre pocas muestras), la mediana/IQR de
esa categoría puede correrse, lo que también perturba levemente los scores de
los productos de unidad simple en esa misma categoría (comparten la misma
`PriceStats`). Esto es un efecto esperado del diseño, no un bug — pero amerita
monitoreo post-deploy: si en una categoría con muchos packs el badge
`precio_alto`/`oferta_real` empieza a verse inconsistente, revisar la
distribución `cats_precios` de esa categoría antes de re-calibrar umbrales.
Re-calibrar thresholds está **fuera de alcance** de este change — ver
`docs/KNOWN_ISSUES.md`.

---

## Parseo de `precioOriginal` — `safe_price` se borró

Desde `close-1nf-and-3nf-foundation` (design DD2), `ar.scraper.aggregator.text.PrecioParser`
(Java) es el único parser que corre sobre el string crudo que scrapea cada
sitio — al momento del scrape, no en este pipeline. `precioOriginal` llega
acá ya resuelto: un número o `None`, nunca el string original.

`safe_price` quedó con **cero callers** y **se borró**. Se la había dejado un
tiempo como "especificación de referencia" de la que `PrecioParser.java` y
`sp_parse_precio_ar` copiaban su contrato, y esa fue exactamente la trampa:
era la única de las tres implementaciones **fuera** de la cadena del fixture
compartido, o sea la única que podía romperse sin poner ningún test en rojo.
Una spec que nadie ejecuta no es una spec, es una copia esperando
desincronizarse. Hoy el contrato vive en `PrecioParser.java` y en
`sp_parse_precio_ar` (SQL, dentro de la migración `V17`), y los dos se
prueban contra el mismo fixture
(`scraper/src/test/resources/price-parser-cases.tsv`) para que no puedan
divergir en silencio — ni siquiera divergir de forma consistente hacia una
respuesta incorrecta: un bug real en la regla del punto único (exigir
parte entera chica para leer un decimal, en vez de bastar con que la parte
decimal tenga 1-2 dígitos) estaba clonado en las tres implementaciones y
sólo se detectó corriendo el parser contra el catálogo real. Corregido en
lockstep en las tres.

**Categoría de `categoriaStats` (`cats_precios`, línea ~680)**: la clave pasa
de `norm_cat((categoria or 'General').strip() or 'General')` a
`(categoria or '').strip() or 'Otros'` — la categoria CANÓNICA (V13, Title
Case), no la salida de `norm_cat`, porque `categoria_stats.categoria` tiene
FK a `categoria(nombre)` desde `V16` y ese FK nunca aceptó minúsculas.
`'Otros'` es el bucket de abstención de `V12`, que sí está en el canon —
`'general'` nunca lo estuvo. `norm_cat` sigue intacto para todo lo demás:
sigue siendo la clave de `grupos_precios`/`elegir_cat`, el scoring por
producto, un concern distinto.

---

## Historial de precios

La tabla `precio_historico` es el **único dueño** del historial de precios: guarda
CAMBIOS (ver [`DATABASE.md`](./DATABASE.md)). El ML no lleva estado propio.

Antes de cada corrida, `PrecioHistoricoExporter` (invocado por `PythonRunner`) arma
`ml_historial.json` desde la tabla, sólo para los productos que se van a puntuar:

```json
{
  "https://url-producto": [
    {"fecha": "2026-10-31", "precio": 15990},
    {"fecha": "2026-11-01", "precio": 15990},
    {"fecha": "2026-11-02", "precio": 14990}
  ]
}
```

El log de cambios se **densifica** a un punto por día, en escalón (el último precio
vigente se arrastra), sobre los últimos 60 días terminando hoy
(`HistorialDensificador`). Así `trend()` (media móvil de 7), `histN >= 3` y
`is_historical_low` conservan su semántica sin tocar la lógica de badges. Un producto
sin ninguna fila en la tabla no figura en el JSON.

`ml_pipeline.py` agrega el precio de hoy **en memoria** (el ML corre ANTES del upsert,
así que la tabla todavía no lo tiene) y **nunca reescribe el archivo**. `PythonRunner`
lo borra en un `finally`, también si el pipeline falla.

**Importación única del historial viejo**: antes el ML era dueño de ese JSON (un punto
por día visto, tope de 60). Si al empezar una corrida hay un `precio_historico.json`
en el directorio —sólo puede ser el viejo: el derivado se llama `ml_historial.json`—, se
aparta como `precio_historico.json.legacy`, se colapsa a cambios (último precio de cada
día, sólo donde el precio se movió) y se inserta en la tabla en una transacción, solo
para URLs presentes en `productos` y con `ON CONFLICT DO NOTHING` (idempotente; nunca
pisa lo que la tabla ya tiene). Recién entonces el archivo pasa a
`precio_historico.json.imported`. Si la importación falla, el `.legacy` queda y se
reintenta en la corrida siguiente.

**Actualización (decouple-services-postgres, Batch 2, design D4)**: desde este cambio, Python SÍ tiene acceso directo a la base — `ml_pipeline.py`/`ml_embeddings.py`/`ml_train.py` conectan vía `psycopg2` usando el env var `DATABASE_URL` (el mismo `DATABASE_URL` que usa Java para `spring.datasource.url`, pero traducido de formato JDBC a DSN libpq por `PythonRunner.toPsycopgDsn` antes de pasarlo al subproceso — psycopg2 no entiende el prefijo `jdbc:`). Ya no hay un `db_path` posicional ni un archivo `scraper.db` que resolver: `PythonRunner` fija `DATABASE_URL`/`SCRAPER_MODELS_ROOT`/`HF_HOME` como variables de entorno del subproceso (design D5).

**Purga automática**: entradas > 90 días se eliminan en cada run (salvo favoritos).

---

<!-- Movido desde CLAUDE.md (2026-09-28) -->
## Pipeline ML

Detalle y guía de extensión en [`docs/ML_PIPELINE.md`](./ML_PIPELINE.md).

**`ml_pipeline.py` (estadístico):** por categoría+género calcula `PriceStats`
(mediana, IQR, MAD, CV, Tukey fences). Score compuesto = 40% percentil + 35%
z-score modificado + 25% distancia a mediana/IQR → `price_segment`
(budget/standard/premium/luxury). **Todo el scoring usa precio unitario**
(`precio/cantidadUnidades`); display, descuento e historial usan precio de góndola.

**Qué población puntúa a un producto.** La de su segmento (ver abajo). Lo que no tiene segmento con masa suficiente cae a
las stats de su categoría (`categoria_stats`, que también alimentan el panel de tendencias); la clave `base|sub|género` y la
cadena de categorías padre (`CAT_PARENTS`) que existían antes de `V173` se retiraron con `V174`. Mezclar subs miente: Cooler
líquida (mediana $222k) y pasta ($16,8k), CPU am5 ($637k) y am4 ($276k), y por eso el segmento parte por sub y por capacidad.
Las etiquetas de deporte de `SubcategoryResolver` (tier 2: `running`, `hockey`, `tenis`...) se ponen por coincidencia de nombre
sobre cualquier categoría y no son un tipo de producto: no forman parte del camino del segmento. Todo el scoring usa precio
unitario; `MlEnricher` no manda `cantidadUnidades`, así que el precio unitario por pack no corre en producción.

**Precio contra el segmento (`segmento`, `segmentosStats`, `V173`).** Java manda por producto `segmento`: la lista de slugs
de su hoja de /picks, de la hoja a la raíz (`["almacenamiento/nvme/1tb", "almacenamiento/nvme", "almacenamiento"]`; vacía
si `SegmentoResolver` no resuelve nada), y ese mismo camino es el que persiste `productos.segmento_id`. `ResultAggregator` extrae los atributos antes de llamar al pipeline (la cubeta de capacidad sale de ellos); el camino lo arma `MlEnricher` con el puerto `RutaDeSegmento`, que implementa `SegmentoConfig` (`ml` no puede depender de `segmento`: cerraría un ciclo por `pcs`). El pipeline cuenta
los productos con precio unitario > 0 de cada nodo (un nodo cuenta a todos los que lo tienen en su camino) y puntúa cada
producto contra el primer nodo de su camino con al menos `MIN_GROUP` (10) productos: la hoja (1 TB NVMe), si no su sub
(NVMe), si no su categoría. Esas stats **reemplazan** a las del grupo para percentil, z-score, score compuesto, segmento
de precio, outliers, `statQuality` y `statN`; un producto sin camino (o sin ningún nodo con masa suficiente) se puntúa contra las stats de su categoría
(`categoria_stats`; `Otros` si no tiene). `V174` retiró el grupo `base|género` que hacía de intermedio, así que el pipeline ya no emite `grupo` ni `gruposStats`. El género no es parte del segmento: sigue siendo un filtro.
Cada score trae `segmento` (el slug elegido, `''` si ninguno) y la salida trae `segmentosStats`: `{slug: {n, mean, median,
mode, std, cv, q1, q3, iqr, mad, fence_low, fence_high}}` sólo de los nodos que algún score usó. Java los guarda en
`segmento_precio_stats` y el nodo elegido en `productos.ml_segmento_id`, en la misma transacción que las filas de producto
(`ProductRepository`: stats, productos, poda). El detalle, las tarjetas y el gráfico de historial comparan contra ese mismo
segmento (`segmentoStats`, `meta.segmentosStats`). Las stats de un nodo describen lo que **esa corrida** puntuó: una corrida parcial arma poblaciones más chicas y
sobreescribe las de la corrida completa.

`Red` pasó a llamarse `Networking` en `V141`; sus subs son las de `NetworkingReglas` (Title Case). Un modelo de texto entrenado antes de `V141` sigue prediciendo `Red`: `predict_category` lo traduce con `ETIQUETAS_RENOMBRADAS` hasta el próximo reentrenamiento. Lo mismo pasa con `Mousepad` y `Mat Escritorio`, que `V142` unió en `Mousepad y Mat`: `ETIQUETAS_RENOMBRADAS` los traduce igual.

**Categorías partidas (`V161`).** `Celular`, `Impresión`, `Reloj`, `Cooler`, `Pequeño Electrodoméstico` y `TV y Audio` mezclaban cosas distintas; `CorteDeCategoria` (después de calcular la sub, en `NormalizerService`) manda las filas a `Accesorio de Celular`, `Insumo de Impresión`, `Correa de Reloj`, `Pasta Térmica`, `Repuesto de Electrodoméstico` y `Soporte TV`. El modelo de texto se entrenó con las madres como etiqueta, así que un accesorio con confianza >= 0,80 volvía a `Celular`: no alcanza con `ETIQUETAS_RENOMBRADAS` (una etiqueta madre es de dos categorías), por eso `MlEnricher` no acepta una `categoriaML` que sea la madre de la categoría que la fila ya tiene (`CategoriasPartidas.volveriaAlOrigen`). El reentrenamiento aprende las seis etiquetas nuevas con las filas ya renormalizadas. Detalle y medición en `docs/DATABASE.md` (`V161`).

`TR3` (`V143`) no renombra categorías: el clasificador por nombre manda a `Bazar` las asaderas, moldes, bandejas de horno y fuentes de cocina (antes `Fuente`, por la hoja de Oncity o por la categoría guardada usada como `raw`), a `Mueble`, `Depósito de Jardín` y `Caja de Herramientas` lo que se llamaba `gabinete`, a `Celular` los cargadores y fundas de reloj, y a `Pequeño Electrodoméstico` las máquinas de coser, afeitadoras, exprimidores, jugueras y balanzas de uso doméstico. Una hoja curada de Oncity gana sobre el nombre salvo que el nombre diga una de las categorías de `CATEGORIAS_QUE_PISAN_LA_HOJA` (`Fuente` -> `Bazar`, `GPU` -> `Motherboard`/`CPU`/`RAM`, `Cable` -> `Ficha y Prolongador`, `Tablet` -> `Juguete`) o sea un cargador o funda de reloj bajo la hoja `Reloj`. `Reloj` suma las subs `malla` y `analógico` (`RelojReglas`); un reloj `analógico` es `indumentaria` en las tiendas sin rubro forzado. Como la clave de `ml_pipeline` es el nombre de la categoría, el modelo de texto sigue prediciendo las categorías viejas de estas filas hasta el próximo reentrenamiento.

`TR4` (`V144`) agrega tres categorías sin renombrar nada: `Artículo de Bebé` (`juguetes`), `Salud` (`belleza`) y `Librería` (`oficina`), las tres por IPC (sin `categoria.indice`), y subs en Title Case para `Lavarropas`, `Cocina y Horno`, `Heladera`, `Calefactor` y `Termotanque` (`GrandesElectroSubcategoryResolver`; el detalle, en `docs/DATABASE.md`). Las produce el clasificador por nombre (`BebeClassifier`, `SaludClassifier`, `LibreriaClassifier`) y casi todas salen de `Otros`: medido sobre las 169.717 filas activas de una copia de `V137`, 509 `Otros` -> `Artículo de Bebé`, 492 -> `Librería`, 164 -> `Salud`, más 35 balanzas de baño de `Pequeño Electrodoméstico` -> `Salud`, 19 monitores y baby calls de `Monitor` y `Cámara` -> `Artículo de Bebé` y unas 35 filas más que una hoja o un clasificador de ropa leían mal (cochecitos como camisa o bota, chupetes y mamaderas de `Bazar`, cunas de `Cama`, barbijos de `Protección Personal`). El orden importa: `Salud` corre justo antes de las familias de electrodomésticos (para que la balanza de baño no sea un `Pequeño Electrodoméstico`; la de cocina, la de precisión y la comercial no son `Salud`), `Artículo de Bebé` y `Librería` corren al final y sólo nombran lo que ninguna familia reclamó, salvo el monitor de bebé y el nombre que *empieza* con cochecito, mamadera, chupete, pañal, andador o cuna (antes de las familias, que los leían como ropa, `Monitor` o `Cámara`) y `Librería` donde el guard de no-textil se abstiene (`aros` vetaba "Libreta Aros Premium"). Una hoja curada como `Otros`, `Cámara` o `Monitor` cede ante las tres (`CATEGORIAS_QUE_PISAN_LA_HOJA`); cualquier otra hoja sigue ganando. Las rodilleras, tobilleras y muñequeras siguen en `Accesorio Deportivo` y el cuidado bucal, la crema de afeitar y los repelentes no tienen categoría. Como la clave de `ml_pipeline` es el nombre de la categoría, el modelo de texto no conoce las tres hasta el próximo reentrenamiento: no puede devolver una fila a ellas, y `MlEnricher` (`catML >= 0.80`) puede devolver una fila movida a la categoría vieja.

**Badges (multi-badge, no exclusivo):** condiciones independientes, no una cadena
`elif`. Prioridad (el principal es el primero del set): `all_time_low` >
`below_market` > `verified_deal` > `trending` > `price_dropping` > `above_market`
> `fake_discount`. Persistido en `productos.ml_badge` como TEXT comma-delimited;
`/api/data?badge=` filtra por **pertenencia al set**, no por igualdad exacta.
`ofertaReal` es un boolean aparte.

**Stage 1b — ensemble texto+imagen:** gate `needs_image_fallback` (confianza de
texto <0.75, categoría genérica o género vacío). Máx 400 inferencias por run,
cache-first. Override de categoría gateado por incompatibilidad de tipos +
no-downgrade + confianza ≥0.82/0.92. Los atributos visuales se agregan de forma
**aditiva** — el texto gana.

**`ml_train.py`:** entrena SOLO el clasificador de texto (TF-IDF + `SGDClassifier` log loss;
con 60.9k filas y 260 clases, 50 s y 555 MB) → `_models/text_classifier.pkl`. `coef_` se guarda
en orden Fortran: en orden C, scipy lo copia entero en cada `predict_proba` de una fila (63 ms vs
0,68 ms sobre el mismo resultado). `--images` es no-op: la clasificación
visual es zero-shot, sin entrenamiento.

**`ml_embeddings.py`:** `hf-hub:Marqo/marqo-fashionSigLIP` vía `open_clip`,
zero-shot con prompts en inglés y labels en español; abstiene bajo umbral (ver abajo).
Cache en `image_embeddings` (invalidada por `MODEL_VERSION`). `HF_HOME` =
`<SCRAPER_MODELS_ROOT>/marqo`.

**Umbrales de `classify`: probabilidad para fit/estampado/escote, coseno para
categoría/género.** El coseno crudo imagen-texto de SigLIP no pasa de ~0,09
(p90 medido sobre 2.492 imágenes reales), así que el viejo `min_prob` 0,20
nunca se cumplía y fit/estampado/escote quedaban siempre vacíos. Para esos tres,
`classify` aplica softmax sobre `coseno × logit_scale` (91,86 en este modelo) y
asigna sólo si la probabilidad top llega al umbral, calibrado contra la etiqueta
que trae el nombre del producto en una muestra al azar de 2.000 imágenes:

| Señal | Umbral | Acierto medido |
|---|---|---|
| `estampado` | 0,80 | 0,96 (n=55) |
| `escote` | 0,80 | 0,99 (n=95) |
| `fit` | se abstiene siempre | 0,77 a 0,85; nunca ≥0,85 con n≥30 |

Categoría y género siguen con el coseno crudo a propósito: el stage 1b compara
`catMLConf` contra la probabilidad del texto, y una categoría de imagen que
acierta 57% le ganaría al texto. Con `classify(embedding, categoria)` la
categoría de texto acota la señal: `escote` sólo en prendas de arriba,
`estampado` sólo en prendas (nunca calzado, bolsos, accesorios, `Medias` ni
`Otros`). Persistir es aditivo: un `''` no pisa un valor existente. Desde `V153` el
resultado se escribe en `producto_visual` (`fit_id`, `estampado_id`, `escote_id`,
`color_id`; ver [`DATABASE.md`](./DATABASE.md#v153--atributos-visuales-producto_visual-y-cuatro-lookups)),
con el mismo `INSERT ... ON CONFLICT (url) DO UPDATE ... COALESCE` que usa
`sp_upsert_run`: la etiqueta se resuelve por nombre contra los lookups `fit`,
`estampado`, `escote` y `color`, y una etiqueta que no está ahí o una señal en
blanco no escribe nada ni pisa lo que ya había. Los labels de `PROMPTS` y las claves de
`COLOR_PALETTE` son el vocabulario: agregar uno exige insertarlo en el lookup con una
migración, y `test_ml_embeddings_visual_vocabulary.py` falla si divergen.

**Backfill visual (`ml_embeddings.py backfill`):** `--rubro <r>`, `--limit <n>`
(cuenta pendientes después del filtro de cache, así un segundo piloto avanza),
`--workers <n>` (descargas concurrentes, 8), `--batch <n>` (un forward por
chunk, 64), `--force`, `--no-gpu`. Orden `md5(url), url`: estable pero repartido
entre sitios; con `ORDER BY url` un piloto de 500 salía casi entero de un sitio.
Corre sobre `_tools/vision-venv` (CUDA), no sobre `_tools/ml-venv`:

```bash
DATABASE_URL=postgresql://postgres@127.0.0.1:5432/scraper SCRAPER_MODELS_ROOT=$PWD/_models \
  _tools/vision-venv/bin/python scraper/src/main/resources/ml/ml_embeddings.py backfill --rubro indumentaria
```

Medido en una RTX 3080: 8,5–25 img/s, limitado por la descarga; 0,16–0,28 MB por
imagen. La corrida completa sobre indumentaria (2026-12-03, 52.190 imágenes):
82 min, ~7,9 GB de descarga, 259 fallos (0,5%). Cobertura sobre las 52.193
filas activas: embedding 51.933 (99,5%), `color_dominante` 51.933 (antes
1.132), `estampado` 18.048 (69,8% de las 25.839 prendas), `escote` 11.309
(70,6% de las 16.024 prendas de arriba), `fit` 0 (abstención).

⚠️ **El scoring NO es reentrante, y a lo sumo corre UNA vez a la vez.**
`PythonRunner.ejecutar` resuelve tres rutas **fijas** en el cwd del proceso
—`ml_productos.json`, `ml_output.json`, `ml_historial.json`— y se las pasa
al subproceso como argv, así que dos corridas concurrentes se escriben los
archivos entre sí y ninguna falla ruidosamente: la segunda lee el input de la
primera o publica un output mezclado. Había dos llamadores capaces de chocar —el
path de scrape vía `ResultAggregator` y `POST /api/ml/aplicar`, que lanzaba su
hilo virtual **sin guard alguno**, a diferencia del entrenamiento, que ya
reservaba su slot con `intentarReservarSecuenciaIndiceVisual`—. Hoy el slot lo
toma `conReservaDeScoring` (CAS, molde del entrenamiento) y `/api/ml/aplicar`
rechaza en la puerta con **409** si hay un scrape `RUNNING` u otro scoring en
vuelo. El scrape es el dueño prioritario: degradarlo en silencio (su `ejecutar`
devolviendo `null` = corrida sin ML) para que entre un "aplicar" manual sería el
intercambio equivocado, y por eso el rechazo va en el endpoint y no en el path
de scrape. En el frontend, `MlStatusPanel.handleApply` **tiene** que avisar del
rechazo: mostraba "Aplicando..." tres segundos indistinguibles del camino feliz,
así que un guard correcto se veía como un no-op silencioso.

**`/api/ml/aplicar` también escribe en la base.** `/api/data` (y con él el panel de
Oportunidades) lee de la base, y `productos.ml_*` más `producto_badge` sólo los
escribía el upsert de un scrape. Por eso un "aplicar" manual actualizaba la memoria y
`ml_output` pero la base seguía idéntica (`all_time_low` 6463 antes y después).
Ahora, tras `enriquecer`, persiste con `ProductPort.actualizarMl`: un `UPDATE` de
`ml_score`/`ml_oferta`/`ml_tendencia`/`ml_segment`/`ml_zscore` y el reemplazo de los
`producto_badge` (principal primero, `posicion`), en una transacción. Sólo toca filas
que ya existen, nunca inserta un producto; el trigger de versión del catálogo se
dispara con el cambio de badges, que es lo que invalida las caches.

**Ojo con la taxonomía de `categoria`:** el vocabulario canónico pasó de 88 a
103 valores en `richer-category-taxonomy`, a **105** en `V32`, a **106** en `V38` (`Mini PC`) a **266** con `V64`..`V69` (Easy) y a **272** con `V74` (`Videojuego`, `Consola`, `Figura Coleccionable`, `Peluche`, `Juego de Mesa`, `Libro`) y a **273** con `V82` (`Combo de Actualización`: CPU + motherboard vendidos juntos), y vive en DOS
lugares que no pueden divergir — `CategoryGroups.canonicalCategories()` y la
tabla `categoria`. Dar de alta una categoría son **dos** cambios: el keyword que
la produce y la migración que la inserta. Si falta la migración, la FK rechaza
cada producto, pero `ProductRepository` se traga los errores SQL: el síntoma es
`"0 nuevos"` en una corrida sana, no un error. Detalle y porqué en
[`docs/DATABASE.md`](./DATABASE.md) (`V31`, `V32`) y
[`docs/ARCHITECTURE.md`](./ARCHITECTURE.md).

**El orden de `normalizarCategoria`:** nombre, hoja mapeada del árbol del sitio
(`sitio_categoria.categoria`, `V70`), `raw`, alias, peso, `Otros`. La hoja va antes que
`raw` porque es curada e idempotente: `raw` acierta o erra por coincidencia de palabras,
y al renormalizar es la categoría guardada, no el texto del sitio. Excepción en
`NormalizerService` (no en el clasificador): en `elmundodeljuguete` una hoja mapeada a
categoría de juguetes va antes que el nombre.

**`Bombacha` es la ropa interior de abajo de mujer** (`V84`): `bombacha`, `panty`/`panties`,
`culotte`, `colaless`/`cola less`, `vedetina` y `tanga` (que vivía en `KW_CALZONCILLO` y
mandaba las tangas de mujer a `Calzoncillos`, o sea a hombre). `IndumentariaClassifier` la
chequea antes que `Calzoncillos`, con `KW_BOMBACHA_VETO`: traje de baño (`bikini`, `baño`,
`malla`, `playa`, `swim`), `pantalon culotte`/`jean`/`bermuda`/`short` y la bombacha gaucha
(`campo`, `gaucho`, `gabardina`, `rural`). `GenderResolver` la trata como categoría femenina
(como `Corpino`). `ropa interior femenina` sigue en `Corpino` (no distingue arriba de abajo).
El zero-shot de imagen tiene su etiqueta (`ml_embeddings.py`: "women's panties or bikini briefs
underwear, not swimwear"), y `ml_train.py` la agrupa igual que `calzoncillos`.

**`Perfume` tiene rubro propio y subcategorías** (`V90`). `RubroResolver` manda `Perfume` a `belleza` (hasta `V112` el rubro se llamaba `perfumeria`), salvo en un sitio
con `rubro_forzado` `tecnologia`/`oficina`, que sigue ganando. `SubcategoryResolver` lo parte por nombre en `Eau de Parfum`
(`eau de parfum`, `edp`, `parfum`), `Eau de Toilette` (`eau de toilette`, `edt`), `Body Splash` (`body splash`, `body mist`,
`splash`) y `Colonia` (`colonia`, `eau de cologne`); gana la primera en ese orden y, si ninguna aparece, queda `''`. El tier
deportivo (`hockey`, `running`...) no corre para `Perfume`. `KW_PERFUME` ya no matchea `splash` pelado ni `colonia` como
subcadena (las antiparras `Base-X Splash` y la `Teja Colonial` eran `Perfume`). `POST /api/ml/renormalizar` actualiza la `sub_categoria` y el `rubro` de las filas guardadas, y unas `Perfume` mal clasificadas (los inflables `Splash` de Elmundodeljuguete) conservan la categoría hasta el próximo scrape del sitio.

**Moda de mujer por sustantivo líder, y `Bijouterie`** (`V92`). Las Pepas dejó 144 filas en `Otros`; quedan 15 (`llavero`, `aplique`,
`cuaderno`, `boligrafo`, `pin`: sin categoría). `IndumentariaClassifier` suma al final reglas por **primera palabra** del nombre
(`KW_*_LIDER`; `Remera con Aros` sigue siendo `Remera`): `blusa`/`camisola` → `Camisa`; `tapado`/`trench`/`parka`/`kimono` → `Campera`;
`babucha` → `Pantalón`; `enteriza` → `Enterito`; `chatita`/`guillermina de` → `Zapato`; `capucha`/`pañuelo` → `Bufanda` (con
`KW_PANUELO_VETO`: los pañuelos descartables no). `Bijouterie` es categoría nueva (aros, collar, choker, anillo, pulsera, broche,
scrunchie, hebilla, dije, brazalete): `CategoryClassifier` la chequea **antes** de `NonTextileGuard`, que veta esas palabras a propósito
(collares de mascota, anillos de sellado, broches de media sombra de Easy), y la protege `KW_BIJOUTERIE_VETO` (perro, gato, medida
`cm`/`mm`, `talla`, `reloj`, `inteligente`...). Un `Perfume para Auto` ya no es `Perfume`: `KW_LIMPIEZA_AUTO_LIDER` lo manda a `Limpieza de Auto`
(rubro `hogar`), junto a `aromatizante`. Canon 277.

**Belleza** (`V112`, `V113`, canon 290). El rubro `perfumeria` pasó a `belleza` y suma `Maquillaje`, `Cuidado de la Piel` y `Cuidado del Cabello`. `BellezaClassifier` corre antes de
`NonTextileGuard` (que veta `crema`/`shampoo`/`gel`/`protector solar` para las prendas): parte de `KW_BELLEZA_VETO` (mascotas, autos, pintura, madera, telas, `Perfume`/`Desodorante` en el nombre)
y `Maquillaje` suma `KW_MAQUILLAJE_VETO` (sets de juguete, el plural `Set De Maquillajes` de las jugueterías, estuches). Orden dentro del clasificador: labial-cuidado, `Maquillaje`, `Cabello`, `Piel`.
Una hoja curada fuera de belleza le gana a un nombre de belleza (y a `Perfume`). Sub-categorías: `Maquillaje` Labios/Uñas/Ojos/Rostro; `Piel` Protector Solar/Corporal/Facial;
`Cabello` Tintura/Shampoo/Acondicionador/Tratamiento; `Perfume` suma `Extracto` (`extrait`, antes de `Eau de Parfum`). Sin sub de deporte para las tres.

**`Desodorante` y `Llavero`** (`V93`, canon 279). `desodorante `/`antitranspirante` salen de `KW_PERFUME` a `KW_DESODORANTE`, que `AccesoriosClassifier`
chequea antes ("Desodorante ... fragancia X" es `Desodorante`); es categoría de `belleza` y no tiene subcategoría de perfume
(`SubcategoryResolver` sólo la da a `Perfume`). `Llavero` (`KW_LLAVERO`: `llavero`/`keychain` en cualquier parte del nombre) corre primero en
`CategoryClassifier`, antes de Figura Coleccionable/Juguete/Peluche y de `NonTextileGuard`, salvo que el nombre **arranque** con
mochila/bolso/cartera/riñonera; no pertenece a ningún grupo de rubro (el rubro sigue al sitio). `pin`/`pins` son líder de `Bijouterie`.
`V93` también realinea las `Perfume` guardadas sin palabra de fragancia (los inflables `Splash`, la `Teja Colonial`).

**`Vincha`, `Bandana` y `Traje Deportivo`** (`V94`, canon 282). `vincha`/`bandana` ya no son `Gorra` (`KW_VINCHA`/`KW_BANDANA`, antes de `KW_GORRA` en
`AccesoriosClassifier`; "Bermuda Bandana" sigue siendo `Bermuda`). `tracksuit`/`catsuit` son `Traje Deportivo` (`TrajeDeportivoClassifier`, antes de
`ConjuntoClassifier`) salvo una pieza suelta que arranca con campera/pantalón/...; Funko es siempre `Juguete` (primero en `CategoryClassifier`) y las
`Juguete` con `lego` tenían `sub_categoria = 'lego'` (desde `V96` son la categoría `LEGO`).

**`Camisaco`, `LEGO`, `TCG` y `Wall Panel`** (`V96`, canon 286). `camisaco` es `Camisaco` (`KW_CAMISACO`, antes de `Saco`; `KW_SACO` ahora usa
` saco ` con espacio, porque `saco ` terminaba `camisaco `). `blazer` sólo es `Saco` si **lidera** el nombre (`KW_SACO_BLAZER_LIDER`); "Nike Blazer
Low/Mid" son `Zapatilla Urbana`/`Skate` (`KW_URBANA_MODELO`/`KW_SKATE_MODELO`) y `Trailblazer` una `Mochila`; `mochila`/`backpack` vetan `Saco`.
`KW_TOP_VETO` (limpia, cepillo, bcaa, cápsula, proteína, whey, creatina) saca de `Top` los no-prenda, que siguen a su familia. `GymratTagger` nunca
marca `Camisa` ni `Chomba`. `LEGO` es una `Juguete` con la palabra `lego` entera (`KW_LEGO`), también cuando la `Juguete` viene de la hoja curada de Elmundodeljuguete (`CategoryClassifier.separarLego`, `V97`); `TCG` son los juegos de cartas coleccionables
(`KW_TCG`: tcg, trading card, booster pack/box, elite trainer box; o `card game`/`starter deck` junto a una franquicia de `KW_TCG_FRANQUICIA`), con
veto de taza/peluche/figura/consola (`KW_TCG_VETO`); un "Juego de Cartas" de fiesta sigue siendo `Juego de Mesa`. `SubcategoryResolver` da a la `TCG`
su franquicia (`pokemon`, `dragon ball`, `magic`, `yu-gi-oh`, `one piece`, `lorcana`, `digimon`) y ni `TCG` ni `LEGO` tienen subcategoría de deporte.
`Wall Panel` (`KW_WALL_PANEL`: wall panel, wallpanel, panel wpc) corre antes de `Placa Decorativa` en `ConstruccionClassifier`; el "panel ranurado" de
ferretería no es un wall panel.

**Sillas** (`V118`). `Silla` tiene `sub_categoria` por nombre: `gamer`, `oficina`, `infantil`, `exterior`, `comedor` (en ese orden de precedencia; sin señal queda vacía; `V146` suma al final una entrada de materiales de comedor que no mueve ninguna silla que ya tenía sub). El rubro lo decide la fila de
`categoria_rubro` (`V138`; antes `CategoryGroups.rubroDeSubcategoria`): `comedor`, `exterior` e `infantil` son `hogar`, `gamer` y `oficina` siguen en `oficina`, y un sitio con `rubro_forzado` conserva el suyo. Detalle y medición en `docs/DATABASE.md` (`V118`).

**Profundidad de `/picks`** (`V146`). Cinco categorías de `tecnologia` y `oficina` ganan subs por nombre, y la migración escribe las mismas reglas sobre lo guardado: `Webcam` por resolución (`4k`, `2k`, `full hd`, `hd`), `Impresión` suma `impresora 3d` y `filamento` (filamento y resina; una impresora 3D ya no queda como `impresora`), `Librería` (`Cartuchera`, `Carpeta`, `Cuaderno`, `Agenda`, `Arte`, `Marcador y Lápiz`, gana el primer sustantivo), `Combo de Actualización` por socket (`am4`, `am5`, `lga1700`, `lga1851`, con las regex de `V103`) y `Silla` suma materiales y artículos de comedor (`plástica`, `madera`, `tapizada`, `apilable`...) a `comedor`, en la última entrada para no mover ninguna silla que ya tenía sub. Las reglas por regex viven en `SubsPorNombre` (la de `Combo` en `HardwareSubcategoryResolver`); `Librería` ya no recibe el tier 2 deportivo (una cartuchera con `Basket` en el nombre es `Cartuchera`: la regla corre antes). Detalle y medición en `docs/DATABASE.md` (`V146`).

**Fugas y subs de `tecnologia`, lote 2** (`V147`). Dos cambios. (1) `AccesorioDeEquipoReglas`, la primera regla de `TechClassifier` (después del veto de prendas y antes del veto de accesorios, que devolvía el soporte o la funda a la hoja curada, es decir a `Notebook`): si el nombre habla de una tablet, una notebook o un micrófono y **abre** con el sustantivo de un accesorio, no es ese equipo. Un soporte, base o cooler de notebook es `Soporte Laptop`; una funda, bolso o morral, `Mochila` (sub `notebook`); un cuaderno `Notebook`, `Librería`; lo que se vende para una tablet (funda, protector, lápiz, soporte, cargador) y los e-readers, `Otros` (no es de celular: `CelularClassifierTest`), salvo un teclado o una funda con teclado (`Teclado`) y un joystick (`Joystick`); una webcam que nombra su micrófono, `Webcam`; un soporte, brazo, pie o filtro de micrófono, `Otros`. Se devuelve la categoría (incluida `Otros`) en vez de `""` justamente para que la hoja curada no la rescate. No se creó ninguna categoría. (2) Subs por nombre en `SubsPorNombre`: `Micrófono` (`Corbatero` > `Inalámbrico` > `USB` > `Condensador` > `Dinámico`), `UPS` (`UPS` > `Estabilizador`), `Tablet` (`Kids` > `iPad` > `Samsung` > `Lenovo`; Xiaomi, con 8 filas, no tiene), `Notebook` (`gamer` y `oficina`, las del tier de palabras clave, siguen ganando; después `macbook`, `core ultra` antes que `intel core`, `básica` para Celeron, Pentium, Athlon y la serie N, `ryzen`) y `Accesorio Gaming` por plataforma, con los valores y el orden de las reglas de `Consola`. La migración escribe las mismas regex sobre lo guardado. Detalle y medición en `docs/DATABASE.md` (`V147`).

**Fugas y subs de `tecnologia` y `oficina`, lote 3** (`V148`). Dos cambios. (1) `AccesorioDeEquipoReglas` suma contextos, con el mismo criterio del sustantivo que abre el nombre: un teclado musical (`Yamaha`, `Casio`, piano u órgano + teclado) y su soporte no son `Teclado` (`Otros`, donde ya vivían los instrumentos); una `Fuente` que no es de PC (conmutada, LED, CCTV, 12/24/48 V, Hue) es `Iluminación`, un inyector PoE `Networking`, un cargador USB / PD `Celular` (sub `Cargador`, que ahora también lee `fuente`), un bebedero `Accesorio para Mascota`, un amplificador `TV y Audio`, un molde de silicona `Bazar`; los periféricos que sólo nombran la notebook (parlantes, auriculares, disco, monitor, mouse, teclado y combos, micrófono, hub y adaptador no inalámbricos), con o sin marca antes (`Dehuka`, `Tucano`, `Macally`...), van a su categoría (`TV y Audio`, `Auricular`, `Almacenamiento`, `Monitor`, `Mouse`, `Teclado`, `Micrófono`, `Cable`), una funda o mochila con marca a `Mochila`, "Soporte para Portátiles" a `Soporte Laptop` y un nombre que abre con `Tablet` es `Tablet` aunque diga "SSD" y "11 pulgadas". (2) Subs: `Teclado` suma `Combo teclado + mouse` (nombra los dos; gana a `mecánico`/`inalámbrico`/`gamer`), `Mouse` suma `ergonómico` (vertical, trackball, Lift / MX Ergo, o "ergonómico" sin gamer, Razer ni RGB; un gamer que lo dice sigue `gamer`), `Cooler` queda `líquida` (ahora también `watercooler`, `líquido`, `coreliquid`, `masterliquid`; nunca pasta ni pad) > `gabinete` > `pasta` > `Cooler de aire` (CPU, socket, torre, línea de modelo) > `Ventilador` (el viejo `aire` del tier de palabras clave no tenía filas y se retiró), `Mini PC` queda `Barebone` > `AMD Ryzen` > `Intel` y `Escritorio` suma `Gamer` después de `Motorizado`. El tercer nivel de `/picks` suma `NivelLiquida` (`Cooler`, radiador en mm: `120mm`, `240mm`, `280mm`, `360mm`), sobre `radiadorMm` de `CoolerSpecsReader`, que ahora lee también `watercooler`, `líquido`, `coreliquid` y `masterliquid` como líquida; no hay columna nueva. La migración escribe las mismas regex sobre lo guardado. Detalle y medición en `docs/DATABASE.md` (`V148`).

**Subs de `Gabinete` por tipo** (`V149`). `SubsPorNombre` suma `Gabinete`, con las reglas en este orden: `Con fuente` (nombra fuente, psu o una potencia; no `S/Fuente` ni `solo fuente SFX`), `Panorámico` (panoramic, pano, pecera, dual chamber, vista, view), `Mini / Micro` (itx, micro-atx, matx, mini tower, mini; no con un teclado en el nombre), `Full Tower` (full tower, e-atx) y `Airflow / Mesh`; el resto queda vacío, sin adivinar "Mid Tower". Además `AccesorioDeEquipoReglas` manda a `Cooler` el ventilador "para gabinete" (nombre que abre con ventilador / fan, con el token `gabinete`; no si dice water, AIO o líquido). La migración repite las mismas regex.

**Electrodomésticos chicos y TV y Audio** (`V128`). `SubcategoryResolver` delega en `ElectroSubcategoryResolver`, que le da `sub_categoria` a `Pequeño Electrodoméstico` (13 valores, de `Cafetera` a `Tostadora y Sandwichera`) y a `TV y Audio` (10, de `Barra de Sonido` a `Tocadiscos`) por el **sustantivo líder** del nombre. Cada regla es `cat|sub|líderes|alguna|veto` y gana la primera que dispara: el nombre (sin acentos, con `/ : , ; + ( ) [ ]` como espacios, tras el prefijo de venta, `set`, `kit` y `mini`) debe empezar con un líder, contener alguna de `alguna` si la hay y ninguna de `veto`. Por eso "Soporte para Smart TV" es `Soporte`, "Accesorio para cafetera" es `Accesorio y Repuesto` y "Combo Licuadora + Batidora" es `Licuadora y Exprimidor`. Sin regla queda `''`, sin catch-all, y ninguna de las dos categorías recibe el tier 2 deportivo. El mismo vocabulario escribe `V128` sobre lo guardado (`V128ElectroTvAudioAgreementTest` lo vigila). Con sub, el precio se puntúa contra `<categoría>|<sub>` (ver "Sub-categoría en la clave de precios"): el efecto aparece en el próximo `aplicar`.

**Iluminación y Mueble** (`V129`). `SubcategoryResolver` delega en `HogarSubcategoryResolver` (mismo mecanismo, `LeadingNounRules`, y mismo formato de reglas que el electro) para darle `sub_categoria` a `Iluminación` (14 valores, de `Aplique` a `Velador`) y a `Mueble` (13, de `Alacena` a `Zapatero`) con las palabras del comercio argentino: la lamparita es `Lamparita`, no `Lámpara`. `lámpara`, `led` y `luz` no deciden solos, manda el segundo sustantivo ("Lámpara LED E27" es `Lamparita`, "Lámpara colgante" es `Colgante`, "Lámpara escritorio" es `Velador`); un combo, kit o set de cocina es `Cocina Modular`, y uno de otra cosa se lee por la primera pieza que nombra. `Placard`, `Mesa` ratona o de comedor y `Esquinero` quedan sin sub a propósito. Ninguna de las dos categorías recibe el tier 2 deportivo; `V129` escribe lo mismo sobre lo guardado (`V129HogarAgreementTest`). El precio se puntúa contra `<categoría>|<sub>` desde el próximo `aplicar`.

**Ropa de Cama y Colchón** (`V130`). `CamaSubcategoryResolver` usa el mismo mecanismo (`LeadingNounRules`). La ropa de cama (8 valores, de `Acolchado` a `Protector`) sale del sustantivo líder; el colchón (6 valores) siempre lidera con colchón o sommier, así que su sub es el **tamaño en plazas** (`1 Plaza`, `1 1/2 Plaza`, `2 Plazas`, `2 1/2 Plazas`, `Queen`, `King`), leído de las plazas o de las medidas del nombre; `King Koil` es una marca, no un tamaño. Sin tamaño o sin ser colchón (protector, base, cama) queda sin sub. `V130` escribe lo mismo sobre lo guardado (`V130CamaAgreementTest`). El precio se puntúa contra `<categoría>|<sub>` desde el próximo `aplicar`: un colchón de 1 plaza ya no se compara con uno King.

**Herramienta Manual** (`V131`). `HerramientaSubcategoryResolver` usa el mismo mecanismo (`LeadingNounRules`) y le da 12 valores por sustantivo líder con los nombres de una ferretería (`Pinza y Alicate`, `Llave y Tubo`, `Corte y Limado`, `Medición`, `Juego y Set`...). `set`, `kit` y `juego` se saltean: manda la herramienta que sigue. Toda regla veta las palabras de potencia (eléctrica, batería, `18v`, neumática, taladro), así que un taladro mal clasificado queda sin sub. `V131` escribe lo mismo sobre lo guardado (`V131HerramientaAgreementTest`); el precio se puntúa contra `<categoría>|<sub>` desde el próximo `aplicar`.

**Bicicleta** (`V132`). `BicicletaSubcategoryResolver` usa el mismo mecanismo (`LeadingNounRules`), pero como todo nombre lidera con `bicicleta` la sub es el **tipo** (`Mountain Bike`, `Paseo y Playera`, `Ruta`, `Urbana / Fixie`, `BMX`, `Plegable`, `Eléctrica`, `Infantil`, `Triciclo`, `Camicleta`): sale de una palabra explícita y, si no hay, del **rodado** (R27,5 y R29 son mountain bike, R12 a R16 infantil). R26 solo no decide. Una bici fija o de spinning es equipo de gimnasio y queda sin sub. `V132` escribe lo mismo sobre lo guardado (`V132BicicletaAgreementTest`); el precio se puntúa contra `<categoría>|<sub>` desde el próximo `aplicar`: una bici infantil ya no se compara con una mountain bike.

**Hardware por plataforma** (`V103`). `SubcategoryResolver` le da `sub_categoria` a `CPU` y `Motherboard` (`am4`, `am5`, `lga1700`, `lga1851`,
`lga1200`, `lga1151`), `RAM` (`notebook`, `ddr5`, `ddr4`, `ddr3`), `GPU` (`nvidia`, `amd`, `intel`), `Auricular` (`inalámbrico`, `gamer`, `oficina`,
`in-ear`) y `PC` (`gamer` si lleva GPU dedicada, `oficina` si no); `Gabinete` no tiene. Lee tokens alfanuméricos del nombre, no el nombre con
espacios: `AM5,`, `S.1700` y el pegado `S1700` cuentan. El socket sale de `SocketDeNombre` (`ar.scraper.model`, el mismo que los lectores de `pcs`):
token explícito, si no la generación del modelo de CPU (`Ryzen 5 9600X` → `am5`, `i5 10400` → `lga1200`, `Celeron G4900` → `lga1151`) o el chipset de
la mother (`B650` → `am5`, `B460` → `lga1200`). AM3, LGA2011 y Xeon quedan `''`. Sin token DDR, la RAM toma la generación de la velocidad
(≥ 4800 MHz `ddr5`, 2133-3600 `ddr4`, ≤ 1866 `ddr3`; DDR2 queda `''`). En `Auricular`, `in-ear` va primero si dice buds/TWS/true wireless, luego
`inalámbrico` > `gamer` (líneas de gaming conocidas, 7.1/surround/RGB) > `oficina` (Logitech `H###`/Zone, Genius `HS-###`). Las categorías de tecnología
ya no reciben el tier 2 deportivo: el `tenis` de un `Videojuego` era una fuga. Desde `taxonomia-profundidad` T2 la regla es una lista de permitidas, no de excluidas (párrafo siguiente).

**El tier 2 deportivo es una lista de permitidas.** `sub_categoria` es el eje del tipo de producto; el deporte vive en `deporte` (`V59`). `SubcategoryResolver.admiteDeporte` deja el tier 2 sólo a las categorías de indumentaria y calzado (`CategoryGroups.esIndumentariaOCalzado`), a las de deporte (`esCategoriaDeporte`) y a `Otros`/`Conjunto` (`esCategoriaOtras`: sin clasificar, puede ser ropa deportiva). Todo lo demás (`Pintura`, `Juguete`, `Juego de Mesa`, `Bazar`, `Termo y Botella`, `Toalla`, `Conservadora`...) ya no recibe `natación`, `fútbol`, `básquet`... en la sub: una `Pintura` "para pileta" era `natación`, un `Juguete` "pelota de fútbol" era `fútbol`. Medido en una copia de la base (filas activas), `renormalizar` vació 117 subs de esas categorías y no movió ninguna fila de las permitidas ni ningún `deporte`. Una categoría nueva fuera de indumentaria, calzado y deporte no necesita nada: ya no recibe sub de deporte. `subsPosibles` aplica el mismo criterio (lo lee `V151SubCategoriaLookupTest`); no hubo migración porque ningún chip de `sub_categoria_chip` ofrecía un deporte fuera de esas categorías.

**Hogar con sub por sustantivo líder** (`V162`). `MenajeSubcategoryResolver` (mismo mecanismo `LeadingNounRules`, registrado en `SubcategoryResolver.POR_SUSTANTIVO`) le da sub a diez categorías que tenían ~100 % sin sub, con los nombres que usa el comercio argentino: `Bazar` (12: `Vaso y Copa`, `Vajilla y Servicio`, `Utensilio de Cocina`, `Mate y Accesorios`, `Molde y Asadera`, `Sartén y Wok`, `Contenedor y Frasco`, `Olla y Cacerola`, `Cuchillo`, `Cubiertos`, `Taza y Jarro`, `Jarra y Botella`), `Decoración` (7), `Termo y Botella` (4), `Mesa` (7), `Cortina` (5), `Caja y Canasto` (4), `Sillón` (6), `Cama` (5), `Grifería` (6) y `Maceta` (8). Medido sobre las filas activas de una copia de la dev DB tras `renormalizar` (2026-12-08): `Bazar` 86,1 %, `Decoración` 89,5 %, `Termo y Botella` 99,4 %, `Mesa` 82,6 %, `Cortina` 97,5 %, `Caja y Canasto` 97,2 %, `Sillón` 89,1 %, `Cama` 99,8 %, `Grifería` 89,7 %, `Maceta` 93,8 %; cada una con una muestra de 40 filas leída a mano. Dos reglas del mecanismo mandan acá: `caja` y `de` son prefijos de venta, así que `Caja Organizadora` lidera con `organizadora`; y las líneas de Oxford (`Unni Avela - Juego De Vajilla`) llevan la marca como primer sustantivo, por eso son reglas con `alguna` (marca como líder, `vajilla`/`platos`/`jarros` como señal). **`Cama` es el tipo, no la plaza**: el tamaño no es tipo de producto y, leído del nombre (80x190, 1 1/2, queen…), no pasa del ~79 % porque `King Koil` es una marca; el tamaño de un colchón ya vive en `Colchón` y en `producto_attr_colchon`. **Una sub no legitima una fila de otra categoría**: las sillas de `Mesa` y `Sillón`, las sillas de auto de `Sillón` y los accesorios de baño de `Grifería` están mal clasificados y quedan sin sub (`KNOWN_ISSUES.md`). **`Maceta` es la única categoría cuya sub es un material** (decisión de Santi, 2026-12-08): `Plástico`, `Cerámica`, `Fibrocemento`, `Barro y Terracota`, `Metal`, `Fibra de Vidrio`, `Fibra Natural y Ratán` y `Madera`. El tipo (`Maceta` 92 %, `Portamaceta`, `Jardinera`) casi no separa nada, el material sí; la regla lee el material del nombre con la maceta (o portamaceta, macetero, jardinera) como sustantivo líder, y a falta de uno no hay sub.

**Hogar con sub por sustantivo líder, segunda tanda** (`V163`). `CasaYMascotaSubcategoryResolver` (mismo `LeadingNounRules`, registrado en `SubcategoryResolver.POR_SUSTANTIVO`) le da sub a nueve categorías más: `Toalla` (8: `Juego de Toallas`, `Toalla de Baño`, `Toalla de Playa y Microfibra`, `Toallón`, `Toalla de Mano y Rostro`, `Bata`, `Poncho`, `Toalla de Piso y Alfombra de Baño`), `Artículo de Limpieza` (12), `Accesorio de Auto` (11, incluido `Accesorio de Moto`: baúles, alarmas e intercomunicadores que dicen moto), `Estantería` (6), `Accesorio de Baño` (7), `Parrilla` (7), `Accesorio para Mascota` (10), `Cama para Mascota` (4) y `Máquina de Jardín` (6). Medido sobre las filas activas de una copia de la dev DB tras `renormalizar` (2026-12-08): `Toalla` 98,0 %, `Artículo de Limpieza` 97,2 %, `Accesorio de Auto` 97,5 %, `Estantería` 99,4 %, `Accesorio de Baño` 86,4 %, `Parrilla` 98,3 %, `Accesorio para Mascota` 88,8 %, `Cama para Mascota` 98,1 %, `Máquina de Jardín` 99,3 %; cada una con una muestra de 40 filas leída a mano (0 a 3 errores, los vetables se vetaron). Reglas del mecanismo que mandan acá: `set`, `kit`, `combo` y `de` son prefijos de venta, así que un `Set de Baño` lidera con `baño` y la regla del set usa un líder comodín (`" "`) con `set` como señal; los neumáticos lideran con la medida (`225/45 R17`), que el normalizador reduce a `r17`; `Cort.Cesped` y `Bord.` llevan el punto pegado y son sus propios líderes. **Una sub no legitima una fila de otra categoría** (como en `V162`): alfombras, cortinas, mamparas, duchadores y flexibles dentro de `Accesorio de Baño`, camas y mantas dentro de `Accesorio para Mascota`, alfombras dentro de `Toalla` quedan sin sub (`KNOWN_ISSUES.md`). **`Alimento para Mascota` va por animal** (`V164`; decisión de Santi 2026-12-08: por animal): `Perro` y `Gato`, sacados de la palabra (perro, gato, kitten, cachorro, puppy) o de una marca o línea de un solo animal. Medido tras `renormalizar` sobre una copia: 751 de 793 filas activas con sub (94,7 %: 461 `Perro`, 290 `Gato`); muestra a mano de 40, 0 errores. Un nombre sin animal (`Royal Canin Urinary S/O`, snacks genéricos) o con los dos queda sin sub; `Cachorro` y `Gatito` no son subs y no hay otro animal material (ave, pez, roedor: 0 a 1 fila). **`Alfombra` no se siembra**: sólo los subs con señal propia en el nombre (`Felpudo y Limpiapiés` 79, `Alfombra de Baño` 75, `Alfombra Infantil y de Juego` 21, `Alfombra de Cocina y Exterior` 12, `Bajada de Cama` 9 de 459 filas activas) suman 42,7 %, y llegar al 98 % exigía un tipo por defecto (`Alfombra de Living y Dormitorio`) que se asignaba a cualquier alfombra sin otra pista, una sub comodín; sin él no pasa el piso del 80 %.

**Construcción con sub por sustantivo líder** (`V165`). `ConstruccionSubcategoryResolver` (mismo `LeadingNounRules`, registrado en `SubcategoryResolver.POR_SUSTANTIVO`) le da sub a nueve categorías de ferretería y corralón que tenían ~100 % sin sub, con los nombres del rubro argentino: `Pintura` (14, `Esmalte Sintético`, `Látex`, `Impregnante y Protector de Madera`, `Aerosol`…), `Impermeabilizante` (6), `Accesorio de Caño` (9), `Herraje` (7), `Herramienta Eléctrica` (16), `Revestimiento` (6), `Tornillo` (6), `Llave de Luz` (4) y `Fijación` (6). Medido tras `renormalizar` sobre una copia, sobre filas activas: `Pintura` 97,2 %, `Herraje` 98,7 %, `Accesorio de Caño` 98,4 %, `Impermeabilizante` 93,2 %, `Fijación` 91,3 %, `Herramienta Eléctrica` 90,4 %, `Tornillo` 90,0 %, `Llave de Luz` 87,8 %, `Revestimiento` 83,2 %. `Accesorio de Pintura` (59,2 %), `Taladro` (75,5 %) y `Accesorio de Herramienta` (79,0 % una vez quitados los subs que etiquetaban `Clavo`, `Protección Personal`, `Lubricante`, `Cinta Adhesiva` y `Herramienta Manual`) quedaron bajo el piso de 80 % y no reciben sub: sin árbol parcial. Ninguna regla es comodín; cada sub exige una señal en el nombre, y un veto (`sintetico`, `madera`) saca de la sub a lo que sólo comparte una palabra. `Esmalte Acrílico` va a `Esmalte al Agua`; `aerosol` no marca `Membrana Asfáltica`.

**Juguetería con sub por sustantivo líder** (`V166`). `ArticuloDeBebeSubcategoryResolver` y `FiguraColeccionableSubcategoryResolver` (mismo `LeadingNounRules`, registrados en `SubcategoryResolver.POR_SUSTANTIVO`) le dan sub a dos categorías de juguetes que tenían ~100 % sin sub. `Artículo de Bebé` (98,1 % de las filas activas, medido tras `renormalizar` sobre una copia): `Cochecito y Coche`, `Cuna y Corralito`, `Chupete y Tetina`, `Andador y Caminador`, `Mamadera y Alimentación`, `Lactancia`, `Pañales y Cambiador`, `Monitor y Baby Call`, `Gimnasio y Juego`, `Higiene y Cuidado`, `Huevito y Silla de Auto`, `Seguridad del Hogar`, `Accesorio de Cochecito`, `Mecedora y Hamaca`. `Figura Coleccionable` (87,5 %): `Amiibo`, `Figura Mini de Videojuego` (World of Nintendo), `Blind Box y Miniatura` (Re-Ment, gashapon, caja sorpresa), `Figura Articulada` (Nendoroid, Figma, action figure), `Figura de Premio` (Banpresto, DXF, Q Posket) y `Estatua y Diorama` (Iron Studios; las figuras `Minico` quedan sin sub). Los nombres de juguete suelen abrir con la marca o la franquicia: la regla es una lista de líderes de LÍNEA (`amiibo`, `re-ment`, `iron studios`, `world of nintendo`, `banpresto`...) con una señal de tipo obligatoria en `alguna` (`blind box`, `estatua`, `action figure`, `prize`...), nunca la franquicia sola, y un veto de `peluche`/`plush`, constructores y `playset`/`pista`, que son filas de `Peluche` o `Juguete` y quedan sin sub. La franquicia y la marca siguen en `producto_attr_juguete` (F7): la sub es el tipo. `Juguete`, `Peluche` y `Juego de Mesa` no tienen sub (64 %, 68 % y 65 % en el mejor eje; `docs/KNOWN_ISSUES.md`); los Funko, `LEGO` y `TCG` no cambian. No cambia ningún `rubro`, `genero` ni `categoria` (renormalizar sobre la copia: 0 cambios en 199.814 filas).

**Líneas de juguetes y figuras** (`V182`). `LineasDeJuguetesClassifier` corre primero entre las familias de tiempo libre: el nombre de un coleccionable suele ser marca + franquicia + personaje, sin sustantivo, y palabras como `Rides`, `Kenner` o `Suit` lo mandaban a calzado o ropa. Decide por línea (`Playmobil`, `Hot Toys`, `Model Kit`) o por franquicia **y** fabricante (`Star Wars` + `Hasbro`), nunca por la franquicia sola. `KW_LINEA_VETO` deja afuera la ropa, los accesorios y los videojuegos licenciados. `Black Series` no es una línea: también lo es de herramientas Lusqtoff. `Figura Coleccionable` suma la sub `Model Kit`; en Blinktrash 454 de 472 figuras tienen sub.

**Rompecabezas, juegos de mesa, libros y golosinas** (`V191`). `JuegosYLibrosSubcategoryResolver` prueba reglas en orden y gana la primera; `Rompecabezas` se divide por la mayor cantidad de piezas del nombre. `ReubicacionPorNombre` saca los rompecabezas de `Juego de Mesa` y `Juguete`, salvo accesorios (tapete, organizador) y juegos que solo los mencionan. La sub `Golosinas` de `Alimentos` tiene su propia fila en `categoria_rubro` y va a `juguetes`.

**Electro y tecnología con sub** (`V167`). `AireVentiladorAspiradoraSubcategoryResolver` (`LeadingNounRules`, registrado en `SubcategoryResolver.POR_SUSTANTIVO`) arma tres árboles por tipo de producto, medidos tras `renormalizar` sobre una copia (filas activas): `Aspiradora` 80,4 % (`Vertical e Inalámbrica`, `Robot`, `Polvo y Agua e Industrial`, `Trineo y Ciclónica`, `De Mano y Portátil`, `Limpia Tapizados`), `Ventilador` 94,2 % (`De Techo`, `De Pie`, `Turbo e Industrial`, `De Mesa y Escritorio`, `De Pared`, `Portátil y USB`; `Turbo e Industrial` va antes que `De Pie` y `De Pared` y se veta cuando la fila dice `de pie`, `techo`, `de mesa` o `escritorio`) y `Aire Acondicionado` 97,2 % (`Split`, `Ventana`, `Portátil`; `inverter`, `frío/calor` y `A.A.SP` cuentan como `Split`). Una regla vacía al principio de `Aspiradora` veta piscina y limpiavidrios, que no son aspiradoras de piso. `Cámara` y `Cable` ya tenían subs que describían una característica en una parte del catálogo; `SubsDeAmpliacion` (regex sobre tokens, igual que `SubsPorNombre`) agrega subs de TIPO que se consultan **después** de la regla vieja, por lo que una fila que ya tenía sub la conserva: `Cámara` 83,2 % (`Seguridad`, `Acción y 360`, `Digital y Fotográfica`, `Instantánea`; vetos por sustantivo líder de accesorio y de `mic`, `flow`, `link`, `luna`, `mascara`) y `Cable` 90,1 % (`audio`, `Tipo C y Lightning`, `Cable de Red`, `Interno de PC`, más `poder` y `video` por señales nuevas). La regla es que una sub es el TIPO de producto: la resolución de un monitor, el vidrio o el RGB de un gabinete son specs (atributos tipados, F2) y una sub de característica con primer-match-gana esconde las demás, así que `Monitor` (59,0 % con `portátil` y `ultrawide`) y `Gabinete` (34,2 % con `Mid Tower`) no se amplían; lo único que cambia en `Monitor` es que `qhd` ya no es `4k` (26 filas quedan sin sub). El orden de las reglas importa en `Cámara` (`Digital y Fotográfica` antes que `Acción y 360`: una `SJCAM ZV100` digital no es una cámara de acción) y en `Cable` (`video`, `Cable de Red` y `audio` antes que `Tipo C y Lightning`). `Organización` (66,2 %) y `Libro` (57,8 %) no tienen sub nueva (`docs/KNOWN_ISSUES.md`). El armador de PCs (`ar.scraper.pcs`) no lee ninguna de estas subs. No cambia ningún `rubro`, `genero` ni `categoria` (renormalizar sobre la copia: 0 cambios en 199.814 filas).

**Prendas de arriba sin sub nueva por tipo (T7b, sin migración).** `Remera`, `Musculosa`, `Buzo`, `Campera`, `Camisa`, `Chomba` y `Top Deportivo` no recibieron un árbol de tipo de prenda: medido sobre los nombres activos, ninguna llega al 80 % ni con señales que ya rozan el catch-all (mejores coberturas: `Camisa` 75,4 %, `Chomba` 73,5 %, `Top Deportivo` 52,6 %, `Buzo` 49,8 %, `Remera` 43,0 %, `Campera` 40,8 %, `Musculosa` 37,0 %; detalle en `docs/KNOWN_ISSUES.md`). Siguen valiendo los subs de `SUBCATEG_TIER1` que ya existían (`compresión`, `deportiva`, `manga larga`, `oversize`, `estampada` en `Remera`; `hoodie` en `Buzo`; `polar`, `rompevientos`, `outdoor` en `Campera`; `lino`, `cuadros`, `oxford`, `denim` en `Camisa`), y el deporte sigue fuera de la sub (T7a). `MarcasPicksView.etiquetaDeCategoria` depende del valor exacto `compresión` en `Remera`. Los constructores de outfits y el recomendador leen la sub sólo como rasgo genérico (`RasgosBase`, `TasteProfile`), sin ningún valor fijo de estas categorías.

**Prendas de abajo, calzado y accesorios por tipo (T7c–T7e, `V169`).** Se midió cada categoría sobre los nombres activos antes de escribir Java. Solo `Botines` y `Ojotas` pasan el 80 %: `CalzadoSubcategoryResolver` (regex sobre el texto con `GamingReglas.tokens`, registrado en `SubcategoryResolver` antes de `POR_SUSTANTIVO`; `Botines` sale de `SUBCATEG_TIER1`) rotula `Botines` por el terreno del taco (`campo`: `fg`/`mg`/`sg`/`terreno firme`/`con tapones`; `césped sintético`: `tf`/`turf`/`ag`/`artificial`/`society`; `futsal`: `ic`/`in`/`indoor`/`cancha cubierta`/`sala`; el terreno firme gana si el nombre trae los dos, y rugby queda sin sub) y `Ojotas` por tipo (`clog` y `slide` por la palabra específica, y entre `ojota` y `sandalia` gana la que aparece primero). El deporte no es sub y la línea de modelo (`Phantom`, `Predator`, `Havaianas`) es un atributo. Medido tras `renormalizar` sobre una copia: `Botines` 82,0 %, `Ojotas` 97,4 %, 0 cambios de categoría/rubro/género/deporte. `Pantalón`, `Short`, `Calza`, `Bermuda`, `Malla`, `Medias`, las cuatro `Zapatilla*`, `Sneaker`, `Mochila`, `Bolso`, `Gorra`, `Guantes`, `Lentes` y `Accesorio Deportivo` no llegan (7,7–79,6 %, detalle en `docs/KNOWN_ISSUES.md`): el nombre es `<categoría> <marca> <línea> <género>` y el corte, el largo o el tipo no aparecen. Siguen valiendo los subs por tipo que ya tenían.

**El sustantivo líder manda en la prenda; sin sustantivo manda la hoja del sitio** (`PrendaLider`, `FamiliasDePrenda`). El orden de las keywords de `IndumentariaClassifier` decidía antes que el sustantivo con que arranca el nombre: `Zapatillas ... Denim` era `Jean`, `Zapatillas Fila Euro Jogger` era `Jogging`, `Guantes adidas Predator` era `Botines`, `Calza ... Ankle` era `Botas`, `Chomba jersey` era `Sweater`, `Gorra Havaianas` era `Ojotas`, `Gafa ... Technium` era `Zapatilla Running`, y `KW_CALZA` ("calza" sin borde de palabra) convertía el raw `Hombre > Calzado` de Nike en `Calza`: 869 zapatillas de Nike y 22 de Equus. Ahora `CategoryClassifier` pasa el resultado por **un paso de conciliación** (`PrendaLider.reconciliar`, una clase aparte, datos y no ramas): una tabla de grupos (`grupo|categoría por defecto|categorías compatibles`) y dos tablas de palabras que la usan, una por **sustantivo líder del nombre** (`LeadingNounRules`, el mismo motor de las subs, con prefijo de venta, `set`, `kit` y `mini` salteados) y otra por **tramo de la hoja** (`Hombre > Calzado`, `Ropa > remeras-camisetas`; `hombre`, `mujer`, `niños` y similares se saltan hacia el tramo de arriba). Reglas: (1) si el nombre arranca con un sustantivo de la tabla y la categoría que salió no es compatible con él, gana el sustantivo (`Zapatillas ... malla` queda `Zapatilla*`, no `Malla`; `Short de baño` queda `Malla`, `Bermuda Jean` queda `Bermuda`); (2) sin sustantivo de prenda, la hoja del sitio fija la familia y la keyword sólo refina **dentro** de ella (`Nike Stride` en `remeras-camisetas` es `Remera`, `Nike Reax 8 SL` en `Calzado` es `Zapatilla`); (3) un sustantivo gana sobre una hoja que no coincide (`Campera tejida` bajo `Sweaters` sigue siendo `Campera`); (4) sólo se corrige una categoría que ya es una prenda (`FamiliasDePrenda`) o una fuga por palabra suelta (`Peluche`, `Alimentos`), nunca un `Mueble` o un `Juguete`; (5) el relleno de `Otros` (`Chinelas`→`Ojotas`, `Zapatos`/`Guillerminas`/`Náuticos`→`Zapato`, `Remerón`→`Remera`, `Jog`→`Jogging`, `Piluso`→`Gorro`, `Botinero`/`Morral`/`Necessaire`/`Tote bag`/`Paletero`/`Raquetero`→`Bolso`, `Lente de sol`→`Lentes`, `Cuello térmico`→`Bufanda`, `Crop`→`Top`, `TopMega`→`Bicicleta`, y `Raqueta`/`Palo`/`Bocha`/`Grip`/`Inflador`/`Silbato`/`Antivibrador`/`Pizarra táctica`/`Patas de rana`→`Equipamiento Deportivo`, `Venda`/`Pantorrillera`/`Gemelera`/`Cabezal`/`Protector bucal`/`Tapones de oído`/`Clip nasal`→`Accesorio Deportivo`) corre **al final**, después del árbol y del raw, y sólo en `rubro` `indumentaria` o `deporte` (una `Valija` de juguete o un `Cabezal` de ducha no son ropa ni deporte); (6) `KW_CALZA` ahora es la palabra (`calza `, `calzas`, `calza-`, `calza/`, `calza,`): `calzado` ya no es `Calza`. `NonTextileGuard` no cambia: `Zapatillas Asics Gel Nimbus` sigue vetada por `gel`, pero el relleno final la manda a `Zapatilla*`. **`POST /api/ml/renormalizar` lee la hoja sin cambio de esquema**: `SitioCategoriaPort.rutaPorOrigen` arma la ruta (`padre_id` recursivo, una consulta por sitio) y `NormalizerService` se la pasa al clasificador como `hoja`; el `raw` sigue siendo la categoría guardada, así que una `Calza` mal guardada se repara sin volver a scrapear y una segunda corrida escribe 0 filas (`PrendaLiderRenormalizarTest`). **El modelo de texto se entrenó con las etiquetas viejas** (zapatillas de Nike como `Calza`) y a confianza >= 0,80 las devolvía: `MlEnricher` no acepta una `categoriaML` que cruce de familia (`FamiliasDePrenda.cruzaDeFamilia`: calzado, torso, piernas, interior, medias, accesorio, bolso), junto al guard de `CategoriasPartidas`; dentro de la familia sigue refinando (`Remera`→`Musculosa`), y el reentrenamiento ya aprende las etiquetas corregidas. Medido sobre las 174.424 filas activas de la dev DB, clasificador de master contra el nuevo (`odd/contra.py`, 25.828 filas con hoja legible): contradicciones 1.525 (5,9 %) → 158 (0,61 %); 39 son `Campera tejida` de Equus bajo `Sweaters` (la hoja miente, la fila está bien) y unas 40 son sets o `Guantes Training` que la medición cuenta como contradicción sin serlo. `Otros` en indumentaria 1.116 → 456 (renormalizar), de los que 97 pasaron después a `Corbata` y `Body` (`V175`). Filas cuya categoría no cambia: 0 diferencias en `sub_categoria`, `deporte`, `segmento` y `rubro`.

**`Corbata` y `Body`** (`V175`). `Corbata` la dan `corbata`, `corbatín` y `moño` como sustantivo líder; `moño` se mira en el nombre con su `ñ` (sin acentos es `mono`, un `Enterito`: ahí estaban los 46 moños de Equus) y no cuenta si el nombre habla de pelo, cabello, regalo o vincha. `Body` la dan `body`, `bodysuit` y `leotardo`, con veto de perfumería, suplementos y aparatos (`splash`, `mist`, `lotion`, `advance`, `groomer`, `band`…). Cada una es su propia familia en `FamiliasDePrenda`: el modelo de texto y el zero-shot de imagen no las conocen, así que no pueden moverlas a otra prenda. `Body` es categoría femenina en `GenderResolver`, salvo señal infantil o masculina.

El sustantivo líder también gana sobre una palabra de GPU o de auricular en `TechClassifier`: `Water Cooler ... Titan 240 RX`, `Pasta Térmica ... Para
Cpu / Gpu`, `Gabinete ... GPU Mount`, `Fuente ... Para GPU` y `Mouse ... RX` ya no son `GPU` (`KW_NO_GPU_LIDER`); `Soporte`/`Rig` para una placa o unos
auriculares es un accesorio (`KW_SOPORTE_LIDER`); un combo, un mouse o un reloj que trae un auricular no es `Auricular`; `Headphone Jack` es una salida
de audio; los `My Arcade` son `Consola`; y `Combo Actualización ...` es `Combo de Actualización` aunque liste una RAM. `KW_GPU` pide un modelo:
` rx 4..9`, ` arc a3/a5/a7/b5/pro `.

**Género fijo por sitio.** `NormalizerService.GENERO_FIJO_POR_SITIO` (sitio → género) gana
sobre todo: `elmundodeljuguete` → `infantil`, `equus` → `hombre`, `laspepas`, `ayrun` y `lufit` → `mujer`.

**Ruido a `Otros` por sitio.** `NormalizerService.PALABRAS_OTROS_POR_SITIO` manda a `Otros`, antes
del clasificador, los nombres con ciertas palabras completas sólo en ese sitio: `oneplaceworld`
(hamaca, combo) y `kingofthekongo` (tote). Es por sitio porque en otras tiendas son productos
legítimos (`Reposera y Hamaca`, combos de suplementos, `Bolso`).

**`deporte` es una dimensión, no una categoría.** Una camiseta de Boca sigue siendo
`Remera` y además lleva `deporte='futbol'` (`V59`). `SportResolver` decide con el
mapa de `SportTaxonomy` (futbol, snowboard, natacion, hockey, rugby, tenis, basquet, voley,
ciclismo, golf, combate, running, handball, escalada; el primero que matchea gana; los tres últimos son de `V168` y van al final a propósito: no le sacan el deporte a una fila que ya lo tenía). En indumentaria y calzado el deporte **no** va en `sub_categoria` (la sub es solo el tipo de prenda): `SubcategoryResolver` ya no lo emite ahí, y `POST /ml/renormalizar` completa `deporte` en las filas que no lo tenían (nunca reemplaza ni borra uno guardado). `Zapatilla Running` es `running` aunque el nombre no lo diga. `snowboard` (`V85`: `snowboard`,
`snow`, `ski`, `esqui`, `anon`) va **antes** de natacion a propósito: las antiparras de
nieve de Burton se llaman "Lentes Para Antiparras Anon M5" y `antiparra` es palabra de
natación. No hay `fijaciones` pelado (ferretería). Dar de alta un deporte son
**dos** cambios, igual que una categoría: el keyword y la fila en la tabla `deporte`
(FK). Los clubes van con nombre completo (`river plate`, no `river`: "Kennebec
River" es Timberland). `EligibilityPolicy` saca de armadores, recomendados y de los picks por defecto
todo lo que tiene deporte, salvo `running`, `handball` y `escalada` (ropa de uso general, no merch de un club o de un deporte de nicho: sacarla vaciaba ~3.700 filas de los picks y de los armadores), o es `infantil` (en picks y en recomendados, el rubro `juguetes`
queda exento del veto `infantil`: un juguete es infantil por definición, y `elegibleEnFeed`
es la única copia de esa excepción; los armadores siguen con el veto estricto); el catálogo los sigue listando y filtra
con `?deporte=`, y `/mejores/picks?deporte=` también los devuelve cuando se pide su deporte. Los sufijos de talle de kids (`jr`, `ps`, `gs`, `td`…) sólo
cuentan en ropa (`V60`): fuera de ella "450 GS" son gramos y "PC/PS" es una consola.
Y todas las señales cortas de género (`nino`, `bebe`, `w`, `men`, `male`, `dama`) son
palabras enteras: como substring "argiNINA" era `infantil` y "neW Era" o "New
Balance" eran `mujer` (167 prendas activas, medido 2026-11-02). Las filas ya
guardadas se corrigen en el próximo scrape: sin el género crudo del sitio, una
migración no puede saber si el `mujer` venía del nombre o del sitio.

**Un nombre de marca no es un sustantivo de producto.** `Proteína` era la
categoría más grande del rubro suplementos y **61 de sus 201 filas no eran
proteína** (medido 2026-09-02): `"protein "` sin espacio adelante se metía
adentro de `MYPROTEIN` y `The Protein Lab`, y `"whey"` se comía la marca
`Natural Whey`, que en este catálogo vende cero whey. `V32` limpió eso —
`CategoryClassifier.sinMarcasQueNombranProteina` **borra** esas marcas del texto
antes de clasificar nutrición, en vez de vetar el producto, para no perder los
whey legítimos de esas mismas marcas— y recién después splitteó la categoría en
`Proteína Isolada` y `Proteína Vegetal`. El orden importa: splitear un balde
sucio da sub-baldes sucios.

**Clustering:** `cluster_productos` usa norms cacheadas + índice invertido
término→cluster + conteos O(1). Al tocarlo, construí los corpus de test con
tokens **alfabéticos**: el tokenizer descarta dígitos, así que un vocabulario
`tok1, tok2…` colapsa en UN cluster y esconde tanto el blowup como cualquier
regresión.

---

## Fugas del clasificador por nombre: Kit, Knit, Lamp, Cookie, Set y litros

Seis reglas del clasificador compartido leían una palabra de modelo o de tela como otro producto (medido sobre Sportline y la base de dev):

- **El primer sustantivo manda.** Con una prenda, calzado o bolso al frente (`KW_ROPA_O_CALZADO_LIDER`), `Kit`, `Lamp`, `Cookie`, `Maple`, `Pack` y `Set`
  son parte del nombre (`Pantalón adidas Kit`, `Remera Snauwaert Lamp`, `Zapatillas Timberland Maple Grove`, `Medias Topper Pack X 3`): ni `Conjunto`,
  ni `Iluminación`, ni `Alimentos`. Con un pantalón o short al frente (`KW_PIERNAS_LIDER`) las palabras de torso (`fleece`) no lo vuelven buzo.
- **`knit` ya no es `Sweater`** (`Remera Heavy Knit`, `Zapatillas Puma Knit`); `tejido` y `lana` siguen.
- **`Set`, `Kit`, `Combo` y `Pack` sólo hacen `Conjunto` si hay una prenda** (`KW_CONJUNTO_DEBIL` + torso, piernas o ropa suelta); `conjunto`, `total look` y
  `dos piezas` siempre (`KW_CONJUNTO_FUERTE`). Un `Set Lijas` o un `Set X 2 Velas` se abstiene y decide la hoja curada.
- **Un peso o volumen al final dice "alimento" sólo si nada más describe la fila** (`raw` vacío): `Fondo Galvite 0,5 L` bajo `Pinturas` es pintura.

Medido sobre las 82.654 filas activas de la base de dev (clasificador viejo contra nuevo, mismas entradas, sin `raw`): **1.850 filas cambian** (2,2 %): 1.759
salen de `Conjunto` (477 a `Otros`, 369 a `Juguete`, el resto a su categoría: `Accesorio de Herramienta`, `Medias`, `Pantalón`, `Remera`, `Decoración`...),
86 de `Sweater` y 5 de `Alimentos`; `Conjunto` baja de 2.122 a 363. Ninguna fila entra a `Conjunto`. El clasificador tarda ~45 ms más sobre las 82.654
filas (≈0,5 µs por fila, ~9 %). Quedan mal, y ya lo estaban: `Set De Tenis` (zapatilla) y `Metal Machines ... Pack` (zapatilla running).

---

## Evaluación offline de recomendados

`GET /api/ml/recomendados/evaluacion?k=24` (ADMIN; contrato en `docs/openapi.yaml`, semántica en `docs/API_REFERENCE.md`) mide qué tan bien un ranker anticipa lo que cada usuario terminó eligiendo, sin tocar `GET /api/recomendados`. Código: `OfflineEvaluator` y `TextSimilarityIndex` en `ar.scraper.outfits`.

**Positivo** = evento `like`, `ver`, `favorito` o `detalle`, o `impresion` con `dwell_ms >= 2000` (`OfflineEvaluator.DWELL_POSITIVO_MS`). **Negativo** = `dislike`.

**Protocolo por usuario:**
1. Se ordenan las URL positivas distintas por el instante de su primer evento positivo.
2. El holdout son las últimas `max(1, n / 5)` (el 20 %, mínimo una).
3. La historia son los eventos **estrictamente anteriores** al primer evento positivo del holdout; un like posterior no entra al ranker (sin fuga).
4. Se omite al usuario (`usuariosOmitidos`) si no tiene positivos en la historia o si no le queda holdout (con un solo positivo).

**Rankers** (interfaz `OfflineEvaluator.Ranker`). Los cuatro sacan de la lista las URL positivas de la historia:
- `actual`: `RecommendationService` alimentado sólo con los likes y dislikes de la historia, convertidos con `FeedbackModels.build` como en `RecomendadosController.recomendados`.
- `perfil`: el `TasteProfile` (sección siguiente) construido con los eventos de la historia y `ahora` = el instante de corte del holdout, ordenado con `RecommendationService.rankPagina(..., perfil, ...)`; el dislike de la historia excluye sólo esa URL, como en `/recomendados`.
- `multifuente`: el feed de `/recomendados` completo (sección "Candidatos, diversidad y exploración"), con el mismo perfil y `FeedbackModel` que `perfil` y el tope por categoría activo.
- `texto`: perfil `TextSimilarityIndex` = suma de los vectores de los positivos (peso +1) y de los dislikes (peso -0,5); sólo entran productos con puntaje positivo.

**`TextSimilarityIndex`:** tokens del nombre (minúsculas, sin acentos, partidos en no alfanuméricos, largo >= 2) más los rasgos de una lista de `ExtractorDeRasgos` (cada extractor agrega sus tokens; el nombre se tokeniza en el índice): `RasgosBase` emite `m:marca`, `c:categoria`, `s:sub_categoria` y `d:deporte` (sin vacíos ni centinelas `DESCONOCIDA`/`NINGUNA`; el rubro no es un token porque lo compartirían todos los productos del rubro), `RasgosDeAtributos` (un extractor por familia tipada, sección siguiente) y `RasgosCapacidad`, que emite, sólo para las categorías con nivel en `CatalogoDeCapacidades` (`Almacenamiento`, `RAM`, `GPU`, `Fuente`, `Cooler`) y con capacidad reconocida (`TechSpecsParser`), `k:categoria:cubeta` más una escalera `k:categoria:>=cubeta` por cada cubeta desde la primera hasta la propia (en el orden de `cubetas()`): un like a un M.2 de 1 TB y un dislike a uno de 128 GB dejan `>=128gb` en ~0 y suben `>=250gb` … `>=1tb`, o sea que 1, 2 y 4 TB suben, 500 GB un poco y 128 GB baja. TF-IDF con tf sublineal (`1 + ln tf`), idf suavizado (`ln((1+n)/(1+df)) + 1`) y norma L2; índice invertido término → (producto, peso) en arrays primitivos, y el puntaje de un perfil recorre sólo los postings de sus términos.

**Rasgos de los atributos tipados (`RasgosDeAtributos`).** Un extractor por familia, registrado por clase de record en `RasgosTipados.porDefecto()`; todos emiten con el prefijo `a:` y la categoría normalizada (minúsculas, sin acentos, espacios a `-`). Un atributo categórico emite `a:<categoria>:<atributo>:<valor>`; uno numérico emite su cubeta `a:<categoria>:<atributo>:<slug>` y, si la escala es escalera, además `a:<categoria>:<atributo>:>=<slug>` desde la primera cubeta hasta la propia, igual que `k:`. Un atributo ausente (vacío, `0`, `DESCONOCIDA`/`DESCONOCIDO`/`NINGUNA`) no emite nada. Las cubetas son datos (`EscalasDeRasgos`, validadas por `EscalaDeRasgos`: semiabiertas `[desde, hasta)`, contiguas desde 0, la última abierta) y salen de percentiles del catálogo activo; las trazas no se persisten (el índice se reconstruye), así que cambiar una escala no invalida nada guardado. Los pesos son los del índice (TF-IDF con norma L2), sin término propio: el término `texto` ya está acotado a [-1, 1] por la calibración.

| Familia (record) | Categóricos | Numéricos |
|---|---|---|
| CPU | `socket`, `gama`, `chip`, `modelo` | - |
| Motherboard | `socket`, `ddr`, `formato`, `chip`, `wifi:si` | - |
| RAM | `ddr`, `memoria` | `velocidad` (MHz, escalera) |
| GPU | `chip`, `gama`, `modelo` | - |
| Fuente | `certificacion` | - |
| Gabinete | `formato`, `tamanio` | - |
| Cooler | `tipo`, `disipador`, un `socket` por socket soportado | - |
| Almacenamiento | `tipo` | - |
| Mini PC | `gama`, `chip` | - |
| Suplemento | `subtipo` | `tamanio` (escalera; escala según la familia masa/volumen/conteo) |
| Perfume | `concentracion` | `volumen` (ml, cubetas) |
| Desodorante | - | `volumen` (ml, cubetas) |
| Calzado | `modelo` (el uso ya es el rasgo `c:`) | - |
| Juguete | `franquicia` | - |
| Celular | - | `almacenamiento` (GB, escalera), `ram` (GB, escalera), `pulgadas` (cubetas) |
| Televisor | - | `pulgadas` (escalera) |
| Heladera | - | `litros` (escalera) |
| Lavarropas | - | `carga` (kg, escalera) |
| Electro | - | `watts` (cubetas), `litros` (escalera) |
| Colchón | - | `ancho` (cm, cubetas; largo y alto no emiten: constante y 12% de cobertura) |
| Pintura | - | `litros` (escalera) |
| Iluminación | - | `watts` (cubetas) |

**Cubetas por atributo** (límites en la unidad del atributo; cada cubeta es `[desde, hasta)`):

| Escala | Cubetas (slug: desde) |
|---|---|
| Celular almacenamiento | `64gb`: 0, `128gb`: 100, `256gb`: 200, `512gb`: 400, `1tb`: 800 |
| Celular RAM | `4gb`: 0, `8gb`: 6, `12gb`: 10, `16gb`: 16 |
| Celular pulgadas | `menos-6-5`: 0, `6-5`: 6,5, `6-7`: 6,7, `6-8-o-mas`: 6,8 |
| Televisor pulgadas | `hasta-32`: 0, `40-43`: 36, `50`: 47, `55`: 52, `65`: 60, `75`: 70, `85-o-mas`: 80 |
| Heladera litros | `hasta-150`: 0, `150-250`: 150, `250-350`: 250, `350-450`: 350, `450-o-mas`: 450 |
| Lavarropas kg | `6kg`: 0, `8kg`: 6,5, `10kg`: 9, `11kg-o-mas`: 11 |
| Electro watts | `hasta-600`: 0, `600-1200`: 600, `1200-1800`: 1200, `1800-2100`: 1800, `2100-o-mas`: 2100 |
| Electro litros | `hasta-1`: 0, `1-3`: 1, `3-10`: 3, `10-25`: 10, `25-50`: 25, `50-o-mas`: 50 |
| Colchón ancho | `80`: 0, `90`: 85, `100`: 95, `140`: 120, `160`: 150, `180`: 170, `200`: 190 |
| Pintura litros | `hasta-500ml`: 0, `1l`: 0,75, `2l`: 1,5, `4l`: 3, `10l`: 7, `20l`: 15 |
| Iluminación watts | `hasta-5`: 0, `5-9`: 5, `9-15`: 9, `15-30`: 15, `30-60`: 30, `60-o-mas`: 60 |
| Perfume ml | `hasta-40`: 0, `50`: 40, `75-80`: 70, `100`: 90, `125`: 110, `150-o-mas`: 140 |
| Desodorante ml | `hasta-90`: 0, `90-140`: 90, `140-200`: 140, `200-o-mas`: 200 |
| Suplemento masa (g) | `hasta-200g`: 0, `250-300g`: 200, `500g`: 350, `1kg`: 600, `2kg`: 1200, `3kg-o-mas`: 2500 |
| Suplemento volumen (ml) | `hasta-150ml`: 0, `150-400ml`: 150, `400-750ml`: 400, `750ml-o-mas`: 750 |
| Suplemento conteo | `hasta-15`: 0, `30`: 15, `60`: 45, `90-o-mas`: 90 |
| RAM velocidad (MHz) | `hasta-2666`: 0, `3200`: 3000, `4800`: 4000, `5600-6000`: 5200, `6400-o-mas`: 6200 |

Fuente de las cubetas: percentiles (p5/p25/p50/p75/p95) de los atributos que los extractores sacan hoy de los nombres de las filas activas (174.343 filas, 2026-12-04): celular almacenamiento 64/128/256/256/512 GB (n=857), RAM 4/4/8/12/12 GB (n=731), pulgadas 6,3/6,67/6,7/6,78/6,9 (n=314); televisor 32/50/55/65/85" (n=575); heladera 76/254/340/414/543 L (n=692); lavarropas 5,5/6,5/8/10/12 kg (n=588); colchón ancho 80/90/140/160/200 cm (n=1.435); pintura 0,12/1/2/4/20 L (n=3.571); iluminación 3/6/12/24/100 W (n=957); perfume 30/75/100/100/150 ml (n=1.701); desodorante 5/123/150/160/250 ml (n=104); suplemento masa 49/250/400/907/2.268 g (n=623); RAM 3.200/3.200/4.800/5.600/6.400 MHz (n=571). Los límites son los puntos medios entre los valores comerciales frecuentes, de modo que un valor típico (1 TB, 55", 100 ml, 2 kg) cae en el centro de su cubeta. Una escalera sólo se usa donde "más es mejor o comparable" (almacenamiento, RAM, pulgadas de TV, litros, kg de carga, tamaño del envase, velocidad de RAM); donde el valor es una elección discreta (pantalla del celular, ancho de colchón, watts de una lámpara o un calefactor, volumen de un perfume) las cubetas son simples. `RasgosCapacidad` se mantiene como está (rasgos `k:` byte a byte): ya cubre almacenamiento, RAM, GPU, fuente y refrigeración líquida desde `CatalogoDeCapacidades`, y `RasgosTecnologia` no emite esos campos para no contarlos dos veces.

**Evaluación offline por familia.** `EvaluacionOfflineDeRasgosTest` corre `OfflineEvaluator.evaluar` con el ranker `texto` sobre catálogos de fixtures (no la base): por cada caso de `CasosDeRasgosPorFamilia` hay dos variantes idénticas salvo un atributo, un usuario que dio like a cinco de la variante gustada y un holdout con la sexta; con los rasgos tipados el hit@k y el recall@k son 1,0 y el MRR supera al del índice sin ellos (que empata las dos variantes). `RasgosPorFamiliaEnElRankingTest` verifica lo mismo en el ranking del feed con el término `texto`.


**Métricas por ranker** (promedio sobre `usuariosEvaluados`): `hitAtK` (parte de usuarios con al menos una URL del holdout entre las primeras `k`), `recallAtK` (URL del holdout en el top-k dividido el tamaño del holdout; las que no están en el catálogo cuentan en el denominador y nunca aciertan), `mrr` (1 / posición del primer acierto, 0 si no hay en el top-k), `categoriasDistintas` y `marcasDistintas` (valores distintos no vacíos, sin distinguir mayúsculas, dentro del top-k). `holdoutFueraDeCatalogo` cuenta las URL del holdout que ya no están en el catálogo en memoria.

**Costo medido** (2026-12-03, copia de la base de dev, 173.469 activos, `-Xmx2g`): el índice se construye en cada llamada; sin eventos la respuesta tarda ~0,44 s y con 3 usuarios ~0,64 s. El RSS del proceso sube ~80 MB. No hay caché porque es un endpoint de admin, offline.

## Perfil de gusto del feed /recomendados

`TasteProfile` (`ar.scraper.outfits`) reemplaza, en `GET /api/recomendados`, el boost por likes de marca+categoría. Se arma en cada request con los últimos 500 eventos del usuario (`FeedbackPort.obtenerRecomendacionEventos(usuario, 500)`, más nuevo primero) y el catálogo en memoria; las URL que ya no están en el catálogo se ignoran. No hay migración ni estado nuevo.

**Favoritos actuales.** `GET /api/recomendados` lee también la tabla `favoritos` del usuario (`FavoritosPort.listarFavoritos`) y cada favorito suma al perfil `3 · max(0,5, 0,5^(edadEnDías / 14))`, con la edad de `added_at` (ISO-8601 UTC; sin fecha o ilegible vale el piso 0,5, y un favorito viejo nunca baja de ahí). No lleva el factor de sesión y no mueve el evento más nuevo que lo define. Un perfil con sólo favoritos no es vacío, y sus URL entran en `pesosTexto()` (fuente `texto`) y en `tocado` (exploración). Las URL favoritas se excluyen del feed igual que un dislike por URL. Sin favoritos el perfil es el de siempre.

**Peso de un evento:** `like` y `favorito` +3, `ver` +2, `detalle` +1, `impresion` +0,5 sólo con `dwell_ms >= 2000` (si no, 0), `dislike` -3. Se multiplica por el decaimiento `0,5^(edadEnDías / 14)` (vida media de 14 días; un instante futuro tiene edad 0) y por 2 si el evento cae dentro de los 30 minutos previos al evento más nuevo del usuario (sesión actual).

**Evidencia por feature**, de cada producto tocado: los tres niveles de taxonomía (`rubro`, `rubro|categoria`, `rubro|categoria|sub_categoria`, saltando los vacíos), la marca y, sólo en indumentaria, `color_dominante`, `estampado` y `escote`. Cada feature guarda `S` (suma firmada de pesos) y `N` (suma de los valores absolutos).

**Encogimiento** con `K = 3`: una hoja sin padre vale `S / (N + K)` (queda en (-1, 1) y tiende a 0 con poca evidencia). La taxonomía se encoge hacia su padre: `A_rubro = S/(N+K)`, `A_cat = (S + K·A_rubro)/(N + K)`, `A_sub = (S + K·A_cat)/(N + K)`. Un producto usa el nivel más profundo con evidencia: sin evidencia en su sub hereda la de su categoría, sin la categoría la de su rubro.

**Mezcla base:** `afinidad = 0,6·taxonomía + 0,25·marca + 0,15·visual`, recortada a [-1, 1]. `visual` es el promedio de las afinidades de los atributos no vacíos del producto (0 si no hay o no es indumentaria). Perfil vacío = 0 para todo.

**Término de texto.** Cuando el índice `TextSimilarityIndex` ya está construido y el perfil tiene masa de texto positiva, la afinidad suma un término `texto` por producto y los pesos pasan a: con embebida `0,30·taxonomía + 0,10·marca + 0,05·visual + 0,25·embebida + 0,30·texto`, sin embebida `0,40·taxonomía + 0,15·marca + 0,10·visual + 0,35·texto` (suman 1 en los dos casos). `texto` = `puntuar(perfil)[producto] / ‖perfil‖`: el coseno firmado contra el vector de texto del perfil (los documentos ya tienen norma 1, el perfil resta los dislikes), calibrado como el centroide visual: media y desvío sobre 2.000 productos al azar con semilla fija (42), `(coseno − μ) / (2σ)` recortado a [-1, 1]. Un producto que no está en el índice vale 0. El puntaje de texto se calcula una vez por request (el mismo arreglo alimenta la fuente `texto`) y es exacto por producto, así que entra en la parte barata de la poda y sus cotas (± el peso de la embebida) no cambian. Sin índice, sin masa positiva o con desvío ~ 0 el término no existe y rigen exactamente los pesos de arriba. Efecto: cada rasgo suma, el de un like y el de un dislike se anulan y lo que ambos comparten (la categoría `Juguete`) queda en 0: un like a un LEGO sube a los demás LEGO, un dislike a una Barbie baja a las demás Barbie y el resto de los juguetes no se castiga.

**Similitud visual por embeddings (sólo indumentaria).** Fuente: la tabla `image_embeddings` (`url` = URL de la **imagen**, `embedding` = `bytea` de float32 little-endian de `dim*4` bytes, L2-normalizado, `model_version = marqo-fashionSigLIP-v1`). `ImageEmbeddingPort` entrega en streaming (cursor, fetch de 500 filas) sólo las filas de esa versión de modelo cuya URL sea la `imagen_url` de un producto activo (`activo IS NOT FALSE`) con `rubro = 'indumentaria'`; no se materializa una lista de `float[]`. `ImageEmbeddingIndex` (inmutable) las guarda cuantizadas a int8 con escala por vector (`maxAbs/127`) en un único `byte[]` contiguo, más la inversa de la norma de cada vector cuantizado y un mapa `imagen_url -> slot`; omite las filas con `blob != dim*4`, con otra `dim` que la primera, con NaN o todo ceros, y las URL repetidas. El coseno se calcula con producto punto entero (par de slots) o con acumulación en `float` contra el centroide (ruta caliente, sin asignar por producto).

*Calibración.* Al construir el índice se mide la media y el desvío del coseno sobre 20.000 pares al azar con semilla fija (42); sólo deciden si la función está habilitada (con menos de 2 vectores, o desvío ~ 0, queda apagada). La afinidad se calibra **por perfil**: un centroide es un promedio y su coseno con cualquier producto queda más alto que el de un par, así que `μ` y `σ` salen del coseno del centroide contra 2.000 slots al azar con semilla fija.

*Centroide.* Con los mismos eventos, pesos, decaimiento y sesión de arriba, cada evento sobre un producto de indumentaria cuya `imagen_url` tiene slot suma `peso · vector` a un centroide firmado. Si la suma de `|peso|` de esos productos es 0, o la norma del centroide es ~0 (likes y dislikes que se cancelan), no hay centroide. Si no, se normaliza y se cuantiza a int8 una vez por request; el producto punto contra cada slot es `byte·byte` con acumulador entero. La afinidad embebida de un producto es `clamp((cos(centroide, p) − μ) / (2σ), −1, 1)` con el `μ`/`σ` del perfil.

*Mezcla.* Con centroide, producto de indumentaria **y** con slot: `afinidad = 0,45·taxonomía + 0,20·marca + 0,10·visual + 0,25·embebida`. En cualquier otro caso (sin índice, sin centroide, otro rubro, `imagen_url` ausente o sin embedding) rige exactamente la mezcla de abajo, y sin centroide no se consulta ni la `imagen_url`.

*Carga y recarga.* `ImageEmbeddingIndexProvider` carga perezosamente en el primer uso y recarga cuando cambia el objeto de catálogo servido (identidad de `ScraperService.getLastResult()`). La carga se hace fuera de todo lock y se publica con una escritura atómica; un request que llega mientras otro carga no espera: usa el índice anterior, o uno vacío si es la primera carga. Si la carga falla se loguea un `WARN`, se sirve un índice vacío (función apagada) y se reintenta recién en el próximo cambio de catálogo. `GET /api/ml/recomendados/evaluacion` usa el mismo índice en el ranker `perfil`.

*Se apaga* (cae a la mezcla sin embebida, sin error) cuando: no hay filas de `marqo-fashionSigLIP-v1` para indumentaria activa, hay menos de 2 vectores válidos, `σ` ~ 0, la carga falló, o el perfil no tiene centroide.

*Poda.* Calcular el coseno de ~52k productos por request costaba ~45 ms. Con centroide, `RecommendationService` hace dos pasadas: la primera calcula para cada producto elegible la cota inferior y superior del puntaje con la embebida en −1 y +1 (sin producto punto) y el umbral = la N-ésima mejor cota inferior (`N = desde + tamanio`); la segunda calcula el puntaje exacto sólo de los productos cuya cota superior alcanza el umbral. El resultado es idéntico al cálculo completo (`RecommendationServicePodaTest` lo compara contra fuerza bruta, con empates y páginas profundas).

*Medición* (2026-12-03, base de dev, 173.469 activos, 50.342 vectores, usuario con 500 eventos, `-Xmx2g`, 400 corridas alternadas de construir perfil + `rankPagina`): índice cargado en 2,4–3,8 s, heap +49 MB. Perfil sin embeddings p50 35 ms / p95 40 ms; con embeddings y poda p50 49 ms / p95 56 ms (+14 ms). Sin poda, con producto punto en float, eran p50 90 ms / p95 100 ms. El primer request después de un cambio de catálogo paga la carga del índice.

**Multiplicador:** `1 + 0,75·afinidad` (0,25 a 1,75, el mismo techo que tenía el boost) sobre `baseMlScore`. Con perfil, `RecommendationService.rankPagina(..., perfil, ...)` lee el `exclude` del `FeedbackModel` como URL exactas (`FeedbackModels.buildPorUrl`): el dislike saca sólo ese producto y el descarte de categoría sigue permanente. Los outfits y las demás llamadas conservan el comportamiento anterior.

## Candidatos, diversidad y exploración del feed /recomendados

`GET /api/recomendados` ya no ordena el catálogo entero por un solo puntaje. `FeedReranker` (`ar.scraper.outfits`) arma la lista en varios pasos, después de aplicar los filtros `categoria`/`genero` como antes. No hay migración ni estado nuevo; los outfits no cambian.

**Candidatos** (`CandidateSources`, una sola pasada por el catálogo). Cada fuente aporta un top-K con las mismas reglas de elegibilidad, dislike por URL exacta y descarte de categoría del perfil:
- `perfil`: top 400 por el puntaje con perfil (`baseMlScore · (1 + 0,75·afinidad)`).
- `visual`: top 200 de indumentaria por coseno puro contra el centroide, sólo si el perfil tiene centroide. El coseno int8 se calcula una vez por producto y sirve también para el puntaje de `perfil`.
- `texto`: top 200 por similitud TF-IDF (`TextSimilarityIndex`) contra el vector de texto del perfil: las URL tocadas con los mismos pesos de evento, decaimiento y factor de sesión que `TasteProfile` (`pesosTexto()`). Sólo entra si ese vector tiene masa positiva y el índice no está vacío. El puntaje de texto sale del índice invertido, una vez por request antes de la pasada, y adentro de ella es una búsqueda por URL.
- `tendencia`: top 200 por `baseMlScore`, igual para todos.
- `rubro` (reserva): el perfil lleva la **masa explícita positiva por rubro**: la suma, sobre las hojas `categoria|sub` del rubro (sub vacía = una hoja propia), de la masa explícita neta de cada hoja si es positiva (pesos (mismo decaimiento, factor de sesión y peso de favorito de arriba) de `like`, `dislike`, `favorito`, `ver`, `detalle` y de los favoritos actuales; **nunca** de `impresion`). Así un rubro con un like y un dislike en hojas distintas conserva la masa de la hoja que gustó. Si hay **1 o más rubros con masa explícita > 0** (`TasteProfile.rubrosAfines`, hasta `MAX_RUBROS_AFINES = 4`, de mayor a menor masa, empate por nombre), cada uno arma su lista así: hasta `MAX_NODOS_RESERVA = 4` nodos con evidencia directa y masa > 0 (`TasteProfile.nodoDirecto`: `categoria|sub` si el nodo sub existe, si no `categoria`), de mayor a menor masa (empate por clave), cada uno con su propio top `K_NODO = 20`, más un top 20 del resto del rubro (productos de otro nodo o con masa ≤ 0). La lista final intercala los nodos en orden de masa (uno de cada uno por ronda) y termina con el resto, así que un nodo con muchos productos no desplaza a otro más liviano. Dentro de cada top el orden es lexicográfico: primero la masa neta del nodo directo del producto (0 si no tiene), después `afinidad`, después `baseMlScore`; se compone como `masa + 0,2·(afinidad + 0,05·baseMlScore/100)` (`PESO_AFINIDAD_RESERVA = 0,2`, `PESO_PRECIO_RESERVA = 0,05`), y el peso chico impide que la afinidad supere una diferencia de masa de 0,5. No suma al puntaje del pool: viaja aparte en `Pool.reservas()` (rubro, masa, lista). Un rubro con sólo impresiones no tiene reserva (llega por la lista principal y la exploración). Sin ningún rubro con masa explícita positiva no hay reservas y el feed es idéntico al anterior.

Se deduplican por URL y cada candidato suma `w · (1 − posición/K)` por cada fuente donde aparece. Con la fuente `texto`, `w` = 0,5 (perfil) / 0,2 (visual) / 0,15 (texto) / 0,15 (tendencia), renormalizados sobre las fuentes presentes. **Sin `texto` quedan los pesos de siempre, 0,6 / 0,25 / 0,15, y el pool es idéntico al anterior**: no se reescalan, así que apagar el índice no cambia el feed. Sin eventos sólo queda `tendencia`.

**Índice de texto fuera del request.** `TextSimilarityIndexProvider` lo construye (~0,44 s, ~80 MB) en un único hilo daemon, no en el hilo del request: mientras se arma sirve el índice anterior (por URL, así que un índice viejo sólo puntúa lo que aún existe) o uno vacío la primera vez, y si la construcción falla queda vacío para ese catálogo. La identidad es la del `List<Product>` en memoria. El primer request tras un arranque o una recarga de catálogo no tiene fuente `texto`.

**Diversidad.** Recorrido codicioso en ventanas de 24: como máximo 4 por categoría (se desactiva si se pidió `categoria`), 3 por marca y 6 por sitio; un valor vacío no tiene tope. El que no entra se posterga, no se descarta; si en 200 posiciones de adelanto nada cumple los topes, sale el primero igual.

**Reserva por rubro.** Con reservas, los lugares donde `posiciónEmitidas % CADA_RESERVA == CADA_RESERVA / 2 - 1` (`CADA_RESERVA = 6`: las posiciones 3, 9, 15 y 21 de cada página de 24, contando desde 1; nunca coinciden con una de exploración) se reparten por déficit: `share_r = masa_r / Σ masa` sobre los rubros reservados, y con `n` productos ya emitidos sale del rubro con mayor `share_r·(n+1) − emitidos_r` (`emitidos_r` cuenta todo lo emitido de ese rubro, también lo de la lista principal), saltando lo ya emitido y respetando los topes de la ventana sin relajarlos. Un rubro sobreservado (déficit ≤ 0) no recibe lugar; si ninguno tiene déficit positivo, el lugar sale de la lista principal como siempre. Empate de déficit: el orden de `rubrosAfines`. Así un rubro con señal explícita pero que el puntaje de precio no favorece (tecnología frente a indumentaria) aparece en la primera página sin gastar lugares en el rubro que la lista principal ya sirve de más.

**Exploración.** Uno de cada 8 lugares (12,5%) sale de productos elegibles fuera del pool cuyo `rubro|categoria` el perfil no tocó, ordenados por un hash de la URL con semilla = hash(usuario, día UTC, identidad del catálogo). La lista entera es la misma para todas las páginas del mismo día, así que la página n es un tramo de ella: no se repiten URL entre páginas. Cambia al día siguiente o cuando se recarga el catálogo.

**Más allá del pool** sigue el ranking con perfil sin las URL ya emitidas. `total` conserva su significado: cantidad de productos elegibles.

**Caché por usuario.** `RecomendadosController` guarda el feed ya re-rankeado (hasta 240 posiciones, más `total` y el tamaño del universo filtrado) en un LRU de 512 entradas (`FeedCache`). Clave: usuario, día UTC, identidad del catálogo, identidad del índice de texto, `categoria` y `genero` normalizados (minúsculas; `genero` vacío o `unisex` es lo mismo). Una página dentro de esa profundidad es un tramo de la entrada y no lee eventos, feedback ni descartes de la base; una página más honda recalcula con su propia profundidad y reemplaza la entrada. La respuesta es idéntica a la no cacheada porque el re-ranking es un recorrido codicioso: una lista más honda empieza con la más corta (probado con 40, 700 y 3000 productos). La entrada guarda el catálogo con una referencia débil, así que un catálogo viejo no queda retenido por el caché. Se descartan todas las entradas del usuario al recibir `like`, `dislike`, `favorito` o `ver` en `POST /recomendados/eventos`, en `POST /recomendados/feedback`, `POST`/`DELETE /recomendados/dismiss-categoria`, `POST`/`DELETE /outfits/feedback` y `POST`/`DELETE /favoritos` (el caché es un bean compartido); `impresion` y `detalle` no invalidan. Una escritura en vuelo cuando llega una invalidación no se guarda. Límite conocido: el decaimiento del perfil usa el instante del cálculo, no el de cada request del mismo día.

**Base de tendencia.** El top de `tendencia` no depende del usuario, salvo por lo que él excluye. `CandidateSources.baseTendencia` guarda por (catálogo, `categoria`, `genero`) los primeros 1000 elegibles ya ordenados; cada usuario recorre esa lista saltando lo que excluye y toma 200. El orden relativo de dos productos no cambia al sacar otros, así que el resultado es exactamente el de recalcular; si a un usuario le sobran menos de 200 y la lista estaba truncada, esa request recalcula en la pasada como antes. La base del feed por defecto (`categoria` y `genero` vacíos) la arma en segundo plano `BaseTendenciaProvider`, con el mismo patrón que el índice de texto: un solo hilo daemon, identidad del catálogo (referencia débil), y se dispara junto con la del índice de texto al publicarse `CatalogoActualizado` (el listener sólo encola, no espera; `ScraperService` lo publica cada vez que cambia la foto servida, incluidas las ediciones en memoria), con el primer request como respaldo; si todavía no está lista, ese request la calcula en línea (mismo resultado) y los siguientes usan la precalculada. Las bases filtradas siguen en un LRU de 64 entradas que se llena a demanda.

*Medición* (2026-12-03, base de dev, 173.469 activos, 50.342 vectores, usuario con 500 eventos, `-Xmx2g`, 2 procesos por lado × 300 requests alternados, construir perfil + página de 24): página 0 master p50 64–65 / p95 65–67 ms, este feed p50 95 / p95 96–97 ms; página 10 igual; sin eventos master 40 / 41 ms, este feed 84–85 / 85 ms. La primera versión, con una pasada por fuente, daba p95 183–191 ms.
