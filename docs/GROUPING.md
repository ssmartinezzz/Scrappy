# Agrupado de `/api/grupos`

Paquete `ar.scraper.aggregator.grouping`. Decide qué publicaciones de distintos sitios son el mismo producto.

**Consumidores:** `GET /api/grupos` (el tool MCP `comparar_entre_sitios` y las suites de perf) y
`GET /api/producto/{key}/comparado`, que dibuja una línea por tienda en el gráfico de
`/historial/:key` ([`FRONTEND.md`](./FRONTEND.md)). La página `/grupos` se borró el 2026-11-14.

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
| Fuente | **marca**, **vatios**, modelo, certificación 80 Plus (la más alta que el nombre declara: `White … Gold` es Gold). Ni la versión ATX ni la de PCIe entran: es la misma fuente con ATX 3.0 que con 3.1 |
| Monitor | con código de modelo: marca + código; sin código: marca + pulgadas + resolución + Hz |
| Cooler, Gabinete, Mouse, Teclado, Auricular, Joystick, Networking | **marca**, **código de modelo**, palabras del modelo, inalámbrico si se declara |
| Notebook | **marca**, **código de modelo**, procesador, memorias, pulgadas, táctil si se declara (`touch`, `tactil`) |
| Celular | **marca**, **modelo**, **almacenamiento declarado** (sin él abstiene), RAM declarada, red como faceta (`4g` si el nombre dice 4G o LTE y no 5G, `5g` si dice 5G y no 4G, vacía si dice ambas o ninguna), variante (`FE`, `Pro`, `Ultra`). Fuera de la clave: colores (lista propia de Celular, incluidos los nombres Pantone), `galaxy`, `moto`, NFC, tarjeta SIM, pantalla (`6.7`), el dígito suelto de la RAM (`8/256`) y los códigos de fábrica (`SM-A165M`, `XT2625`) |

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
- Una familia sin resolutor (todas las de indumentaria, suplementos, hogar…) no tiene entidad: `tipo_producto_id` es NULL.


### Agrupado por entidad

`GroupingService.agrupar` reparte las ofertas en `AgrupadorPorTipo` (paquete `aggregator.grouping`, lógica pura de la clave en `tipoproducto.ClaveDeTipo` y `PalabrasDeVariante`):

1. **Ofertas con la misma entidad** forman un grupo (`Product.tipo`, leído de `tipo_producto` por `ProductRowMapper`; los dos caminos de respaldo de `ScraperService` lo resuelven con el registro).
2. **Absorción de entidades compatibles.** Dentro de `categoria + marca`, de la clave más rica a la más pobre (orden total: riqueza y después texto de la clave), una entidad entra a un grupo sólo si es compatible con la clave fusionada del grupo y **exactamente un** grupo califica. Con dos candidatos queda sola, así que ninguna entidad puentea dos contradictorias y el orden de entrada no importa. Compatible quiere decir: misma marca, ninguna faceta declarada en ambas con valores distintos, ninguna palabra de variante en la diferencia (`PalabrasDeVariante`: lista cerrada común más una por familia, en datos), y las palabras del modelo contenidas una en la otra, o bien con un solapamiento de al menos 2/3 de la menor, sin dígitos en la diferencia y con un ancla (dos palabras compartidas, o una con dígito que no sea de variante).
3. **Veto de tienda.** Un grupo veta a una entidad si para una tienda que ambos listan ningún par de precios queda dentro del 10%: una tienda que publica los dos artículos a precios muy distintos dice que el detalle es real (`Fury Beast` y `Fury Beast RGB` a 100 000 y 200 000).
4. **Sin entidad** (o de una familia sin agrupación por entidad) sigue el camino de siempre: identidad + Jaccard + `NameSpecs`. No se une a un grupo por entidad.

`nombre` del grupo y el JSON no cambian. La etiqueta de la entidad es una bolsa de palabras ordenada alfabéticamente, peor que el nombre más corto, y por eso no se usa.

**Familias que conservan el camino viejo** (`AgrupadorPorTipo.CATEGORIAS_SIN_AGRUPACION`): Cooler, Fuente, Networking, Joystick, Gabinete, Teclado. En una muestra de 80 pares que el camino por entidad separaba y el viejo unía, estas familias eran en su mayoría separaciones equivocadas (el nombre de cada tienda agrega o calla palabras descriptivas: `LCD`, `TG`, `ARGB`, `Español`, el color de un DualSense), y no alcanzaron la barra. Agregar una familia a ese conjunto no pide nada más.

#### Medición contra master (`tecnologia` + `celulares`, 174 424 filas, mismo orden de entrada, `GroupingService` real)

| | Master | Rama |
|---|---|---|
| Pares de ofertas en el mismo grupo | 38 468 | 43 317 |
| Unidos por la rama, no por master | | 5 383 |
| Separados por la rama, unidos por master | | 534 |

El resto de los rubros es idéntico a master (la partición de 135 652 grupos coincide). Por familia, separados / unidos: Mouse 102 / 1145, RAM 93 / 468, GPU 80 / 266, Motherboard 75 / 465, Auricular 68 / 713, Celular 51 / 1073, CPU 31 / 683, Almacenamiento 18 / 287, Monitor 14 / 223, Notebook 2 / 60. NV3 1 TB: 7 tiendas en un grupo (master: 6 grupos, el mayor de 2). A400 240 GB: 8 ofertas en un grupo.

#### Límites conocidos del agrupado por entidad

- Una entidad ambigua (la de un `A16 4GB 128GB` sin red, con grupos 4G y 5G) queda sola: es la regla, no un error.
- Una oferta sin entidad no se une a un grupo por entidad (153 de los pares que master unía tenían un lado sin entidad: Networking 20, Auricular 16, Celular 16, Cooler 16, Motherboard 15, Joystick 14, Almacenamiento 12).
- Siguen separándose por error los casos en que una tienda calla una palabra de variante que la otra dice y no es una variante (`Corsair HS80 RGB` con y sin `Wireless`, `Fury Beast` con y sin `RGB`, `M916 K1NG Pro` con y sin `4K`).
