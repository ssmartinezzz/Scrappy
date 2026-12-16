package ar.scraper.db;

import ar.scraper.busqueda.BusquedaPorPalabras;
import ar.scraper.catalog.CatalogFilter;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("BusquedaSql — the catalog q finds the same products as the in-memory word search")
class BusquedaSqlTest extends PostgresTestBase {

    private static final List<String> NOMBRES = List.of(
            "Ssd M.2 Kingston 1tb Nv3 6000mb/s", "HD SSD 1TB KINGSTON SNVS NV3", "SSD NV3 1 TB Gen4",
            "SSD NV3 1 TB", "SSD NV3 1  TB", "SSD NV3 1 TBX", "SSD 11TB", "Disco 1.5TB", "Disco 1,5 TB",
            "Combo 11TB + 1TB", "Auricular Bt Inalámbrico", "AURICULAR BT INALAMBRICO", "Pintura 1 Lata",
            "Placa RTX3060 12GB", "Ryzen 5 5600", "Zapatilla Niño 42", "Omega 60 Cápsulas", "Omega 60capsulas",
            "Vaso 16oz", "Vaso 16 Oz", "Short 50% off", "Cable C++ (2m) [negro]", "Remera a_b\\c", "Remera axb",
            "Disco 5TB", "Pintura 1 L");

    private CatalogQueryRepository repo;
    private List<Product> productos;

    @BeforeEach
    void cargar() {
        var db = TestDatabaseServices.create(dataSource());
        repo = new CatalogQueryRepository(dataSource(), db.siteRegistry());
        productos = IntStream.range(0, NOMBRES.size()).mapToObj(i -> Product.builder().sitio("Freres")
                .nombre(NOMBRES.get(i)).precio(100.0 + i).url("https://s.com/" + i)
                .categoria("Remera").rubro("indumentaria").marca(i % 2 == 0 ? "Nike" : null).build()).toList();
        assertThat(db.upsertProductos(productos).nuevos()).isEqualTo(NOMBRES.size());
    }

    private List<String> enSql(String q) {
        return repo.buscar(CatalogFilter.todo().conQ(q), "precio_asc", 1, 100).productos().stream()
                .map(Product::nombre).toList();
    }

    private List<String> enMemoria(String q) {
        return productos.stream().filter(BusquedaPorPalabras.de(q)).map(Product::nombre).toList();
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"nv3", "kingston nv3", "1tb kingston nv3", "NV3 1 TB", "1tb", "1 tb", "5tb", "1.5tb", "1,5 tb",
            "auricular inalambrico", "inalámbrico AURICULAR", "1 l", "3060", "600", "56", "5", "nino 42", "60 cápsulas",
            "60capsulas", "16oz", "16 oz", "50%", "c++", "(2m)", "[negro]", "a_b\\c", "tb", "nike", "nike ssd"})
    @DisplayName("finds what the in-memory search finds, and finds something")
    void sameAsInMemory(String q) {
        assertThat(enMemoria(q)).isNotEmpty();
        assertThat(enSql(q)).containsExactlyElementsOf(enMemoria(q));
    }

    @Test
    @DisplayName("a quantity finds it glued or spaced and never inside another number")
    void quantity() {
        assertThat(enSql("1 tb")).containsExactly("Ssd M.2 Kingston 1tb Nv3 6000mb/s", "HD SSD 1TB KINGSTON SNVS NV3",
                "SSD NV3 1 TB Gen4", "SSD NV3 1 TB", "SSD NV3 1  TB", "Combo 11TB + 1TB");
    }

    @Test
    @DisplayName("a word absent from every product finds nothing")
    void noMatch() {
        assertThat(enSql("nv3 heladera")).isEmpty();
        assertThat(enSql("a.b")).isEmpty();
    }
}
