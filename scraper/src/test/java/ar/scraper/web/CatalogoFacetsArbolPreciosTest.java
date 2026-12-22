package ar.scraper.web;

import ar.scraper.config.ScraperConfig;
import ar.scraper.db.DatabaseService;
import ar.scraper.db.TestDatabaseServices;
import ar.scraper.indices.Deflactor;
import ar.scraper.indices.IndiceService;
import ar.scraper.model.Product;
import ar.scraper.web.support.Wire;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("CatalogoController — arbolCategorias and precios travel on /api/facets only")
class CatalogoFacetsArbolPreciosTest extends ar.scraper.db.support.PostgresTestBase {

    private DatabaseService db;
    private CatalogoController controller;

    @BeforeEach
    void setUp() {
        ScraperService service = mock(ScraperService.class);
        when(service.cotaDeLectura()).thenReturn(Optional.empty());
        ScraperConfig config = mock(ScraperConfig.class);
        when(config.getMoneda()).thenReturn("ARS");
        db = TestDatabaseServices.create(dataSource());
        IndiceService indices = mock(IndiceService.class);
        when(indices.deflactorParaRubro(any(), any(), any(), any())).thenReturn(Deflactor.NEUTRO);
        controller = new CatalogoController(service, db.presets(), db.historial(), db.catalogQuery(), db.productos(),
                config, indices);
    }

    private void unProducto() {
        Product producto = Product.builder().sitio("Test").nombre("Remera").precio(1500)
                .url("https://arbol.test/1").imagenUrl("img").categoria("Remera").genero("unisex")
                .talles(List.of("M")).ml(Product.MlScore.EMPTY).marca("Nike").rubro("indumentaria")
                .senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).subCategoria("deportiva").visual(Product.VisualAttrs.EMPTY).build();
        assertThat(db.upsertProductos(List.of(producto)).nuevos()).isEqualTo(1);
    }

    @Test
    @DisplayName("the JSON carries the tree and the histogram with their field names")
    void jsonDeFacets() {
        unProducto();

        JsonNode body = Wire.data(controller.facets());

        assertThat(body.path("arbolCategorias").toString()).isEqualTo(
                "[{\"categoria\":\"Remera\",\"rubro\":\"indumentaria\",\"n\":1,"
                        + "\"subs\":[{\"valor\":\"deportiva\",\"n\":1}]}]");
        assertThat(body.path("precios")).hasSize(22);
        assertThat(body.path("precios").get(1).toString()).isEqualTo("{\"desde\":1473,\"hasta\":2169,\"n\":1}");
    }

    @Test
    @DisplayName("meta.facets of /api/data does not grow with them")
    void metaDeDataSinArbol() {
        unProducto();

        JsonNode facets = Wire.data(controller.data(0, 24, null, null, null, null, null, null, null, null,
                null, null, "precio_asc", null, null, null, null, null, null, null, null, null, null))
                .path("meta").path("facets");

        assertThat(facets.path("marcas").has("Nike")).isTrue();
        assertThat(facets.has("arbolCategorias")).isFalse();
        assertThat(facets.has("precios")).isFalse();
    }

    @Test
    @DisplayName("an empty catalog answers both as empty lists")
    void catalogoVacio() {
        JsonNode body = Wire.data(controller.facets());

        assertThat(body.path("arbolCategorias").isArray()).isTrue();
        assertThat(body.path("arbolCategorias")).isEmpty();
        assertThat(body.path("precios").isArray()).isTrue();
        assertThat(body.path("precios")).isEmpty();
    }
}
