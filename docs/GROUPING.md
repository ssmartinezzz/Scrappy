# Agrupado de `/api/grupos`

Paquete `ar.scraper.aggregator.grouping`. Decide qué publicaciones de distintos sitios son el mismo producto.

**Consumidores:** `GET /api/grupos` (el tool MCP `comparar_entre_sitios` y las suites de perf) y
`GET /api/producto/{key}/comparado`, que dibuja una línea por tienda en el gráfico de
`/historial/:key` ([`FRONTEND.md`](./FRONTEND.md)). La página `/grupos` se borró el 2026-11-14.

`q` filtra **después** de agrupar (`BusquedaPorPalabras`, en el controller, igual que `sitio`, `stock` y `segmento`); sólo
`categoria` y `rubro` recortan el catálogo antes. Medido el 2026-12-15 sobre 174 424 ofertas activas contra filtrar antes:
`king` pasa de 114 a 195 grupos y `auricular inalambrico` de 45 a 67, porque entran las tiendas cuyo nombre omite la palabra.
Cada búsqueda cuesta ~20 ms (~90 ms con `minSitios=1`) sin guardar una entrada por texto buscado; a cambio, la primera de
cada versión del catálogo paga el agrupado entero (~1.6 s, ~4 s con la JVM recién arrancada), que comparte con el listado sin
`q` y con `/producto/{key}/comparado`.

## Criterio

| Paso | Regla | Dónde |
|---|---|---|
| Bloque | Familia de categoría: primera palabra de `categoria` | `ProductIdentity` |
| Firma | Palabras significativas − palabras de la propia categoría − relleno | `JaccardSimilarity.firma`, `StopWords` |
| Umbral | Jaccard ≥ 0.60 | `JaccardSimilarity` |
| Guardas | Nunca agrupa: marca o código de modelo distintos, niños vs adulto (`nino`, `kids`, `bebe`, `baby`, `jr`… en el nombre), ni un nombre que sólo dice marca + categoría ("Buzo Lacoste"). Con `marca` vacía (99.9% de tecnología) la marca sale del nombre con una lista de fabricantes propia del agrupado (`NameBrands`, sin NVIDIA/AMD/Intel); los conjuntos de marcas deben cruzarse ("HP HyperX" ≈ "HyperX"). Un lado vacío abstiene | `JaccardSimilarity.compatibles`, `NameBrands` |
| Specs del nombre | Nunca agrupa dos nombres que **declaran** una spec distinta (tabla de abajo). Si sólo un nombre la declara, abstiene | `NameSpecs` |
| Absorción | Por sitio, sólo los candidatos de mayor puntaje. Los empates entran juntos sólo si son casi idénticos entre sí (Jaccard ≥ 0.8 y compatibles: variantes de color); si no, el match es ambiguo y ese sitio no entra | `subAgruparPorJaccard` |
| Candidatos | Prefix filtering sobre los tokens más raros. Exacto para Jaccard ≥ t | `subAgruparPorJaccard` |

## Specs del nombre (`NameSpecs`)

Se extraen del nombre en minúsculas y sin tildes. Una spec veta el par sólo si **los dos** nombres la declaran.

