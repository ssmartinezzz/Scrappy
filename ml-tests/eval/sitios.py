import csv
import json
import os
import random
import shlex
import subprocess
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
RECURSOS = RAIZ / "scraper/src/test/resources/eval"
POR_SITIO = RECURSOS / "sitios"
TRABAJO = Path(__file__).with_name("etiquetado")
DESEMPATES = TRABAJO / "desempates.tsv"
PSQL = os.environ.get("EVAL_PSQL", "docker exec -i fashion-scraper-pg psql -U postgres -d scraper")
JSONL = "*.jsonl"
MUESTRA = 60
PRIMER_ID = 10_000
POR_PARTE = 1_300

CONSULTA = """
WITH RECURSIVE arbol AS (
  SELECT id, nombre::text AS ruta FROM sitio_categoria WHERE padre_id IS NULL
  UNION ALL
  SELECT s.id, a.ruta || ' > ' || s.nombre FROM sitio_categoria s JOIN arbol a ON s.padre_id = a.id
), unicos AS (
  SELECT DISTINCT ON (sitio_key, lower(nombre)) * FROM productos
  WHERE activo IS NOT FALSE
  ORDER BY sitio_key, lower(nombre), md5('eval-sitio' || url)
), ordenados AS (
  SELECT u.*, a.ruta,
    row_number() OVER (PARTITION BY u.sitio_key ORDER BY a.ruta NULLS LAST, md5('eval-sitio' || u.url)) - 1 AS pos,
    count(*) OVER (PARTITION BY u.sitio_key) AS n
  FROM unicos u LEFT JOIN arbol a ON a.id = u.sitio_categoria_id
)
SELECT json_build_object('url', o.url, 'sitio', s.nombre, 'sitioKey', s.sitio_key,
  'rubroForzado', s.rubro_forzado, 'rubroPorDefecto', s.rubro_por_defecto, 'nombre', o.nombre,
  'origenId', c.origen_id, 'ruta', o.ruta, 'hoja', c.nombre, 'hojaCategoria', c.categoria,
  'hojaSub', c.sub_categoria, 'estrato', s.sitio_key, 'nEstrato', o.n, 'categoriaDb', o.categoria)
FROM ordenados o JOIN sitio s ON s.sitio_key = o.sitio_key LEFT JOIN sitio_categoria c ON c.id = o.sitio_categoria_id
WHERE s.origen <> 'historico' AND (o.n <= %(m)d OR floor((o.pos + 1) * %(m)d::numeric / o.n) > floor(o.pos * %(m)d::numeric / o.n))
ORDER BY s.sitio_key, o.pos;
"""

CATEGORIAS = """
SELECT c.nombre || ' [' || coalesce(string_agg(DISTINCT cr.rubro, ','), '-') || ']'
FROM categoria c LEFT JOIN categoria_rubro cr ON cr.categoria = c.nombre
GROUP BY c.nombre ORDER BY min(cr.rubro), c.nombre;
"""


def consultar(sql):
    salida = subprocess.run([*shlex.split(PSQL), "-v", "ON_ERROR_STOP=1", "-At"], input=sql, text=True,
                            capture_output=True, check=True)
    return salida.stdout.splitlines()


def leer(archivo):
    return [json.loads(linea) for linea in archivo.read_text(encoding="utf-8").splitlines()]


def guardar(archivo, casos):
    archivo.write_text("".join(json.dumps(c, ensure_ascii=False) + "\n" for c in casos), encoding="utf-8")


def muestrear(sitios):
    POR_SITIO.mkdir(parents=True, exist_ok=True)
    previos = {c["url"]: c for c in leer(RECURSOS / "categorias.jsonl")}
    existentes = {a.stem: leer(a) for a in POR_SITIO.glob(JSONL)}
    siguiente = max((c["id"] for casos in existentes.values() for c in casos), default=PRIMER_ID - 1) + 1
    nuevos = {}
    for linea in consultar(CONSULTA % {"m": MUESTRA}):
        caso = json.loads(linea)
        clave = caso["sitioKey"]
        if clave in existentes or (sitios and clave not in sitios):
            continue
        previo = previos.get(caso["url"], {})
        grupo = nuevos.setdefault(clave, [])
        grupo.append({"id": siguiente, **caso,
                      "particion": previo.get("particion", ("dev", "test")[len(grupo) % 2]),
                      "etiqueta": previo.get("etiqueta"), "alternativas": previo.get("alternativas", []),
                      "origen": previo.get("origen", "pendiente")})
        siguiente += 1
    for clave, casos in nuevos.items():
        guardar(POR_SITIO / f"{clave}.jsonl", casos)
    print(len(nuevos), "sitios nuevos,", sum(map(len, nuevos.values())), "productos")


