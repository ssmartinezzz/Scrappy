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
import java.sql.PreparedStatement;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Epic("Persistence")
@Feature("Brand")
@Story("marca FK never rejects abstention")
@DisplayName("V21 — marca FK abstention (real Postgres)")
class MarcaFkAbstentionTest extends PostgresTestBase {

    @BeforeEach
    void seedSitio() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                    + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') "
                    + "ON CONFLICT DO NOTHING");
        }
    }

    @Test
    @DisplayName("marca=NULL nunca es rechazado por la FK — es la abstención")
    void nullMarcaIsNeverRejected() {
        assertThatCode(() -> insertarConMarca("https://marca-fk.test/null", null))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("una marca curada real (sembrada por V21) satisface la FK")
    void aCuratedBrandSatisfiesTheFk() {
        assertThatCode(() -> insertarConMarca("https://marca-fk.test/nike", "Nike"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("una marca inexistente SÍ es rechazada — la FK enforcea de verdad")
    void aNonexistentBrandIsRejected() {
        assertThatThrownBy(() -> insertarConMarca("https://marca-fk.test/inventada", "MarcaQueNoExiste"))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("NULL en la DB sale como \"\" del lado Java (ProductRowMapper ya era null-safe)")
    void nullComesBackAsEmptyStringThroughTheJavaMapper() throws Exception {
        insertarConMarca("https://marca-fk.test/lectura", null);

        DatabaseService db = TestDatabaseServices.create(dataSource());
        Product leido = db.cargarProductos().stream()
                .filter(p -> "https://marca-fk.test/lectura".equals(p.url()))
                .findFirst()
                .orElseThrow();

        assertThat(leido.marca()).isEqualTo("");
    }

    private void insertarConMarca(String url, String marca) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO productos (url, sitio, nombre, precio, marca) VALUES (?, 'Sitio', 'Producto', 1000, ?)")) {
            ps.setString(1, url);
            ps.setString(2, marca);
            ps.executeUpdate();
        }
    }
}