| Spec | Ejemplos | Compatibles si |
|---|---|---|
| Unidades normalizadas: capacidad (TB→GB, `2x8gb`=16), peso (kg/lb→g), volumen (l/oz→ml), W, Hz, MHz, GHz, mAh, DPI, pulgadas, cápsulas, servicios | `2 LB` ≈ `907 gr`, `24 oz` ≈ `700ml`, `1TB` = `1024GB`, `7''` = `7"` | algún valor coincide con tolerancia del 4% |
| Dimensiones con unidad (`900x400x3mm`) | mousepad L vs XL | algún par de lados coincide |
| Talle en letra (`s`…`xxxl`), en palabra (`small`, `medium`, `large`, `xlarge`) y `talle N` | mousepad **S** vs **XL**, Gigantus **Large** vs **XXL** | algún valor coincide |
| Género (`hombre`, `mujer`, `dama`, `caballero`, `men`, `women`…; `unisex` abstiene). Si el nombre calla, decide el campo `genero` (sólo `hombre`/`mujer`) | Charged Assert 10 **de Hombre** vs **para Mujer** | algún valor coincide |
| Variante de modelo (lista curada: `hi`/`high`, `mid`, `lo`/`low`, `og`, `sl`, `rc`, `rs`, `xl`, `lx`, `cs`, `st`, `tr`, `ss`, `ls`, `classic`), comparada junto con la suela | Duramo **SL** vs **RC**, Kakari **SG** vs **RS**, Suede **XL** vs **Classic**, Dunk **Low** vs **Hi** | algún valor coincide |
| Luz (`rgb`, `lcd`) | Titan 240 RX **RGB** vs **LCD** | algún valor coincide |
| Certificación 80 Plus (`bronze`…`titanium`), sólo si el nombre dice "80 plus"/"80+" | Smart BX3 **Bronze** vs **Gold** | algún valor coincide |
| Línea de hardware (`tuf`, `strix`, `ryuo`, `prime`, `dual`, `aorus`, `eagle`, `ventus`…; sin `rog` ni `gaming`, que cruzan líneas) | ASUS **TUF** LC III vs ROG **Strix** LC III | algún valor coincide |
| Número de modelo suelto de 3–5 dígitos | RTX **5060** vs **5080**, Elite **301** vs **600** | un conjunto incluye al otro (`860` ≈ `860 2280`) |
| Código corto letra+dígito | Throne **R1** vs **R20**, MWE **V2** vs **V3** | un conjunto incluye al otro |
| Tier de GPU (`ti`, `super`, `xt`, `xtx`) | 5060 vs 5060 **Ti** | iguales, sólo si los dos tienen número de modelo |
| Versión de 1–2 dígitos: romanos a número, `3.0` = `3`, `2.5` es un solo valor; ignora `talle N`, SATA III, 80 Plus, USB/PCIe/ATX/Gen x.y, DDR, pulgadas | Caven **2.0** vs **III**, Copa Pure **IV** vs **3** | un conjunto incluye al otro; además versión ∪ número de modelo (New Balance **80** vs **370**) |
| Suela de botín (`fg`, `tf`, `ag`, `mg`, `sg`, `ic`; "cancha cubierta"/"sala"/"futsal" = ic, "multitapón"/"pasto artificial" = tf, "in" sólo como última palabra) | Predator Club **FG** vs **In**, Copa Pure **FG** vs **TF** | algún valor coincide (`FG/MG` ≈ `FG`) |
| Edición (`elite`, `pro`, `academy`, `club`, `league`, `lite`, `plus`, `max`, `mini`, `ultra`, `base`, `alpha`, `platform`, `se`) | Mercurial **Elite** vs **Club**, Viper V3 Pro vs Pro **SE** | iguales |

El número de una unidad nunca es la cola de un código: "Gigantus **V2 L**" no son 2 litros (antes la L se perdía y
el pad L agrupaba con el XXL); "6x500ml" sigue siendo 500 ml.

Ruido descartado a propósito: velocidades (`6000MB/s` no es talle S ni capacidad), `M.2`, separador de miles
(`20.000 DPI`), cantidad de fans o packs (`x3`, `4x`: las tiendas los informan distinto para el mismo gabinete),
`AxB` sin unidad (ambiguo).

Antes la versión se comparaba por igualdad estricta: "ATX 3.1 PCIe 5.1" en un solo lado bastaba para que una fuente
no agrupe. Medido con una réplica del algoritmo sobre la base de dev (81.6k activos, 2026-11-14), primera ronda: 64 de 3178 grupos
multi-sitio cambian; revisados a mano, todos cortes correctos (placas de video 5060 / 5060 Ti / 5080 mezcladas en un
grupo, mousepad S con XL, whey 2 lb con 5 lb, RAM 3000 con 3200 MHz, mochila 25 L con 8 L). Segunda ronda (versiones, edición, niños, sólo-marca): 3172 → 3216 grupos
multi-sitio; recupera procesadores y fuentes que la igualdad estricta separaba. Tercera ronda (marca del nombre, empates
ambiguos): 3224 → 3260 grupos, 10 367 → 9 911 productos agrupados; grupos con precio máx/mín ≥ 1.6: 482 → 422. Cuarta ronda (suela de botín): 3260 → 3270 grupos.
Quinta ronda, medida con el propio Java sobre el catálogo con `genero` (talla en palabra, unidad pegada a un código,
género, 80 Plus, línea de hardware): 3272 → 3435 grupos multi-sitio, 9903 → 9786 productos agrupados, grupos con
precio máx/mín ≥ 1.6: 425 → 409. El género parte grupos que Sporting armaba con su versión Hombre y la Mujer a la vez.
Sexta ronda (variante de modelo, luz): 3435 → 3434 grupos, 9786 → 9777 productos; los 15 grupos que cambian son cortes
correctos (también separó gabinetes Corsair 4500X RS-R y 5400 LX-R mezclados). Las palabras de dos letras son una lista
curada a propósito: la mayoría de las que aparecen en los nombres es ruido (`de`, `cm`, `un`, `oc`, `tg`, `pc`).

