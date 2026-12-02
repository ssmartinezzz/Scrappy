from gevent import monkey  # noqa: E402

monkey.patch_all()

import os  # noqa: E402
import subprocess  # noqa: E402
import sys  # noqa: E402
from dataclasses import dataclass  # noqa: E402
from pathlib import Path  # noqa: E402

import gevent  # noqa: E402
import pytest  # noqa: E402
import requests  # noqa: E402
from locust.argument_parser import parse_options  # noqa: E402
from locust.env import Environment  # noqa: E402
from locust.html import get_html_report  # noqa: E402
from locust.stats import stats_history  # noqa: E402

sys.path.insert(0, str(Path(__file__).resolve().parent))
import carga  # noqa: E402


def pytest_addoption(parser):
    parser.addoption(
        "--ui",
        action="store_true",
        help="Levanta la UI web de Locust en :8089 durante la corrida, para "
             "verla moverse en vivo. Sin esto igual queda el reporte HTML.",
    )


@pytest.fixture(scope="session")
def host() -> str:
    url = os.environ.get("PERF_API_BASE_URL", "http://localhost:3000")
    try:
        r = requests.get(f"{url}/", timeout=5)
    except requests.RequestException as e:
        pytest.fail(
            f"no hay backend en {url} ({e}).\n"
            "  scripts/dev-db.sh up\n"
            "  tests/e2e/run-e2e.sh --api --keep-up",
            pytrace=False,
        )
    assert r.status_code == 200, f"GET / contestó {r.status_code}, esperaba el 200 de liveness"
    return url


_PERF = Path(__file__).resolve().parents[1]
_CREDENCIALES = _PERF / ".perf-credentials.env"


def _leer_archivo_de_credenciales() -> tuple[str, str] | None:
    if not _CREDENCIALES.exists():
        return None
    valores = {}
    for linea in _CREDENCIALES.read_text(encoding="utf-8").splitlines():
        linea = linea.strip()
        if not linea or linea.startswith("#") or "=" not in linea:
            continue
        clave, _, valor = linea.partition("=")
        valores[clave.strip()] = valor.strip()
    usuario, password = valores.get("PERF_USERNAME"), valores.get("PERF_PASSWORD")
    return (usuario, password) if usuario and password else None


@pytest.fixture(scope="session")
def credenciales(host: str) -> tuple[str, str]:
    usuario, password = os.environ.get("PERF_USERNAME"), os.environ.get("PERF_PASSWORD")

    if not (usuario and password):
        par = _leer_archivo_de_credenciales()
        if par is None:
            print(f"\nsin credenciales: creando la cuenta con {_PERF / 'perf-user.sh'}")
            resultado = subprocess.run(
                [str(_PERF / "perf-user.sh")],
                capture_output=True, text=True,
                env={**os.environ, "PERF_API_BASE_URL": host},
            )
            if resultado.returncode != 0:
                pytest.fail(
                    "no se pudo crear la cuenta de performance:\n"
                    f"{resultado.stdout}{resultado.stderr}\n"
                    "Corré el script a mano con un ADMIN:\n"
                    "  ADMIN_USERNAME=<vos> ADMIN_PASSWORD=<tu password> "
                    "tests/perf/perf-user.sh",
                    pytrace=False,
                )
            par = _leer_archivo_de_credenciales()
        assert par is not None, f"{_CREDENCIALES} quedó sin PERF_USERNAME/PERF_PASSWORD"
        usuario, password = par

    os.environ["PERF_USERNAME"], os.environ["PERF_PASSWORD"] = usuario, password
    return usuario, password


@pytest.fixture(scope="session", autouse=True)
def token(host: str, credenciales: tuple[str, str]) -> str:
    usuario, password = credenciales
    r = requests.post(
        f"{host}/api/auth/login",
        json={"username": usuario, "password": password},
        timeout=30,
    )
    assert r.status_code == 200, (
        f"login como {usuario!r} contestó {r.status_code}: {r.text[:200]} — "
        "sin token no hay nada que medir"
    )
    carga.TOKEN = r.json()["data"]["accessToken"]
    return carga.TOKEN


@dataclass
class Medicion:
    stats: object

    def p95(self, nombre: str) -> float | None:
        entrada = self.stats.get(nombre, "GET") if nombre != "login" \
            else self.stats.get(nombre, "POST")
        if entrada.num_requests == 0:
            return None
        return entrada.get_response_time_percentile(0.95)

    @property
    def requests(self) -> int:
        return self.stats.total.num_requests

    @property
    def fallos(self) -> int:
        return self.stats.total.num_failures

    @property
    def tasa_de_error(self) -> float:
        return self.stats.total.fail_ratio

    def tabla(self) -> str:
        filas = [f"{'endpoint':22} {'n':>5} {'p95 ms':>8} {'techo':>7}"]
        for nombre in sorted(carga.PRESUPUESTO):
            p = self.p95(nombre)
            if p is None:
                continue
            n = (self.stats.get(nombre, "POST") if nombre == "login"
                 else self.stats.get(nombre, "GET")).num_requests
            filas.append(f"{nombre:22} {n:>5} {p:>8.0f} {carga.PRESUPUESTO[nombre]:>7}")
        return "\n".join(filas)


RESULTADOS = Path(__file__).resolve().parent / ".resultados"


@pytest.fixture
def correr_carga(host: str, request):
    def _correr(clase_de_usuario, *, usuarios: int, spawn_rate: float, segundos: float) -> Medicion:
        entorno = Environment(user_classes=[clase_de_usuario], host=host,
                              parsed_options=parse_options(args=[]))
        entorno.create_local_runner()

        muestreo = gevent.spawn(stats_history, entorno.runner)

        argv = sys.argv
        try:
            if request.config.getoption("--ui"):
                sys.argv = ["locust"]
                entorno.create_web_ui("127.0.0.1", 8089)
                print("\n  UI de Locust en vivo: http://localhost:8089\n")

            entorno.runner.start(usuarios, spawn_rate=spawn_rate)
            gevent.spawn_later(segundos, entorno.runner.quit)
            entorno.runner.greenlet.join()
        finally:
            muestreo.kill(block=False)
            if entorno.web_ui:
                entorno.web_ui.stop()
            sys.argv = argv

        medicion = Medicion(entorno.stats)
        print(f"\n{medicion.tabla()}\n")

        RESULTADOS.mkdir(exist_ok=True)
        reporte = RESULTADOS / f"{request.node.name}.html"
        reporte.write_text(get_html_report(entorno, show_download_link=False),
                           encoding="utf-8")
        print(f"  reporte: {reporte}\n")
        return medicion

    return _correr
