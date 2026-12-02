from __future__ import annotations

import os
from typing import Any

from mcp.server import MCPServer
from mcp.server.mcpserver.exceptions import ToolError

from .client import ApiClient, ApiError, ForbiddenOperation
from .local import LocalOps, resolve_credentials

COMPACT_FIELDS = ("key", "nombre", "precio", "precioOrig", "descuento", "sitio", "marca",
                  "categoria", "sub_categoria", "genero", "rubro", "url", "stock", "vistoEnStockAt",
                  "mejorPromo", "medios")

INSTRUCTIONS = """Scrappy: catalog of Argentine online stores (clothing, gym, supplements, PC hardware,
home). Prices are ARS. Search with buscar_productos, then use a row's `key` with ver_producto
(financiacion_producto for live installment plans).
Rows carry `mejorPromo` and `medios` (payment promos); promos lists them by site or medio.
Mutations (scrape, ML, reclassification, config) are real and affect the shared catalog.
Nothing can be deleted through this server.
Not installed, not running, or a tool says "backend not reachable" / "sin credenciales"? Call
`quickstart`: it diagnoses this machine and names the next tool (instalar → configurar_admin →
levantar_servicios → diagnosticar). Works on Linux, macOS and Windows, with no backend."""


def build_server(api: ApiClient, local: LocalOps | None = None) -> MCPServer:
    mcp = MCPServer("scrappy-catalog", instructions=INSTRUCTIONS)
    local = local or LocalOps()

    def call(method: str, path: str, params: dict | None = None, body: Any = None) -> Any:
        try:
            return api.request(method, path, params=params, json=body)
        except (ApiError, ForbiddenOperation) as e:
            raise ToolError(str(e)) from e

    @mcp.tool()
    def buscar_productos(q: str | None = None, categoria: list[str] | None = None,
                         sub_categoria: list[str] | None = None, marca: list[str] | None = None,
                         sitio: str | None = None, rubro: str | None = None, genero: str | None = None,
                         talle: list[str] | None = None, precio_min: float | None = None,
                         precio_max: float | None = None, orden: str | None = None,
                         badge: str | None = None, gymrat: bool | None = None,
                         page: int = 0, size: int = 24, cursor: str | None = None,
                         completo: bool = False, stock: str | None = None) -> dict:
        body = call("GET", "/api/data", {
            "q": q, "categoria": categoria, "subCategoria": sub_categoria, "marca": marca,
            "sitio": sitio, "rubro": rubro, "genero": genero, "talle": talle,
            "precioMin": precio_min, "precioMax": precio_max, "orden": orden, "badge": badge,
            "gymrat": gymrat, "page": page, "size": size, "cursor": cursor, "stock": stock,
        })
        data = body["data"]
        productos = data["productos"] if completo else [
            {k: row[k] for k in COMPACT_FIELDS if k in row} for row in data["productos"]]
        return {"productos": productos, "nextCursor": data.get("nextCursor"), "page": body.get("page")}

    @mcp.tool()
    def ver_producto(key: str) -> dict:
        return call("GET", f"/api/producto/{key}")

    @mcp.tool()
    def financiacion_producto(key: str) -> dict:
        return call("GET", f"/api/producto/{key}/financiacion")

    @mcp.tool()
    def promos(sitio: str | None = None, medio: str | None = None, page: int = 0, size: int = 50) -> dict:
        return call("GET", "/api/promos", {"sitio": sitio, "medio": medio, "page": page, "size": size})

    @mcp.tool()
    def facetas() -> dict:
        return call("GET", "/api/facets")

    @mcp.tool()
    def comparar_entre_sitios(q: str | None = None, categoria: str | None = None,
                              rubro: str | None = None, sitio: str | None = None,
                              min_sitios: int = 2, page: int = 0, size: int = 20,
                              stock: str | None = None) -> dict:
        return call("GET", "/api/grupos", {"q": q, "categoria": categoria, "rubro": rubro, "sitio": sitio,
                                           "minSitios": min_sitios, "page": page, "size": size,
                                           "stock": stock})

    @mcp.tool()
    def mejores(categoria: str | None = None, rubro: str | None = None, genero: str | None = None,
                gymrat: bool | None = None, cursor: str | None = None, limit: int = 20) -> dict:
        if categoria:
            return call("GET", "/api/mejores/picks", {"categoria": categoria, "rubro": rubro, "genero": genero,
                                                      "gymrat": gymrat, "cursor": cursor, "limit": limit})
        body = call("GET", "/api/mejores", {"rubro": rubro, "gymrat": gymrat, "genero": genero})
        return {"data": [{k: c.get(k) for k in ("categoria", "count", "rubro", "mediana")} for c in body["data"]]}

    @mcp.tool()
    def oportunidades_cuotas(url: str) -> dict:
        return call("GET", "/api/recomendacion", {"url": url})

    @mcp.tool()
    def tendencias() -> dict:
        return call("GET", "/api/tendencias")

    @mcp.tool()
    def estado() -> dict:
        return {
            "scraper": call("GET", "/api/status"),
            "ml": call("GET", "/api/ml/estado"),
            "corrida_interrumpida": call("GET", "/api/scrape/interrupted"),
        }

    @mcp.tool()
    def sitios() -> dict:
        return call("GET", "/api/sitios")

    @mcp.tool()
    def armar_pc(presupuesto: float, opciones: dict[str, Any] | None = None) -> dict:
        return call("GET", "/api/pcs/builder", {"presupuesto": presupuesto, **(opciones or {})})

    @mcp.tool()
    def armar_outfit(presupuesto: float, categorias: list[str], genero: str | None = None,
                     estilo: str | None = None, excluir: list[str] | None = None,
                     opciones: dict[str, Any] | None = None) -> dict:
        return call("GET", "/api/outfits/builder", {
            "presupuesto": presupuesto, "categorias": ",".join(categorias), "genero": genero,
            "estilo": estilo, "excluir": _csv(excluir), **(opciones or {})})

    @mcp.tool()
    def armar_suplementos(tipos: list[str], presupuesto: float = 0, excluir: list[str] | None = None,
                          incluir_sin_stock: bool | None = None) -> dict:
        return call("GET", "/api/suplementos/builder", {"tipos": ",".join(tipos), "presupuesto": presupuesto,
                                                        "excluir": _csv(excluir),
                                                        "incluirSinStock": incluir_sin_stock})

    @mcp.tool()
    def lanzar_scrape(sitios: list[str] | None = None, precio_min: float | None = None,
                      precio_max: float | None = None, force_retrain: bool | None = None) -> dict:
        return call("POST", "/api/scrape", {"sitios": sitios, "precioMin": precio_min,
                                            "precioMax": precio_max, "forceRetrain": force_retrain})

    @mcp.tool()
    def cancelar_scrape() -> dict:
        return call("POST", "/api/scrape/cancel")

    @mcp.tool()
    def retomar_scrape() -> dict:
        return call("POST", "/api/scrape/resume")

    @mcp.tool()
    def reclasificar(url: str, categoria_propuesta: str, sub_categoria_propuesta: str | None = None,
                     marca_propuesta: str | None = None, genero_propuesto: str | None = None,
                     categoria_actual: str | None = None, nombre_producto: str | None = None) -> dict:
        body = {"url": url, "categoriaPropuesta": categoria_propuesta,
                "subCategoriaPropuesta": sub_categoria_propuesta, "marcaPropuesta": marca_propuesta,
                "generoPropuesto": genero_propuesto, "categoriaActual": categoria_actual,
                "nombreProducto": nombre_producto}
        return call("POST", "/api/agent/apply", {}, {k: v for k, v in body.items() if v is not None})

    @mcp.tool()
    def api_reference() -> str:
        return call("GET", "/api/openapi.yaml")

    @mcp.tool()
    def api_call(method: str, path: str, params: dict[str, Any] | None = None,
                 body: dict[str, Any] | list | None = None) -> Any:
        return call(method, path, params, body)

    _register_local_tools(mcp, local)
    return mcp


