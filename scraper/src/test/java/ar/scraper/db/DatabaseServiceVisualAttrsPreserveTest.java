package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Visual attributes")
@Story("RELY-001: additive-preserve upsert of fit/estampado/escote/color_dominante")
@DisplayName("DatabaseService — visual attrs preserved across blank-visual upserts")
class DatabaseServiceVisualAttrsPreserveTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        abrirBaseDeDatosTemporal();
    }

    @Step("Open temp-file SQLite DB and initialize schema")
    private void abrirBaseDeDatosTemporal() {
        db = TestDatabaseServices.create(dataSource());
    }


    private Product productoConVisual(String url, Product.VisualAttrs visual) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Remera con visual")
                .precio(15000.0)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M", "L"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria("")
                .visual(visual)
                .build();
    }

    @Test
    void reUpsertWithBlankVisualAttrsPreservesPreviouslyPersistedValues() {
        Allure.parameter("scenario", "blank-visual re-upsert preserves prior values");
        String url = "https://site.com/visual-preserve";
        Product.VisualAttrs visualInicial =
                new Product.VisualAttrs("oversize", "estampado", "capucha", "gris");

        db.upsertProductos(List.of(productoConVisual(url, visualInicial)));

        db.upsertProductos(List.of(productoConVisual(url, Product.VisualAttrs.EMPTY)));

        List<Product> cargados = db.cargarProductos();
        assertThat(cargados).hasSize(1);
        assertThat(cargados.get(0).visual()).isEqualTo(visualInicial);

        Optional<Product> obtenido = db.obtenerProducto(url);
        assertThat(obtenido).isPresent();
        assertThat(obtenido.get().visual()).isEqualTo(visualInicial);
    }

    @Test
    void reUpsertWithNonBlankVisualAttrsRefreshesValues() {
        Allure.parameter("scenario", "non-blank visual re-upsert refreshes values");
        String url = "https://site.com/visual-refresh";
        Product.VisualAttrs visualInicial =
                new Product.VisualAttrs("oversize", "estampado", "capucha", "gris");
        Product.VisualAttrs visualNuevo =
                new Product.VisualAttrs("regular", "liso", "con cuello", "azul");

        db.upsertProductos(List.of(productoConVisual(url, visualInicial)));
        db.upsertProductos(List.of(productoConVisual(url, visualNuevo)));

        List<Product> cargados = db.cargarProductos();
        assertThat(cargados).hasSize(1);
        assertThat(cargados.get(0).visual()).isEqualTo(visualNuevo);
    }

    @Test
    void firstUpsertWithNonBlankVisualAttrsPersistsThem() {
        Allure.parameter("scenario", "first upsert with non-blank visual attrs");
        String url = "https://site.com/visual-first";
        Product.VisualAttrs visual = new Product.VisualAttrs("regular", "liso", "con cuello", "azul");

        db.upsertProductos(List.of(productoConVisual(url, visual)));

        List<Product> cargados = db.cargarProductos();
        assertThat(cargados).hasSize(1);
        assertThat(cargados.get(0).visual()).isEqualTo(visual);
    }
}
