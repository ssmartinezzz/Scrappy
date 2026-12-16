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
SEGMENT_FIELDS = ("slug", "etiqueta")

INSTRUCTIONS = """Scrappy: catalog of Argentine online stores (clothing, gym, supplements, PC hardware,
home). Prices are ARS. Search with buscar_productos, then use a row's `key` with ver_producto
(financiacion_producto for live installment plans).
Rows carry `mejorPromo` and `medios` (payment promos); promos lists them by site or medio.
Rows also carry `segmento` {slug, etiqueta}: the product's leaf in the segment tree
(categoria > sub > capacidad, e.g. `almacenamiento/nvme/1tb`). Filter by it with
`segmento=<slug>` in buscar_productos and comparar_entre_sitios (a node includes all its
descendants); get valid slugs from facetas first, never guess them.
Mutations (scrape, ML, reclassification, config) are real and affect the shared catalog.
Nothing can be deleted through this server.
Not installed, not running, or a tool says "backend not reachable" / "sin credenciales"? Call
`quickstart`: it diagnoses this machine and names the next tool (instalar → configurar_admin →
levantar_servicios → diagnosticar). Works on Linux, macOS and Windows, with no backend."""


DESC_BUSCAR_PRODUCTOS = (
    "Search the catalog. `q` matches products holding every word in the name or brand, in any "
    "order, ignoring accents. `segmento` is a slug from `facetas` (e.g. "
    "`almacenamiento/nvme/1tb`); a node includes all its descendants, so "
    "`almacenamiento/nvme` covers every NVMe capacity. Use it instead of free text when the "
    "sub-type matters: a word search only sees what the store wrote in the name. An unknown slug "
    "returns an empty page. Rows carry `segmento` {slug, etiqueta}."
)

DESC_FACETAS = (
    "Filter facets (talles, generos, categorias, marcas, subCategorias, deportes...) plus "
    "`segmentos`, the segment tree: [{slug, etiqueta, padre, n}] where `n` counts the active "
    "products of the node and its descendants. Without `segmento` only the top-level nodes "
    "(categories) come back; pass a slug to get that node and everything under it. Call this "
    "first to learn the valid `segmento` slugs for buscar_productos and "
    "comparar_entre_sitios."
)

DESC_COMPARAR_ENTRE_SITIOS = (
    "Compare the same product across stores. `q` takes words in any order (`1tb kingston nv3`) and "
    "returns whole groups where one offer holds them all. The grouping does not look at capacity, so a "
    "group can mix 1 TB and 2 TB offers: pass `segmento` (a slug from `facetas`, e.g. "
    "`almacenamiento/nvme/1tb`) to keep only the offers of that segment and its descendants; "
    "groups left with fewer than `min_sitios` stores disappear. Each offer in `precios` "
    "carries its `segmento` {slug, etiqueta} and each group the deepest segment all its "
    "offers share."
)


def _compact_row(row: dict) -> dict:
    compact = {k: row[k] for k in COMPACT_FIELDS if k in row}
    segmento = row.get("segmento")
    if segmento:
        compact["segmento"] = {k: segmento[k] for k in SEGMENT_FIELDS if k in segmento}
    return compact


def _segment_view(segmentos: list[dict], slug: str | None) -> list[dict]:
    if not slug:
        return [s for s in segmentos if s.get("padre") is None]
    wanted = slug.strip().lower()
    inside: set[str] = set()
    view = []
    for s in segmentos:
        if s["slug"] == wanted or s.get("padre") in inside:
            inside.add(s["slug"])
            view.append(s)
    return view


def build_server(api: ApiClient, local: LocalOps | None = None) -> MCPServer:
    mcp = MCPServer("scrappy-catalog", instructions=INSTRUCTIONS)
    local = local or LocalOps()

    def call(method: str, path: str, params: dict | None = None, body: Any = None) -> Any:
        try:
            return api.request(method, path, params=params, json=body)
        except (ApiError, ForbiddenOperation) as e:
            raise ToolError(str(e)) from e

    @mcp.tool(description=DESC_BUSCAR_PRODUCTOS)
    def buscar_productos(q: str | None = None, categoria: list[str] | None = None,
                         sub_categoria: list[str] | None = None, marca: list[str] | None = None,
                         sitio: str | None = None, rubro: str | None = None, genero: str | None = None,
                         talle: list[str] | None = None, precio_min: float | None = None,
                         precio_max: float | None = None, orden: str | None = None,
                         badge: str | None = None, gymrat: bool | None = None,
                         page: int = 0, size: int = 24, cursor: str | None = None,
                         completo: bool = False, stock: str | None = None,
                         segmento: str | None = None) -> dict:
        body = call("GET", "/api/data", {
            "q": q, "categoria": categoria, "subCategoria": sub_categoria, "marca": marca,
            "sitio": sitio, "rubro": rubro, "genero": genero, "talle": talle,
            "precioMin": precio_min, "precioMax": precio_max, "orden": orden, "badge": badge,
            "gymrat": gymrat, "page": page, "size": size, "cursor": cursor, "stock": stock,
            "segmento": segmento,
        })
        data = body["data"]
        productos = data["productos"] if completo else [_compact_row(row) for row in data["productos"]]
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

    @mcp.tool(description=DESC_FACETAS)
    def facetas(segmento: str | None = None) -> dict:
        body = call("GET", "/api/facets")
        data = body.get("data")
        if isinstance(data, dict):
            data["segmentos"] = _segment_view(data.get("segmentos") or [], segmento)
        return body

    @mcp.tool(description=DESC_COMPARAR_ENTRE_SITIOS)
    def comparar_entre_sitios(q: str | None = None, categoria: str | None = None,
                              rubro: str | None = None, sitio: str | None = None,
                              min_sitios: int = 2, page: int = 0, size: int = 20,
                              stock: str | None = None, segmento: str | None = None) -> dict:
        return call("GET", "/api/grupos", {"q": q, "categoria": categoria, "rubro": rubro, "sitio": sitio,
                                           "minSitios": min_sitios, "page": page, "size": size,
                                           "stock": stock, "segmento": segmento})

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