def pendientes():
    return [c for a in sorted(POR_SITIO.glob(JSONL)) for c in leer(a) if c["origen"] == "pendiente"]


def ciego(_):
    if TRABAJO.exists():
        sys.exit(f"{TRABAJO} ya existe: cruzalo o borralo antes de armar otro")
    casos = pendientes()
    TRABAJO.mkdir()
    (TRABAJO / "categorias.txt").write_text("\n".join(consultar(CATEGORIAS)) + "\n", encoding="utf-8")
    partes = -(-len(casos) // POR_PARTE)
    for pasada, semilla in (("a", 1), ("b", 2)):
        mezcla = random.Random(semilla).sample(casos, len(casos))
        for n in range(partes):
            with (TRABAJO / f"{pasada}{n + 1}.tsv").open("w", encoding="utf-8", newline="") as f:
                w = csv.writer(f, delimiter="\t")
                w.writerows([c["id"], c["sitio"], c["nombre"], c["ruta"] or ""] for c in mezcla[n::partes])
    print(len(casos), "productos en", partes, "partes por pasada")


def leer_pasada(pasada):
    etiquetas = {}
    for archivo in sorted(TRABAJO.glob(f"labels_{pasada}*.tsv")):
        for linea in archivo.read_text(encoding="utf-8").splitlines():
            ident, categoria, alternativas, _ = (linea.split("\t") + ["", ""])[:4]
            etiquetas[int(ident)] = (None if categoria == "null" else categoria, set(filter(None, alternativas.split(";"))))
    return etiquetas


def aplicar_a_sitios(decisiones):
    for archivo in POR_SITIO.glob(JSONL):
        casos = leer(archivo)
        for c in casos:
            c.update(decisiones.get(c["id"], {}))
        guardar(archivo, casos)


def cruzar(_):
    a, b = leer_pasada("a"), leer_pasada("b")
    casos = pendientes()
    faltan = [c["id"] for c in casos if c["id"] not in a or c["id"] not in b]
    if faltan:
        sys.exit(f"faltan etiquetas de {len(faltan)} productos: {faltan[:10]}")
    acuerdos = {}
    with DESEMPATES.open("w", encoding="utf-8", newline="") as f:
        w = csv.DictWriter(f, ["id", "sitio", "nombre", "ruta", "a", "b", "decision"], delimiter="\t")
        w.writeheader()
        for c in casos:
            (uno, alt_uno), (dos, alt_dos) = a[c["id"]], b[c["id"]]
            if uno == dos:
                acuerdos[c["id"]] = {"etiqueta": uno, "alternativas": sorted(alt_uno & alt_dos - {uno}), "origen": "acuerdo"}
                continue
            w.writerow({"id": c["id"], "sitio": c["sitio"], "nombre": c["nombre"], "ruta": c["ruta"] or "",
                        "a": ";".join([str(uno), *sorted(alt_uno)]), "b": ";".join([str(dos), *sorted(alt_dos)]), "decision": ""})
    aplicar_a_sitios(acuerdos)
    print(len(acuerdos), "acuerdos,", len(casos) - len(acuerdos), "desempates en", DESEMPATES)


def desempatar(_):
    decisiones = {}
    for fila in csv.DictReader(DESEMPATES.open(encoding="utf-8"), delimiter="\t"):
        if fila["decision"]:
            etiqueta, *alternativas = fila["decision"].split(";")
            decisiones[int(fila["id"])] = {"etiqueta": None if etiqueta == "null" else etiqueta,
                                           "alternativas": sorted(alternativas), "origen": "desempate"}
    aplicar_a_sitios(decisiones)
    print(len(decisiones), "desempatados,", len(pendientes()), "pendientes")


if __name__ == "__main__":
    pasos = {"muestrear": muestrear, "ciego": ciego, "cruzar": cruzar, "desempatar": desempatar}
    pasos[sys.argv[1]](sys.argv[2:])
