package ar.scraper.outfits;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TextSimilarityIndex")
class TextSimilarityIndexTest {

    private static Product p(String nombre, String marca, String categoria, String subCategoria) {
        return Product.builder()
                .sitio("TestSitio").nombre(nombre).precio(10000)
                .url("https://t/" + nombre.replace(' ', '-'))
                .imagenUrl("img").categoria(categoria).genero("hombre").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca(marca).rubro("indumentaria")
                .gymrat(false).subCategoria(subCategoria).build();
    }

    private static String url(Product p) {
        return p.url();
    }

    private final Product aireRunning = p("Zapatilla Nike Air Running", "Nike", "Zapatilla", null);
    private final Product aireMax = p("Zapatilla Nike Air Max", "Nike", "Zapatilla", null);
    private final Product remera = p("Remera Algodon Lisa", "Adidas", "Remera", null);
    private final Product heladera = p("Heladera No Frost", "", "Heladera", null);

    private final TextSimilarityIndex indice =
            new TextSimilarityIndex(List.of(aireRunning, aireMax, remera, heladera));

    private TextSimilarityIndex.Perfil perfilDe(Product... productos) {
        Map<String, Double> pesos = new java.util.HashMap<>();
        for (Product p : productos) pesos.put(url(p), 1.0);
        return indice.perfil(pesos);
    }

    @Test
    void aSimilarNameRanksAboveUnrelatedOnes() {
        List<String> top = indice.topK(perfilDe(aireRunning), 3, Set.of(url(aireRunning)));

        assertThat(top).first().isEqualTo(url(aireMax));
        assertThat(top).doesNotContain(url(heladera));
    }

