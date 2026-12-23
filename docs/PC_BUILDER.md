# Armador de PCs

> Fases 1 a 12 del armador `ar.scraper.pcs`: parser, reglas, ranking, gama, preferencias, homelab, benchmarks, índice gaming. Movido desde `CLAUDE.md` (2026-09-28), que pasó a ser sólo índice.

## Armador de PCs (`ar.scraper.pcs`) — fases 1 a 12

**Fase 1** es el parser: `TechSpecsParser.parse(nombre, categoria)` →
`TechSpecs(socket, ddr, formFactor, watts, capacidadGb, tipoMemoria, gama,
certificacion, velocidadMhz, tipoAlmacenamiento)`, puro, fill-only y con
abstención (`""`/`0`/`DESCONOCIDA`/`NINGUNA`, `EMPTY`) igual que `VisualAttrs`.
Desde la fase 6 es un registry categoría → `LectorDeSpecs` (`specs/`, uno por
categoría, sobre un `Tokens` que tokeniza una vez), con la firma pública intacta.

**Fase 2** es `PcBuilder.armar(productos, presupuesto, conGpu, excluir[, gama])`,
servido por `GET /api/pcs/builder` (`AUTHENTICATED`). Molde de
`SupplementCombo`: un pick por slot, best-effort, presupuesto opcional,
`excluir` con fallback por slot. Desde la fase 6 el builder es un orquestador
sobre objetos: cada `SlotDeArmado` lleva su categoría, sus
`ReglaCompatibilidad` y su `CriterioDeSeleccion`; `ContextoDeArmado` acumula lo
ya elegido. Desde `V152` el armador **no re-parsea el nombre**: lee los
`Atributos*` que cada producto trae de las tablas `producto_attr_<familia>`
(ver abajo), y `TechSpecs` se deriva de ellos.
Lo que hay que saber:

