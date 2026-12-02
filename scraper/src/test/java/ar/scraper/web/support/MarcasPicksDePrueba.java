package ar.scraper.web.support;

import ar.scraper.web.MarcasPicksController;
import ar.scraper.web.RespuestaGzip;
import ar.scraper.web.ScraperService;
import ar.scraper.web.cache.CatalogoDerivadoCache;
import ar.scraper.web.cache.CatalogoPaginas;
import ar.scraper.web.cache.CuerposGzip;
import tools.jackson.databind.json.JsonMapper;

public final class MarcasPicksDePrueba {

    private MarcasPicksDePrueba() {}

    public static RespuestaGzip sinGzip() {
        return new RespuestaGzip(JsonMapper.builder().build(), new CuerposGzip(), false);
    }

    public static MarcasPicksController controller(ScraperService service, CatalogoDerivadoCache derivados) {
        return new MarcasPicksController(service, derivados, new CatalogoPaginas(derivados), sinGzip());
    }
}
