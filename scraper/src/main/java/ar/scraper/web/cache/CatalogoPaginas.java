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

@Component
public class CatalogoPaginas {

    private final CatalogoDerivadoCache derivados;
    private final PoliticaStock politicaStock;
    private final CatalogoDeCapacidades capacidades;

    public CatalogoPaginas(CatalogoDerivadoCache derivados) {
        this(derivados, PoliticaStock.porDefecto());
    }

    public CatalogoPaginas(CatalogoDerivadoCache derivados, PoliticaStock politicaStock) {
        this(derivados, politicaStock, CatalogoDeCapacidades.porDefecto());
    }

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
        return marcasPagina(k, null, cursor, limite);
    }

    public MarcasPicksDtos.MarcasPagina marcasPagina(MarcasKey k, String marca, String cursor, int limite) {
        return MarcasPicksView.paginaMarcas(MarcasPicksView.filtrarPorMarca(derivados.marcas(k), marca), k.sort(),
                cursor, limite);
    }

    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String cursor, int limite) {
        return picks(k, categoria, null, cursor, limite);
    }

    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String subCategoria, String cursor, int limite) {
        return picks(k, categoria, subCategoria, null, cursor, limite);
    }

    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String subCategoria, String capacidad,
            String cursor, int limite) {
        return picks(k, categoria, subCategoria, null, capacidad, cursor, limite);
    }

    public MarcasPicksDtos.PicksPagina picks(MejoresKey k, String categoria, String subCategoria, String deporte,
            String capacidad, String cursor, int limite) {
        var ranking = derivados.rankingPicks(k).get(categoria);
        var base = ranking == null ? List.<MarcasPicksView.Ranked>of() : ranking.base(deporte);
        var porSub = MarcasPicksView.filtrarPorSub(base, subCategoria);
        var nivel = capacidades.de(categoria);
        var lista = StringUtils.isBlank(capacidad) ? porSub
                : nivel.isPresent() ? MarcasPicksView.filtrarPorCapacidad(porSub, capacidad)
                : List.<MarcasPicksView.Ranked>of();
        var pagina = MarcasPicksView.pagina(lista, cursor, limite, politicaStock);
        pagina.setCapacidades(nivel.map(n -> MarcasPicksView.cubetas(porSub, n)).orElse(List.of()));
        pagina.setCapacidadTitulo(nivel.map(NivelCapacidad::titulo).orElse(""));
        return pagina;
    }
}