| | |
|---|---|
| **El presupuesto se reparte por cuotas, no lo agarra el primer slot** (D3, fase 8) | `CuotasDePresupuesto` le da a cada slot `share × presupuesto` más lo que los anteriores dejaron sin gastar. Con GPU: mother 12 · cpu 20 · ram 10 · gabinete 6 · fuente 10 · gpu 30 · almacenamiento 12; se **normalizan sobre los slots presentes**, así que sin GPU ese 30 se reparte solo y el cooler de gama ALTA entra con su 6 sin tabla nueva. Las proporciones son **supuestas, no medidas**, igual que el piso de watts. Antes cada slot veía TODO el restante y, con el precio como mero desempate, se llevaba el mejor que entrara: medido con $2.000.000, la RAM se llevaba $1.102.200 —el 55% de la caja— y al llegar el slot `fuente` no quedaba nada asequible, así que caía al fallback *"gastá lo mínimo"* y elegía la más barata del catálogo, **sin certificar**. El ranking de fuente ya era correcto; nunca llegaba a ejercerse |
| **Presupuesto vacío es el modo "top top"** (D4, fase 8) | Sin presupuesto no hay cuotas ni filtro de precio: gana el mejor de cada slot por eje técnico, cueste lo que cueste. Es un modo, no un caso borde |
| **El fallback "el más barato" se conserva** (D5, fase 8) | Cuando ni con el arrastre entra nada en la cuota, el slot elige el más barato compatible en vez de salir vacío: un armado incompleto es peor que uno con un componente flojo, y `sinCompatible` sigue reservado para los vetos |
| **La mother es el ancla y se elige primero** | Los vetos de socket, DDR y form factor la referencian. Orden: mother → cpu → (cooler, si corresponde) → ram → gabinete → fuente → gpu (sólo con `conGpu=true`) → almacenamiento. Es greedy: si ninguna CPU es compatible con la mother elegida, el slot sale en `sinCompatible`, no se prueba otra mother. Desde la fase 11 la mother se rankea primero por la mejor CPU que su socket puede pagar (ver Fase 11) |
| **Un veto sólo dispara cuando los DOS lados parsearon** | socket CPU↔mother · DDR RAM↔mother · gabinete ⊇ mother (`ITX < MATX < ATX < EATX`) · watts fuente ≥ piso · certificación fuente ≥ mínima. Abstención = sin veto, la política de `VisualCoherence`. Con 7% de cobertura en gabinete, lo contrario vaciaría el slot |
| ⚠️ **La gama es la ÚNICA regla donde la abstención VETA** (D2) | `ReglaGama` exige `candidato.gama() == pedida`, así que `DESCONOCIDA` cae. Es al revés a propósito: el usuario pidió un tier, y de un nombre que no se pudo leer no se puede afirmar que esté en ese tier. Sin gama pedida (`null`) la regla no filtra nada. El costo es el 17% de CPUs sin tier legible, y el mensaje del slot lo dice |
| **El ranking es una escalera de tecnología por slot; el precio es sólo desempate** (D12, extendida en fase 7 por D4/D9) | `baseMlScore` salió del armador entero: es un percentil de PRECIO y donde participe vuelve "lo más barato" por la ventana — el mismo defecto que ya se arregló en `OutfitBudgetBuilder`. Desde fase 8 (con los ejes de la fase 11): cpu: gama → **rendimiento** desc → **nivel** de familia desc → **año** desc · gpu: gama → **rendimiento** desc → **año** desc → **nivel** de modelo desc → VRAM (`capacidadGb`) desc · mother: mejor CPU de su socket → DDR → tier de chipset, rankeado por **distancia a la gama pedida** (D9: ALTA→X/Z, MEDIA→B, BAJA→A/H; sin gama pedida cae al orden absoluto X/Z<B<A/H de fase 6) · ram: DDR → módulos (kit `NxMGB`) desc → **latencia** asc → MHz → GB · fuente: certificación desc · almacenamiento: NVMe > SSD > HDD · cooler: `TipoCooler` LIQUIDO > AIRE (fase 7, antes sólo precio) · gabinete: sólo precio (más grande ≠ mejor; el ruido que hacía elegir un service se corrigió en el clasificador, no acá — ver Taxonomía y clasificación). Siempre precio asc → url asc al final, abstención última en todo sub-eje nuevo (D13) |
| **La abstención va ÚLTIMA en todo eje de ranking** (D13) | `DESCONOCIDA`/`DESCONOCIDO` se mapean al último escalón a mano, nunca por ordinal; `0` y `""` son el mismo centinela para su eje. Un pendrive (sin tecnología legible) ya no puede ganarle a un NVMe como "el disco de la PC" — se hunde solo, sin veto nuevo. `Certificacion.NINGUNA` sí compara por ordinal: es el escalón real de abajo, no abstención |
| **La DDR de la mother se deriva del socket cuando el nombre no la dice** | `AM5`/`LGA1851` → DDR5, `AM4` → DDR4, `LGA1700` queda abstenida (plataforma mixta). Vive en `ContextoDeArmado`, no en el parser, y el ranking de mother la comparte (D14): "la más barata" clavaba AM4/DDR4 y después `ReglaDdr` vetaba toda la RAM DDR5 |
| **El piso de watts y la certificación mínima salen de la gama pedida** (`EstimadorDeConsumo`) | alta: 750 / 1000 W con GPU, GOLD · media: 550 / 750, BRONZE · económica o sin gama: 450 / 650, NINGUNA. Siguen siendo constantes, ahora por tier; el consumo de la GPU sigue sin parsearse |
| **El slot `cooler` existe en gama alta, si se pide un tipo, o si la CPU viene sin cooler** (D4) | Se inserta después del cpu. La CPU se elige primero y recién ahí se lee su nombre (`CpuSpecsReader.diceSinCooler`: `S/Cooler`, `Sin Cooler`, `No incluye cooler`); un nombre que no dice nada no agrega nada. El cooler agregado toma una cuota de los slots que faltan (`CuotasDePresupuesto.agregando`) y no usa el sobrante de los demás: con el sobrante, un armado de $800.000 le ponía un AIO de $94.990 a un Ryzen 5 3400G. Una CPU que trae cooler sigue recibiendo otro en gama alta |
| **Un candidato agotado no es candidato** | `PcsController` filtra con `PoliticaStock.candidatos` antes de armar: un `sin_stock` fresco queda afuera por defecto; `desconocido` (nunca chequeado, o chequeo vencido) sigue elegible porque la abstención no veta. `incluirSinStock=true` lo vuelve a admitir. Es un filtro de candidatos, no un peso: el ranking no cambia, y un slot cuyos únicos candidatos estaban agotados sale en `sinStock`. Semántica del campo: `docs/API_REFERENCE.md` → GET /data |
| `sinStock` ≠ `sinCompatible`, y ambos traen **motivo** (D6) | Sin candidatos en la categoría vs. candidatos que todos cayeron por veto. `PcBuild.mensajes` (slot → motivo de la regla que vació el slot) es lo que la UI pinta debajo del placeholder. Ninguno aborta el armado |
| **Pasarse del presupuesto se informa** | `excedente` = total menos presupuesto. `cambioMasBarato` propone **un** reemplazo que deja el armado adentro del presupuesto: por slot, el mejor candidato compatible que alcanza a cubrir el excedente; entre slots, el que deja el total más cerca del presupuesto. `null` si ningún cambio solo alcanza. Una mother propuesta conserva el socket y todos los demás picks; una CPU sin cooler no se propone si el armado no tiene uno, y tampoco una parte sin su dato clave legible (watts de la fuente, GB de la RAM o del disco): así entraban pendrives, carcasas de disco y una lámina de silicona guardada en `Fuente` |
| **Cambiar una parte** (`CambioDeParte`) | `fijar=slot:url,...` deja esas partes idénticas y sólo vuelve a elegir los slots que faltan, con el presupuesto que las fijas no gastan (`CuotasDePresupuesto.conFijados`). Va el slot porque homelab tiene dos discos. En este modo `excluir` es estricto: sin otra opción, el slot vuelve en `sinStock`, no con la misma parte. Cambiar sólo la mother exige el socket de la CPU fijada y que RAM, gabinete y cooler sigan entrando. "Otra plataforma" fija el resto y manda `excluirSocket`: excluir URLs no alcanza, porque hay otras mothers del mismo socket |
| **`referencias`: el pick contra el mercado** | `PcBuild.referencias` (`cpu`/`gpu`, sólo si hay pick) trae, por slot, `escala` (`gaming` / `blender` / `gpu`, según `uso`), el `pick` y la `mejorDeGama` y `mejorDelCatalogo` (puntaje > 0, `null` si nadie califica). Se calcula sobre el pool de la categoría **sin** el `excluir`, así cambiar una parte no las mueve; puntaje 0 en el pick es abstención. `PcBuildJson` también serializa `modelo`, `rendimiento`, `rendimientoGaming`, `latenciaCl` y `anioChipset` por pick |

**Escala de gama** (`Gama`, `BAJA < MEDIA < ALTA` + `DESCONOCIDA`; en el cable
es `economica|media|alta`, dueño único `GamaWire`, que nunca emite `DESCONOCIDA`):

| Gama | CPU | GPU |
|---|---|---|
| ALTA | i9 · Ryzen 9 · cualquier `X3D` · Ultra 9 · i7 · Ryzen 7 · Ultra 7 | RTX x090/x080/x070 · RX 9070 · RX x900/x800 |
| MEDIA | i5 · Ryzen 5 · Ultra 5 | RTX x060 · RX 9060 · RX x700/x600 |
| BAJA | i3 · Ryzen 3 · Ultra 3 · Athlon · Celeron · Pentium | RTX x050 · GTX · ARC · RX 9050 · RX x500 y abajo |

⚠️ **Radeon numera de DOS maneras y las dos están vivas en el catálogo** (64
filas RX 9000 contra 28 de RX 5000–7000, medido 2026-09-19): en la serie 9000
manda la **decena** como en Nvidia, en las anteriores la **centena**. Una sola
regla numérica se come una de las dos, y con la gama como filtro duro más la
abstención que veta, eso saca a las RX 9070 de **todo** armado sin un solo
error. `GpuSpecsReader` ramifica por serie antes de mirar el tier.

