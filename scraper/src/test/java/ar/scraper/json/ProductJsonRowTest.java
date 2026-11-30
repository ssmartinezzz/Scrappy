package ar.scraper.json;

import ar.scraper.indices.Confianza;
import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ProductJsonRowTest {

    private static Product.ProductBuilder base() {
        return Product.builder().sitio("Sitio").nombre("Nombre").precio(1000).url("https://x.test/p").talles(List.of());
    }

    private static ObjectNode row(Product p) {
        ObjectNode n = new ObjectMapper().createObjectNode();
        ProductJson.escribir(n, p);
        return n;
    }

    @Test
    void fullRowCarriesEveryFieldUnderItsExactName() {
        Product p = base().precioOriginal(1250.0).imagenUrl("https://img.test/a.jpg").categoria("Remera")
                .genero("mujer").marca("Nike").rubro("deportes").deporte("running").cantidadUnidades(4)
                .talles(List.of("S", "M"))
                .ml(new Product.MlScore(77, List.of("oferta", "top"), true, "baja", 12, 1.5, "premium"))
                .senal(new Product.SenalCompra("comprar", 88, Confianza.OBSERVADO))
                .build();

        JsonNode n = row(p);

        assertThat(fieldNames(n)).containsExactlyInAnyOrder("key", "sitio", "nombre", "precio", "precioOrig",
                "descuento", "img", "categoria", "genero", "marca", "rubro", "deporte", "cantidadUnidades", "esPack",
                "precioUnitario", "enStock", "stock", "vistoEnStockAt", "stockChequeadoAt", "talles", "ml", "senal");
        assertThat(n.get("key").asText()).isEqualTo(ar.scraper.catalog.ProductKey.of("https://x.test/p"));
        assertThat(n.get("sitio").asText()).isEqualTo("Sitio");
        assertThat(n.get("nombre").asText()).isEqualTo("Nombre");
        assertThat(n.get("precio").asDouble()).isEqualTo(1000d);
        assertThat(n.get("precioOrig").asDouble()).isEqualTo(1250d);
        assertThat(n.get("descuento").asBoolean()).isTrue();
        assertThat(n.get("img").asText()).isEqualTo("https://img.test/a.jpg");
        assertThat(n.get("categoria").asText()).isEqualTo("Remera");
        assertThat(n.get("genero").asText()).isEqualTo("mujer");
        assertThat(n.get("marca").asText()).isEqualTo("Nike");
        assertThat(n.get("rubro").asText()).isEqualTo("deportes");
        assertThat(n.get("deporte").asText()).isEqualTo("running");
        assertThat(n.get("cantidadUnidades").asInt()).isEqualTo(4);
        assertThat(n.get("esPack").asBoolean()).isTrue();
        assertThat(n.get("precioUnitario").asDouble()).isEqualTo(250d);
        assertThat(strings(n.get("talles"))).containsExactly("S", "M");

        JsonNode ml = n.get("ml");
        assertThat(fieldNames(ml)).containsExactlyInAnyOrder("badge", "badges", "scoreP", "ofertaReal", "tendencia",
                "pctil", "zScore", "segment");
        assertThat(ml.get("badge").asText()).isEqualTo("oferta");
        assertThat(strings(ml.get("badges"))).containsExactly("oferta", "top");
        assertThat(ml.get("scoreP").asInt()).isEqualTo(77);
        assertThat(ml.get("ofertaReal").asBoolean()).isTrue();
        assertThat(ml.get("tendencia").asText()).isEqualTo("baja");
        assertThat(ml.get("pctil").asInt()).isEqualTo(12);
        assertThat(ml.get("zScore").asDouble()).isEqualTo(1.5);
        assertThat(ml.get("segment").asText()).isEqualTo("premium");

        JsonNode senal = n.get("senal");
        assertThat(fieldNames(senal)).containsExactlyInAnyOrder("senal", "scoreCompra", "confianza");
        assertThat(senal.get("senal").asText()).isEqualTo("comprar");
        assertThat(senal.get("scoreCompra").asInt()).isEqualTo(88);
        assertThat(senal.get("confianza").asText()).isEqualTo("observado");
    }

    @Test
    void protocolRelativeImagesGetHttpsAndOthersAreUntouched() {
        assertThat(row(base().imagenUrl("//cdn.test/a.png").build()).get("img").asText())
                .isEqualTo("https://cdn.test/a.png");
        assertThat(row(base().imagenUrl("http://cdn.test/a.png").build()).get("img").asText())
                .isEqualTo("http://cdn.test/a.png");
    }

    @Test
    void nullsBecomeSafeDefaults() {
        Product p = base().imagenUrl(null).categoria(null).genero(null).marca(null).rubro(null).deporte(null)
                .talles(null).ml(new Product.MlScore(50, List.of(), false, null, 50, 0.0, null))
                .senal(null).build();

        JsonNode n = row(p);

        assertThat(n.get("img").asText()).isEmpty();
        assertThat(n.get("categoria").asText()).isEmpty();
        assertThat(n.get("genero").asText()).isEmpty();
        assertThat(n.get("marca").asText()).isEmpty();
        assertThat(n.get("deporte").asText()).isEmpty();
        assertThat(n.get("rubro").asText()).isEqualTo("indumentaria");
        assertThat(n.get("talles").isArray()).isTrue();
        assertThat(n.get("talles")).isEmpty();
        assertThat(n.get("ml").get("badge").asText()).isEmpty();
        assertThat(n.get("ml").get("badges")).isEmpty();
        assertThat(n.get("ml").get("tendencia").asText()).isEqualTo("estable");
        assertThat(n.get("ml").get("segment").asText()).isEqualTo("standard");
        assertThat(n.get("senal").get("senal").asText()).isEqualTo("sin_datos");
        assertThat(n.get("senal").get("scoreCompra").asInt()).isEqualTo(50);
        assertThat(n.get("senal").get("confianza").asText()).isEqualTo("sin_datos");
        assertThat(n.get("precioOrig").isNull()).isTrue();
        assertThat(n.get("descuento").asBoolean()).isFalse();
    }

    @Test
    void absentMlOmitsTheBlock() {
        assertThat(row(base().ml(null).build()).has("ml")).isFalse();
    }

    @Test
    void knownStockIsWrittenAsABoolean() {
        assertThat(row(base().enStock(true).build()).get("enStock").asBoolean()).isTrue();
    }

    @Test
    void unitPriceDividesOnlyForPositiveUnits() {
        assertThat(ProductJson.precioUnitario(base().precio(900).cantidadUnidades(3).build())).isEqualTo(300d);
        assertThat(ProductJson.precioUnitario(base().precio(900).cantidadUnidades(0).build())).isEqualTo(900d);
        assertThat(ProductJson.precioUnitario(base().precio(900).cantidadUnidades(1).build())).isEqualTo(900d);
    }

    private static List<String> fieldNames(JsonNode n) {
        List<String> out = new ArrayList<>();
        n.fieldNames().forEachRemaining(out::add);
        return out;
    }

    private static List<String> strings(JsonNode arr) {
        List<String> out = new ArrayList<>();
        arr.forEach(e -> out.add(e.asText()));
        return out;
    }
}
