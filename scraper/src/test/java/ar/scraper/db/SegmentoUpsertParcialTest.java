package ar.scraper.db;

import ar.scraper.aggregator.NormalizerService;
import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.catalog.ProductKey;
import ar.scraper.catalog.ProductPort;
import ar.scraper.catalog.RegistroDeExtractoresDeAtributos;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.ml.CategoriaStatsPort;
import ar.scraper.ml.FinanciacionEnricher;
import ar.scraper.ml.MlEnricher;
import ar.scraper.ml.MlOutputPort;
import ar.scraper.ml.PythonRunner;
import ar.scraper.ml.SenalEnricher;
import ar.scraper.model.Product;
import ar.scraper.pcs.ExtractorDeAtributosTecnologia;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Epic("Persistence")
@Feature("segmento API")
@DisplayName("upsertParcial — the per-site mid-run write keeps the capacity leaf")
class SegmentoUpsertParcialTest extends PostgresTestBase {

    private static final String SITIO = "Sitio";
    private static final String URL = "https://parcial.test/ssd-nvme-1tb";
    private static final String UN_TERA = "almacenamiento/nvme/1tb";
    private static final String SUB = "almacenamiento/nvme";

    private DatabaseService db;
    private ResultAggregator agregador;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        NormalizerService normalizer = mock(NormalizerService.class);
        when(normalizer.normalizar(anyList())).thenAnswer(inv -> inv.getArgument(0));
        agregador = new ResultAggregator(normalizer, mock(PythonRunner.class), mock(MlEnricher.class),
                mock(SenalEnricher.class), mock(FinanciacionEnricher.class), mock(MlOutputPort.class),
                mock(CategoriaStatsPort.class), mock(ProductPort.class),
                new RegistroDeExtractoresDeAtributos(List.of(new ExtractorDeAtributosTecnologia())));
    }

    private static Product ssdSinAtributos() {
        return Product.builder().sitio(SITIO).nombre("SSD NVMe Kingston 1TB").precio(100000).url(URL)
                .imagenUrl("http://img.example/x.jpg").categoria("Almacenamiento").subCategoria("nvme")
                .genero("unisex").talles(List.of()).ml(Product.MlScore.EMPTY).rubro("tecnologia")
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).visual(Product.VisualAttrs.EMPTY).build();
    }

    private String segmentoGuardado() {
        return db.productos().obtenerProductoPorKey(ProductKey.of(URL)).orElseThrow().segmento().slug();
    }

    @Test
    @DisplayName("a mid-run write of a product normalized with its attributes lands on the capacity leaf")
    void landsOnTheLeaf() {
        var stats = db.productos().upsertParcial(SITIO, agregador.normalizarParaUpsertParcial(List.of(ssdSinAtributos())), List.of());

        assertThat(stats.nuevos()).isEqualTo(1);
        assertThat(segmentoGuardado()).isEqualTo(UN_TERA);
    }

    @Test
    @DisplayName("a later mid-run write of the same product does not demote it to its sub")
    void doesNotDemote() {
        db.productos().upsertParcial(SITIO, agregador.normalizarParaUpsertParcial(List.of(ssdSinAtributos())), List.of());
        db.productos().upsertParcial(SITIO, agregador.normalizarParaUpsertParcial(
                List.of(ssdSinAtributos().toBuilder().precio(110000).build())), List.of());

        assertThat(segmentoGuardado()).isEqualTo(UN_TERA);
    }
}
