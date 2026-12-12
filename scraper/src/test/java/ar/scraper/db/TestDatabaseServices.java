package ar.scraper.db;

import ar.scraper.testsupport.TestRubros;

import ar.scraper.classification.RubroResolver;
import ar.scraper.classification.SiteRegistry;

import ar.scraper.db.support.TestTransactions;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;

public final class TestDatabaseServices {

    private TestDatabaseServices() {}

    public static DatabaseService create(DataSource raw) {
        PlatformTransactionManager tm = TestTransactions.manager(raw);
        DataSource dataSource = TestTransactions.aware(raw);
        SiteRegistry siteRegistry = new SiteRegistry(new JdbcSiteSource(dataSource));
        RubroResolver rubroResolver = TestRubros.resolver(siteRegistry);
        return new DatabaseService(dataSource, siteRegistry, rubroResolver,
                tx(new CronRepository(dataSource), tm),
                new FavoritosRepository(dataSource), tx(new PresetRepository(dataSource), tm),
                new HistorialRepository(dataSource),
                new CatalogQueryRepository(dataSource, siteRegistry),
                tx(new ProductRepository(dataSource, siteRegistry, rubroResolver, tm,
                        new SitioCategoriaRepository(dataSource)), tm),
                tx(new CategoriaStatsRepository(dataSource), tm), tx(new MlOutputRepository(dataSource), tm),
                tx(new ScrapeRunRepository(dataSource), tm),
                tx(new SitiosRepository(dataSource, siteRegistry), tm),
                tx(new FeedbackRepository(dataSource), tm), tx(new SavedOutfitsRepository(dataSource), tm),
                tx(new SavedPcsRepository(dataSource), tm),
                new PreferenciaArmadorRepository(dataSource),
                tx(new PreciosExternosRepository(dataSource), tm));
    }

    public static ar.scraper.catalog.ProductPort productos(DataSource raw) {
        PlatformTransactionManager tm = TestTransactions.manager(raw);
        DataSource dataSource = TestTransactions.aware(raw);
        SiteRegistry siteRegistry = new SiteRegistry(new JdbcSiteSource(dataSource));
        return tx(new ProductRepository(dataSource, siteRegistry, TestRubros.resolver(siteRegistry), tm,
                new SitioCategoriaRepository(dataSource)), tm);
    }

    public static ar.scraper.catalog.AtributosPort atributos(DataSource raw) {
        return new AtributosRepository(TestTransactions.aware(raw), TestTransactions.manager(raw));
    }

    public static ar.scraper.catalog.PromoQueryPort promoQuery(DataSource raw) {
        return new PromoQueryRepository(TestTransactions.aware(raw));
    }

    private static <T> T tx(T repository, PlatformTransactionManager tm) {
        return TestTransactions.proxy(repository, tm);
    }
}