**Persistencia** (`V35` + `V36`, detalle en [`docs/DATABASE.md`](./DATABASE.md)):
`gama` es lookup con FK, no un TEXT con CHECK (D8); `preferencia_armador` es
**una fila por usuario** (D9), servida por `GET`/`PUT /api/pcs/preferencia` —
GET da 204 hasta que el usuario guarda una, y **el armador nunca la aplica
solo**: `/pcs` la precarga en las etiquetas y manda `gama=` explícito.
Los atributos tipados se guardan con su propio write path (`AtributosPort.guardar`
desde el cierre de cada corrida, no `sp_upsert_run` — D11), una tabla por
familia desde `V152` (`producto_tech_specs` ya no existe); es la base del filtro por specs de `/catalogo`, que **no** es de esta
fase (D3c). **La abstención ahí es NULL, nunca una fila de lookup** (D10):
`DESCONOCIDA`/`NINGUNA` son centinelas del dominio Java y un centinela no es
un valor de FK — exactamente lo que rompió `marca=''` en `V21`.

Desde fase 7, `V36` suma tres lookups más (`marca_chip`, `chipset_tier`,
`tipo_cooler`, mismo molde que los seis de `V35`) y columnas nullable en
`preferencia_armador` (las seis preferencias — `ram_dual`/`wifi` son la
excepción `NOT NULL DEFAULT false`, D2 de `pc-builder-deep-taxonomy`) y en
`producto_tech_specs` (`marca_chip_id`, `chipset_tier_id`, `tipo_cooler_id`,
`generacion`, `modulos`, `wifi`). **`socketsSoportados` (el veto cooler↔mother
de D6, fase 7) no se persistía en `V36`**: la tabla guardaba un `socket_id`
singular. `V152` lo resuelve con la tabla hija `producto_attr_cooler_socket`
y persiste también `nivel`, `modelo`, `latencia_cl`,
`anio_chipset`, `clase_disipador` y `heatpipes`.

**Fase 3** es la página `/pcs`, sin picker de tipos porque los slots son fijos
del lado del servidor. `PcsPanel` sólo compone: `useArmadorPc` (estado),
`lib/pcs.js` (opciones y wire), `ElegirPc` y `PcArmada`. Se elige con etiquetas
(tocar de nuevo saca; no hay `Cualquiera`), presupuesto y **Armar la PC**; la
placa de video es un grupo propio (`Sumar placa`, `NVIDIA`, `AMD Radeon`). El
resultado reemplaza la elección; la preferencia se persiste al armar (también
al rearmar desde un faltante), no al cambiar una parte.

El resultado (`PcArmada`, lógica en `lib/pcArmada.js`) muestra total, barra
contra el presupuesto armado, lista por slot con foto o dibujo de la pieza,
compatibilidad (sólo lo que los datos prueban), rendimiento, Guardar y Armar
otra. Con `excedente`, `cambioMasBarato` se
aplica en el cliente, sin pedir nada. Cada `sinStock`/`sinCompatible` es una
tarjeta con su `mensaje` y, si algo se pidió para ese slot, un botón que lo
saca y rearma sin salir del resultado. En mobile: **Editar pedido** y barra
inferior con total y Guardar PC.

Cada fila tiene **Cambiar** (`fijar` con el resto y `excluir` con hasta 8 URLs
ya vistas de ese slot; si se agotan, reintenta excluyendo sólo la actual).
Mother y procesador ofrecen además **Otra plataforma** (fija lo que no es
mother, procesador, cooler ni memoria, y manda `excluirSocket`) cuando se
conoce el socket. La respuesta se acepta sólo si no pierde ninguna parte (en
otra plataforma puede irse el cooler); si no, la PC queda igual y la fila avisa.
Un solo pedido vivo: el nuevo aborta el anterior. Después de un cambio, o de
**Usar**, una tira permite volver un paso sin pedir nada.
El dibujo sólo anima lo que entra por un toque o por un armado nuevo (60 ms
entre piezas), nunca al restaurar, cambiar, deshacer o redimensionar; con
`prefers-reduced-motion` queda sólo la opacidad.

**Fase 4** persiste el build (`saved_pcs` + `saved_pc_item`, molde
`saved_outfits`, `gama_id` nullable desde `V35`) con Guardar en `/pcs` y
listado en `/armadores` — ver el párrafo de esa ruta más abajo.

**Fase 5** es la tool `propose_pc` del agente (ver LLM Catalog Agent), que
acepta `gama` como enum.

**Fase 7** agrega seis preferencias técnicas pedidas como filtro duro y
profundiza los ejes de ranking dentro de cada tier — pedido explícito del
usuario ("muchas veces no me arma bien").

| | |
|---|---|
| **Las seis preferencias** viven en `PreferenciasDeArmado` (`ddr`, `marcaCpu`, `marcaGpu`, `tipoAlmacenamiento`, `ramDual`, `wifi`), todas nullable = "no pedida" (D1). Cable: `ddr=DDR4\|DDR5` (mother+ram) · `marcaCpu=intel\|amd` (mother+cpu) · `marcaGpu=nvidia\|amd` (gpu) · `tipoAlmacenamiento=nvme\|sata\|hdd` (almacenamiento) · `ramDual=true` (ram) · `wifi=true` (mother). Una regla por preferencia, molde `ReglaGama`: `ReglaDdrPedida`, `ReglaMarcaChip` (una sola clase sirve a mother/cpu/gpu — D3, la marca de la mother sale del socket: `AM*`→AMD, `LGA*`→Intel), `ReglaTipoAlmacenamiento`, `ReglaRamDual`, `ReglaWifi` |
| ⚠️ **La abstención vuelve a vetar cuando HAY preferencia pedida** (D2, misma inversión que `gama`) | Pedir DDR5 y no poder leer la DDR de una mother (ni derivarla del socket) la descarta. **Excepción escrita a propósito**: `ramDual`/`wifi` nunca abstienen — el nombre es la afirmación (`2x` presente / `wifi` presente), y su ausencia es `false`, no "no sé"; sólo `TRUE` pide algo, `FALSE` se comporta como "no pedida" |
| **Compatibilidad nueva, sólo donde los dos lados parsean** (D6) | RAM `SODIMM` (notebook) veta incondicional en el slot ram — `tipoMemoria` nunca abstiene, no hace falta el guard de "los dos lados parsearon" —; cooler↔mother por socket, cuando el cooler lista sockets soportados y la mother parseó el suyo (`socketsSoportados`, sin persistir — ver Persistencia); sockets viejos (`LGA1151`, `LGA1200`, `AM3` + chipsets `H310/B360/Z390/H410/B460/Z490/H510/B560`) suman al vocabulario de `MotherboardSpecsReader`/`CpuSpecsReader` para que `ReglaSocket` los vea en vez de abstenerlos |
| **`TipoCooler`** (`LIQUIDO`/`AIRE`/`DESCONOCIDO`, molde `TipoAlmacenamiento`) | Le da al slot cooler un eje real por primera vez — hasta fase 6 sólo tenía precio, y el más barato de una categoría con ruido de clasificación ganaba siempre |

