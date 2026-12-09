import argparse
import ast
import io
import json
import re
import subprocess
import sys
import tokenize
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[1]

DIRECTIVAS = re.compile(
    r"NOSONAR|eslint-disable|eslint-enable|@vite-ignore|istanbul ignore|c8 ignore|v8 ignore"
    r"|@vitest-environment|@ts-|@jsx|#__PURE__|@__PURE__|noqa|type:\s*ignore|pylint:"
    r"|fmt:\s*(?:off|on)|pragma",
    re.IGNORECASE,
)
CODING = re.compile(r"^#.*coding[:=]\s*[-\w.]+")
MIGRACION = re.compile(r"^V\d+__.*\.sql$")
EXCLUIDOS = {"node_modules", "target", "dist", "_tools"}
JAVA = {".java"}
SQL = {".sql"}
PYTHON = {".py"}
JS = {".js", ".jsx", ".mjs", ".cjs"}
TAG_DOLAR = re.compile(r"\$([A-Za-z_][A-Za-z0-9_]*)?\$")


def omitido(ruta):
    partes = Path(ruta).parts
    if EXCLUIDOS.intersection(partes):
        return True
    return bool(MIGRACION.match(partes[-1])) if partes else True


def permitido(texto):
    return bool(DIRECTIVAS.search(texto))


def _linea(texto, pos):
    return texto.count("\n", 0, pos) + 1


def hallazgos_python(texto):
    res = []
    try:
        for tok in tokenize.generate_tokens(io.StringIO(texto).readline):
            if tok.type != tokenize.COMMENT:
                continue
            fila = tok.start[0]
            if fila == 1 and tok.string.startswith("#!"):
                continue
            if fila <= 2 and CODING.match(tok.string):
                continue
            if permitido(tok.string):
                continue
            res.append((fila, tok.string))
        arbol = ast.parse(texto)
    except (tokenize.TokenError, SyntaxError, IndentationError) as e:
        return [(0, "PARSE ERROR: %s" % e)]
    for nodo in ast.walk(arbol):
        if isinstance(nodo, (ast.Module, ast.ClassDef, ast.FunctionDef, ast.AsyncFunctionDef)):
            cuerpo = nodo.body
            if cuerpo and isinstance(cuerpo[0], ast.Expr):
                v = cuerpo[0].value
                if isinstance(v, ast.Constant) and isinstance(v.value, str):
                    res.append((cuerpo[0].lineno, "docstring: " + v.value.strip()))
    return sorted(res)


def hallazgos_java(texto):
    res = []
    i, n = 0, len(texto)
    while i < n:
        c = texto[i]
        if texto.startswith('"""', i):
            i += 3
            while i < n and not texto.startswith('"""', i):
                i += 2 if texto[i] == "\\" else 1
            i += 3
        elif c == '"' or c == "'":
            i += 1
            while i < n and texto[i] != c and texto[i] != "\n":
                i += 2 if texto[i] == "\\" else 1
            i += 1
        elif texto.startswith("//", i):
            fin = texto.find("\n", i)
            fin = n if fin < 0 else fin
            cuerpo = texto[i:fin]
            if not permitido(cuerpo):
                res.append((_linea(texto, i), cuerpo))
            i = fin
        elif texto.startswith("/*", i):
            fin = texto.find("*/", i + 2)
            fin = n if fin < 0 else fin + 2
            cuerpo = texto[i:fin]
            if not permitido(cuerpo):
                res.append((_linea(texto, i), cuerpo))
            i = fin
        else:
            i += 1
    return res


def hallazgos_sql(texto):
    res = []
    i, n = 0, len(texto)
    pila = []
    while i < n:
        c = texto[i]
        if c == "'":
            i += 1
            while i < n:
                if texto[i] == "'":
                    if i + 1 < n and texto[i + 1] == "'":
                        i += 2
                        continue
                    break
                i += 1
            i += 1
        elif c == '"':
            i += 1
            while i < n:
                if texto[i] == '"':
                    if i + 1 < n and texto[i + 1] == '"':
                        i += 2
                        continue
                    break
                i += 1
            i += 1
        elif c == "$" and (i == 0 or not (texto[i - 1].isalnum() or texto[i - 1] == "_")):
            m = TAG_DOLAR.match(texto, i)
            if m:
                if pila and pila[-1] == m.group(0):
                    pila.pop()
                else:
                    pila.append(m.group(0))
                i = m.end()
            else:
                i += 1
        elif texto.startswith("--", i):
            fin = texto.find("\n", i)
            fin = n if fin < 0 else fin
            cuerpo = texto[i:fin]
            if not permitido(cuerpo):
                res.append((_linea(texto, i), cuerpo))
            i = fin
        elif texto.startswith("/*", i):
            fin = texto.find("*/", i + 2)
            fin = n if fin < 0 else fin + 2
            cuerpo = texto[i:fin]
            if not permitido(cuerpo):
                res.append((_linea(texto, i), cuerpo))
            i = fin
        else:
            i += 1
    return res


