package ar.scraper.web.cache;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.model.Product;
import ar.scraper.web.cache.MarcasPicksView.Ranked;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MarcasPicksRankingPicksTest {

    private static Product p(int i, String sub, String deporte) {
        return Product.builder()
                .sitio("Sitio").nombre("P" + i).precio(1000).url("https://s/r" + String.format("%03d", i)).imagenUrl("img")
                .categoria("Remera").genero("unisex").talles(List.of())
                .ml(new Product.MlScore(1 + (i % 7), "", false, "estable", 1))
                .marca("Marca").rubro("indumentaria").gymrat(false).marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).subCategoria(sub).deporte(deporte).build();
    }

    private static MarcasPicksView.RankingPicks ranking() {
        List<Product> ps = new ArrayList<>();
        String[] subs = {"", "oversize", "basica"};
        String[] deportes = {null, null, "running", "futbol", "tenis"};
        for (int i = 0; i < 60; i++) ps.add(p(i, subs[i % 3], deportes[i % 5]));
        var r = new AggregatedResult(ps, Map.of("Sitio", ps.size()), Map.of(), ResultAggregator.calcularFacets(ps), 0, 0);
        return MarcasPicksView.rankingPicks(r, null, false, "", x -> 0, PoliticaStock.porDefecto()).get("Remera");
    }

    private static List<String> urls(List<Ranked> l) {
        return l.stream().map(Ranked::url).toList();
    }

    @Test
    void theDefaultPathReturnsTheCachedVisibleListWithoutCopying() {
        var r = ranking();

        assertThat(r.base(null)).isSameAs(r.visibles());
        assertThat(r.base("  ")).isSameAs(r.visibles());
        assertThat(MarcasPicksView.filtrarPorSub(r.base(null), null)).isSameAs(r.visibles());
    }

    @Test
    void visiblesAreTheEligibleSubsetOfTodosInTheSameOrder() {
        var r = ranking();

        var esperado = r.todos().stream()
                .filter(x -> ar.scraper.outfits.EligibilityPolicy.elegibleEnFeed(x.producto())).toList();
        assertThat(urls(r.visibles())).isEqualTo(urls(esperado));
        assertThat(r.visibles().size()).isLessThan(r.todos().size());
    }

    @Test
    void aSportReadsFromTheFullRankingAndKeepsItsOrder() {
        var r = ranking();

        var esperado = r.todos().stream().filter(x -> "running".equals(x.producto().deporte())).toList();
        assertThat(esperado).isNotEmpty();
        assertThat(urls(r.base("running"))).isEqualTo(urls(esperado));
        assertThat(urls(r.base("RUNNING"))).isNotEqualTo(urls(esperado));
    }

    @Test
    void subAndSportCombineLikeTheirIntersection() {
        var r = ranking();

        var esperado = r.todos().stream()
                .filter(x -> "futbol".equals(x.producto().deporte()) && "oversize".equals(x.producto().subCategoria()))
                .toList();
        var visto = MarcasPicksView.filtrarPorSub(r.base("futbol"), "oversize");
        assertThat(visto).isNotEmpty();
        assertThat(urls(visto)).isEqualTo(urls(esperado));
    }

    @Test
    void subWithoutSportFiltersTheVisibleList() {
        var r = ranking();

        var esperado = r.visibles().stream().filter(x -> "basica".equals(x.producto().subCategoria())).toList();
        assertThat(urls(MarcasPicksView.filtrarPorSub(r.base(null), "basica"))).isEqualTo(urls(esperado));
    }
}
