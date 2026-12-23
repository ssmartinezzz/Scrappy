# Combo de suplementos

> Subtipos, pick por categoría, marca y $/g, y rotación de "Cambiar todo". Separado de [`docs/OUTFITS.md`](./OUTFITS.md) (2026-09-29).

## Subtipos y ranking

`SupplementCombo` arma el combo con **43 subtipos en 9 grupos**, en este orden:

| Grupo | Subtipos |
|---|---|
| Proteína | Proteína en Polvo · Proteína Vegana · Gainer · Bebida Proteica |
| Fuerza | Creatina · Óxido Nítrico · Testosterona y ZMA · Beta Alanina |
| Energía | Pre-Workout · Geles · Cafeína · Carbohidratos |
| Recuperación | BCAA · Magnesio · Hidratación · Glutamina · Descanso |
| Definición | Quemador · Carnitina |
| Salud | Colágeno · Omega 3 · Antioxidantes · Complejo B · Vitamina D · Vitamina C · Multivitamínico · Digestión · Foco · Zinc |
| Snacks | Barra Proteica · Alfajor Proteico · Cupcakes y Budines · Cookies Proteicas · Omelette Proteico · Frutos Secos |
| Siropes y untables | Pasta de Maní · Miel / Endulzante · Salsas y Aderezos · Maple / Sirope · Mermelada / Dulce |
| Cocina | Pancake / Waffle · Fideos / Arroz · Harinas y Granola |

