package ar.scraper.ml;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("ML Pipeline")
@Feature("Score Enrichment")
@DisplayName("MlEnricher — wiring ML scores into Product")
class MlEnricherTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SITIO = "Sitio";
    private static final String SEGMENTO = "segmento";
    private static final String NVME = "almacenamiento/nvme";

    @Test
    void packProductPreservesCantidadUnidadesAfterEnrichment() throws Exception {
        Product pack = Product.builder()
                .sitio("Sitio")
                .nombre("Pack x3 Remeras")
                .precio(15000.0)
                .precioOriginal(null)
                .url("https://site.com/pack")
                .imagenUrl("")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(3)
                .build();

        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/pack": {
                            "composite": 60,
                            "badge": "precio_bajo",
                            "pctil": 40
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(pack), mlOutput);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).cantidadUnidades()).isEqualTo(3);
        assertThat(result.get(0).esPack()).isTrue();
        assertThat(result.get(0).ml().badge()).isEqualTo("precio_bajo");
    }

    @Test
    void singleUnitProductStaysNonPackAfterEnrichment() throws Exception {
        Product single = Product.builder()
                .sitio("Sitio")
                .nombre("Remera básica")
                .precio(5000.0)
                .precioOriginal(null)
                .url("https://site.com/single")
                .imagenUrl("")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .build();

        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/single": { "composite": 50, "badge": "", "pctil": 50 }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(single), mlOutput);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).cantidadUnidades()).isEqualTo(1);
        assertThat(result.get(0).esPack()).isFalse();
    }

    @Test
    void productWithoutMatchingScoreIsReturnedUnchanged() throws Exception {
        Product pack = Product.builder()
                .sitio("Sitio")
                .nombre("Pack x4 Medias")
                .precio(8000.0)
                .precioOriginal(null)
                .url("https://site.com/sinmatch")
                .imagenUrl("")
                .categoria("Medias")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(4)
                .build();

        JsonNode mlOutput = MAPPER.readTree("""
                { "scores": {} }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(pack), mlOutput);

        assertThat(result).hasSize(1);
        assertThat(result.get(0)).isEqualTo(pack);
        assertThat(result.get(0).cantidadUnidades()).isEqualTo(4);
    }

    @Test
    void badgesArrayIsParsedInOrderWithPrincipalFirst() throws Exception {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Campera oferta")
                .precio(20000.0)
                .precioOriginal(null)
                .url("https://site.com/badges-a")
                .imagenUrl("")
                .categoria("Camperas")
                .genero("unisex")
                .talles(List.of())
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/badges-a": {
                            "composite": 60, "pctil": 40,
                            "badge": "verified_deal",
                            "badges": ["verified_deal", "trending"]
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).ml().badges()).containsExactly("verified_deal", "trending");
        assertThat(result.get(0).ml().badge()).isEqualTo("verified_deal");
    }

    @Test
    void missingBadgesArrayFallsBackToSingleElementListFromLegacyBadgeString() throws Exception {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Remera oferta")
                .precio(10000.0)
                .precioOriginal(null)
                .url("https://site.com/badges-b")
                .imagenUrl("")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/badges-b": {
                            "composite": 50, "pctil": 50, "badge": "all_time_low"
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).ml().badges()).containsExactly("all_time_low");
        assertThat(result.get(0).ml().badge()).isEqualTo("all_time_low");
    }

    @Test
    void blankBadgeAndMissingBadgesArrayYieldsEmptyBadgeSet() throws Exception {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Remera normal")
                .precio(10000.0)
                .precioOriginal(null)
                .url("https://site.com/badges-c")
                .imagenUrl("")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/badges-c": { "composite": 50, "pctil": 50, "badge": "" }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).ml().badges()).isEmpty();
        assertThat(result.get(0).ml().badge()).isEmpty();
    }

    private static Product productoConGenero(String genero, String url) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(10000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("")
                .categoria("Remera")
                .genero(genero)
                .talles(List.of())
                .build();
    }

    @Test
    void nonBlankTextGeneroIsPreservedEvenWhenImageGenderPresent() throws Exception {
        Product p = productoConGenero("hombre", "https://site.com/a");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/a": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "generoML": "mujer", "genImgConf": 0.99
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).genero()).isEqualTo("hombre");
    }

    @Test
    void blankTextGeneroIsFilledWithDecisiveHombreImageGender() throws Exception {
        Product p = productoConGenero("", "https://site.com/b");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/b": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "generoML": "hombre", "genImgConf": 0.85
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).genero()).isEqualTo("hombre");
    }

    @Test
    void blankTextGeneroIsFilledWithDecisiveMujerImageGender() throws Exception {
        Product p = productoConGenero("", "https://site.com/c");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/c": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "generoML": "mujer", "genImgConf": 0.85
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).genero()).isEqualTo("mujer");
    }

    @Test
    void unisexImageGenderNeverFillsBlankTextGenero() throws Exception {
        Product p = productoConGenero("", "https://site.com/d");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/d": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "generoML": "unisex", "genImgConf": 0.99
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).genero()).isBlank();
    }

    @Test
    void belowThresholdImageGenderConfidenceLeavesGeneroBlank() throws Exception {
        Product p = productoConGenero("", "https://site.com/e");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/e": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "generoML": "hombre", "genImgConf": 0.79
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).genero()).isBlank();
    }

    @Test
    void missingImageGeneroLeavesGeneroBlank() throws Exception {
        Product p = productoConGenero("", "https://site.com/f");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/f": { "composite": 50, "badge": "", "pctil": 50 }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).genero()).isBlank();
    }

    @Test
    void categoryRefinementStillAppliesAlongsideGenderFillIn() throws Exception {
        Product p = productoConGenero("", "https://site.com/g");
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/g": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "categoriaML": "Zapatilla", "catMLConf": 0.9,
                            "generoML": "mujer", "genImgConf": 0.85
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).categoria()).isEqualTo("Zapatilla");
        assertThat(result.get(0).genero()).isEqualTo("mujer");
    }

    @Test
    void visualAttrsPopulatedVerbatimFromFitPrintNecklineColorScoreKeys() throws Exception {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Buzo con capucha")
                .precio(20000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-h")
                .imagenUrl("")
                .categoria("Buzo")
                .genero("unisex")
                .talles(List.of())
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/visual-h": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "fit": "oversize", "print": "estampado",
                            "neckline": "capucha", "color": "gris"
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        Product.VisualAttrs visual = result.get(0).visual();
        assertThat(visual.fit()).isEqualTo("oversize");
        assertThat(visual.estampado()).isEqualTo("estampado");
        assertThat(visual.escote()).isEqualTo("capucha");
        assertThat(visual.colorDominante()).isEqualTo("gris");
    }

    @Test
    void missingVisualAttrScoreKeysDefaultToEmptyStringsWhenNoPriorVisual() throws Exception {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Remera lisa")
                .precio(8000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-i")
                .imagenUrl("")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/visual-i": { "composite": 50, "badge": "", "pctil": 50 }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        Product.VisualAttrs visual = result.get(0).visual();
        assertThat(visual.fit()).isEmpty();
        assertThat(visual.estampado()).isEmpty();
        assertThat(visual.escote()).isEmpty();
        assertThat(visual.colorDominante()).isEmpty();
    }

    @Test
    void missingVisualAttrScoreKeysPreserveExistingNonBlankVisual() throws Exception {
        Product.VisualAttrs visualPrevio = new Product.VisualAttrs("oversize", "estampado", "capucha", "gris");
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Remera lisa")
                .precio(8000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-i")
                .imagenUrl("")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visualPrevio)
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/visual-i": { "composite": 50, "badge": "", "pctil": 50 }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).visual()).isEqualTo(visualPrevio);
    }

    @Test
    void blankVisualAttrScoreValuesDefaultToEmptyStringsWhenNoPriorVisual() throws Exception {
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Campera")
                .precio(25000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-j")
                .imagenUrl("")
                .categoria("Camperas")
                .genero("unisex")
                .talles(List.of())
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/visual-j": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "fit": "", "print": "", "neckline": "", "color": ""
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        Product.VisualAttrs visual = result.get(0).visual();
        assertThat(visual.fit()).isEmpty();
        assertThat(visual.estampado()).isEmpty();
        assertThat(visual.escote()).isEmpty();
        assertThat(visual.colorDominante()).isEmpty();
    }

    @Test
    void blankVisualAttrScoreValuesPreserveExistingNonBlankVisual() throws Exception {
        Product.VisualAttrs visualPrevio = new Product.VisualAttrs("regular", "liso", "con cuello", "azul");
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Campera")
                .precio(25000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-j")
                .imagenUrl("")
                .categoria("Camperas")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visualPrevio)
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/visual-j": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "fit": "", "print": "", "neckline": "", "color": ""
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).visual()).isEqualTo(visualPrevio);
    }

    @Test
    void nonBlankVisualAttrScoreValuesOverrideExistingVisualPerField() throws Exception {
        Product.VisualAttrs visualPrevio = new Product.VisualAttrs("regular", "liso", "con cuello", "azul");
        Product p = Product.builder()
                .sitio("Sitio")
                .nombre("Campera")
                .precio(25000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-k")
                .imagenUrl("")
                .categoria("Camperas")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visualPrevio)
                .build();
        JsonNode mlOutput = MAPPER.readTree("""
                {
                    "scores": {
                        "https://site.com/visual-k": {
                            "composite": 50, "badge": "", "pctil": 50,
                            "fit": "oversize"
                        }
                    }
                }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(p), mlOutput);

        Product.VisualAttrs visual = result.get(0).visual();
        assertThat(visual.fit()).isEqualTo("oversize");
        assertThat(visual.estampado()).isEqualTo("liso");
        assertThat(visual.escote()).isEqualTo("con cuello");
        assertThat(visual.colorDominante()).isEqualTo("azul");
    }

    @Test
    void productWithoutMatchingScorePreservesVisualAttrsUnchanged() throws Exception {
        Product.VisualAttrs visual = new Product.VisualAttrs("regular", "estampado", "capucha", "gris");
        Product conVisual = Product.builder()
                .sitio("Sitio")
                .nombre("Buzo con visual")
                .precio(20000.0)
                .precioOriginal(null)
                .url("https://site.com/visual-ml")
                .imagenUrl("")
                .categoria("Buzo")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visual)
                .build();

        JsonNode mlOutput = MAPPER.readTree("""
                { "scores": {} }
                """);

        MlEnricher enricher = new MlEnricher();
        List<Product> result = enricher.enriquecer(List.of(conVisual), mlOutput);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).visual()).isEqualTo(visual);
    }

    @Test
    @DisplayName("the products sent to the pipeline carry sub_categoria, which keys Celular's price distribution")
    void serializedProductsCarrySubCategoria() throws Exception {
        Product telefono = Product.builder().sitio("Samsung").nombre("Galaxy A57 5G").precio(1199999.0)
                .url("https://shop.samsung.com.ar/galaxy-a57-5g/p").categoria("Celular").subCategoria("Smartphone")
                .build();
        Product sinSub = telefono.toBuilder().url("https://x/2").subCategoria(null).build();

        JsonNode filas = MAPPER.readTree(new MlEnricher().serializarProductos(List.of(telefono, sinSub)));

        assertThat(filas.get(0).path("subCategoria").asText()).isEqualTo("Smartphone");
        assertThat(filas.get(1).path("subCategoria").asText()).isEmpty();
    }

    private static JsonNode mlDice(String url, String categoria, double confianza) throws Exception {
        return MAPPER.readTree("""
                {"scores": {"%s": {"composite": 50, "badge": "", "pctil": 50,
                                   "categoriaML": "%s", "catMLConf": %s}}}
                """.formatted(url, categoria, confianza));
    }

    @Test
    @DisplayName("a row the rules split away from its parent is not flipped back by a model trained before the split")
    void aSplitRowIsNotMovedBackToItsParentCategory() throws Exception {
        for (String[] par : new String[][]{
                {"Accesorio de Celular", "Celular"}, {"Insumo de Impresión", "Impresión"}, {"Correa de Reloj", "Reloj"},
                {"Pasta Térmica", "Cooler"}, {"Repuesto de Electrodoméstico", "Pequeño Electrodoméstico"},
                {"Soporte TV", "TV y Audio"}}) {
            Product p = productoConGenero("", "https://site.com/split").toBuilder().categoria(par[0]).build();

            List<Product> result = new MlEnricher().enriquecer(List.of(p), mlDice("https://site.com/split", par[1], 0.95));

            assertThat(result.get(0).categoria()).as(par[0]).isEqualTo(par[0]);
        }
    }

    @Test
    @DisplayName("control: the guard is only for the way back; the model still refines any other category and a parent row follows it")
    void theGuardOnlyBlocksTheWayBack() throws Exception {
        Product accesorio = productoConGenero("", "https://site.com/a").toBuilder().categoria("Accesorio de Celular").build();
        Product telefono = productoConGenero("", "https://site.com/t").toBuilder().categoria("Celular").build();

        assertThat(new MlEnricher().enriquecer(List.of(accesorio), mlDice("https://site.com/a", "Cable", 0.95)).get(0).categoria())
                .isEqualTo("Cable");
        assertThat(new MlEnricher().enriquecer(List.of(telefono), mlDice("https://site.com/t", "Accesorio de Celular", 0.95)).get(0).categoria())
                .isEqualTo("Accesorio de Celular");
    }

    @Test
    void theGroupTheScoreWasComputedAgainstReachesTheProduct() throws Exception {
        Product p = Product.builder().sitio(SITIO).nombre("Remera").precio(1000.0).url("https://site.com/r")
                .imagenUrl("").categoria("Remera").genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY)
                .marca("").rubro("indumentaria").gymrat(false).marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY).cantidadUnidades(1).build();
        JsonNode mlOutput = MAPPER.readTree("""
                {"scores": {"https://site.com/r": {"composite": 60, "pctil": 40, "grupo": "remera|compresion"}}}
                """);

        List<Product> result = new MlEnricher().enriquecer(List.of(p), mlOutput);

        assertThat(result.get(0).ml().grupo()).isEqualTo("remera|compresion");
    }

    @Test
    void aScoreWithoutGroupLeavesItEmpty() throws Exception {
        Product p = Product.builder().sitio(SITIO).nombre("Remera").precio(1000.0).url("https://site.com/r")
                .imagenUrl("").categoria("Remera").genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY)
                .marca("").rubro("indumentaria").gymrat(false).marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY).cantidadUnidades(1).build();
        JsonNode mlOutput = MAPPER.readTree("""
                {"scores": {"https://site.com/r": {"composite": 60, "pctil": 40}}}
                """);

        assertThat(new MlEnricher().enriquecer(List.of(p), mlOutput).get(0).ml().grupo()).isEmpty();
    }

    @Test
    @DisplayName("the products sent to the pipeline carry the segment path, from the leaf to the category")
    void serializedProductsCarryTheSegmentPath() throws Exception {
        Product ssd = Product.builder().sitio(SITIO).nombre("SSD NVMe 1 TB").precio(100000.0).url("https://site.com/ssd")
                .categoria("Almacenamiento").subCategoria("nvme")
                .atributos(new ar.scraper.model.atributos.AtributosAlmacenamiento(1000,
                        ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento.NVME)).build();
        Product remera = Product.builder().sitio(SITIO).nombre("Remera").precio(1000.0).url("https://site.com/remera")
                .categoria("Remera").build();
        Product sinCategoria = Product.builder().sitio(SITIO).nombre("Algo").precio(1000.0).url("https://site.com/x").build();

        var resolver = ar.scraper.segmento.SegmentoResolver.porDefecto();
        MlEnricher conRuta = new MlEnricher(p -> resolver.resolver(p).map(ar.scraper.segmento.SegmentoResolver.Hoja::ruta).orElse(List.of()));

        JsonNode filas = MAPPER.readTree(conRuta.serializarProductos(List.of(ssd, remera, sinCategoria)));

        assertThat(MAPPER.convertValue(filas.get(0).path(SEGMENTO), List.class))
                .containsExactly("almacenamiento/nvme/1tb", NVME, "almacenamiento");
        assertThat(MAPPER.convertValue(filas.get(1).path(SEGMENTO), List.class)).containsExactly("remera");
        assertThat(filas.get(2).path(SEGMENTO).isArray()).isTrue();
        assertThat(filas.get(2).path(SEGMENTO)).isEmpty();
    }

    @Test
    @DisplayName("the segment the score was computed against reaches the product, and a score without one leaves it empty")
    void theSegmentTheScoreWasComputedAgainstReachesTheProduct() throws Exception {
        Product p = Product.builder().sitio(SITIO).nombre("SSD").precio(1000.0).url("https://site.com/s")
                .imagenUrl("").categoria("Almacenamiento").subCategoria("nvme").genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY)
                .marca("").rubro("tecnologia").gymrat(false).marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY).cantidadUnidades(1).build();
        JsonNode con = MAPPER.readTree("""
                {"scores": {"https://site.com/s": {"composite": 60, "pctil": 40, "segmento": "almacenamiento/nvme"}}}
                """);
        JsonNode sin = MAPPER.readTree("""
                {"scores": {"https://site.com/s": {"composite": 60, "pctil": 40}}}
                """);

        assertThat(conRuta().enriquecer(List.of(p), con).get(0).ml().segmento()).isEqualTo(NVME);
        assertThat(conRuta().enriquecer(List.of(p), sin).get(0).ml().segmento()).isEmpty();
    }

    private static MlEnricher conRuta() {
        var resolver = ar.scraper.segmento.SegmentoResolver.porDefecto();
        return new MlEnricher(p -> resolver.resolver(p).map(ar.scraper.segmento.SegmentoResolver.Hoja::ruta).orElse(List.of()));
    }

    private static Product almacenamiento(String url) {
        return Product.builder().sitio(SITIO).nombre("SSD NVMe 1 TB").precio(1000.0).url(url)
                .imagenUrl("").categoria("Almacenamiento").subCategoria("nvme").genero("unisex").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca("").rubro("tecnologia").gymrat(false).marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY).cantidadUnidades(1)
                .atributos(new ar.scraper.model.atributos.AtributosAlmacenamiento(1000,
                        ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento.NVME)).build();
    }

    @Test
    @DisplayName("a refined category moves the product out of the node it was scored against, so the segment is cleared and the score stays")
    void refinedCategoryClearsASegmentOutsideTheFinalPath() throws Exception {
        JsonNode mlOutput = MAPPER.readTree("""
                {"scores": {"https://site.com/a1": {"composite": 61, "pctil": 40, "segmento": "almacenamiento/nvme/1tb",
                  "categoriaML": "Memoria RAM", "catMLConf": 0.9}}}
                """);

        Product result = conRuta().enriquecer(List.of(almacenamiento("https://site.com/a1")), mlOutput).get(0);

        assertThat(result.categoria()).isEqualTo("Memoria RAM");
        assertThat(result.ml().segmento()).isEmpty();
        assertThat(result.ml().scoreP()).isEqualTo(61);
    }

    @Test
    @DisplayName("a category the model does not change keeps the segment the score was computed against")
    void keptCategoryKeepsTheSegment() throws Exception {
        JsonNode mlOutput = MAPPER.readTree("""
                {"scores": {"https://site.com/a2": {"composite": 61, "pctil": 40, "segmento": "almacenamiento/nvme/1tb",
                  "categoriaML": "Almacenamiento", "catMLConf": 0.9}}}
                """);

        Product result = conRuta().enriquecer(List.of(almacenamiento("https://site.com/a2")), mlOutput).get(0);

        assertThat(result.ml().segmento()).isEqualTo("almacenamiento/nvme/1tb");
    }

    @Test
    @DisplayName("a segment that is an ancestor of the final path is kept, one that is not on it is cleared")
    void ancestorOfTheFinalPathIsKept() throws Exception {
        JsonNode ancestro = MAPPER.readTree("""
                {"scores": {"https://site.com/a3": {"composite": 61, "pctil": 40, "segmento": "almacenamiento"}}}
                """);
        JsonNode ajeno = MAPPER.readTree("""
                {"scores": {"https://site.com/a3": {"composite": 61, "pctil": 40, "segmento": "almacenamiento/ssd"}}}
                """);

        assertThat(conRuta().enriquecer(List.of(almacenamiento("https://site.com/a3")), ancestro).get(0).ml().segmento())
                .isEqualTo("almacenamiento");
        assertThat(conRuta().enriquecer(List.of(almacenamiento("https://site.com/a3")), ajeno).get(0).ml().segmento())
                .isEmpty();
    }
}
