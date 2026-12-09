import shutil
import sys
from pathlib import Path

import pytest

RAIZ = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(RAIZ / "scripts"))

import check_no_comments as cnc  # noqa: E402

BABEL = (RAIZ / "frontend" / "node_modules" / "@babel" / "parser").is_dir() and shutil.which("node")
requiere_babel = pytest.mark.skipif(not BABEL, reason="babel o node no disponibles")


def _revisar(tmp_path, nombre, contenido):
    ruta = tmp_path / nombre
    ruta.parent.mkdir(parents=True, exist_ok=True)
    ruta.write_text(contenido, encoding="utf-8")
    return cnc.revisar([(str(ruta), contenido)])


def _lineas(res):
    return [l for hs in res.values() for l, _ in hs]


def test_java_comentarios_de_linea_y_bloque(tmp_path):
    src = "class A {\n  int x; // nota\n  /* b */ int y;\n  /** doc */\n  void f() {}\n}\n"
    assert _lineas(_revisar(tmp_path, "A.java", src)) == [2, 3, 4]


def test_java_texto_que_parece_comentario_no_se_marca(tmp_path):
    src = (
        'class A {\n'
        '  String a = "http://x // y /* z */";\n'
        "  char c = '\"';\n"
        '  String e = "a\\"//b";\n'
        '  String t = """\n'
        '      // no es comentario\n'
        '      /* tampoco */\n'
        '      """;\n'
        '}\n'
    )
    assert _revisar(tmp_path, "A.java", src) == {}


def test_java_directiva_permitida(tmp_path):
    src = "class A {\n  int x; // NOSONAR\n}\n"
    assert _revisar(tmp_path, "A.java", src) == {}


def test_sql_comentarios(tmp_path):
    src = "SELECT 1; -- nota\n/* bloque */\nSELECT 2;\n"
    assert _lineas(_revisar(tmp_path, "R__x.sql", src)) == [1, 2]


def test_sql_texto_que_parece_comentario_no_se_marca(tmp_path):
    src = (
        "SELECT 'a -- b', 'it''s -- x', \"col--umn\", 'c /* d */';\n"
        "SELECT $$ -- dentro de un literal $$;\n"
    )
    res = _revisar(tmp_path, "R__x.sql", src)
    assert _lineas(res) == [2]


def test_sql_comentario_plpgsql_dentro_de_cuerpo_dolar_se_marca(tmp_path):
    src = "CREATE FUNCTION f() RETURNS int AS $body$\nBEGIN\n  -- hola\n  RETURN 1;\nEND;\n$body$ LANGUAGE plpgsql;\n"
    assert _lineas(_revisar(tmp_path, "R__f.sql", src)) == [3]


def test_sql_comillas_dentro_de_cuerpo_dolar_siguen_siendo_sql(tmp_path):
    src = "DO $$\nBEGIN\n  PERFORM 'x -- y';\nEND;\n$$;\nSELECT 1; -- fuera\n"
    assert _lineas(_revisar(tmp_path, "R__f.sql", src)) == [6]


def test_sql_directiva_permitida(tmp_path):
    assert _revisar(tmp_path, "R__x.sql", "SELECT 1; -- NOSONAR\n") == {}


def test_migracion_versionada_se_omite(tmp_path):
    assert _revisar(tmp_path, "db/migration/V12__algo.sql", "-- vieja\nSELECT 1;\n") == {}


@pytest.mark.parametrize("carpeta", ["node_modules", "target", "dist", "_tools"])
def test_carpetas_excluidas_se_omiten(tmp_path, carpeta):
    assert _revisar(tmp_path, carpeta + "/a.py", "# x\n") == {}


def test_python_comentario(tmp_path):
    assert _lineas(_revisar(tmp_path, "a.py", "x = 1  # nota\n")) == [1]


def test_python_docstrings(tmp_path):
    src = '"""modulo"""\n\n\nclass C:\n    """clase"""\n\n    def f(self):\n        """func"""\n        return 1\n'
    assert _lineas(_revisar(tmp_path, "a.py", src)) == [1, 5, 8]


def test_python_shebang_y_coding_permitidos(tmp_path):
    src = "#!/usr/bin/env python3\n# -*- coding: utf-8 -*-\nx = '# no es comentario'\n"
    assert _revisar(tmp_path, "a.py", src) == {}


def test_python_string_con_numeral_no_se_marca(tmp_path):
    assert _revisar(tmp_path, "a.py", "x = '''# a\n# b'''\ny = '# c'\n") == {}


@pytest.mark.parametrize(
    "directiva",
    [
        "NOSONAR", "noqa: E402", "type: ignore", "pylint: disable=x", "fmt: off", "fmt: on",
        "pragma: no cover",
    ],
)
def test_python_directivas_permitidas(tmp_path, directiva):
    assert _revisar(tmp_path, "a.py", "x = 1  # %s\n" % directiva) == {}


@requiere_babel
def test_js_comentarios(tmp_path):
    src = "const a = 1; // nota\n/* b */\nconst c = 2;\n"
    assert _lineas(_revisar(tmp_path, "a.js", src)) == [1, 2]


@requiere_babel
def test_js_texto_que_parece_comentario_no_se_marca(tmp_path):
    src = (
        "const a = 'http://x';\n"
        "const b = `// ${a} /* y */`;\n"
        "const r = /\\/\\/ foo/g;\n"
        "export const El = () => <a href=\"x\">https://x.com</a>;\n"
    )
    assert _revisar(tmp_path, "a.jsx", src) == {}


@requiere_babel
def test_jsx_comentario_en_llaves_se_marca(tmp_path):
    src = "export const El = () => (\n  <div>\n    {/* x */}\n  </div>\n);\n"
    assert _lineas(_revisar(tmp_path, "a.jsx", src)) == [3]


@requiere_babel
@pytest.mark.parametrize(
    "directiva",
    [
        "NOSONAR", "eslint-disable-next-line no-x", "eslint-enable", "@vite-ignore",
        "istanbul ignore next", "c8 ignore next", "v8 ignore next", "@vitest-environment jsdom",
        "@ts-check", "@jsx h", "#__PURE__", "@__PURE__", "pragma",
    ],
)
def test_js_directivas_permitidas(tmp_path, directiva):
    assert _revisar(tmp_path, "a.js", "const a = 1; /* %s */\n" % directiva) == {}


def test_main_sale_con_1_si_hay_hallazgos(tmp_path, capsys, monkeypatch):
    monkeypatch.chdir(tmp_path)
    p = tmp_path / "a.py"
    p.write_text("x = 1  # nota\n", encoding="utf-8")
    assert cnc.main([str(p)]) == 1
    assert "a.py:1: # nota" in capsys.readouterr().out


def test_main_sale_con_0_si_esta_limpio(tmp_path, monkeypatch):
    monkeypatch.chdir(tmp_path)
    p = tmp_path / "a.py"
    p.write_text("x = 1\n", encoding="utf-8")
    assert cnc.main([str(p)]) == 0


def test_main_rechaza_rutas_fuera_del_directorio_actual(tmp_path, monkeypatch):
    afuera = tmp_path / "afuera.py"
    afuera.write_text("x = 1  # nota\n", encoding="utf-8")
    adentro = tmp_path / "repo"
    adentro.mkdir()
    monkeypatch.chdir(adentro)
    with pytest.raises(SystemExit, match="fuera del directorio actual"):
        cnc.main(["../afuera.py"])