def _register_local_tools(mcp: MCPServer, local: LocalOps) -> None:
    def guarded(fn, *args):
        try:
            return fn(*args)
        except ApiError as e:
            raise ToolError(str(e)) from e

    @mcp.tool()
    def quickstart() -> dict:
        return guarded(local.quickstart)

    @mcp.tool()
    def instalar() -> dict:
        return guarded(local.start_install)

    @mcp.tool()
    def estado_instalacion() -> dict:
        return guarded(local.install_status)

    @mcp.tool()
    def configurar_admin(usuario: str = "admin", password: str | None = None) -> dict:
        return guarded(local.configure_admin, usuario, password)

    @mcp.tool()
    def levantar_servicios(modo: str = "local") -> dict:
        return guarded(local.start_services, modo)

    @mcp.tool()
    def bajar_servicios() -> dict:
        return guarded(local.stop_services)

    @mcp.tool()
    def diagnosticar() -> dict:
        return guarded(local.diagnose)

    @mcp.tool()
    def logs_locales(servicio: str = "backend", lineas: int = 80) -> dict:
        return guarded(local.logs, servicio, lineas)


def _csv(values: list[str] | None) -> str | None:
    return ",".join(values) if values else None


def main() -> None:
    local = LocalOps()

    def credentials() -> tuple[str, str]:
        user, password, _ = resolve_credentials(os.environ, local.root)
        return user, password

    api = ApiClient(os.environ.get("SCRAPPY_API_URL") or "http://localhost:3000", credentials=credentials)
    build_server(api, local).run()


if __name__ == "__main__":
    main()
