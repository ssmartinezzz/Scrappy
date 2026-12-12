package ar.scraper.web.dto;

import ar.scraper.catalog.Facets;
import ar.scraper.indices.Confianza;
import ar.scraper.model.Product;
import ar.scraper.model.promo.Alcance;
import ar.scraper.model.promo.PromoVigente;
import ar.scraper.model.promo.TipoMedio;
import ar.scraper.model.promo.TipoPromo;
import ar.scraper.scheduling.CronExecution;
import ar.scraper.scheduling.CronJob;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DtoMappingTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private static Product.ProductBuilder base() {
        return Product.builder().sitio("Sitio").nombre("Nombre").precio(1000).url("https://x.test/p").talles(List.of());
    }

    private static JsonNode row(Product p) {
        return JSON.valueToTree(CatalogoDtos.ProductoRow.of(p, "12 cuotas"));
    }

    private static List<String> names(JsonNode n) {
        List<String> out = new ArrayList<>();
        n.fieldNames().forEachRemaining(out::add);
        return out;
    }

    @Test
    void theScoringSegmentIsOnTheWireOnlyWhenThereIsOne() {
        Product con = base().ml(new Product.MlScore(70, List.of(), false, "baja", 20, 2.5, "premium", "remera/hombre")).build();
        Product sin = base().ml(Product.MlScore.EMPTY).build();

        assertThat(row(con).path("ml").path("segmento").asText()).isEqualTo("remera/hombre");
        assertThat(row(sin).path("ml").has("segmento")).isFalse();
    }

    @Test
    void rowWireFormatPinsEveryFieldName() {
        Product p = base().precioOriginal(1500.0).imagenUrl("https://img.test/a.jpg").categoria("Remera")
                .genero("hombre").marca("Nike").rubro("deportes").deporte("running").gymrat(true)
                .marcaPremium(true).cantidadUnidades(2).subCategoria("Basica").talles(List.of("M"))
                .ml(new Product.MlScore(70, List.of("oferta"), true, "baja", 20, 2.5, "premium"))
                .senal(new Product.SenalCompra("comprar", 90, Confianza.EXTRAPOLADO))
                .finan(new Product.SenalFinanciacion("conviene", 12.5, 7.5, 0, 0, 0))
                .build();

        JsonNode n = row(p);

        assertThat(names(n)).contains("key", "sitio", "nombre", "precio", "precioOrig", "descuento", "url", "img",
                "categoria", "genero", "marca", "rubro", "deporte", "gymrat", "marcaPremium", "cantidadUnidades",
                "esPack", "precioUnitario", "stock", "vistoEnStockAt", "stockChequeadoAt", "sub_categoria", "talles",
                "ml", "senal", "senalFinanciacion", "medios");
        assertThat(n.has("subCategoria")).isFalse();
        assertThat(n.get("sub_categoria").asText()).isEqualTo("Basica");
        assertThat(n.get("url").asText()).isEqualTo("https://x.test/p");
        assertThat(n.get("precioOrig").asDouble()).isEqualTo(1500d);
        assertThat(n.get("precioUnitario").asDouble()).isEqualTo(500d);
        assertThat(n.get("gymrat").asBoolean()).isTrue();
        assertThat(n.get("marcaPremium").asBoolean()).isTrue();
        assertThat(n.get("rubro").asText()).isEqualTo("deportes");
        assertThat(n.get("talles").get(0).asText()).isEqualTo("M");

        JsonNode ml = n.get("ml");
        assertThat(names(ml)).containsExactlyInAnyOrder("badge", "badges", "scoreP", "ofertaReal", "tendencia", "pctil",
                "zScore", "segment");
        assertThat(ml.get("badge").asText()).isEqualTo("oferta");
        assertThat(ml.get("badges").get(0).asText()).isEqualTo("oferta");
        assertThat(ml.get("tendencia").asText()).isEqualTo("baja");
        assertThat(ml.get("segment").asText()).isEqualTo("premium");
        assertThat(ml.get("zScore").asDouble()).isEqualTo(2.5);

        JsonNode senal = n.get("senal");
        assertThat(senal.get("senal").asText()).isEqualTo("comprar");
        assertThat(senal.get("scoreCompra").asInt()).isEqualTo(90);
        assertThat(senal.get("confianza").asText()).isEqualTo("extrapolado");

        JsonNode fin = n.get("senalFinanciacion");
        assertThat(fin.get("senal").asText()).isEqualTo("conviene");
        assertThat(fin.get("ahorroReal").asDouble()).isEqualTo(12.5);
        assertThat(fin.get("vp").asDouble()).isEqualTo(7.5);
        assertThat(fin.get("presetLabel").asText()).isEqualTo("12 cuotas");
    }

    @Test
    void protocolRelativeImageGetsHttps() {
        assertThat(row(base().imagenUrl("//cdn.test/a.png").build()).get("img").asText())
                .isEqualTo("https://cdn.test/a.png");
        assertThat(row(base().imagenUrl("http://cdn.test/a.png").build()).get("img").asText())
                .isEqualTo("http://cdn.test/a.png");
    }

    @Test
    void nullsFallBackToSafeDefaults() {
        Product p = base().imagenUrl(null).rubro(null).talles(null)
                .ml(new Product.MlScore(50, List.of(), false, null, 50, 0.0, null))
                .senal(null).finan(null).build();

        JsonNode n = row(p);

        assertThat(n.get("rubro").asText()).isEqualTo("indumentaria");
        assertThat(n.get("img").asText()).isEmpty();
        assertThat(n.get("talles").isArray()).isTrue();
        assertThat(n.get("talles")).isEmpty();
        assertThat(n.get("ml").get("badge").asText()).isEmpty();
        assertThat(n.get("ml").get("badges")).isEmpty();
        assertThat(n.get("ml").get("tendencia").asText()).isEqualTo("estable");
        assertThat(n.get("ml").get("segment").asText()).isEqualTo("standard");
        assertThat(n.get("senal").get("senal").asText()).isEqualTo("sin_datos");
        assertThat(n.get("senal").get("confianza").asText()).isEqualTo("sin_datos");
        assertThat(n.get("senalFinanciacion").get("senal").asText()).isEqualTo("sin_datos");
        assertThat(n.get("senalFinanciacion").get("ahorroReal").asDouble()).isZero();
    }

    @Test
    void absentMlIsOmitted() {
        assertThat(row(base().ml(null).build()).has("ml")).isFalse();
    }

    @Test
    void facetsDtoFactories() {
        CatalogoDtos.FacetsDto vacio = CatalogoDtos.FacetsDto.vacio();
        assertThat(vacio).isNotNull();
        assertThat(vacio.getTalles()).isEmpty();
        assertThat(vacio.getDeportes()).isEmpty();
        assertThat(vacio.getRubros()).isNull();
        assertThat(vacio.getGymratCount()).isZero();

        Map<String, Long> m = Map.of("a", 1L);
        Facets f = new Facets(m, Map.of("g", 2L), Map.of("c", 3L), Map.of("m", 4L), Map.of("b", 5L),
                Map.of("s", 6L), Map.of("f", 7L), Map.of("e", 8L), Map.of("x", 9L), Map.of("k", 10L),
                Map.of("d", 11L));
        CatalogoDtos.FacetsDto dto = CatalogoDtos.FacetsDto.of(f, Map.of("r", 12L), 13, 14);
        assertThat(dto).isNotNull();
        assertThat(dto.getTalles()).isEqualTo(m);
        assertThat(dto.getGeneros()).containsEntry("g", 2L);
        assertThat(dto.getCategorias()).containsEntry("c", 3L);
        assertThat(dto.getMarcas()).containsEntry("m", 4L);
        assertThat(dto.getBadges()).containsEntry("b", 5L);
        assertThat(dto.getSubCategorias()).containsEntry("s", 6L);
        assertThat(dto.getFits()).containsEntry("f", 7L);
        assertThat(dto.getEstampados()).containsEntry("e", 8L);
        assertThat(dto.getEscotes()).containsEntry("x", 9L);
        assertThat(dto.getColorDominantes()).containsEntry("k", 10L);
        assertThat(dto.getDeportes()).containsEntry("d", 11L);
        assertThat(dto.getRubros()).containsEntry("r", 12L);
        assertThat(dto.getGymratCount()).isEqualTo(13L);
        assertThat(dto.getPackCount()).isEqualTo(14L);
    }

    @Test
    void siteProgressTruncatesOnlyBeyondSixtyCharacters() {
        String sixty = "e".repeat(60);
        assertThat(ScrapeDtos.SitioProgreso.desde("S", "OK", 3, 40L, sixty).getError()).isEqualTo(sixty);
        assertThat(ScrapeDtos.SitioProgreso.desde("S", "OK", 3, 40L, sixty + "x").getError())
                .isEqualTo(sixty + "...");
        assertThat(ScrapeDtos.SitioProgreso.desde("S", "OK", 3, 40L, "  ").getError()).isNull();
        assertThat(ScrapeDtos.SitioProgreso.desde("S", "OK", 3, 40L, null).getError()).isNull();
        ScrapeDtos.SitioProgreso p = ScrapeDtos.SitioProgreso.desde("S", "FALLO", 3, 40L, null);
        assertThat(p.getEstado()).isEqualTo("fallo");
        assertThat(p.getCount()).isEqualTo(3);
        assertThat(p.getDurMs()).isEqualTo(40L);
    }

    @Test
    void cronDtosCopyEveryField() {
        CronDtos.Job job = CronDtos.Job.from(new CronJob(5, "nightly", 10d, 20d, List.of("a"), true, false,
                "0 0 * * * *", true, "c", "u", "l", "n"));
        assertThat(job).isNotNull();
        assertThat(job.getId()).isEqualTo(5L);
        assertThat(job.getName()).isEqualTo("nightly");
        assertThat(job.getPrecioMin()).isEqualTo(10d);
        assertThat(job.getPrecioMax()).isEqualTo(20d);
        assertThat(job.getSitios()).containsExactly("a");
        assertThat(job.isForceRetrain()).isTrue();
        assertThat(job.isUseGpu()).isFalse();
        assertThat(job.getCronExpr()).isEqualTo("0 0 * * * *");
        assertThat(job.isEnabled()).isTrue();
        assertThat(job.getCreatedAt()).isEqualTo("c");
        assertThat(job.getUpdatedAt()).isEqualTo("u");
        assertThat(job.getLastRunAt()).isEqualTo("l");
        assertThat(job.getNextRunAt()).isEqualTo("n");

        CronDtos.Execution ex = CronDtos.Execution.from(new CronExecution(8, 5, "s", "f", "ok", "why", "log", 1200));
        assertThat(ex).isNotNull();
        assertThat(ex.getId()).isEqualTo(8L);
        assertThat(ex.getJobId()).isEqualTo(5L);
        assertThat(ex.getStartedAt()).isEqualTo("s");
        assertThat(ex.getFinishedAt()).isEqualTo("f");
        assertThat(ex.getStatus()).isEqualTo("ok");
        assertThat(ex.getSkippedReason()).isEqualTo("why");
        assertThat(ex.getLogOutput()).isEqualTo("log");
        assertThat(ex.getDurationMs()).isEqualTo(1200);
    }

    @Test
    void bestPromoCopiesTheBadgeFields() {
        PromoVigente p = new PromoVigente("S", "Galicia", TipoMedio.BANCO, "visa", TipoPromo.CUOTAS_SIN_INTERES, 6,
                new BigDecimal("15.5"), Alcance.SITIO, LocalDate.parse("2026-01-01"), null, "txt", Instant.EPOCH);

        PromoDtos.Mejor m = PromoDtos.Mejor.of(p);

        assertThat(m).isNotNull();
        assertThat(m.medio()).isEqualTo("Galicia");
        assertThat(m.red()).isEqualTo("visa");
        assertThat(m.tipo()).isEqualTo("cuotas_sin_interes");
        assertThat(m.cuotas()).isEqualTo(6);
        assertThat(m.pct()).isEqualTo(15.5);
    }
}