**Fase 8** arregla el tope del catálogo y el reparto del presupuesto — pedido
del usuario (2026-09-22): "las fuentes que tiene el armador de PC no están
certificadas" y, preguntando por el modo sin presupuesto, "si quiero ir a lo
top top?".

| | |
|---|---|
| ⚠️ **`generacion` no es una magnitud, son dos** (D2) | En Intel es la generación Core real (`i7 14700F` → 14); en AMD y Nvidia es el **dígito de los miles del modelo** (`Ryzen 9 9950X3D` → 9, `RTX 5080` → 5). Comparadas crudas, `14 > 9 > 5` hacía que **Intel le ganara a AMD en CPU y AMD a Nvidia en GPU, siempre**, por aritmética y no por potencia: sin presupuesto el armado era `i7 14700F` + `RX 9070` teniendo un `Ryzen 9 9950X3D` y una `RTX 5080` en el catálogo. `EjesTecnicos.anioCpu`/`anioGpu` la normalizan a año de lanzamiento, ramificando por marca. La tabla es **por slot, no global**: `AMD`+`9` es Ryzen 9000 (2024) en CPU y RX 9000 (2025) en GPU. Sin marca legible, o fuera de tabla, abstiene y va última — un número sin escala no puede rankear contra uno que sí la tiene. Misma clase de bug que las RX 9000 de la fase 7 |
| **`nivel`: el escalón DENTRO de la gama** (D1) | `Gama.ALTA` mete en la misma bolsa a `i7`, `i9`, `Ryzen 9` y `Ultra 9`, y a `RTX 5090`, `RTX 5080` y `RX 9070`. `nivel` (CPU `9\|7\|5\|3` de la familia · GPU `90\|80\|70\|60\|50` del modelo, ramificando por serie igual que `gama()`) es la única magnitud de potencia **comparable entre marcas**: un `i9` y un `Ryzen 9` son pares. Cobertura medida (dev DB, 7054 filas, 2026-09-22): CPU **374/427 (88%)**, GPU **346/388 (89%)**. Athlon/Celeron/Pentium abstienen: tienen gama BAJA pero no juegan en la escala |
| ⚠️ **El orden de los dos ejes DIFIERE entre CPU y GPU, y es medido** | CPU va `nivel → año`: el dígito de familia es un escalón estable y de vida larga, así que un `i9` de 2023 vale más que un `Ryzen 7` de 2024. GPU va `año → nivel`: el escalón de modelo no sobrevive a cinco años de proceso — una `RX 6900 XT` (x90 de 2020) no es comparable con una `RTX 5080` (x80 de 2025), y con el nivel primero le ganaba. `gama` corre antes que los dos, así que una x50 nueva nunca le gana a una x90 vieja: están en gamas distintas |
| **`nivel` no se persistía en esta fase** (D7) | En ese momento no hubo migración; `V152` lo persiste en `producto_attr_cpu`/`_gpu`/`_minipc` |
| **`ReglaCertificacion` NO cambió** (D6) | Sigue dejando pasar `NINGUNA` (política normal de abstención). Con el reparto por cuotas la fuente sin certificar deja de ganar por presupuesto agotado, que era la causa real; invertir la regla vaciaría el slot en vez de arreglarlo |
| **DDR2 entró al vocabulario de `RamSpecsReader`** | Una sola fila activa, pero sin leerla el reader abstiene, `ReglaDdr` no puede vetarla, y una `Kimota DDR2 2GB` de 2007 ganaba el slot `ram` de un armado con mother DDR5 por ser lo más barato del pool |

Medido en el catálogo real (dev DB, 7054 filas de `tecnologia`, 2026-09-22),
corriendo `PcBuilder.armar` de verdad — la fuente sale **certificada en los 8
armados** probados (4 presupuestos × 2 gamas):

| | antes de fase 8 | después |
|---|---|---|
| sin presupuesto, gpu | `RX 9070` $1.324.990 | `RTX 5080` $2.988.500 |
| sin presupuesto, cpu | `i7 14700F` $588.270 | `i9 14900K` $685.072 |
| $2.000.000, fuente | `Jalatec Jt-520` **`NINGUNA`** $25.881 | `Corsair RM750` **`PLATINUM`** |
| $2.000.000, gpu | `"ARMADO ITEM 6302"` $800 | `RX 6900 XT` $739.878 |
| $2.000.000, almacenamiento | `Bracket Disco SSD` $3.300 | `SSD M.2 1TB` $217.339 |

⚠️ **El `Ryzen 9 9950X3D` sigue sin salir en el modo top-top, y no es el
ranking**: la mother se elige primero (`Asrock Z790I`, `LGA1700`) y
`ReglaSocket` veta todo AM5 después — el `i9 14900K` es el tope real de esa
plataforma. Es la limitación greedy que ya describe la fila "la mother es el
ancla": no se prueba otra mother. Probar varias plataformas es otro tamaño de
cambio, y queda pendiente.

**Fase 9** hace pedibles cuatro ejes que el armador decidía solo, y profundiza
dos rankings — pedido del usuario (2026-09-22): *"que en /pcs se pueda elegir
la cantidad de GB... profundidad del gabinete... más profundidad en los cooler,
water, aire... más profundidad en los watts de las fuentes"*.