## Medición (dev, 33.5k activos, 2026-10-13)

| | Antes | Ahora |
|---|---|---|
| Grupos multi-sitio | 1717 | 2761 |
| Catálogo entero sin filtros | 169 ms | 333 ms (cacheado en `CatalogoDerivadoCache`) |

Con las cuatro rondas (2026-11-14, 81.6k activos, mediana caliente, A/B intercalado contra master, máquina cargada):
grupos multi-sitio 3175 → 3272, productos agrupados 10 339 → 9 903, catálogo entero 712 → ~950 ms (+33%). `NameSpecs.of`
cuesta ~6 µs por nombre; el resto del aumento es el bucle de candidatos: con más precisión cada semilla absorbe menos y
quedan más semillas. Se paga una vez por clave cacheada.

## Límites conocidos

- Nombres genéricos pueden juntar de más: "Remera Topper Basic" ≈ "Run Basic".
- "8gb"/"16gb" cuentan como código de modelo: la misma GPU con otra memoria no agrupa (a propósito). El mismo
  efecto deja afuera `3200mhz` vs `3200 MHz` o `1kg` vs `1000 g`: sacar las unidades de los códigos sumaría 49
  grupos, pero junta memorias de marcas distintas cuando la tienda deja `marca` vacía. No se hizo.
- `NameBrands` (ahora en `ar.scraper.nombre`, para que el dominio de `tipoproducto` lo pueda usar) es independiente de `BrandExtractor.MARCAS` (ésa es la de preferencias de armadores e indumentaria).
- Una variante en un solo lado abstiene: "Puma Suede XL" sigue agrupando con un "Puma Suede" a secas.
- "8500G" (Ryzen) se lee como 8500 g: inofensivo, los dos lados lo leen igual.
- El sitio de Nike repite "Nike Sportswear Club" para decenas de productos distintos: el nombre es idéntico, no hay qué comparar.
- Ropa con nombre genérico ("Remera adidas Boca Juniors") sigue mezclando: el nombre no alcanza.
- Un nombre que no declara la spec abstiene: "Mousepad Raptor Ultra Glide" sigue agrupando con el XL.

## Tipo de producto

Paquete `ar.scraper.tipoproducto` (dominio puro, sin Spring ni Jackson). Es la segunda mitad del agrupado: en vez de decidir en cada lectura con similitud, **persiste** qué publicaciones son el mismo artículo (`tipo_producto`, `productos.tipo_producto_id`; esquema y escritura en [`DATABASE.md`](./DATABASE.md), `V176`). `GroupingService` lo lee primero (sección "Agrupado por entidad", abajo).

**Qué es.** Un artículo vendible, lo venda quien lo venda: el Kingston NV3 de 1 TB es una sola entidad en Compragamer, Armytech, Venex, Maximus, Gamerfactory, Fullh4rd y Oncity. Dos ofertas son el mismo artículo exactamente cuando comparten `tipo_producto_id`.

**Cómo se arma.** Un `ResolutorDeTipo` por familia (`categorias()` + `resolver(Product)`), registrados en `RegistroDeResolutoresDeTipo`, que rechaza una categoría repetida: una familia nueva es una clase nueva más una línea en `porDefecto()`. El nombre pasa por `NombreNormalizado` (minúsculas, sin tildes, `Cantidades` para las medidas, marcas de `ar.scraper.nombre.NameBrands`), se le sacan las notas que no son del artículo (`(Similar 960GB)`, `+Q 500GB`, `6000MB/s`, `2280`, `M.2` como palabra suelta) y se arma la clave `marca|palabras del modelo|faceta|faceta…`, exacta y sin depender del orden de las palabras. No hay comparación difusa: ni umbral, ni Jaccard.

**Abstención.** Cada familia declara partes **obligatorias**. Si el nombre no las tiene, el resolutor se abstiene y `tipo_producto_id` queda NULL: no unir es siempre mejor que unir dos artículos distintos. También se abstiene ante accesorios, combos y kits (`combo`, `kit`, `pack`, ` + `, funda, adaptador…): nunca comparten entidad con el artículo suelto. Si dos nombres difieren en un atributo **declarado** (capacidad, MHz, DDR, vatios, `con cooler`, `inalámbrico`…), son entidades distintas; y si uno lo declara y el otro lo calla, también (límite conocido, abajo).

