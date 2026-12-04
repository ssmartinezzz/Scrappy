package ar.scraper.web.cache;

import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.catalog.SubChipsSource.SubChip;
import ar.scraper.model.Product;
import ar.scraper.web.dto.MarcasPicksDtos;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MarcasPicksSubChipsTest {

    private static final List<SubChip> CURADOS = List.of(
            new SubChip("Labios", "Labios"),
            new SubChip("Ojos", "Ojos"),
            new SubChip("Uñas", "Uñas"));

    private static Product maquillaje(String nombre, String sub) {
        return Product.builder()
                .sitio("TestSitio").nombre(nombre).precio(10000)
                .url("https://t/" + nombre.replace(' ', '-')).imagenUrl("img")
                .categoria("Maquillaje").genero("mujer").talles(List.of()).subCategoria(sub)
                .ml(Product.MlScore.EMPTY).marca("Marca").rubro("belleza")
                .gymrat(false).build();
    }

    private static List<MarcasPicksDtos.MejoresCategoria> mejores(Product... ps) {
        AggregatedResult r = new AggregatedResult(List.of(ps), Map.of(), Map.of(), null, 0, 0);
        return MarcasPicksView.mejores(r, "belleza", false, "", PoliticaStock.porDefecto(),
                categoria -> "Maquillaje".equals(categoria) ? CURADOS : List.of());
    }

    @Test
    void curatedChipsKeepTheirOrderAndCountTheProductsOfTheContext() {
        var out = mejores(maquillaje("Labial A", "Uñas"), maquillaje("Labial B", "Labios"),
                maquillaje("Labial C", "Labios"), maquillaje("Labial D", "Uñas"));

        assertThat(out).singleElement().satisfies(c -> assertThat(c.getSubCategorias())
                .extracting(MarcasPicksDtos.SubCategoriaChip::getValor, MarcasPicksDtos.SubCategoriaChip::getCount)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("Labios", 2), org.assertj.core.groups.Tuple.tuple("Uñas", 2)));
    }

    @Test
    void aCuratedSubWithNoProductGetsNoChip() {
        var out = mejores(maquillaje("Labial A", "Labios"));

        assertThat(out.get(0).getSubCategorias()).extracting(MarcasPicksDtos.SubCategoriaChip::getValor)
                .containsExactly("Labios").doesNotContain("Ojos", "Uñas");
    }

    @Test
    void anUncuratedSubIsNotOfferedEvenWhenProductsCarryIt() {
        var out = mejores(maquillaje("Labial A", "Labios"), maquillaje("Labial B", "Rostro"));

        assertThat(out.get(0).getSubCategorias()).extracting(MarcasPicksDtos.SubCategoriaChip::getValor)
                .containsExactly("Labios");
    }

    @Test
    void blankSubsDoNotCountAndACategoryWithoutCuratedChipsOmitsTheField() throws Exception {
        var sinSub = mejores(maquillaje("Labial A", ""), maquillaje("Labial B", null));
        assertThat(sinSub.get(0).getSubCategorias()).isEmpty();

        AggregatedResult r = new AggregatedResult(List.of(maquillaje("Labial A", "Labios")), Map.of(), Map.of(), null, 0, 0);
        var sinChips = MarcasPicksView.mejores(r, "belleza");
        assertThat(sinChips.get(0).getSubCategorias()).isEmpty();
        assertThat(new ObjectMapper().writeValueAsString(sinChips.get(0))).doesNotContain("subCategorias");
    }

    @Test
    void theChipIsSerializedWithValueLabelAndCount() throws Exception {
        var out = mejores(maquillaje("Labial A", "Labios"));

        assertThat(new ObjectMapper().writeValueAsString(out.get(0)))
                .contains("\"subCategorias\":[{\"valor\":\"Labios\",\"etiqueta\":\"Labios\",\"count\":1}]");
    }
}
