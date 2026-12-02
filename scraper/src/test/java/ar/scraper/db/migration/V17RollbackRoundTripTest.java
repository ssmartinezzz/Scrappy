package ar.scraper.db.migration;

import ar.scraper.db.TestDatabaseServices;
import ar.scraper.db.DatabaseService;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Price normalization")
@Story("V17 rollback returns precio_orig to TEXT")
@DisplayName("V17 migration — the documented rollback actually runs")
class V17RollbackRoundTripTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    @Test
    @DisplayName("Rolling back returns precio_orig to TEXT with a canonical numeric string")
    void rollbackReturnsPrecioOrigToText() throws Exception {
        String url = "https://site.com/v17-rollback";
        db.upsertProductos(List.of(Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(1000.0)
                .precioOriginal(45000.0)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build()));

        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(rollbackSql());

                assertThat(dataType(st, "productos", "precio_orig")).isEqualTo("text");

                String crudo = valor(st, "SELECT precio_orig FROM productos WHERE url = '" + url + "'");
                assertThat(crudo).isEqualTo("45000.");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("Un producto sin precio original vuelve a NULL, no a un string vacío")
    void rollbackKeepsNullAsNull() throws Exception {
        String url = "https://site.com/v17-rollback-null";
        db.upsertProductos(List.of(Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(1000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build()));

        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute(rollbackSql());

                try (ResultSet rs = st.executeQuery(
                        "SELECT precio_orig FROM productos WHERE url = '" + url + "'")) {
                    assertThat(rs.next()).isTrue();
                    rs.getString(1);
                    assertThat(rs.wasNull()).isTrue();
                }
            } finally {
                c.rollback();
            }
        }
    }

    private static String valor(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as("query returned a row: %s", sql).isTrue();
            return rs.getString(1);
        }
    }

    private static String dataType(Statement st, String tabla, String columna) throws Exception {
        return valor(st, "SELECT data_type FROM information_schema.columns "
                + "WHERE table_schema='public' AND table_name='" + tabla + "' "
                + "AND column_name='" + columna + "'");
    }

    private static String rollbackSql() {
        return DocumentedRollback.sqlFor("V17");
    }
}
