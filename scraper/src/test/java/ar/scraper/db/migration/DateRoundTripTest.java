package ar.scraper.db.migration;

import ar.scraper.db.TestDatabaseServices;
import ar.scraper.catalog.HistorialEntry;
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
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Column domains")
@Story("V5 — DATE/TIMESTAMPTZ round-trip")
@DisplayName("V5 migration — date/timestamp round-trip through the real write path")
class DateRoundTripTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product producto(String url) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(1000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }

    @Test
    @DisplayName("precio_historico.fecha round-trips as yyyy-MM-dd through getHistorialPrecios")
    void precioHistoricoFechaRoundTrips() {
        String url = "https://site.com/date-roundtrip";
        db.upsertProductos(List.of(producto(url)));

        List<HistorialEntry> historial = db.getHistorialPrecios(url);

        assertThat(historial).hasSize(1);
        String fecha = historial.get(0).fecha();
        assertThat(fecha).matches("^\\d{4}-\\d{2}-\\d{2}$");
    }

    @Test
    @DisplayName("precios_externos.fecha round-trips through the repository write/read path")
    void preciosExternosFechaRoundTrips() {
        String url = "https://site.com/externos-date-roundtrip";
        db.upsertProductos(List.of(producto(url)));
        db.guardarPreciosExternos(url, "MercadoLibre", List.of(
                java.util.Map.of("titulo", "Externo", "precio", 999.0,
                        "url", "http://ext.example", "condicion", "new")));

        List<java.util.Map<String, Object>> externos = db.cargarPreciosExternos(url);

        assertThat(externos).hasSize(1);
        Object fecha = externos.get(0).get("fecha");
        assertThat(fecha).asString().matches("^\\d{4}-\\d{2}-\\d{2}$");
    }

    @Test
    @DisplayName("productos.touched_at/created_at accept sp_upsert_run's 'now' string as a real timestamptz")
    void touchedAtCreatedAtRoundTripAsTimestamptz() throws Exception {
        String url = "https://site.com/touched-created-roundtrip";
        db.upsertProductos(List.of(producto(url)));

        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT touched_at, created_at FROM productos WHERE url = ?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).as("row exists").isTrue();
                Timestamp touchedAt = rs.getTimestamp("touched_at");
                Timestamp createdAt = rs.getTimestamp("created_at");
                assertThat(touchedAt).as("touched_at is a real timestamp, not null/unparseable").isNotNull();
                assertThat(createdAt).as("created_at is a real timestamp, not null/unparseable").isNotNull();
            }
        }
    }

    @Test
    @DisplayName("re-upserting a changed price still records one precio_historico row per day, dates intact")
    void reUpsertKeepsFechaOnEachHistoryRow() {
        String url = "https://site.com/date-roundtrip-reupsert";
        db.upsertProductos(List.of(producto(url)));
        db.upsertProductos(List.of(Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(2000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build()));

        List<HistorialEntry> historial = db.getHistorialPrecios(url);

        assertThat(historial).hasSize(1);
        assertThat(historial.get(0).fecha()).matches("^\\d{4}-\\d{2}-\\d{2}$");
    }
}
