# Eval de categorías

Mide la accuracy de `categoria` contra productos etiquetados sin ver la respuesta del clasificador. Hay dos sets: uno por sitio, que es requisito del alta, y uno global de 1.200.

## Eval por sitio

| | |
|---|---|
| Set | `scraper/src/test/resources/eval/sitios/<sitio_key>.jsonl`, hasta 60 nombres distintos por sitio |
| Baseline | `baseline-sitios.txt` (fallos conocidos) y `sitios-bajo-minimo.txt` (sitios bajo 90 %) |
| Test | `SitiosEvalTest`, corre con la suite del backend |
| Reporte | `scraper/target/eval/sitios.md` |

El test falla si un sitio activo no tiene set, si un producto que estaba bien pasa a estar mal, o si un sitio que no está en la lista baja de 90 %.

### Sitio nuevo

Con el primer scrape ya en la base:

```bash
python3 ml-tests/eval/sitios.py muestrear <sitio_key>   # congela la muestra
python3 ml-tests/eval/sitios.py ciego                   # arma etiquetado/, con dos pasadas mezcladas distinto
python3 ml-tests/eval/sitios.py cruzar                  # guarda los acuerdos y escribe desempates.tsv
python3 ml-tests/eval/sitios.py desempatar              # vuelca la columna decision
```

1. Entre `ciego` y `cruzar`, cada archivo `a*.tsv` y `b*.tsv` se etiqueta por separado con la [guía](./GUIA_ETIQUETADO.md) y `categorias.txt`. La salida va a `labels_a*.tsv` y `labels_b*.tsv`, con columnas `id`, `categoria`, `alternativas` separadas por `;`. Quien etiqueta no ve la categoría guardada.
2. Correr `SitiosEvalTest` y leer `sitios.md`. Las reglas y hojas se corrigen mirando sólo los fallos de `dev`.
3. Cerrar con `-Deval.actualizar=true`. Reescribe el baseline, así que antes hay que correr el test sin esa opción: si no, una regresión queda guardada como fallo conocido.

`EVAL_PSQL` cambia el comando con el que se lee la base.

### Resultado (2026-12-28, 69 sitios, 3.816 productos puntuables)

| | reglas anteriores | reglas actuales |
|---|---|---|
| dev | 90,9 % | 98,4 % |
| test | 90,8 % | 94,8 % |

Las dos columnas usan las mismas etiquetas. El número honesto es el de `test`. Es un promedio por producto de la muestra, no ponderado por el tamaño de cada sitio.

Ningún sitio queda bajo 90 %; el más bajo es `nike`, justo en 90 %. Los cuatro últimos en llegar, set completo y mitad reservada:

| Sitio | set antes | set ahora | test antes | test ahora |
|---|---|---|---|---|
| `baesics` | 82,8 % | 91,4 % | 22/30 | 25/30 |
| `hadriatica` | 86,7 % | 96,7 % | 26/30 | 28/30 |
| `easy` | 88,3 % | 91,7 % | 27/31 | 27/31 |
| `somosrex` | 88,3 % | 93,3 % | 26/30 | 26/30 |

En `easy` y `somosrex` la mejora está sólo en `dev`: la mitad reservada no se movió. Con 60 productos por sitio, un punto y medio es un solo producto.

Las dos pasadas son del mismo modelo: coincidieron en 3.624 de 3.789, y eso mide consistencia, no descarta errores compartidos.

## Set global

| | |
|---|---|
| Set | `scraper/src/test/resources/eval/categorias.jsonl` |
| Baseline | `scraper/src/test/resources/eval/baseline-fallos.tsv` |
| Test | `CategoriasEvalTest`, corre con la suite del backend; falla con cualquier producto que estaba bien y pasa a estar mal |
| Reporte | `scraper/target/eval/categorias.md` |
| Criterio de etiquetado | [`GUIA_ETIQUETADO.md`](./GUIA_ETIQUETADO.md) |

## Resultado (2026-12-28)

| | scrape | renormalizado |
|---|---|---|
| Set | 93,7 % | 95,0 % |
| Ponderada por tamaño de rubro | 93,1 % | 94,2 % |

`scrape` es la primera pasada, sin rubro. `renormalizado` vuelve a normalizar esa salida.

Incluye las reglas del eval por sitio. Antes de corregir reglas de `Libro` y suplementos mirando sólo `dev`: 90,2 % y 91,3 %. Con ellas solas `dev` pasó de 91,1 % a 95,0 % y `test` de 91,4 % a 92,4 %.

## Muestra

100 filas activas por rubro de salida, orden `md5('eval-v2' || url)`. La hoja del árbol del sitio está congelada en cada caso. Donde no hay árbol la categoría cruda va vacía: la base no la guarda, y pasar la categoría guardada filtraría la respuesta. La salida renormalizada coincidía con la base en 1.199 de 1.200 al armar el set.

`particion` separa `dev` y `test`. Las reglas se corrigen mirando `dev`; `test` sólo se mide.

## Etiquetas

1. Dos pasadas ciegas e independientes del mismo modelo: 1.157 iguales de 1.200. Al ser el mismo modelo, ese acuerdo mide consistencia y no descarta errores compartidos.
2. Desempate y vuelta de consistencia con la guía. En esta etapa la salida del clasificador ya era visible.
3. Revisión humana de 255 filas: las contradicciones con el clasificador, los desempates y 105 acuerdos al azar. En esa auditoría, 0 de 105 etiquetas principales estaban mal. `origen` es `humano` en cada fila decidida.
4. De la revisión salieron dos categorías nuevas, `Bebida` y `Patineta y Skate` (`V189`). Cambiaron cinco etiquetas: 196, 631, 671, 796 y 905.

