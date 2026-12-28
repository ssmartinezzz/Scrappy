import csv
import json
import random
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
SET = RAIZ / "scraper/src/test/resources/eval/categorias.jsonl"
SALIDAS = RAIZ / "scraper/target/eval/salidas.tsv"
COLA = Path(__file__).with_name("revision.tsv")
COLUMNAS = ["id", "motivo", "sitio", "nombre", "ruta", "etiqueta", "alternativas", "clasificador", "decision"]


def leer_set():
    return [json.loads(linea) for linea in SET.read_text(encoding="utf-8").splitlines()]


def armar():
    if COLA.exists():
        sys.exit(f"{COLA} ya existe: aplicalo o borralo antes de armar otro")
    salidas = {int(f[0]): f[2] for f in csv.reader(SALIDAS.open(encoding="utf-8"), delimiter="\t")}
    contradice, desempate, acuerdos = [], [], []
    for c in leer_set():
        if c["origen"] == "humano" or c["etiqueta"] is None:
            continue
        if salidas[c["id"]] not in [c["etiqueta"], *c["alternativas"]]:
            contradice.append(("contradice", c))
        elif c["origen"] != "acuerdo":
            desempate.append(("desempate", c))
        else:
            acuerdos.append(("auditoria", c))
    auditoria = random.Random(1).sample(acuerdos, len(acuerdos) // 10)
    with COLA.open("w", encoding="utf-8", newline="") as f:
        w = csv.writer(f, delimiter="\t")
        w.writerow(COLUMNAS)
        for motivo, c in contradice + desempate + auditoria:
            w.writerow([c["id"], motivo, c["sitio"], c["nombre"], c["ruta"] or "", c["etiqueta"],
                        ";".join(c["alternativas"]), salidas[c["id"]], ""])
    print(len(contradice), "contradicen,", len(desempate), "desempates,", len(auditoria), "de auditoría")


def aplicar():
    casos = {c["id"]: c for c in leer_set()}
    canon = {c["categoriaDb"] for c in casos.values()} | {c["etiqueta"] for c in casos.values()}
    pendientes, corregidas, auditadas = 0, 0, [0, 0]
    for fila in csv.DictReader(COLA.open(encoding="utf-8"), delimiter="\t"):
        decision = fila["decision"].strip()
        caso = casos[int(fila["id"])]
        if not decision:
            pendientes += 1
            continue
        etiqueta, *aceptadas = decision.split(";")
        cambia = etiqueta not in ("ok", caso["etiqueta"])
        if decision == "null":
            caso["etiqueta"], caso["alternativas"] = None, []
        elif decision.startswith("+"):
            caso["alternativas"] = sorted({*caso["alternativas"], decision[1:]})
            cambia = False
        elif decision != "ok":
            if etiqueta not in canon:
                print("aviso, categoría no vista en el set:", etiqueta)
            caso["etiqueta"], caso["alternativas"] = etiqueta, sorted(aceptadas)
        caso["origen"] = "humano"
        corregidas += cambia
        if fila["motivo"] == "auditoria":
            auditadas[0] += cambia
            auditadas[1] += 1
    SET.write_text("".join(json.dumps(c, ensure_ascii=False) + "\n" for c in casos.values()), encoding="utf-8")
    print(f"{corregidas} corregidas, {pendientes} pendientes, "
          f"error en auditoría de acuerdos: {auditadas[0]}/{auditadas[1]}")


{"armar": armar, "aplicar": aplicar}[sys.argv[1]]()
