from __future__ import annotations

from dataclasses import dataclass
import os
from pathlib import Path
import shutil
import socket
import subprocess
from typing import Callable, Optional, Sequence

from cli.core.config import Config

CONTAINER = "scrappy-lan-tls"
IMAGE = "nginx:1.27-alpine"

TLS_FRONTEND_PORT = 8443
TLS_BACKEND_PORT = 8444
CA_PORT = 8081

CA_DER_NAME = "scrappy-dev-ca.cer"
CA_PEM_NAME = "rootCA.pem"

DOCKER_MISSING_MESSAGE = (
    "el modo 'lan' necesita Docker para el terminador TLS y no lo encontré. "
    "Instalalo, o usá 'start' (local) que no lo necesita."
)

Runner = Callable[..., object]


class ProxyUnavailable(RuntimeError):
    pass
@dataclass(frozen=True)
class CaUrls:
    ios: str
    android: str


def ca_urls(ip: str, *, ca_port: int = CA_PORT) -> CaUrls:
    base = f"http://{ip}:{ca_port}"
    return CaUrls(ios=f"{base}/{CA_DER_NAME}", android=f"{base}/{CA_PEM_NAME}")


def preflight() -> None:
    if shutil.which("docker") is None:
        raise ProxyUnavailable(DOCKER_MISSING_MESSAGE)


@dataclass(frozen=True)
class CertBundle:
    cert: Path
    key: Path
    ca_pem: Optional[Path]
    ca_der: Optional[Path]
    trusted: bool


def state_dir(cfg: Config) -> Path:
    path = cfg.repo_root / "_tools" / "lan-proxy"
    path.mkdir(parents=True, exist_ok=True)
    return path


def _run_docker(argv: Sequence[str], **kwargs) -> str:
    return subprocess.run(
        list(argv), check=True, capture_output=True, text=True, **kwargs
    ).stdout


def detect_lan_ip() -> str:
    override = os.environ.get("SCRAPPY_LAN_IP", "").strip()
    if override:
        return override

    sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        sock.connect(("1.1.1.1", 53))
        return sock.getsockname()[0]
    finally:
        sock.close()


def ensure_cert(cfg: Config, ip: str) -> CertBundle:
    state = state_dir(cfg)
    cert, key = state / "lan.crt", state / "lan.key"

    if shutil.which("mkcert"):
        subprocess.run(
            ["mkcert", "-cert-file", str(cert), "-key-file", str(key),
             ip, "localhost", "127.0.0.1"],
            check=True, capture_output=True, text=True,
        )
        caroot = Path(
            subprocess.run(["mkcert", "-CAROOT"], check=True,
                           capture_output=True, text=True).stdout.strip()
        )
        ca_pem = state / CA_PEM_NAME
        shutil.copy(caroot / CA_PEM_NAME, ca_pem)
        ca_der = state / CA_DER_NAME
        subprocess.run(
            ["openssl", "x509", "-in", str(ca_pem), "-outform", "der",
             "-out", str(ca_der)],
            check=True, capture_output=True, text=True,
        )
        return CertBundle(cert=cert, key=key, ca_pem=ca_pem, ca_der=ca_der, trusted=True)

    subprocess.run(
        ["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "365",
         "-keyout", str(key), "-out", str(cert), "-subj", f"/CN={ip}",
         "-addext", f"subjectAltName=IP:{ip},DNS:localhost,IP:127.0.0.1"],
        check=True, capture_output=True, text=True,
    )
    return CertBundle(cert=cert, key=key, ca_pem=None, ca_der=None, trusted=False)


def nginx_conf(cfg: Config, *, tls_frontend: int, tls_backend: int, ca_port: int) -> str:
    return f"""events {{}}
http {{
  proxy_http_version 1.1;
  proxy_set_header Host              $host;
  proxy_set_header X-Real-IP         $remote_addr;
  proxy_set_header X-Forwarded-For   $proxy_add_x_forwarded_for;
  proxy_set_header X-Forwarded-Proto https;
  proxy_set_header X-Forwarded-Host  $host;
  proxy_set_header Upgrade           $http_upgrade;
  proxy_set_header Connection        "upgrade";
  client_max_body_size 25m;

  server {{
    listen {ca_port};
    location = /{CA_PEM_NAME} {{ alias /certs/{CA_PEM_NAME}; default_type application/x-x509-ca-cert; }}
    location = /{CA_DER_NAME} {{ alias /certs/{CA_DER_NAME}; default_type application/x-x509-ca-cert; }}
    location / {{ return 404; }}
  }}

  server {{
    listen {tls_frontend} ssl;
    ssl_certificate     /certs/lan.crt;
    ssl_certificate_key /certs/lan.key;
    error_page 497 =301 https://$host:{tls_frontend}$request_uri;
    location / {{ proxy_pass http://127.0.0.1:{cfg.ports.frontend}; }}
  }}

  server {{
    listen {tls_backend} ssl;
    ssl_certificate     /certs/lan.crt;
    ssl_certificate_key /certs/lan.key;
    error_page 497 =301 https://$host:{tls_backend}$request_uri;
    location / {{ proxy_pass http://127.0.0.1:{cfg.ports.backend}; }}
  }}
}}
"""


def start_proxy(
    cfg: Config,
    ip: str,
    *,
    tls_frontend: int = TLS_FRONTEND_PORT,
    tls_backend: int = TLS_BACKEND_PORT,
    ca_port: int = CA_PORT,
    runner: Optional[Runner] = None,
) -> None:
    runner = runner or _run_docker
    state = state_dir(cfg)
    (state / "nginx.conf").write_text(
        nginx_conf(cfg, tls_frontend=tls_frontend, tls_backend=tls_backend,
                   ca_port=ca_port),
        encoding="utf-8",
    )

    try:
        runner(["docker", "rm", "-f", CONTAINER])
    except FileNotFoundError as exc:
        raise ProxyUnavailable(DOCKER_MISSING_MESSAGE) from exc
    except Exception:
        pass

    try:
        runner([
            "docker", "run", "-d", "--name", CONTAINER, "--network", "host",
            "--restart", "no",
            "-v", f"{state / 'nginx.conf'}:/etc/nginx/nginx.conf:ro",
            "-v", f"{state}:/certs:ro",
            IMAGE,
        ])
    except FileNotFoundError as exc:
        raise ProxyUnavailable(DOCKER_MISSING_MESSAGE) from exc
    except Exception as exc:
        raise ProxyUnavailable(f"el terminador TLS no arrancó: {exc}") from exc


def stop_proxy(cfg: Config, *, runner: Optional[Runner] = None) -> None:
    runner = runner or _run_docker
    if not (state_dir(cfg) / "nginx.conf").is_file():
        return
    try:
        runner(["docker", "rm", "-f", CONTAINER])
    except Exception:
        pass


class LanProxyService:
    def __init__(self, runner: Optional[Runner] = None) -> None:
        self._runner = runner

    def preflight(self) -> None:
        return preflight()

    def detect_lan_ip(self) -> str:
        return detect_lan_ip()

    def ensure_cert(self, cfg: Config, ip: str) -> CertBundle:
        return ensure_cert(cfg, ip)

    def start_proxy(self, cfg: Config, ip: str) -> None:
        start_proxy(cfg, ip, runner=self._runner)

    def stop_proxy(self, cfg: Config) -> None:
        stop_proxy(cfg, runner=self._runner)