## Uso

```bash
python3 ml-tests/eval/revision.py armar     # escribe revision.tsv
python3 ml-tests/eval/revision.py aplicar   # vuelca la columna decision al set
python3 ml-tests/eval/revision.py armar sitios   # lo mismo sobre los sets por sitio
```

`decision`: `ok`, otra categoría, `A;B` para etiquetar A y aceptar sólo B además, `+Categoría` para sumar una aceptada, `null` si no se puede saber. Vacía queda pendiente.

Tras cambiar etiquetas o mejorar reglas, correr el test con `-Deval.actualizar=true` para reescribir el baseline.

---

# Histórico: set de 300 productos (2026-09-23)

Primer set de etiquetas de categoría **independiente del clasificador por
keywords**. Generado 2026-09-23 contra la dev DB (16.052 productos activos).

## Qué es, y qué NO es

**No es ground truth.** Son dos opiniones sobre los mismos 300 productos:
`categoria_actual` (la del clasificador por keywords, que es lo que hoy vive en
`productos.categoria`) y `categoria_modelo` (un LLM local etiquetando a ciegas).
Ninguna de las dos está validada por un humano.

Por eso el **77% de acuerdo no es 77% de accuracy de nadie**. Lo que sirve es el
23% en desacuerdo: cada caso es un bug del clasificador **o** un error del
modelo, y separarlos requiere que alguien adjudique. Es una cola de triage con
precisión medida, no una nota.

## Los archivos

| | |
|---|---|
| `muestra-300.tsv` | La muestra. Estratificada por rubro, determinística: `row_number() OVER (PARTITION BY rubro ORDER BY md5(url))`, sin seed. Se regenera idéntica mientras no cambien las filas activas |
| `categorias-eval-300.jsonl` | El set etiquetado, una línea por producto |
| `label_eval_set.py` | El etiquetador. `S=<dir> python3 label_eval_set.py`, con `canon-db.txt` y `muestra.tsv` en `$S` |

Campos del JSONL: `url`, `nombre`, `rubro`, `categoria_actual`,
`categoria_modelo`, `acuerdo`, `reintentado`, `crudo` (la salida sin parsear,
sólo cuando hubo reintento o el modelo se fue del canon).

⚠️ **El formato es propio, no el de KEV.** El plan original decía escribirlo en
la forma que KEV pide, pero el esquema exacto de su JSONL no se verificó — sólo
la descripción en prosa de su README. Convertirlo es un paso aparte, cuando y si
se decide usarlo; inventar los nombres de campo ahora sería un archivo que dice
ser algo que no es.

## Cómo se etiquetó

- Modelo: `qwen3:14b` vía Ollama, `temperature 0`, `think: false`.
  300 productos en **117 s** (~0,3 s cada uno; la primera llamada es la carga).
- **A ciegas** (D3): el modelo nunca ve `categoria_actual`. Si la viera anclaría
  en ella y el acuerdo no mediría nada.
- Vocabulario: las 105 filas de la tabla `categoria` — verificado idéntico a
  `CategoryGroups.canonicalCategories()`, sin drift.
- Mismo criterio que el system prompt del agente: *la categoría es la
  CLASIFICADA, y el nombre puede no contener esa palabra*.
- Toda etiqueta cae dentro del canon: **0 salidas inválidas** tras un reintento
  más estricto.

**No se usó `POST /api/agent/apply`.** Setea `bloqueado_por`
(`ProductRepository.java:660`), el lock de `V3`, que vuelve la fila inmune a
reclasificación en todos los write paths — congelaría exactamente las filas que
el set existe para volver a testear. Y escribiría juicio de un LLM en la única
columna cuyo contrato dice "human-confirmed".

## Acuerdo medido

| Rubro | Acuerdo |
|---|---|
| indumentaria | 76/90 = 84,4% |
| tecnologia | 96/120 = 80,0% |
| oficina | 30/40 = 75,0% |
| suplementos | 29/50 = 58,0% |
| **total** | **231/300 = 77,0%** |

La muestra está estratificada, así que el total **no** es una estimación del
catálogo: sobre-representa oficina (40 de 147 filas) y suplementos (50 de 889).
Para un número global habría que ponderar por rubro.

## Qué encontró (adjudicado por inspección, no a ciegas)

De los 69 desacuerdos se revisaron a mano cuatro grupos. Van en las dos
direcciones, que es justamente por qué ninguna etiqueta es ground truth:

- **El clasificador se equivoca — `Conjunto` se come hardware.** 7 de los 120
  productos de tecnologia de la muestra. Sobre el catálogo entero son **348
  filas de tecnologia en una categoría de ropa**, más que las 212 de
  indumentaria legítimas. Detalle abajo.
- **El clasificador se equivoca — `Silla`** atrapa `Ergonomic Wrist Rest` y
  `Reposapiés Inteligente`, que no son sillas.
- **El modelo se equivoca — `Almacenamiento`**: mandó cuatro SSD M.2 NVMe
  (`HD SSD 1TB PATRIOT P410 M.2 NVME GEN4`) a `Otros`. Son discos, obviamente.
- **El modelo se equivoca — `Red`**: mandó un `Access Point Ubiquiti
  Nanostation` y un `Router Wireless Mercusys` a `Otros`.

El resto es granularidad: `Ojotas`→`Sandalia`, `Zapatilla Skate`→`Zapatilla`,
`Proteína Isolada`→`Proteína`. El modelo tiende al padre; no son bugs.