| | |
|---|---|
| **Cuatro preferencias nuevas**, mismo molde que las seis de la fase 7 | `capacidadMinimaGb` (piso de GB del disco) · `tamanioGabinete` (`mini\|mid\|full`) · `tipoCooler` (`liquido\|aire`) · `wattsMinimos` (piso de la fuente). Reglas `ReglaCapacidadMinima`, `ReglaTamanioGabinete`, `ReglaTipoCoolerPedido`; los watts NO son regla nueva (ver abajo) |
| ⚠️ **El tamaño de torre es un eje DISTINTO del form factor, y "mid-ATX" no existe** | `TamanioGabinete` (`MINI`/`MID`/`FULL`/`DESCONOCIDO`) es cuánto ocupa el gabinete; `formFactor` (ITX/MATX/ATX/EATX) es qué placa entra. El catálogo los nombra por separado —`"MID-TOWER EATX"` trae los dos— y el veto Gabinete ⊇ Mother sigue corriendo sobre `formFactor`, sin tocarse |
| ⚠️ **El gabinete es el eje pobre, y el número hay que medirlo sobre las filas ACTIVAS** | Sobre lo que el armador realmente ve —el snapshot, `activo IS NOT FALSE`— son **40 de 575**: MID 39 · MINI 1 · **FULL 0** (dev DB, 2026-09-22). Sobre el total de 622 filas dan 46 (MID 43 · FULL 2 · MINI 1), pero los dos full tower están soft-deleted, así que hoy pedir `full` no deja dos candidatos sino **ninguno**, y el slot sale en `sinCompatible`. Con la abstención vetando (D2, la misma inversión que `gama`), pedir un tamaño puede dejar el slot vacío. **Toda medición que pretenda describir lo que el armador hace tiene que filtrar por `activo`** — contar el catálogo entero describe otra cosa |
| **`ramMinimaGb` (fase 12): piso de GB de RAM, `ReglaRamMinimaGb`** | Mismo contrato que `capacidadMinimaGb`: "al menos N" sobre el total del kit (`2x16GB` = 32), `0` rechazado en el borde, abstención (`capacidadGb == 0`) veta cuando se pidió. Aplica al slot `ram` de gaming y homelab; el modo mini PC no tiene RAM. Entre los kits que pasan sigue decidiendo el eje de RAM, así que un 64 GB puede ganarle a un 32 GB. Se persiste en `preferencia_armador.ram_minima_gb` (`V47`). Activas: 8 GB (133) · 16 (197) · 32 (105) · 64 (8), más 2/4 GB DDR2/DDR3 residuales |
| **Los dos pisos son "al menos", no valores exactos** | Pedir 1 TB admite un disco de 2 TB, que es justo el mejor candidato. Un piso de `0` se **rechaza** en el borde: un filtro que no filtra no es un pedido |
| **Pedir un tipo de cooler ABRE el slot**, aunque la gama no sea ALTA | Hasta la fase 8 el cooler era una decisión de tier y sólo existía en gama alta. Pedir refrigeración líquida y recibir un armado sin cooler no responde la pregunta que se hizo. Sin pedido, byte por byte igual que antes |
| **El piso de watts pedido SUBE, nunca baja** | `wattsMin = max(EstimadorDeConsumo.wattsMinimos(gama, conGpu), pedido)`. Pedir 550 W en un armado de gama alta con GPU (piso 1000) no puede dejarlo sin fuente suficiente. Por eso no hay `ReglaCompatibilidad` nueva: `ReglaWatts` ya veta contra `contexto.wattsMin()` y no cambió una línea |
| **Dos ejes de ranking nuevos, y los dos cambian el default** | `COOLER`: tipo → **radiador desc** (entre dos AIO gana la de 360mm; 84 de los 171 líquidos lo declaran). `FUENTE`: certificación → **watts desc** — hasta acá el eje era la certificación sola, así que entre dos GOLD desempataba el precio y ganaba la más chica, apenas por encima del piso. La certificación sigue mandando: una GOLD de 650 W le gana a una sin certificar de 1200 W |
| **`tamanioGabinete` y `radiadorMm` SÍ se persisten; los pisos pedidos no** | `V37` (ver [`docs/DATABASE.md`](./DATABASE.md)): lookup `tamanio_gabinete` + columnas en `producto_tech_specs`. Los pisos son del PEDIDO, no del producto, así que van sólo a `preferencia_armador` |
| ⚠️ **Los rollbacks componen en orden inverso, y `V37` lo hizo visible** | `V37` cuelga un `tipo_cooler_id` de `preferencia_armador` que referencia la tabla que creó `V36`, así que el `DROP TABLE tipo_cooler` del bloque de `V36` falla mientras `V37` siga aplicada. `V36RollbackRoundTripTest` ejecuta primero el bloque de `V37`; cada bloque sigue siendo dueño exactamente de sus propios objetos |

⚠️ **Dos defectos que ningún test podía ver, porque son sobre qué hay en el
catálogo y no sobre qué hace el código con lo que le das.** Los encontró armar
de verdad contra la dev DB (T8 de la fase 9), y los dos son de la misma familia
que el bracket y el service de la fase 8:

- **Un fan de gabinete ganaba el slot de refrigeración por aire.** El guard de
  fan de la fase 7 mira **sólo el primer token**, así que ataja `"Fan Cooler
  120mm..."` y dejaba pasar `"Cooler Fan 120mm..."` — el mismo producto con las
  palabras al revés. Las 6 filas activas que lideran así son fans de 120/140mm,
  ninguna es un cooler de CPU, y la más barata ($7.250) se llevaba el slot.
  `CoolerSpecsReader.esLiderCaseFan` cubre ahora el par adyacente (y pela un
  `outlet` líder antes, igual que `startsWithAny`).
- **Un disco externo USB ganaba el slot del disco.** Con un piso de capacidad
  pedido, `"HD HDD EXTERNO 4TB SEAGATE PORTABLE USB 3.0"` le ganaba a los
  internos. 18 de las 266 filas activas de Almacenamiento son externas.
  `AlmacenamientoSpecsReader` **abstiene la tecnología** de un externo en vez de
  vetarlo: misma política que los pendrives — la abstención es el último escalón
  del eje, el producto se hunde solo y sigue siendo elegible como último
  recurso. `externo`/`externa` sola cubre las 18; `portable`/`portatil` no suma
  ninguna por su cuenta y por eso no entra al vocabulario.
