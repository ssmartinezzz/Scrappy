package ar.scraper.web;

import ar.scraper.aggregator.normalize.SportTaxonomy;
import ar.scraper.api.ApiException;
import ar.scraper.api.ApiResponse;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import ar.scraper.web.cache.CatalogoDerivadoCache.MarcasKey;
import ar.scraper.web.cache.CatalogoPaginas;
import ar.scraper.web.cache.CatalogoDerivadoCache.MejoresKey;
import ar.scraper.web.dto.MarcasPicksDtos;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class MarcasPicksController {

    private final ScraperService service;
    private final CatalogoDerivadoCache derivados;
    private final CatalogoPaginas paginas;
    private final RespuestaGzip gzip;

    @GetMapping("/marcas-browser")
    public ResponseEntity<ApiResponse<MarcasPicksDtos.MarcasPagina>> marcasBrowser(@RequestParam(required = false) String rubro,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String marca,
            @RequestParam(defaultValue = "nombre") String sort,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer limit) {
        if (service.getLastResult() == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(ApiResponse.ok(paginas.marcasPagina(
                MarcasKey.de(service.snapshotVersion(), rubro, q, sort), marca, cursor, limit == null ? 48 : limit)));
    }

    public ResponseEntity<ApiResponse<MarcasPicksDtos.MarcasPagina>> marcasBrowser(String rubro, String q, String sort,
            String cursor, Integer limit) {
        return marcasBrowser(rubro, q, null, sort, cursor, limit);
    }

    @GetMapping(value = "/mejores", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> mejores(@RequestParam(required = false) String rubro,
            @RequestParam(required = false) Boolean gymrat,
            @RequestParam(required = false) String genero,
            @RequestHeader(value = HttpHeaders.ACCEPT_ENCODING, required = false) String acceptEncoding) {
        var tipada = mejoresPorCategoria(rubro, gymrat, genero);
        if (tipada.getBody() == null) return tipada;
        Optional<ResponseEntity<byte[]>> comprimida = gzip.de(acceptEncoding, tipada.getBody().getData());
        return comprimida.isPresent() ? comprimida.get() : tipada;
    }

    public ResponseEntity<ApiResponse<List<MarcasPicksDtos.MejoresCategoria>>> mejoresPorCategoria(String rubro,
            Boolean gymrat, String genero) {
        if (service.getLastResult() == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(ApiResponse.ok(
                derivados.mejores(MejoresKey.de(service.snapshotVersion(), rubro, gymrat, genero))));
    }

    @GetMapping("/mejores/picks")
    public ResponseEntity<ApiResponse<MarcasPicksDtos.PicksPagina>> picksDeCategoria(@RequestParam String categoria,
            @RequestParam(required = false) String rubro,
            @RequestParam(required = false) Boolean gymrat,
            @RequestParam(required = false) String genero,
            @RequestParam(required = false) String subCategoria,
            @RequestParam(required = false) String deporte,
            @RequestParam(required = false) String capacidad,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false) Integer limit) {
        if (service.getLastResult() == null) return ResponseEntity.noContent().build();
        return ResponseEntity.ok(ApiResponse.ok(paginas.picks(
                MejoresKey.de(service.snapshotVersion(), rubro, gymrat, genero), categoria, subCategoria,
                deporteConocido(deporte), capacidad, cursor, limit == null ? 24 : limit)));
    }

    private static String deporteConocido(String valor) {
        if (StringUtils.isBlank(valor)) return null;
        String codigo = valor.trim().toLowerCase(Locale.ROOT);
        if (!SportTaxonomy.KEYWORDS.containsKey(codigo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "solicitud_invalida",
                    "deporte desconocido: " + codigo + ". Válidos: " + String.join(", ", SportTaxonomy.KEYWORDS.keySet()));
        }
        return codigo;
    }

    public ResponseEntity<ApiResponse<MarcasPicksDtos.PicksPagina>> picksDeCategoria(String categoria, String rubro,
            Boolean gymrat, String genero, String subCategoria, String capacidad, String cursor, Integer limit) {
        return picksDeCategoria(categoria, rubro, gymrat, genero, subCategoria, null, capacidad, cursor, limit);
    }

    public ResponseEntity<ApiResponse<MarcasPicksDtos.PicksPagina>> picksDeCategoria(String categoria, String rubro,
            Boolean gymrat, String genero, String subCategoria, String cursor, Integer limit) {
        return picksDeCategoria(categoria, rubro, gymrat, genero, subCategoria, null, null, cursor, limit);
    }

    public ResponseEntity<ApiResponse<MarcasPicksDtos.PicksPagina>> picksDeCategoria(String categoria, String rubro,
            Boolean gymrat, String genero, String cursor, Integer limit) {
        return picksDeCategoria(categoria, rubro, gymrat, genero, null, null, cursor, limit);
    }

    public ResponseEntity<ApiResponse<List<MarcasPicksDtos.MejoresCategoria>>> mejoresPorCategoria(String rubro, Boolean gymrat) {
        return mejoresPorCategoria(rubro, gymrat, null);
    }

    public ResponseEntity<ApiResponse<List<MarcasPicksDtos.MejoresCategoria>>> mejoresPorCategoria(String rubro) {
        return mejoresPorCategoria(rubro, null, null);
    }
}
