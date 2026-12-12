package ar.scraper.web;

import ar.scraper.catalog.SegmentoConStats;
import ar.scraper.catalog.SegmentoStats;
import ar.scraper.catalog.SegmentoStatsPort;
import ar.scraper.config.ScraperConfig;
import ar.scraper.db.DatabaseService;
import ar.scraper.db.TestDatabaseServices;
import ar.scraper.indices.IndiceService;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("REST API")
@Feature("Filtros / Facets")
@Story("Segmento")
@DisplayName("CatalogoController — segmento filter, row field and page stats")
class CatalogoSegmentoTest extends ar.scraper.db.support.PostgresTestBase {

    private static final String SUB = "almacenamiento/nvme";
    private static final String UN_TERA = "almacenamiento/nvme/1tb";
    private static final String URL_1TB = "https://site.com/ssd-1tb";
    private static final String URL_2TB = "https://site.com/ssd-2tb";
    private static final String URL_REMERA = "https://site.com/remera";

    private DatabaseService db;
    private SegmentoStatsPort stats;
    private CatalogoController controller;

    @BeforeEach
    void setUp() {
        ScraperService service = mock(ScraperService.class);
        IndiceService indices = mock(IndiceService.class);
        when(indices.deflactorParaRubro(any(), any(), any(), any())).thenReturn(ar.scraper.indices.Deflactor.NEUTRO);
        ScraperConfig config = mock(ScraperConfig.class);
        when(config.getMoneda()).thenReturn("ARS");
        stats = mock(SegmentoStatsPort.class);
        db = TestDatabaseServices.create(dataSource());
        controller = new CatalogoController(service, db.presets(), db.historial(), db.catalogQuery(), db.productos(),
                config, indices, ar.scraper.catalog.PoliticaStock.porDefecto(), ar.scraper.catalog.PromoQueryPort.VACIO,
                stats);
        List<Product> productos = List.of(ssd(URL_1TB, 1000, SUB), ssd(URL_2TB, 2000, ""), remera());
        db.upsertProductos(productos);
        db.productos().actualizarMl(productos, Map.of(SUB,
                new SegmentoStats(51, 340000, 339990, 330000, 40000, 11.84, 310000, 370000, 60000, 25000, 220000, 460000)));
    }

    private static Product ssd(String url, int gb, String segmentoPuntuado) {
        return Product.builder().sitio("Sitio").nombre("SSD " + url).precio(gb * 100.0).url(url).imagenUrl("img")
                .categoria("Almacenamiento").subCategoria("nvme").genero("unisex").talles(List.of())
                .ml(new Product.MlScore(50, List.of(), false, "estable", 50, 0.0, "standard", segmentoPuntuado))
                .rubro("tecnologia").senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .atributos(new AtributosAlmacenamiento(gb, TipoAlmacenamiento.NVME)).build();
    }

    private static Product remera() {
        return Product.builder().sitio("Sitio").nombre("Remera").precio(5000.0).url(URL_REMERA).imagenUrl("img")
                .categoria("Remera").genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY)
                .rubro("indumentaria").senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY).build();
    }

    private JsonNode pedir(String segmento) {
        return Wire.data(controller.data(0, 24, null, null, null, null, null, null, null, null, null, null,
                "precio_asc", null, null, null, null, null, null, null, null, null, null, null, null, segmento));
    }

    @Test
    @DisplayName("a leaf slug keeps one row, and an inner slug keeps its whole subtree")
    void filtersByLeafAndByInnerNode() {
        assertThat(pedir(UN_TERA).path("productos")).hasSize(1);
        assertThat(pedir(UN_TERA).path("productos").get(0).path("url").asText()).isEqualTo(URL_1TB);
        assertThat(pedir("almacenamiento").path("productos")).hasSize(2);
        assertThat(pedir(null).path("productos")).hasSize(3);
    }

    @Test
    @DisplayName("the slug is trimmed and case-insensitive, and an unknown one is an empty page")
    void slugIsNormalizedAndUnknownIsEmpty() {
        assertThat(pedir("  Almacenamiento/NVMe/1TB ").path("productos")).hasSize(1);
        assertThat(pedir("nada/de/esto").path("productos")).isEmpty();
    }

    @Test
    @DisplayName("each row carries its segment with the path from the root")
    void rowsCarryTheirSegment() {
        JsonNode fila = pedir(UN_TERA).path("productos").get(0);

        assertThat(fila.path("segmento").path("slug").asText()).isEqualTo(UN_TERA);
        assertThat(fila.path("segmento").path("etiqueta").asText()).isEqualTo("Almacenamiento · NVMe · 1 TB");
        assertThat(fila.path("segmento").path("ruta")).hasSize(3);
        assertThat(fila.path("ml").path("segmento").asText()).isEqualTo(SUB);
    }

    @Test
    @DisplayName("meta carries the stats of the segments the page was scored against, only for those")
    void metaCarriesTheStatsOfTheScoredSegments() {
        when(stats.paraSegmentos(any())).thenReturn(Map.of(SUB, new SegmentoConStats("Almacenamiento · NVMe",
                new SegmentoStats(51, 340000, 339990, 330000, 40000, 11.84, 310000, 370000, 60000, 25000, 220000, 460000))));

        JsonNode meta = pedir(null).path("meta");

        assertThat(meta.path("segmentosStats").fieldNames()).toIterable().containsExactly(SUB);
        assertThat(meta.path("segmentosStats").path(SUB).path("etiqueta").asText()).isEqualTo("Almacenamiento · NVMe");
        assertThat(meta.path("segmentosStats").path(SUB).path("cv").asDouble()).isEqualTo(11.8);
        assertThat(meta.path("segmentosStats").path(SUB).path("median").asLong()).isEqualTo(339990);
    }

    @Test
    @DisplayName("/api/facets lists the segment tree with the slug, label, parent and active count of each node")
    void facetsEndpointCarriesTheSegmentTree() {
        JsonNode segmentos = Wire.data(controller.facets()).path("segmentos");

        assertThat(segmentos).hasSize(5);
        assertThat(segmentos.get(0).path("slug").asText()).isEqualTo("almacenamiento");
        assertThat(segmentos.get(0).path("n").asLong()).isEqualTo(2);
        assertThat(segmentos.get(0).path("padre").isNull()).isTrue();
        assertThat(segmentos.get(1).path("slug").asText()).isEqualTo(SUB);
        assertThat(segmentos.get(1).path("padre").asText()).isEqualTo("almacenamiento");
        assertThat(segmentos.get(1).path("etiqueta").asText()).isEqualTo("Almacenamiento · NVMe");
    }

    @Test
    @DisplayName("the facets embedded in every /api/data page do not carry the tree")
    void dataMetaFacetsDoNotCarryTheTree() {
        assertThat(pedir(null).path("meta").path("facets").has("segmentos")).isFalse();
    }

    @Test
    @DisplayName("a page with no scored segment has no segmentosStats")
    void noScoredSegmentNoStats() {
        assertThat(pedir(null).path("meta").has("segmentosStats")).isFalse();
    }
}