- **Un disco SAS ganaba el slot de datos de homelab.** Una mother de consumo no
  tiene conector SAS, y el nombre elegido lo aclaraba ("NO SON COMPATIBLES CON
  SATA"). `AlmacenamientoSpecsReader` abstiene la tecnología si el nombre dice
  `sas`, igual que con un externo.
- **Un pendrive no es un disco** (`ReglaDiscoInterno`, 2026-12-23). Reemplaza la
  política anterior de dejarlo como último recurso: con poco presupuesto ganaba
  el más barato, y era un pendrive de 64 GB. Los slots de disco vetan toda
  tecnología no reconocida: pendrives, tarjetas, externos y SAS. Si no queda un
  disco interno, el slot sale en `sinCompatible`. Para no perder internos,
  `"Disco Sólido"` sin la palabra SSD ahora se lee como `SSD`.

- **El slot `cooler` sólo acepta un cooler de CPU** (`ReglaCoolerDeCpu`,
  2026-12-23). Cuando ningún candidato entra en la cuota gana el más barato, y
  el más barato era un fan de gabinete o un bracket de $5.490. La regla veta
  `tipoCooler` `DESCONOCIDO`. `CoolerSpecsReader` abstiene en `"Cooler para
  gabinete"`, bracket, soporte y controladora, y lee como `AIRE` un `"Fan
  Cooler"` que nombra la CPU (28 filas activas que antes abstenían).
- **Fans, pedales y accesorios fuera de `Gabinete`** (`AccesorioDeEquipoReglas`).
  Cada uno recibe una categoría explícita: si el nombre sólo se abstiene,
  `renormalizar` relee la categoría guardada y lo devuelve a `Gabinete`. Medido
  sobre las filas activas: 800 -> 789, sin perder ningún gabinete. Las filas
  guardadas cambian con el próximo scrape o con `POST /api/ml/renormalizar`.
- **Productos que sólo mencionan una parte** (`AccesorioDeEquipoReglas`). Una
  recortadora "i7" ganaba el slot de CPU, dos reproductores de streaming con
  "GB RAM" el de RAM, una lámina antiadherente el de fuente y una carcasa vacía
  el de disco. Decide el sustantivo que abre el nombre. Medido sobre 240 partes
  distintas elegidas: esas 5 salen y no entra ninguna ajena.

**Fase 10** agrega el perfil **homelab** con hardware de consumo, y una
categoría `Mini PC` — pedido del usuario (2026-09-24).

| | |
|---|---|
| **`Uso` es un eje aparte de `Gama`** | `uso=gaming\|homelab` (dueño `UsoWire`), default gaming. Homelab cambia slots y ejes, no las reglas: `almacenamiento` se parte en `sistema` (el eje de siempre) + `datos` (capacidad desc, tecnología abstenida última), la RAM rankea por capacidad primero, cuotas propias. Persistido normalizado: lookup `uso` + FK en `preferencia_armador` (`V39`) |
| **Modo mini PC** | `uso=homelab` + `tamanioGabinete=mini` arma sólo `minipc` + `datos`. En `/pcs` es la etiqueta **Mini PC** de "¿Para qué?" (atajo de UI, no un valor de `UsoWire`): deja Potencia, Si sobra plata y Disco. **Servidor en casa** oculta la placa de video (viaja `conGpu=false`) y el gabinete Mini |
| ⚠️ **No hay hardware de servidor en el catálogo** | Medido (2026-09-24, 6792 filas): 0 ECC, 0 EPYC, 1 Xeon sin mother, 0 rack. El tope "megaservidor" no se puede armar con estas tiendas |
| **Sin presupuesto, el desempate por precio es DESC** (T18) | Adentro de un mismo escalón técnico gana el más caro — decisión del usuario, sólo sin presupuesto, en todos los slots. Con presupuesto sigue asc |
| ⚠️ **Por eso los combos se filtran** | Con el desempate desc, `"Kit Mother ... + Procesador ..."` y `"Mini PC ... + Monitor"` ganaban por caros (y el CPU se compraba dos veces). `PcBuilder.esCombo` (`combo` o `+ <otro componente>`) los saca del pool, soft: sólo entran si son lo único del slot. `80 + Gold` y `+ Wraith Cooler` no son combos |
| **La mother elige plataforma con CPU** (T13) | Con gama pedida, sólo mothers cuyo socket tiene algún CPU elegible de esa gama. Gama BAJA salía `cpu` en `sinCompatible` en todo presupuesto (A620M AM5 contra i3/Athlon AM4/LGA1700) |
| **Socket derivado de la familia** | Athlon G de escritorio → `AM4`, Xeon E5 v3/v4 → `LGA2011-3`, sólo sin socket explícito. Ganaban por el fallback "el más barato" sobre una AM5 |
| **Cooler de aire con eje** (T16) | `ClaseDisipador` (doble torre > torre > desconocida) → heatpipes. Antes los 85 AIRE empataban y ganaba siempre el `Raptor Cryo` de $18.400. No se persiste (precedente `nivel`) |
| ⚠️ **`1.92TB` se leía 92 TB** | El tokenizer corta en el punto. `AlmacenamientoSpecsReader` lee TB decimales aparte |

Limpieza de taxonomía que salió de armar de verdad: mini PCs fuera de `CPU`
(sustantivo líder `mini pc`/`nuc`/`brix`/`cubi`), `memoria` líder con token DDR
gana antes que la marca de CPU (35 RAM "AMD EXPO / Intel XMP" vivían en `CPU`),
thermal pad → `Cooler`, y RAM/SSD "c/disipador", joystick, auricular y
controladora fuera de `Cooler`.

**Fase 11** rankea CPU y GPU por **rendimiento medido**, no por el nombre —
pedido del usuario (2026-10-13). Hasta acá la escalera no distinguía sufijos:
`9070` = `9070 XT`, `5070` = `5070 Ti`, `14600K` = `14400F`, y decidía el precio.

| | |
|---|---|
| **Fuente híbrida** | CPU: mediana de [Blender Open Data](https://opendata.blender.org/) (sin licencia restrictiva, API JSON), generada por `scripts/benchmarks/blender_cpu.py`. GPU: índice 1440p raster curado a mano de la jerarquía de Tom's Hardware (RTX 4090 = 1000). Blender GPU no sirve para gaming: es cómputo y favorece a Nvidia (RX 9070 XT 3279 vs RTX 5070 6173, al revés que en juegos). PassMark (ToS) y Geekbench (403) descartados |
| **Las tablas son datos versionados, no estado del catálogo** | `scraper/src/main/resources/pcs/benchmarks/cpu.csv` y `gpu.csv` (`clave,puntaje,muestras`) + `fuentes.properties` (URL, versión, fecha, licencia, método). Sin migración, sin port, sin bean: `TablaDeRendimiento` + `TablaDeRendimientoCsv`, cargadas una vez. Recurso ausente → tabla vacía → todo se abstiene y decide la escalera de antes. Línea malformada → falla al cargar con `archivo:línea`, y un test carga los archivos reales |
| **La clave canónica incluye el sufijo** | `ryzen-9-9950x3d`, `core-i5-14400f`, `core-ultra-7-265k`, `rtx-5070-ti`, `rx-9070-xt`. Java (`ClaveDeModelo`, desde el nombre del producto) y Python (desde el device de Blender) la calculan por separado y los ata el fixture `scraper/src/test/resources/pcs/benchmarks/claves.csv`, que leen las dos suites: si una se desvía, rompe un test. Mobile y pro abstienen (`6600m`, `RTX A1000`, `RTX PRO`) |
| **Abstención última dentro de la gama** (D13) | `TechSpecs.modelo` (`""`) y `rendimiento` (`0`); `modelo` se persiste en `producto_attr_cpu`/`_gpu` y el puntaje se resuelve al leer (`EspecificacionesDeProducto`), no se guarda. Un modelo sin puntaje pierde contra cualquiera con puntaje de su gama — aunque sea más rápido de verdad |
| **La gama sigue primero** | Es el tier pedido y un filtro duro; el rendimiento ordena **dentro** de ella |
| **La plataforma sigue a la CPU** | La mother se rankea primero por la mejor CPU que su socket puede pagar. Con presupuesto, el techo por socket es la cuota de cpu **más lo que deja la mother más barata elegible de ese socket** (el arrastre real), y la mother descarta placas que, sumadas a esa CPU objetivo, pasan mother + cpu: un chipset mejor no puede comerse la plata de la CPU. Sin presupuesto, gana la mejor CPU del catálogo |
| **`modo=gastar` ("Mejorar la mother" en `/pcs`): el sobrante sube la mother** | `ModoPresupuesto` (`ahorrar` default, `gastar`; dueño `ModoPresupuestoWire`; param de request; la elección se recuerda en `preferencia_armador.gastar_todo` (`V48`, `gastarTodo` en el PUT/GET de `/api/pcs/preferencia`) y el agente la recibe como `modo` en `propose_pc`). Ahorrar es el armado de siempre, con la regla de arriba intacta. Gastar todo corre un paso después del armado: con `presupuesto > 0`, el sobrante `presupuesto - total` va **sólo a la mother** (no se redistribuye). Candidatas: mismo socket que la actual, `precio <= actual + sobrante`, pasan las reglas del slot mother y, con ella como mother, **todos los demás picks siguen pasando las reglas de su slot** (DDR, SODIMM, form factor del gabinete, socket del cooler…). Se rankea con el criterio de la mother pero el empate técnico se rompe hacia la más cara. Las placas `OUTLET` se descartan (soft, como los combos: sólo si queda alguna que no lo sea) únicamente en este modo; la CPU no cambia y el total nunca pasa del presupuesto |
| **RAM: latencia real** | `CL30`, `Cl46`, `C16`, `CL30-38-38-96` → `latenciaCl`; eje en ps (`CL · 2 000 000 / MHz`), abstención última. Un código de modelo (`CMK16GX4M2B3200C16`) es un solo token y abstiene. Cobertura 39%: un kit que dice su CL le gana a uno más rápido que no lo dice |
| **Mother: año del chipset dentro del tier** | `X870E > X670E`, `B850 > B650`, `Z890 > Z790`, `anioChipset` desde una sola tabla en `MotherboardSpecsReader`. **B840 baja al tier de A620**: es silicio A620 (PCIe 3.0, sin OC de CPU) y el año la ponía arriba de B650 |
| **Blender CPU es render multihilo: sólo para `homelab`** | En gaming dejaba un `9800X3D` debajo de un `9950X` o un `14900K`. Resuelto en la fase 12 con un índice gaming aparte |

**Refrescar las tablas.** CPU:
`python3 -I scripts/benchmarks/blender_cpu.py [--version 4.5.0]` — sin
`--version` usa la versión de Blender con más corridas. No mezcla versiones (las
medianas no son comparables), descarta `muestras < 3`, multi-socket, laptop y
sufijos mobile, y actualiza las claves `cpu.*` de `fuentes.properties`. GPU: a
mano, contra la jerarquía vigente; método y abstenciones en `gpu.*` del mismo
archivo. Después de cualquiera de los dos, correr `TablaDeRendimientoCsvTest` y
`ClaveDeModeloTest`, y los tests del script (`uv run --with pytest pytest tests/scripts`).

Cobertura medida (dev DB, filas activas, 2026-10-13): clave canónica en CPU
**484/500 = 96.8%** y GPU **364/374 = 97.3%** de los nombres con gama; con
puntaje, CPU **446/489 = 91.2%** y GPU **367/390 = 94.1%** de las filas con
clave. Lo que falta son Athlon/Celeron/Pentium, modelos con menos de 3 corridas
en Blender (5600T, 5600GE, Ultra 5 225), GT/legacy y RX 9050/9060. 25 GPUs con
nombre pegado (`Rtx5070`) tienen clave pero gama `DESCONOCIDA`: el lector de
gama no separa tokens pegados.

Efecto sobre el catálogo real (24 configs: presupuesto 0/1M/2M/3M × sin
gama/MEDIA/ALTA × con/sin GPU, contra master): la CPU mejora en 16, queda igual
en 8 y no empeora en ninguna — p. ej. 3M sin GPU `14900KF` → `9950X`, 2M con
GPU `9700X` → `5900XT`, MEDIA `9600X` → `Ultra 5 250K`. Para pagar la CPU, la
plataforma a veces baja a placas baratas (A520, A620, B860M). `armar` quedó
9–29% más rápido que master en las configs más pesadas: la clave de GPU se lee
en una pasada de tokens y cada pool se arma una vez por `armar`. El 80% restante
del tiempo es tokenizar y parsear los pools en cada request.

**Fase 12** separa el ranking de CPU por `uso`, deja pedir un piso de RAM y
muestra el rendimiento del armado — pedido del usuario (2026-10-13).

| | |
|---|---|
| **Índice gaming de CPU** | `cpu_gaming.csv`: puntaje 1080p gaming de la jerarquía de Tom's Hardware, **Ryzen 7 9850X3D = 1000**, sólo el índice derivado. La tabla vigente tiene 30 CPUs (35% del catálogo), así que `scripts/benchmarks/gaming_cpu.py` encadena tres tablas viejas (un snapshot de archive.org de 2025-06 y las dos de la página legado) por la **mediana del cociente sobre los chips que comparten** con lo ya armado; la primera que mide un chip gana. `~` no es un dato, y Tom's titula "Ryzen 7" al `7900X3D` |
| **Reglas para lo que nadie midió** | F/KF = el mismo chip; XT = el X de igual cantidad de núcleos (`5900XT` ← `5950X`); Cezanne sin iGPU = su G (`5700` ← `5700G`, `5500` ← `5600G`); GE/T y PRO ← su G (limitados por TDP: sobreestiman, a sabiendas); `9950X3D2` ← `9950X3D`; Ryzen no-X = X × mediana no-X/X medida; Intel no-K = K × `8700/8700K` (un solo par); Phoenix (`8700G/F`, `8600G`, `8500G`, `8400F`) = su Zen 4 de escritorio × el costo de caché de APU medido en Zen 3. Se abstienen `7700X3D` (no existe), `4500`, `4100`, `3500X`, i3 12ª–14ª, Ultra 5 235 y `10400T`. Todo está en `cpu_gaming.*` de `fuentes.properties` |
| **Cobertura** | 452/489 = **92%** de las filas activas de CPU con clave. Orden resultante: `9850X3D` 1000 > `9800X3D` 970 > `7800X3D` 856 > `9700X` 774 > `14700K` 764 > `9900X` 739 > `7700X` 706 |
| **Dos puntajes, el eje lo elige el `uso`** | `TechSpecs.rendimientoGaming` junto a `rendimiento` (tampoco se guarda: se resuelve desde `modelo` al leer). `EjesTecnicos.cpu(Uso)`: `CPU_GAMING` en gaming, `CPU` (Blender) en homelab. Lo usan el slot cpu, la CPU objetivo por socket y la mother (que sigue a la mejor CPU de su socket), así que **la plataforma cambia con el uso** |
| **Efecto (24 configs × uso)** | Homelab: picks **idénticos** a master. Gaming: la CPU pasa a X3D (sin presupuesto `9850X3D` en vez de `9950X3D2`; ALTA con presupuesto `9800X3D`/`7800X3D`/`7600X3D` en vez de `9950X`, Ultra 7 270K Plus o `9700X`) y la mother va a AM5 |
| **Piso de RAM** | Ver `ramMinimaGb` en la tabla de la fase 9. Chips de la UI: 8/16/32/64 GB, los tamaños de kit del catálogo activo (133/197/105/8 filas) |
| **Gráfico de rendimiento** | Bajo los picks, CPU y GPU: el pick contra la mejor de su gama y la mejor del catálogo, cada uno en su escala (`referencias`, descrito en la primera tabla de este doc). Un pick sin benchmark dice "sin benchmark" en vez de dibujar un cero. Barras `role="meter"`, no Recharts: tres barras no necesitan ejes y así se testean en jsdom |
| **Costo** | MedirUno, 1000 corridas intercaladas contra master: +2.2% / +0.1% / +1.5% / +0.2% en las configs más pesadas. Las referencias reusan el pool ya filtrado; recalcularlo (combos) costaba +6–9% |

**Refrescar el índice gaming:** `python3 -I scripts/benchmarks/gaming_cpu.py`
(baja las tres páginas, reescribe `cpu_gaming.csv` y las claves `cpu_gaming.*`),
después `uv run --with pytest pytest tests/scripts` y `TablaDeRendimientoCsvTest`,
que exige el orden X3D de arriba.

**El total estimado de `/pcs` va en pesos y en dólares**, con la cotización del
**mismo servicio que el badge del header** (`GET /api/indices` → `usd.ultimoValor`,
el dólar oficial de `indices-service`). Si ese servicio viene `sin_datos`, sin
valor o falla entero, la línea en dólares **no se muestra** — no hay tasa
hardcodeada de reemplazo, que es la misma regla que `InflacionService` rompía
(ver [Índices y señales](./GOTCHAS.md#índices-y-señales)).

Cobertura medida (TSV de hardware, 3360 filas, reclasificadas con los cambios
de T1/T2a/T4d-1, 2026-09-21): CPU marcaChip **388/389**, generación
**329/389** · GPU marcaChip **438/445**, generación **355/445**, VRAM
(`capacidadGb`) **382/445** · Motherboard marcaChip **511/515**, tierChipset
**509/515**, wifi=true **264/515** (el resto es `false` afirmado, D2) · RAM
módulos (kit `NxMGB` explícito) **46/375** · Cooler, tras la reclasificación
de T4d-1 (323 filas): LIQUIDO 164 · AIRE 99 · DESCONOCIDO 60.

Lo que la medición de fase 1 dijo (dev DB, 2157 filas, 2026-09-18) y condicionó la fase 2:

| Campo | Cobertura | Consecuencia |
|---|---|---|
| Motherboard socket / RAM ddr+GB / Fuente watts | 98–100% | Los vetos CPU↔Mother, RAM↔Mother y watts pueden ser duros |
| CPU socket | 81% | Los misses son casi todos **memorias clasificadas como `CPU`** ("AMD EXPO / Intel XMP"), no CPUs sin socket |
| Motherboard ddr | 78% | El nombre dice socket y no DDR; derivarlo del chipset es seguro en AM4/AM5/LGA1851 y **no** en LGA1700, que es mixto |
| Gabinete formFactor | **7%** | El nombre no lo dice. El veto Gabinete ⊇ Mother no puede correr sobre nombres: abstención = sin veto, igual que `VisualCoherence` |

Y lo que dijo la de fase 6 (dev DB, 3435 filas de hardware, 2026-09-19):
CPU con tier legible **260/313 = 83%** · GPU con familia+modelo **429/462 =
93%** · fuente con certificación 80+ **295/347 = 85%** · RAM con velocidad
**377/387 = 97%** (116 traen el número pelado detrás del `DDRn`; se acepta
sólo contra una whitelist de velocidades DDR reales) · almacenamiento con
tecnología **260/290 = 90%** (los 30 restantes son pendrives y micro SD, no
discos). `Cooler` tiene 483 filas y hasta esta fase no era slot.

El parser **tokeniza** (split en todo no-alfanumérico) en vez de padear
substrings: `1851` no puede matchear adentro de `B860M`. Los sufijos de chipset
son letras, no sólo `M`: `X670E`, `B650EM`, `A620AM` existen y un match de 4-o-5
caracteres perdía todas las Extreme.

---
