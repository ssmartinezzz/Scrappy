package ar.scraper.db;

import ar.scraper.classification.RubroResolver;
import ar.scraper.classification.SiteRegistry;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Configuration")
@Feature("Dependency injection")
@Story("SiteRegistry is one Spring singleton, not two")
@DisplayName("DatabaseService + SiteRegistry — production wiring shares one instance")
class SiteRegistrySingletonWiringTest {

    @Configuration
    static class UnreachableDataSourceConfig {
        @Bean
        org.springframework.transaction.PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new org.springframework.jdbc.datasource.DataSourceTransactionManager(dataSource);
        }

        @Bean
        ar.scraper.classification.RubroCatalogo rubroCatalogo() {
            return ar.scraper.testsupport.TestRubros.catalogo();
        }

        @Bean
        DataSource dataSource() {
            return new DataSource() {
                @Override
                public Connection getConnection() throws SQLException {
                    throw new SQLException("no DB in this wiring-only test, on purpose");
                }

                @Override
                public Connection getConnection(String username, String password) throws SQLException {
                    return getConnection();
                }

                @Override
                public java.io.PrintWriter getLogWriter() {
                    return null;
                }

                @Override
                public void setLogWriter(java.io.PrintWriter out) {
                }

                @Override
                public void setLoginTimeout(int seconds) {
                }

                @Override
                public int getLoginTimeout() {
                    return 0;
                }

                @Override
                public java.util.logging.Logger getParentLogger() throws SQLFeatureNotSupportedException {
                    throw new SQLFeatureNotSupportedException();
                }

                @Override
                public <T> T unwrap(Class<T> iface) {
                    return null;
                }

                @Override
                public boolean isWrapperFor(Class<?> iface) {
                    return false;
                }
            };
        }
    }

    @Test
    @DisplayName("context.getBean(SiteRegistry.class) es exactamente db.siteRegistry()")
    void databaseServiceSiteRegistryIsTheSameSpringSingleton() {
        try (var context = new AnnotationConfigApplicationContext(
                UnreachableDataSourceConfig.class, SiteRegistry.class, JdbcSiteSource.class, RubroResolver.class,
                CronRepository.class,
                FavoritosRepository.class, PresetRepository.class, HistorialRepository.class,
                CatalogQueryRepository.class, ProductRepository.class,
                CategoriaStatsRepository.class, MlOutputRepository.class,
                ScrapeRunRepository.class, SitiosRepository.class,
                FeedbackRepository.class, SavedOutfitsRepository.class,
                SavedPcsRepository.class,
                PreferenciaArmadorRepository.class,
                PreciosExternosRepository.class, SitioCategoriaRepository.class,
                DatabaseService.class)) {

            SiteRegistry theSingleton = context.getBean(SiteRegistry.class);
            DatabaseService db = context.getBean(DatabaseService.class);

            assertThat(db.siteRegistry())
                    .as("DatabaseService must receive the Spring-managed SiteRegistry, not build its own")
                    .isSameAs(theSingleton);
        }
    }
}