| Familia | La clave lleva (obligatorio en **negrita**) |
|---|---|
| Almacenamiento | **marca**, **modelo** (alias de SKU: `SNV3S`→NV3, `SA400S37`→A400), **capacidad** (TB→GB, 480/500/512 y 960/1000 son distintos), medio (SSD, HDD, pendrive, tarjeta), externo, interfaz (M.2, M.2 SATA, SATA), Gen5 |
| RAM | **marca**, **DDR**, **capacidad total**, **MHz**, disposición del kit (`2x16`), formato (`sodimm`; `dimm` sólo si el nombre dice UDIMM/DIMM; vacío si calla), RGB, ECC, línea (Fury Beast, Vengeance…). La latencia CL no entra |
| GPU | **marca**, **chip con su tier** (`RTX 5070 Ti`, `RX 9070 XT`), **VRAM**, línea (Ventus, Gaming Trio…), `2X`, `V2` |
| CPU | **chip** (`Ryzen 7 5700X`, `Core i5 14400F`, `Ultra 5 245K`, `9950X3D2`), caja/bandeja, con/sin cooler |
| Motherboard | **marca**, **chipset**, palabras del modelo, WiFi, DDR |
| Fuente | **marca**, **vatios**, modelo, certificación 80 Plus (la más alta que el nombre declara: `White … Gold` es Gold). Ni la versión ATX ni la de PCIe entran: es la misma fuente con ATX 3.0 que con 3.1. `No modular` / `NM` sí: es otro artículo, también frente a quien lo calla |
| Monitor | con código de modelo: marca + código; sin código: marca + pulgadas + resolución + Hz |
| Cooler, Gabinete, Mouse, Teclado, Auricular, Joystick, Networking | **marca**, **código de modelo**, palabras del modelo, inalámbrico si se declara |
| Notebook | **marca**, **código de modelo**, procesador, memorias, pulgadas, táctil si se declara (`touch`, `tactil`) |
| Celular | **marca**, **modelo**, **almacenamiento declarado** (sin él abstiene), RAM declarada, red como faceta (`4g` si el nombre dice 4G o LTE y no 5G, `5g` si dice 5G y no 4G, vacía si dice ambas o ninguna), variante (`FE`, `Pro`, `Ultra`). Fuera de la clave: colores (lista propia de Celular, incluidos los nombres Pantone), `galaxy`, `moto`, NFC, tarjeta SIM, pantalla (`6.7`), el dígito suelto de la RAM (`8/256`) y los códigos de fábrica (`SM-A165M`, `XT2625`) |
| Zapatilla, Botines, Borcego (`TipoDeCalzado`) | **marca** (`Product.marca`; Jordan es una marca, la publique quien la publique), **palabras del modelo con su versión** (`3.0` es `3`), género. Toda palabra de niñez (`Niño`, `Jr`, `Kids`) es `infantil`, y `unisex` es faceta vacía: no contradice a hombre ni a mujer. En Botines también la suela: `fg` (campo, FG, AG, MG), `tf` (sintético, TT, multitapón), `ic` (sala, futsal) o `sg`, del nombre y si no de la subcategoría. Deporte y material no entran |
| Suplementos (`TipoDeSuplemento`: proteínas, creatina, BCAA, vitaminas, barras…) | **marca** (`Product.marca`), **tamaño** (peso redondeado a 10 g, así 2 lb y 907 g coinciden; o unidades; o volumen), palabras de la línea (`platinum`, `just`, `iso`, `creapure`). Sabor, envase y textos de venta no entran. Dos pesos distintos en un nombre, o un combo, abstienen |

Nunca forman parte de la clave: el color, la velocidad en MB/s, la nota "(Similar 960GB)" / "simil X", `2280`, `M.2` y `PCIe`/`Gen` (salvo Gen5 en almacenamiento), `OC`, `bulk`, ni los códigos de pieza del fabricante. En los periféricos tampoco entran los plurales (`inalámbricos` es `inalámbrico`), `off white`, `camo`, los SKU numéricos y sufijos de catálogo (`910-005272`, `/BZUC`, `7.1`, `3.5mm`, `95Hs`) ni el nombre de la consola (`PlayStation 5` es `PS5`).