def hallazgos_js(archivos):
    if not archivos:
        return {}
    entrada = json.dumps([{"path": p, "content": t} for p, t in archivos])
    try:
        r = subprocess.run(
            ["node", str(RAIZ / "scripts" / "check_no_comments_js.cjs")],
            input=entrada, capture_output=True, text=True, encoding="utf-8",
        )
    except FileNotFoundError:
        sys.stderr.write("check_no_comments: node no disponible, se omite JS\n")
        return {}
    if r.returncode != 0:
        sys.stderr.write(r.stderr or "check_no_comments: fallo el helper JS, se omite JS\n")
        return {}
    res = {}
    for h in json.loads(r.stdout):
        if permitido(h["text"]):
            continue
        res.setdefault(h["path"], []).append((h["line"], h["text"]))
    return res


def revisar(archivos):
    por_archivo = {}
    js = []
    for ruta, texto in archivos:
        if omitido(ruta):
            continue
        ext = Path(ruta).suffix.lower()
        if ext in PYTHON:
            h = hallazgos_python(texto)
        elif ext in JAVA:
            h = hallazgos_java(texto)
        elif ext in SQL:
            h = hallazgos_sql(texto)
        elif ext in JS:
            js.append((ruta, texto))
            continue
        else:
            continue
        if h:
            por_archivo[ruta] = h
    for ruta, h in hallazgos_js(js).items():
        por_archivo[ruta] = sorted(h)
    return por_archivo


def _git(*args):
    return subprocess.run(
        ["git", *args], cwd=RAIZ, capture_output=True, check=True
    ).stdout


def staged():
    nombres = _git("diff", "--cached", "--name-only", "--diff-filter=ACMR", "-z").decode("utf-8")
    for ruta in filter(None, nombres.split("\0")):
        if omitido(ruta) or Path(ruta).suffix.lower() not in PYTHON | JAVA | SQL | JS:
            continue
        yield ruta, _git("show", ":" + ruta).decode("utf-8", errors="replace")


def todos():
    nombres = _git("ls-files", "-z").decode("utf-8")
    for ruta in filter(None, nombres.split("\0")):
        if omitido(ruta) or Path(ruta).suffix.lower() not in PYTHON | JAVA | SQL | JS:
            continue
        p = RAIZ / ruta
        if p.is_file():
            yield ruta, p.read_text(encoding="utf-8", errors="replace")


def desde_disco(rutas):
    base = Path.cwd().resolve()
    for ruta in rutas:
        p = (base / ruta).resolve()
        if not p.is_relative_to(base):
            raise SystemExit("ruta fuera del directorio actual: %s" % ruta)
        yield str(ruta), p.read_text(encoding="utf-8", errors="replace")


def main(argv=None):
    ap = argparse.ArgumentParser()
    ap.add_argument("--staged", action="store_true")
    ap.add_argument("--all", action="store_true")
    ap.add_argument("paths", nargs="*")
    a = ap.parse_args(argv)
    if a.staged:
        fuente = staged()
    elif a.all:
        fuente = todos()
    else:
        fuente = desde_disco(a.paths)
    res = revisar(list(fuente))
    total = 0
    for ruta in sorted(res):
        for linea, texto in res[ruta]:
            total += 1
            resumen = " ".join(texto.split())[:60]
            print("%s:%d: %s" % (ruta, linea, resumen))
    if total:
        print("")
        print("  ✖ commit rechazado — %d comentario(s) en %d archivo(s) (CODE-8)" % (total, len(res)))
        print("    Los nombres cuentan qué hace el código; el porqué va a docs/ o al commit.")
        print("    Detalle en CONTRIBUTING.md. Para saltear: git commit --no-verify")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
