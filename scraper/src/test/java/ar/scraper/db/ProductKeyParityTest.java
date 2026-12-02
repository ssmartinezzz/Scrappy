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
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("producto_key")
@Story("La columna generada y el helper Java no pueden divergir")
@DisplayName("ProductKey.of (Java) == productos.producto_key (SQL)")
class ProductKeyParityTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private static final List<String> URLS = List.of(
            "https://site.com/remera-negra",
            "https://site.com/productos/notebook-15-6-i7-16gb",
            "https://site.com/buscar?q=remera&color=negro&page=2",
            "https://site.com/categoría/niños/muñeco",
            "https://site.com/con espacio/en la ruta",
            "https://site.com/ya%20percent%20encodeado",
            "https://site.com/" + "x".repeat(300),
            "https://site.com/a'comilla\"doble",
            "https://site.com/emoji-👕-producto");

    private Product producto(String url, int i) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto " + i)
                .precio(1000 + i)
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
                .build();
    }

    @Test
    @DisplayName("para cada URL, Postgres y Java calculan el MISMO handle")
    void javaAndPostgresAgreeOnEveryUrl() throws Exception {
        List<Product> productos = new ArrayList<>();
        for (int i = 0; i < URLS.size(); i++) productos.add(producto(URLS.get(i), i));

        UpsertStats stats = db.upsertProductos(productos);
        assertThat(stats.nuevos()).isEqualTo(URLS.size());

        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT url, producto_key FROM productos ORDER BY url")) {
            try (ResultSet rs = ps.executeQuery()) {
                int vistas = 0;
                while (rs.next()) {
                    String url = rs.getString("url");
                    assertThat(rs.getString("producto_key"))
                            .as("handle de %s", url)
                            .isEqualTo(ar.scraper.catalog.ProductKey.of(url));
                    vistas++;
                }
                assertThat(vistas).isEqualTo(URLS.size());
            }
        }
    }

    @Test
    @DisplayName("el handle es estable: re-upsertar no lo cambia")
    void theHandleSurvivesAReUpsert() throws Exception {
        db.upsertProductos(List.of(producto(URLS.get(0), 0)));
        String antes = leerKey(URLS.get(0));

        db.upsertProductos(List.of(producto(URLS.get(0), 999)));

        assertThat(leerKey(URLS.get(0))).isEqualTo(antes);
    }

    @Test
    @DisplayName("dos URLs distintas no comparten handle")
    void differentUrlsGetDifferentHandles() throws Exception {
        db.upsertProductos(List.of(producto(URLS.get(0), 0), producto(URLS.get(1), 1)));

        assertThat(leerKey(URLS.get(0))).isNotEqualTo(leerKey(URLS.get(1)));
    }

    private String leerKey(String url) throws Exception {
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT producto_key FROM productos WHERE url = ?")) {
            ps.setString(1, url);
            try (ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).as("producto %s presente", url).isTrue();
                return rs.getString(1);
            }
        }
    }
}