`NameSpecs` (arriba) **no** se reusa para la clave: es tolerante a propósito (4% de margen, "abstiene si uno calla"), que es lo contrario de una clave exacta. Lo que se comparte es `Cantidades` / `Unidades` y `NameBrands`.

### Medición (dev, 174 424 activos, 2026-12-15)

| Familia | Filas | Sin entidad | Entidades | Con 2+ tiendas | Ofertas en ellas |
|---|---|---|---|---|---|
| Almacenamiento | 566 | 95 | 328 | 72 | 210 |
| RAM | 584 | 41 | 323 | 104 | 316 |
| GPU | 433 | 40 | 183 | 93 | 297 |
| CPU | 565 | 114 | 206 | 122 | 366 |
| Motherboard | 822 | 47 | 463 | 170 | 479 |
| Fuente | 562 | 75 | 374 | 70 | 171 |
| Monitor | 997 | 358 | 516 | 75 | 185 |
| Cooler | 711 | 163 | 393 | 45 | 136 |
| Gabinete | 829 | 148 | 514 | 48 | 125 |
| Mouse | 1063 | 242 | 488 | 80 | 312 |
| Teclado | 1221 | 547 | 575 | 23 | 53 |
| Auricular | 1701 | 735 | 648 | 92 | 293 |
| Joystick | 624 | 292 | 266 | 16 | 54 |
| Networking | 501 | 242 | 233 | 17 | 43 |
| Notebook | 1190 | 507 | 659 | 11 | 25 |
| Celular | 1005 | 310 | 318 | 73 | 342 |

Precisión: 100 entidades multi-tienda al azar (al menos 4 por familia), todos los nombres leídos a mano: 99/100. La que falla es un monitor con código de modelo (`G31H`) publicado como 24" y como 27" por la misma tienda.

### Límites conocidos

- Un atributo declarado en un nombre y callado en otro parte la entidad (`Ryzen 5 4500` con y sin `c/Cooler`; `Kingston Fury Beast` con y sin `RGB`). Es el precio de no adivinar; el agrupado por entidad lo recompone con la absorción. Entidades de una sola tienda que tienen una hermana con la misma marca y modelo en otra: Almacenamiento 146, Auricular 35, CPU 59, Celular 129, Fuente 178, GPU 54, Joystick 10, Monitor 11, Motherboard 90, Mouse 27, Networking 6, Notebook 222, RAM 114, Teclado 11 (cota superior: incluye variantes legítimas, como otra capacidad).
- Un modelo con código identifica al artículo aunque el nombre de una tienda se equivoque en un dato (`ViewSonic VX2418C` figura a 165 Hz y a 180 Hz): se unen.
- Los precios de una misma entidad pueden diferir mucho (Oncity y Cetrogar publican varios artículos al doble): no es un error de la clave, es el dato de la tienda.
- `tipo_producto` no se poda: si la clave de un producto cambia, la fila vieja queda sin ofertas.
- Una familia sin resolutor (la ropa, hogar, herramientas…) no tiene entidad: `tipo_producto_id` es NULL.


### Agrupado por entidad

`GroupingService.agrupar` reparte las ofertas en `AgrupadorPorTipo` (paquete `tipoproducto`, detrás de `model.AgrupadorDeOfertas`; lógica pura de la clave en `tipoproducto.ClaveDeTipo` y `PalabrasDeVariante`):

1. **Ofertas con la misma entidad** forman un grupo (`Product.tipo`, leído de `tipo_producto` por `ProductRowMapper`; los dos caminos de respaldo de `ScraperService` lo resuelven con el registro).
2. **Absorción de entidades compatibles.** Dentro de `categoria + marca`, de la clave más rica a la más pobre (orden total: riqueza y después texto de la clave), una entidad entra a un grupo sólo si es compatible con la clave fusionada del grupo y **exactamente un** grupo califica. Con dos candidatos queda sola, así que ninguna entidad puentea dos contradictorias y el orden de entrada no importa. Compatible quiere decir: misma marca, ninguna faceta declarada en ambas con valores distintos, ninguna palabra de variante en la diferencia (`PalabrasDeVariante`: lista cerrada común más una por familia, en datos), y las palabras del modelo de una contenidas en las de la otra, con un ancla (dos palabras compartidas, o una con dígito que no sea de variante). Si cada lado nombra algo que el otro no (`MX Master` y `MX Anywhere`), no es una omisión: no se unen. Una faceta también puede ser de variante: en RAM, callar `RGB`, el armado del kit o `SODIMM` es otro módulo, y en almacenamiento lo es `gen5`.
3. **Veto de tienda.** Un grupo veta a una entidad si para una tienda que ambos listan ningún par de precios queda dentro del 10%: una tienda que publica los dos artículos a precios muy distintos dice que el detalle es real. El veto sólo impide una unión: se mira después de contar los candidatos, así que nunca convierte una entidad ambigua en una unión con el otro grupo.
4. **Sin entidad** (o de una familia sin agrupación por entidad) sigue el camino de siempre: identidad + Jaccard + `NameSpecs`. No se une a un grupo por entidad.
5. **Reunión** (`ReunionPorEntidad`). Sobre los grupos por nombre, las ofertas de una misma entidad que quedaron repartidas se mudan al grupo que tiene más tiendas de esa entidad. Con la oferta se mudan las de su grupo que son compatibles con ella y con el destino; el resto queda. Nunca se muda hacia un grupo que tenga una oferta contradictoria.

