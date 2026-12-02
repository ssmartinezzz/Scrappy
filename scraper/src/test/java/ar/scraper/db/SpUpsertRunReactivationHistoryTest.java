package ar.scraper.db;

import ar.scraper.catalog.UpsertStats;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("sp_upsert_run")
@Story("Reactivación de un producto soft-deleted")
@DisplayName("sp_upsert_run — un producto que vuelve no inventa un punto de historial")
class SpUpsertRunReactivationHistoryTest extends PostgresTestBase {

    private static final String VUELVE = "https://site.com/vuelve";
    private static final String OTRO   = "https://site.com/otro";

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product producto(String url, double precio) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(precio)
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

    private void backdateHistorial(String url, int dias) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE precio_historico SET fecha = fecha - CAST(? AS INTEGER) WHERE url = ?")) {
            ps.setInt(1, dias);
            ps.setString(2, url);
            ps.executeUpdate();
        }
    }

    private UpsertStats desaparecerYVolver(double precioAlVolver) throws Exception {
        db.upsertProductos(List.of(producto(OTRO, 500.0)));
        assertThat(db.esProductoActivo(VUELVE)).isFalse();

        backdateHistorial(VUELVE, 3);
        return db.upsertProductos(List.of(producto(VUELVE, precioAlVolver), producto(OTRO, 500.0)));
    }

    @Test
    @DisplayName("vuelve al MISMO precio -> sin fila nueva de historial")
    void aProductThatComesBackAtTheSamePriceRecordsNoNewHistoryPoint() throws Exception {
        db.upsertProductos(List.of(producto(VUELVE, 750.0), producto(OTRO, 500.0)));
        assertThat(db.cargarHistorial(VUELVE)).hasSize(1);

        UpsertStats stats = desaparecerYVolver(750.0);

        assertThat(stats.nuevos() + stats.actualizados() + stats.sinCambios()).isEqualTo(2);
        assertThat(db.esProductoActivo(VUELVE)).isTrue();

        assertThat(db.cargarHistorial(VUELVE)).hasSize(1);
    }

    @Test
    @DisplayName("vuelve al mismo precio -> NO se cuenta como nuevo, porque no lo es")
    void aReactivatedProductIsNotCountedAsNew() throws Exception {
        db.upsertProductos(List.of(producto(VUELVE, 750.0), producto(OTRO, 500.0)));

        UpsertStats stats = desaparecerYVolver(750.0);

        assertThat(stats.nuevos()).isZero();
        assertThat(stats.sinCambios()).isEqualTo(2);
    }

    @Test
    @DisplayName("vuelve a OTRO precio -> sí registra el cambio, como cualquier update")
    void aProductThatComesBackAtADifferentPriceStillRecordsTheChange() throws Exception {
        db.upsertProductos(List.of(producto(VUELVE, 750.0), producto(OTRO, 500.0)));

        UpsertStats stats = desaparecerYVolver(900.0);

        assertThat(stats.actualizados()).isEqualTo(1);
        assertThat(db.cargarHistorial(VUELVE)).hasSize(2);
        assertThat(db.obtenerProducto(VUELVE)).get()
                .extracting(Product::precio).isEqualTo(900.0);
    }

    @Test
    @DisplayName("una URL genuinamente nueva sigue contando como nueva y abriendo historial")
    void aGenuinelyNewUrlStillCountsAsNew() {
        UpsertStats stats =
                db.upsertProductos(List.of(producto(VUELVE, 750.0)));

        assertThat(stats.nuevos()).isEqualTo(1);
        assertThat(db.cargarHistorial(VUELVE)).hasSize(1);
    }
}
