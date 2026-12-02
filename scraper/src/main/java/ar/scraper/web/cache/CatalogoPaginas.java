package ar.scraper.web.cache;

import ar.scraper.catalog.PoliticaStock;
import ar.scraper.pcs.capacidad.CatalogoDeCapacidades;
import ar.scraper.pcs.capacidad.NivelCapacidad;
import ar.scraper.web.cache.CatalogoDerivadoCache.MarcasKey;
import ar.scraper.web.cache.CatalogoDerivadoCache.MejoresKey;
import ar.scraper.web.dto.MarcasPicksDtos;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Keyset pages over the cached rankings. It is a separate bean on purpose: a page method inside
 * {@link CatalogoDerivadoCache} would call the {@code @Cacheable} methods through {@code this}, skip the proxy and
 * re-rank the whole catalog on every request. Here every ranking is read through the injected proxy.
 */
@Component
public class CatalogoPaginas {

    private final CatalogoDerivadoCache derivados;
    private final PoliticaStock politicaStock;
    private final CatalogoDeCapacidades capacidades;

    /** Default stock policy (7 days, system clock): for callers that build the bean by hand. */
    public CatalogoPaginas(CatalogoDerivadoCache derivados) {
        this(derivados, PoliticaStock.porDefecto());
    }

    public CatalogoPaginas(CatalogoDerivadoCache derivados, PoliticaStock politicaStock) {
        this(derivados, politicaStock, CatalogoDeCapacidades.porDefecto());
    }

    /** The Spring entry point; a context that registers no {@code CatalogoDeCapacidades} gets the default levels. */
    @Autowired
    public CatalogoPaginas(CatalogoDerivadoCache derivados, PoliticaStock politicaStock,
            org.springframework.beans.factory.ObjectProvider<CatalogoDeCapacidades> capacidades) {
        this(derivados, politicaStock, capacidades.getIfAvailable(CatalogoDeCapacidades::porDefecto));
    }

    public CatalogoPaginas(CatalogoDerivadoCache derivados, PoliticaStock politicaStock, CatalogoDeCapacidades capacidades) {
        this.derivados = derivados;
        this.politicaStock = politicaStock;
        this.capacidades = capacidades;
    }

    public MarcasPicksDtos.MarcasPagina marcasPagina(MarcasKey k, String cursor, int limite) {
        return MarcasPicksView.paginaMarcas(derivados.marcas(k), k.sort(), cursor, limite);
    }

    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String cursor, int limite) {
        return picks(k, categoria, null, cursor, limite);
    }

    /**
     * Like {@link #picks(MejoresKey, String, String, int)} restricted to one stored {@code subCategoria} (exact match
     * after trimming; blank means no restriction). The cached ranking is filtered BEFORE paging, so cursor, nextCursor
     * and total all describe the filtered list. The filter keeps the ranking order, so the keyset binary search still
     * applies; it is one O(n) pass over a single category per request, not memoized.
     */
    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String subCategoria, String cursor, int limite) {
        return picks(k, categoria, subCategoria, null, cursor, limite);
    }

    /**
     * Like the sub-category overload, plus a capacity bucket slug of the category's {@code NivelCapacidad} (blank means
     * no restriction; an unknown slug, or a category without capacity levels, yields an empty page). The buckets and
     * their counts are computed over the sub-filtered list, before the capacity filter, from the very list the page
     * is cut from, so page, total and counts always describe the same snapshot.
     */
    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String subCategoria, String capacidad,
            String cursor, int limite) {
        var ranking = derivados.rankingPicks(k).getOrDefault(categoria, List.of());
        var porSub = MarcasPicksView.filtrarPorSub(ranking, subCategoria);
        var nivel = capacidades.de(categoria);
        var lista = StringUtils.isBlank(capacidad) ? porSub
                : nivel.map(n -> MarcasPicksView.filtrarPorCapacidad(porSub, n, capacidad)).orElse(List.of());
        var pagina = MarcasPicksView.pagina(lista, cursor, limite, politicaStock);
        pagina.setCapacidades(nivel.map(n -> MarcasPicksView.cubetas(porSub, n)).orElse(List.of()));
        pagina.setCapacidadTitulo(nivel.map(NivelCapacidad::titulo).orElse(""));
        return pagina;
    }
}