`nombre` del grupo y el JSON no cambian. La etiqueta de la entidad es una bolsa de palabras ordenada alfabéticamente, peor que el nombre más corto, y por eso no se usa.

**Familias sin absorción** (`AgrupadorPorTipo.CATEGORIAS_SIN_AGRUPACION`): Cooler, Fuente, Networking, Joystick, Gabinete, Teclado, las tres de calzado y las de suplementos. El nombre de cada tienda agrega o calla palabras descriptivas (`LCD`, `TG`, `ARGB`, `Español`, el color de un DualSense) y la absorción separaba pares correctos, así que se agrupan por nombre y después pasan por la reunión.

Cada familia declara en su resolutor el dato que contradice: pulgadas en un monitor con código (`G30H` de 24" y de 27"), DPI en un mouse (`Storm Grip` de 8000 y de 24000) y gama de CPU en una notebook (`Book4` i5 y Core 7). Si el nombre no trae marca, vale la que ya tiene el producto (la tienda Samsung publica `Galaxy Buds3 Pro`).

#### Medición contra master (`tecnologia` + `celulares`, 174 424 filas, mismo orden de entrada, `GroupingService` real)

| | Master | Rama |
|---|---|---|
| Pares de ofertas en el mismo grupo | 38 468 | 43 850 |
| Unidos por la rama, no por master | | 6 073 |
| Separados por la rama, unidos por master | | 691 |

El resto de los rubros es idéntico a master (la partición de 135 662 grupos coincide). Leídos a mano: 71 uniones por absorción de la regla final, ninguna equivocada; 25 de misma entidad, ninguna; las de reunión (149 pares, por arrastre de lo que el grupo ya tenía) rondan el 90%. De los pares separados, cerca del 40% era correcto en master. NV3 1 TB: 7 tiendas en un grupo (master: 6 grupos, el mayor de 2).

Los números de la tabla son de antes de sumar calzado y suplementos. Con la mudanza de ofertas compatibles y las fuentes no modulares aparte, tecnología suma 214 pares y pierde 26.

#### Medición de calzado y suplementos contra master (mismas filas)

| | Ofertas | Con entidad | Pares entre tiendas, master | Rama | Unidos | Separados |
|---|---|---|---|---|---|---|
| Calzado | 6 078 | 4 497 | 3 491 | 5 802 | 2 913 | 602 |
| Suplementos | 1 274 | 453 | 25 | 71 | 46 | 0 |

Los grupos de calzado que mezclan suelas o géneros contradictorios bajan de 36 a 9; los que quedan son grupos por nombre que ya venían mezclados.

#### Límites conocidos del agrupado por entidad

- Un modelo de calzado de una sola palabra (`Zenboost`) no alcanza como ancla: la oferta `unisex` no se muda con la de hombre. Dos claves idénticas sí se reúnen.
- El género y la marca de la entidad de calzado son los del producto; si la tienda los publica mal, la entidad hereda el error.
- Una entidad ambigua (la de un `A16 4GB 128GB` sin red, con grupos 4G y 5G) queda sola: es la regla, no un error.
- Una oferta sin entidad no se une a un grupo por entidad (77 de los pares que master unía tienen un lado sin entidad).
- Siguen separándose por error los casos en que una tienda calla una palabra de variante que la otra dice y no es una variante (`Fury Beast` con y sin `RGB` cuando es el mismo módulo, `M916 K1NG Pro` con y sin `4K`).