Cada producto recibe **un subtipo o ninguno**: ante la duda se abstiene. **La
decisión no vive en el armador**: la toma `TaxonomiaDeSuplementos` (reglas en
`ReglasDeSuplementos`, `ar.scraper.atributos`) vía `ExtractorDeAtributosSuplemento`,
se persiste en `producto_attr_suplemento` (`V154`, vocabulario de `V178`) y
`SupplementCombo` lee `Product.atributos()`. El tamaño para el $/unidad (`MASA` en g,
`VOLUMEN` en ml, `CONTEO` en unidades) sale de `SupplementSizeParser`
(ver [Tamaño](#tamaño)). Los candidatos
con `sin_stock` fresco se descartan antes del pick (`incluirSinStock=true` los
admite; `desconocido` queda): ver `docs/API_REFERENCE.md` → GET /data.

El catálogo se recorre una vez por snapshot: `IndiceDeSuplementos` agrupa los suplementos
por subtipo y se rehace cuando la lista recibida es otra instancia o cambió de tamaño.
La `cantidad` de `GET /api/suplementos/tipos` sale del mismo índice: cuenta el pool del subtipo,
antes de las preferencias de categoría y marca (que ordenan el pick, y cambiarlo puede rotar).

La pantalla `/suplementos` no ofrece los tipos con `cantidad` 0. Las claves de tipo no cambian;
los rótulos, el envase del estante y el nombre corto salen de `frontend/src/lib/suplementos.js`.

## Stack armado

Todo pedido desde el resultado usa `GET /api/suplementos/builder` con `excluir`:

| Acción | `tipos` | `presupuesto` | `excluir` |
|---|---|---|---|
| Cambiar | el del ítem | presupuesto menos el resto del stack | hasta 20 URLs vistas del tipo, la actual al final |
| Cambiar todo | los del stack | el del stack | unas 40 en total, repartidas; al menos la actual de cada tipo |
| Sumar | el agregado | presupuesto menos el total | ninguna |

El tope de URLs evita pasar los 8 KB de cabecera de Tomcat. `presupuesto=0` es "sin límite", así
que con presupuesto se manda al menos 1. Si Cambiar devuelve el mismo producto, reintenta una vez
excluyendo sólo el actual.

**Movimiento**: el estante y las fotos sólo animan lo que entra o sale por un toque, un armado o
un cambio; nunca la selección inicial, al volver con "Editar la lista" ni al cruzar los 900px.
El total cuenta y la barra se mueve con él; el lector de pantalla oye sólo el monto final. Con
`prefers-reduced-motion` queda sólo la opacidad.

## Tamaño

En orden:

1. **Piezas** (cápsulas, comprimidos, tabletas, softgels, perlas, sobres, barras, gomitas) → `CONTEO`, porque la masa es la de cada una.
2. **Unidades genéricas** (`unid`, `u`, `caja x N`, `12x64g`): hasta 6 envases de 150 g o más, o líquidos, es cantidad × contenido; si no, `CONTEO`. Barras, alfajores, geles y cookies nunca multiplican masa.
3. **Volumen o masa**. La misma cantidad en dos sistemas (hasta 20 % de diferencia) usa la métrica; `20g Proteína` no es un tamaño.
4. **Porciones o servicios**, sólo si no hay otra medida.

`mg` es dosis y un número suelto no es tamaño. El tamaño se guarda en
`producto_attr_suplemento`: un cambio del parser se ve recién con el próximo scrape o
`renormalizar`. El sustantivo de un conteo (`cápsula`, `barra`, `porción`…) no se guarda:
sale del nombre al armar el pick.

## Cómo se decide el subtipo

1. **Veto** de merchandising y bazar (guitarras, cables, shakers, tazas, jarros, perfumes, juguetes, ropa).
2. **Combo de productos distintos** → ninguno. Varias unidades del mismo producto conservan el tipo; un pote que mezcla ingredientes toma el principal; un shaker o scoop de regalo no cuenta.
3. **Formato**: barra (sólo si es proteica), alfajor, cupcake, omelette, pancake, cookie, gel deportivo y bebida lista para tomar.
4. **Sustantivo líder**: gana el ingrediente que aparece primero en el nombre.
5. **Líneas conocidas** sin keyword (Syntha, C4, Pre War, Hydroxycut, Animal Pak…).
6. **Categoría** del producto como último recurso.

## Categoría `Otros`

Un producto en `Otros` recibe atributos **sólo si su rubro es `suplementos`**
(`AtributosSuplemento.aplicaA`), sin cambiar su categoría. El refill del arranque y la
limpieza de filas usan la misma condición.

## Combo del outfit de Gym

`OutfitsController` pide `TIPOS_COMBO_OUTFIT`, una lista explícita de 17 subtipos; un
tipo nuevo no agrega una tarjeta a esa grilla. Al migrar a `V178` salieron Snack
Proteico, Mayonesa, Ketchup / Salsa y Mostaza.

## Categoría de proteína

**El pick de Proteína en Polvo elige primero la CATEGORÍA y recién adentro la marca**:
`SUPLEMENTO_CATEGORIA_PRIORIDAD` pone la `Proteína Isolada` arriba. La vegetal no
compite ahí porque tiene su propio subtipo, Proteína Vegana. Para el resto de los
subtipos es un no-op.

## Marca preferida

La **marca preferida tiene dos escalones**. Arriba, **BSN** (marca, o la
**línea** Syntha-6) e **Integralmedica**, con el mismo peso: entre ellas decide
el $/g. Si alguna tiene stock le gana siempre al resto, sin mirar el $/g — pedido
explícito del usuario (2026-09-17), porque con el conjunto plano no salía
nunca: BSN es la más cara por gramo de las cinco originales en las dos categorías de proteína
($209/g contra $77/g de la Star isolada). Abajo, un CONJUNTO sin orden: ENA ·
Gold Nutrition · Star Nutrition · Xtrenght compiten entre sí y **el precio por
unidad de medida decide**. Sigue siendo un filtro DURO contra las no listadas
—una marca de confianza le gana a una desconocida por barata que esté— y
adentro de cada escalón no hay más jerarquía que el $/g.

Era un orden hasta `feat/supplement-pick-by-price-per-gram`, y ahí estaba el
problema: `mejorGrupoDeMarca` se quedaba con la primera marca **con stock**, así
que con una sola whey de ENA en el pool, Star, Gold y BSN quedaban descartadas
**antes de que el $/g las mirara**.

## "Cambiar" y "Cambiar todo"

**Volver a pedir rota de marca** en Proteína en Polvo y Creatina
(`SUBTIPOS_CON_ROTACION_DE_MARCA`, pedido del usuario 2026-09-29). Excluir sólo
URLs no alcanzaba: con varios potes de BSN, cada click caía en otro BSN. Ahora
se cuenta cuántas veces se mostró cada marca preferida y gana la menos vista
—en el empate, primero BSN e Integralmedica y después el resto, cada escalón por
$/g—: Integralmedica → BSN → la mejor $/g sin mostrar → … (otro pote)… Una marca sin stock se saltea.

## Syntha-6 y `BrandExtractor`

⚠️ **Syntha-6 es una LÍNEA, no una marca**, y por eso vive en un array aparte
(`SUPLEMENTO_LINEAS_PREFERIDAS`) que matchea contra el nombre normalizado:
`Product.marca()` de un Syntha-6 dice `BSN`, que es quien lo fabrica, así que
meterla en el conjunto de marcas arrastraría el catálogo entero de BSN con ella.
`BSA` salió del conjunto — el usuario confirmó que fue un typo, y no matcheaba
un solo producto del catálogo. Compara contra `Product.marca()`, que sale de
`BrandExtractor` — así que una marca sólo puede ganar acá si además está en
`BrandExtractor.MARCAS`. Las dos listas viajan juntas o la preferencia es código
muerto (lo fue: hasta 2026-08-11 la lista curada no tenía ni una marca de
suplementos, y todos caían al fallback por sitio). Ahí van sólo formas que se
sostienen solas bajo `\b`: `Star` y `Gold` pelados matchearían "All Star" y
"Gold Standard".

> ⚠️ `NO_ALFANUMERICO` tiene que seguir siendo el **primer** campo estático de
> `SupplementCombo`: varios inicializadores debajo normalizan keywords al
> construirse, y un `Pattern` declarado después llega null a su propio uso.
> `ExceptionInInitializerError` es el único síntoma.
