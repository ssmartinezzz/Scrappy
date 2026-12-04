package ar.scraper.config;

import ar.scraper.catalog.PoliticaStock;
import ar.scraper.classification.RubroCatalogo;
import ar.scraper.classification.RubroSource;
import ar.scraper.classification.SiteRegistry;
import ar.scraper.classification.SiteSource;
import ar.scraper.indices.IndiceRefreshJob;
import ar.scraper.indices.IndiceService;
import ar.scraper.indices.IndicePort;
import ar.scraper.catalog.AtributosPort;
import ar.scraper.scheduling.CronJobService;
import ar.scraper.scheduling.CronPort;
import ar.scraper.scheduling.CronSchedule;
import ar.scraper.scheduling.RunLogCapture;
import ar.scraper.scrape.ScrapeControlPort;
import ar.scraper.scrape.StatusEvents;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfigBeanFactoriesTest {

    @Test
    void classificationBeansAreBuiltFromTheirSources() {
        ClassificationConfig cfg = new ClassificationConfig();
        SiteSource siteSource = mock(SiteSource.class);
        when(siteSource.cargar()).thenReturn(Map.of());
        RubroSource rubroSource = mock(RubroSource.class);
        RubroCatalogo catalogo = mock(RubroCatalogo.class);
        when(rubroSource.cargar()).thenReturn(catalogo);

        SiteRegistry registry = cfg.siteRegistry(siteSource);

        assertThat(registry).isNotNull();
        assertThat(cfg.rubroCatalogo(rubroSource)).isSameAs(catalogo);
        assertThat(cfg.rubroResolver(registry, catalogo)).isNotNull();
        assertThat(cfg.brandExtractor()).isNotNull();
    }

    @Test
    void schedulingBeansAreBuilt() {
        SchedulingConfig cfg = new SchedulingConfig();
        CronPort db = mock(CronPort.class);
        Clock clock = Clock.systemUTC();

        RunLogCapture capture = cfg.runLogCapture();
        var runner = cfg.cronJobRunner(mock(ScrapeControlPort.class), db, clock, capture, mock(StatusEvents.class));

        assertThat(capture).isNotNull();
        assertThat(runner).isNotNull();
        assertThat(cfg.cronJobService(db, runner, clock, mock(CronSchedule.class))).isNotNull();
    }

    @Test
    void indicesBeansAreBuilt() {
        IndicesConfig cfg = new IndicesConfig();
        var deflactor = cfg.deflactorPorRubro(mock(RubroCatalogo.class));
        IndiceService service = cfg.indiceService(mock(IndicePort.class), Map.of(), deflactor);

        assertThat(deflactor).isNotNull();
        assertThat(service).isNotNull();
        assertThat(cfg.indiceRefreshJob(service)).isNotNull();
    }

    @Test
    void outfitsAndPcsBeansAreBuilt() {
        OutfitsConfig outfits = new OutfitsConfig();
        var recommendation = outfits.recommendationService();
        assertThat(recommendation).isNotNull();
        assertThat(outfits.outfitService(recommendation)).isNotNull();

        PcsConfig pcs = new PcsConfig();
        assertThat(pcs.pcBuilder()).isNotNull();

        AtributosConfig atributos = new AtributosConfig();
        AtributosPort port = mock(AtributosPort.class);
        var registro = atributos.registroDeExtractoresDeAtributos(
                java.util.List.of(atributos.extractorDeAtributosTecnologia(),
                        atributos.extractorDeAtributosSuplemento(),
                        atributos.extractorDeAtributosBelleza(),
                        atributos.extractorDeAtributosCalzado(),
                        atributos.extractorDeAtributosJuguete(),
                        atributos.extractorDeAtributosCelular(),
                        atributos.extractorDeAtributosElectrodomesticos(),
                        atributos.extractorDeAtributosHogar()));
        assertThat(registro).isNotNull();
        assertThat(atributos.indexadorDeAtributos(port)).isNotNull();
        assertThat(atributos.reposicionDeAtributos(port, registro)).isNotNull();
    }

    @Test
    void transactionBeansWrapTheSamePool() {
        TransactionConfig cfg = new TransactionConfig();
        DataSourceProperties props = new DataSourceProperties();
        props.setUrl("jdbc:postgresql://127.0.0.1:1/none");
        props.setUsername("u");
        try (HikariDataSource pool = cfg.hikariPool(props)) {
            assertThat(cfg.transactionManager(pool)).isInstanceOf(DataSourceTransactionManager.class);
            assertThat(cfg.dataSource(pool)).isInstanceOf(TransactionAwareDataSourceProxy.class);
        }
    }

    @Test
    void stockPolicyRejectsNonPositiveVigencia() {
        StockConfig cfg = new StockConfig();
        Clock clock = Clock.fixed(Instant.parse("2026-01-10T00:00:00Z"), ZoneOffset.UTC);

        assertThatThrownBy(() -> cfg.politicaStock(clock, 0))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("STOCK_VIGENCIA_DIAS must be >= 1, got 0");
        assertThatThrownBy(() -> cfg.politicaStock(clock, -3)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stockPolicyUsesTheConfiguredDays() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-10T00:00:00Z"), ZoneOffset.UTC);

        PoliticaStock one = new StockConfig().politicaStock(clock, 1);

        assertThat(one).isNotNull();
        assertThat(one.corte()).isEqualTo(Instant.parse("2026-01-10T00:00:00Z").minus(Duration.ofDays(1)));
    }

    @Test
    void tickersDelegate() {
        CronJobService service = mock(CronJobService.class);
        new CronTicker(service).tick();
        verify(service).tick();

        IndiceRefreshJob job = mock(IndiceRefreshJob.class);
        new IndiceRefreshRunner(job).diario();
        verify(job).diario();
    }
}