    @Test
    void everyVectorIsL2Normalized() {
        for (Product p : List.of(aireRunning, remera, heladera)) {
            double norma = indice.vectorDe(url(p)).values().stream().mapToDouble(v -> v * v).sum();
            assertThat(norma).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-6));
        }
    }

    @Test
    void brandCategoriaAndSubCategoriaTokensAreIndexed() {
        Product p = p("Alfa", "Nike", "Zapatilla", "Running");
        var vector = new TextSimilarityIndex(List.of(p)).vectorDe(url(p));

        assertThat(vector).containsKeys("alfa", "m:nike", "c:zapatilla", "s:running");
    }

    @Test
    void sentinelsAndBlanksProduceNoFieldTokens() {
        Product p = p("Alfa", "DESCONOCIDA", " ", null);
        Product q = p("Beta", "NINGUNA", "", "");
        var indiceSinCampos = new TextSimilarityIndex(List.of(p, q));

        assertThat(indiceSinCampos.vectorDe(url(p)).keySet()).containsExactly("alfa");
        assertThat(indiceSinCampos.vectorDe(url(q)).keySet()).containsExactly("beta");
    }

    @Test
    void aSharedBrandAloneLinksTwoProductsWithDisjointNames() {
        Product a = p("Alfa", "Zed", "Cat1", null);
        Product b = p("Beta", "Zed", "Cat2", null);
        Product c = p("Gamma", "Otra", "Cat3", null);
        var indiceMarca = new TextSimilarityIndex(List.of(a, b, c));

        var top = indiceMarca.topK(indiceMarca.perfil(Map.of(url(a), 1.0)), 5, Set.of(url(a)));

        assertThat(top).containsExactly(url(b));
    }

    @Test
    void aSharedCategoriaAloneLinksTwoProductsWithDisjointNames() {
        Product a = p("Alfa", "M1", "Cat", null);
        Product b = p("Beta", "M2", "Cat", null);
        var indiceCategoria = new TextSimilarityIndex(List.of(a, b));

        assertThat(indiceCategoria.topK(indiceCategoria.perfil(Map.of(url(a), 1.0)), 5, Set.of(url(a))))
                .containsExactly(url(b));
    }

    @Test
    void accentsAndCaseDoNotChangeTheVector() {
        Product con = p("Remera Algodón LISA", "Adidas", "Remera", null);
        Product sin = p("Remera Algodon Lisa", "Adidas", "Remera", null);
        var vectorCon = new TextSimilarityIndex(List.of(con)).vectorDe(url(con));
        var vectorSin = new TextSimilarityIndex(List.of(sin)).vectorDe(url(sin));

        assertThat(vectorCon.keySet()).isEqualTo(vectorSin.keySet()).contains("algodon");
    }

    @Test
    void shortTokensAndPunctuationAreDropped() {
        Product p = p("Remera 3x1 - A (Lisa)", "", "", null);

        assertThat(new TextSimilarityIndex(List.of(p)).vectorDe(url(p)).keySet())
                .containsExactlyInAnyOrder("remera", "3x1", "lisa");
    }

    @Test
    void anUnknownUrlHasNoVectorAndContributesNothing() {
        assertThat(indice.contiene("https://t/otra")).isFalse();
        assertThat(indice.vectorDe("https://t/otra")).isEmpty();
        assertThat(indice.vectorDe(null)).isEmpty();
        assertThat(indice.perfil(Map.of("https://t/otra", 1.0)).estaVacio()).isTrue();
    }

    @Test
    void anEmptyProfileRanksNothing() {
        assertThat(indice.topK(indice.perfil(Map.of()), 5, Set.of())).isEmpty();
    }

    @Test
    void theExclusionSetRemovesUrlsFromTheRanking() {
        var perfil = perfilDe(aireRunning);

        assertThat(indice.topK(perfil, 5, Set.of())).contains(url(aireRunning), url(aireMax));
        assertThat(indice.topK(perfil, 5, Set.of(url(aireRunning), url(aireMax))))
                .doesNotContain(url(aireRunning), url(aireMax));
    }

    @Test
    void topKIsCappedAndBestFirst() {
        var perfil = perfilDe(aireRunning);

        assertThat(indice.topK(perfil, 1, Set.of())).containsExactly(url(aireRunning));
        assertThat(indice.topK(perfil, 0, Set.of())).isEmpty();
    }

    @Test
    void aDislikePushesSimilarProductsBelowNeutralOnes() {
        Product nikeRojo = p("Buzo Nike Rojo", "Nike", "Buzo", null);
        Product adidasRojo = p("Buzo Adidas Rojo", "Adidas", "Buzo", null);
        var i = new TextSimilarityIndex(List.of(nikeRojo, adidasRojo, aireRunning, remera));

        var perfil = i.perfil(Map.of(url(nikeRojo), 1.0, url(aireRunning), -1.0));
        double[] puntajes = i.puntuar(perfil);

        assertThat(puntajes[3]).isZero();
        assertThat(puntajes[1]).isPositive();
        assertThat(i.topK(perfil, 5, Set.of(url(nikeRojo)))).containsExactly(url(adidasRojo));
    }

    @Test
    void sublinearTfAndIdfDownweightRepeatedAndCommonTerms() {
        Product repetido = p("lisa lisa lisa unico", "", "", null);
        Product comun1 = p("lisa comun", "", "", null);
        Product comun2 = p("lisa comun", "", "", null);
        var i = new TextSimilarityIndex(List.of(repetido, comun1, comun2));

        var vector = i.vectorDe(url(repetido));
        assertThat(vector.get("unico") / vector.get("lisa"))
                .isCloseTo((1 + Math.log(2.0)) / (1 + Math.log(3.0)), org.assertj.core.data.Offset.offset(1e-4));
    }

    @Test
    void sizeAndDuplicateUrlsAreHandled() {
        var duplicado = new TextSimilarityIndex(List.of(aireRunning, aireRunning, remera));

        assertThat(duplicado.tamanio()).isEqualTo(3);
        assertThat(duplicado.topK(duplicado.perfil(Map.of(url(aireRunning), 1.0)), 5, Set.of()))
                .containsExactly(url(aireRunning));
    }
}
