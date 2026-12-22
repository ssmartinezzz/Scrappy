package ar.scraper.db;

import ar.scraper.catalog.CatalogFilter;
import ar.scraper.catalog.CategoriaFaceta;
import ar.scraper.catalog.Facets;
import ar.scraper.catalog.FranjaDePrecio;
import ar.scraper.catalog.SubCategoriaFaceta;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;

@DisplayName("/api/facets — category tree, price histogram and uncapped brands, SQL path")
class CatalogArbolPreciosFacetTest extends PostgresTestBase {

    private DatabaseService db;
    private CatalogQueryRepository repo;
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        jdbc = new JdbcTemplate(dataSource());
    }

    @AfterEach
    void limpiarVocabulario() {
        jdbc.update("DELETE FROM productos");
        jdbc.update("DELETE FROM categoria WHERE nombre = 'rEMERA'");
        jdbc.update("DELETE FROM marca WHERE nombre ~ '^Marca[0-9]{2}$'");
    }

    private void guardar(Product... productos) {
        assertThat(db.upsertProductos(List.of(productos)).nuevos()).isEqualTo(productos.length);
    }

    private long totalDe(String... categorias) {
        return repo.buscar(CatalogFilter.todo().conCategorias(List.of(categorias)), "precio_asc", 1, 50).total();
    }

    private static String url(int i) {
        return "https://arbol.test/" + i;
    }

    private static Product producto(int i, String categoria, String sub, String rubro, double precio) {
        return producto(i, categoria, sub, rubro, precio, "Nike", 1);
    }

    private static Product producto(int i, String categoria, String sub, String rubro, double precio,
                                    String marca, int unidades) {
        return Product.builder().sitio("Test").nombre("Producto " + i).precio(precio).url(url(i))
                .imagenUrl("http://img.example/x.jpg").categoria(categoria).genero("unisex")
                .talles(List.of("M")).ml(Product.MlScore.EMPTY).marca(marca).rubro(rubro)
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(unidades).subCategoria(sub).visual(Product.VisualAttrs.EMPTY).build();
    }

    @Test
    @DisplayName("one entry per rubro and category, subs counted, both ordered by count then name")
    void arbolPorRubroYCategoria() {
        guardar(producto(1, "Remera", "oversize", "indumentaria", 1000),
                producto(2, "Remera", "oversize", "indumentaria", 1000),
                producto(3, "Remera", "deportiva", "indumentaria", 1000),
                producto(4, "Remera", "", "indumentaria", 1000),
                producto(5, "Remera", "deportiva", "tecnologia", 1000),
                producto(6, "Zapatilla", "", "indumentaria", 1000),
                producto(7, "Remera", "oversize", "indumentaria", 1000));
        jdbc.update("UPDATE productos SET categoria = NULL WHERE url = ?", url(7));

        assertThat(repo.facetas().arbolCategorias()).containsExactly(
                new CategoriaFaceta("Remera", "indumentaria", 4,
                        List.of(new SubCategoriaFaceta("oversize", 2), new SubCategoriaFaceta("deportiva", 1))),
                new CategoriaFaceta("Remera", "tecnologia", 1, List.of(new SubCategoriaFaceta("deportiva", 1))),
                new CategoriaFaceta("Zapatilla", "indumentaria", 1, List.of()));
    }

    @Test
    @DisplayName("blank rubro is indumentaria, case variants merge, and n adds up to the categorias facet")
    void rubroVacioYCapitalizacion() {
        guardar(producto(1, "Remera", "", "indumentaria", 1000),
                producto(2, "Remera", "", "indumentaria", 1000),
                producto(3, "Remera", "", "tecnologia", 1000),
                producto(4, "Zapatilla", "", "indumentaria", 1000));
        jdbc.update("INSERT INTO categoria (nombre) VALUES ('rEMERA') ON CONFLICT DO NOTHING");
        jdbc.update("UPDATE productos SET rubro = NULL WHERE url = ?", url(1));
        jdbc.update("UPDATE productos SET categoria = 'rEMERA' WHERE url = ?", url(2));

        Facets facetas = repo.facetas();

        assertThat(facetas.arbolCategorias()).extracting(CategoriaFaceta::categoria, CategoriaFaceta::rubro,
                        CategoriaFaceta::n)
                .containsExactly(
                        tuple("Remera", "indumentaria", 2L),
                        tuple("Remera", "tecnologia", 1L),
                        tuple("Zapatilla", "indumentaria", 1L));
        facetas.categorias().forEach((categoria, n) -> assertThat(facetas.arbolCategorias().stream()
                .filter(c -> c.categoria().equals(categoria)).mapToLong(CategoriaFaceta::n).sum()).isEqualTo(n));
        assertThat(facetas.categorias()).containsEntry("Remera", 3L);
    }

    @Test
    @DisplayName("filtering by a category returns the count its facet shows, even next to one sharing its first word")
    void filtrarPorCategoriaDaElConteoDeLaFaceta() {
        guardar(producto(1, "Zapatilla", "", "indumentaria", 1000),
                producto(2, "Zapatilla Running", "", "indumentaria", 1000),
                producto(3, "Zapatilla Running", "", "indumentaria", 1000),
                producto(4, "Remera", "", "indumentaria", 1000),
                producto(5, "Remera", "", "indumentaria", 1000));
        jdbc.update("INSERT INTO categoria (nombre) VALUES ('rEMERA') ON CONFLICT DO NOTHING");
        jdbc.update("UPDATE productos SET categoria = 'rEMERA' WHERE url = ?", url(5));

        assertThat(repo.facetas().categorias())
                .containsOnly(entry("Zapatilla", 1L), entry("Zapatilla running", 2L), entry("Remera", 2L))
                .allSatisfy((categoria, n) -> assertThat(totalDe(categoria)).isEqualTo(n));
        assertThat(totalDe("Zapatilla", "Zapatilla running")).isEqualTo(3L);
        assertThat(totalDe("Zapa")).isZero();
        assertThat(totalDe("%")).isZero();
    }

    @Test
    @DisplayName("inactive rows and rows past the read cut are left out of the tree and the histogram")
    void inactivasYCota() {
        guardar(producto(1, "Remera", "oversize", "indumentaria", 1500),
                producto(2, "Remera", "oversize", "indumentaria", 1500),
                producto(3, "Remera", "oversize", "indumentaria", 1500));
        jdbc.update("UPDATE productos SET activo = false WHERE url = ?", url(2));
        jdbc.update("UPDATE productos SET touched_at = now() + interval '1 hour' WHERE url = ?", url(3));

        Facets acotadas = repo.facetas(Optional.of(Instant.now().plusSeconds(60)));

        assertThat(acotadas.arbolCategorias()).containsExactly(
                new CategoriaFaceta("Remera", "indumentaria", 1, List.of(new SubCategoriaFaceta("oversize", 1))));
        assertThat(acotadas.precios().stream().mapToLong(FranjaDePrecio::n).sum()).isEqualTo(1);
    }

    @Test
    @DisplayName("22 contiguous log buckets, outliers clamped, price 0 left out, unit price like the price filter")
    void histograma() {
        guardar(producto(1, "Remera", "", "indumentaria", 10),
                producto(2, "Remera", "", "indumentaria", 1000),
                producto(3, "Remera", "", "indumentaria", 1473),
                producto(4, "Remera", "", "indumentaria", 90_000_000),
                producto(5, "Remera", "", "indumentaria", 5_000_000),
                producto(6, "Remera", "", "indumentaria", 4000, "Nike", 4),
                producto(7, "Remera", "", "indumentaria", 2000));
        jdbc.update("UPDATE productos SET precio = 0 WHERE url = ?", url(7));

        List<FranjaDePrecio> precios = repo.facetas().precios();

        assertThat(precios).hasSize(22);
        assertThat(precios.get(0).desde()).isEqualTo(1000);
        assertThat(precios.get(21).hasta()).isEqualTo(5_000_000);
        assertThat(IntStream.range(1, 22).allMatch(i -> precios.get(i).desde() == precios.get(i - 1).hasta())).isTrue();
        assertThat(precios.get(0).hasta()).isEqualTo(1473);
        List<Long> esperado = new ArrayList<>(java.util.Collections.nCopies(22, 0L));
        esperado.set(0, 3L);
        esperado.set(1, 1L);
        esperado.set(21, 2L);
        assertThat(precios).extracting(FranjaDePrecio::n).containsExactlyElementsOf(esperado);
    }

    @Test
    @DisplayName("every brand is listed, biggest first, past the former cap of 30")
    void marcasSinTope() {
        List<Product> productos = new ArrayList<>();
        IntStream.range(0, 35).forEach(i -> productos.add(
                producto(i, "Remera", "", "indumentaria", 1000, "Marca%02d".formatted(i), 1)));
        productos.add(producto(35, "Remera", "", "indumentaria", 1000, "Marca34", 1));
        IntStream.range(0, 35).forEach(i -> jdbc.update(
                "INSERT INTO marca (nombre) VALUES (?) ON CONFLICT DO NOTHING", "Marca%02d".formatted(i)));
        assertThat(db.upsertProductos(productos).nuevos()).isEqualTo(36);

        assertThat(repo.facetas().marcas()).hasSize(35);
        assertThat(repo.facetas().marcas().keySet().iterator().next()).isEqualTo("Marca34");
    }

    @Test
    @DisplayName("an empty catalog gives an empty tree and an empty histogram")
    void catalogoVacio() {
        Facets facetas = repo.facetas();

        assertThat(facetas.arbolCategorias()).isEmpty();
        assertThat(facetas.precios()).isEmpty();
    }
}
