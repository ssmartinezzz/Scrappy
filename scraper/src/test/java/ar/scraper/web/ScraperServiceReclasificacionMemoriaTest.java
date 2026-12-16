package ar.scraper.web;

import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.config.ScraperConfig;
import ar.scraper.db.DatabaseService;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Scraper Orchestration")
@Story("Reclasificación en memoria")
@DisplayName("ScraperService — patch del catálogo en memoria tras reclasificar")
class ScraperServiceReclasificacionMemoriaTest {

    private static final String URL = "https://site.com/epic-shirt";

    private Product producto(String url, String categoria, String marca,
                             String genero, String subCategoria) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Epic Shirt")
                .precio(1000)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("")
                .categoria(categoria)
                .genero(genero)
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .subCategoria(subCategoria)
                .visual(null)
                .build();
    }

    private ScraperService serviceCon(Product... productos) {
        return serviceCon(Mockito.mock(ar.scraper.catalog.ProductPort.class), productos);
    }

    private ScraperService serviceCon(ar.scraper.catalog.ProductPort port, Product... productos) {
        ScraperConfig config = Mockito.mock(ScraperConfig.class);
        ResultAggregator aggregator = Mockito.mock(ResultAggregator.class);
        DatabaseService db = Mockito.mock(DatabaseService.class);
        ScraperService service = new ScraperService(config, aggregator,
                Mockito.mock(ar.scraper.scrape.ScrapeRunPort.class),
                Mockito.mock(ar.scraper.classification.SitiosPort.class),
                Mockito.mock(ar.scraper.ml.MlOutputPort.class),
                Mockito.mock(ar.scraper.classification.SiteRegistry.class),
                port,
                Mockito.mock(ar.scraper.catalog.IndexadorDeAtributos.class));
        List<Product> lista = List.of(productos);
        service.setLastResultParaTest(new AggregatedResult(
                lista, java.util.Map.of("Sitio", lista.size()), java.util.Map.of(),
                ResultAggregator.calcularFacets(lista), 1000, 1000));
        return service;
    }

    @Test
    @DisplayName("reemplaza la clasificación del producto reclasificado")
    void patchesTheReclassifiedProduct() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento", "indumentaria");

        Product patched = service.getLastResult().productos().get(0);
        assertThat(patched.categoria()).isEqualTo("Remera");
        assertThat(patched.marca()).isEqualTo("Monkyforce");
        assertThat(patched.genero()).isEqualTo("hombre");
        assertThat(patched.subCategoria()).isEqualTo("Entrenamiento");
    }

    @Test
    @DisplayName("the patched product resolves its entity when the reload finds nothing")
    void elParcheResuelveElTipo() {
        Product viejo = producto(URL, "Camisa", "Genérica", "unisex", "Casual").toBuilder()
                .nombre("Mouse Logitech M280 Wireless Black").rubro("tecnologia").build();
        ScraperService service = serviceCon(viejo);

        service.actualizarProductoEnMemoria(URL, "Mouse", "Logitech", "", "", "tecnologia");

        Product parcheado = service.getLastResult().productos().get(0);
        assertThat(parcheado.tipo()).isNotNull();
        assertThat(parcheado.tipo().identidad()).isEqualTo("Mouse/logitech|m280|inalambrico|");
    }

    @Test
    @DisplayName("takes the row reloaded from the database, so the segment the trigger recomputed reaches memory")
    void takesTheReloadedRow() {
        var port = Mockito.mock(ar.scraper.catalog.ProductPort.class);
        Product viejo = producto(URL, "Camisa", "Genérica", "unisex", "Casual").toBuilder()
                .segmento(new ar.scraper.model.SegmentoRef("camisa", "Camisa", "", List.of())).build();
        Product recargado = producto(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento").toBuilder()
                .segmento(new ar.scraper.model.SegmentoRef("remera/entrenamiento", "Remera · Entrenamiento", "",
                        List.of())).build();
        Mockito.when(port.cargarProductosPorUrl(List.of(URL))).thenReturn(List.of(recargado));
        ScraperService service = serviceCon(port, viejo);

        service.actualizarProductoEnMemoria(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento", "indumentaria");

        assertThat(service.getLastResult().productos().get(0).segmento().slug()).isEqualTo("remera/entrenamiento");
        assertThat(service.getLastResult().productos().get(0).categoria()).isEqualTo("Remera");
    }

    @Test
    @DisplayName("keeps the patched fields when the reload finds nothing or fails")
    void fallsBackToThePatchWhenTheReloadFails() {
        var port = Mockito.mock(ar.scraper.catalog.ProductPort.class);
        Mockito.when(port.cargarProductosPorUrl(List.of(URL))).thenThrow(new IllegalStateException("db down"));
        ScraperService service = serviceCon(port, producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento", "indumentaria");

        assertThat(service.getLastResult().productos().get(0).categoria()).isEqualTo("Remera");
    }

    @Test
    @DisplayName("preserva los campos que la reclasificación no toca")
    void preservesUntouchedFields() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento", "indumentaria");

        Product patched = service.getLastResult().productos().get(0);
        assertThat(patched.nombre()).isEqualTo("Epic Shirt");
        assertThat(patched.precio()).isEqualTo(1000);
        assertThat(patched.url()).isEqualTo(URL);
        assertThat(patched.talles()).containsExactly("M");
        assertThat(patched.cantidadUnidades()).isEqualTo(1);
    }

    @Test
    @DisplayName("no toca los demás productos del catálogo")
    void leavesOtherProductsAlone() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"),
                producto("https://site.com/otro", "Pantalón", "Otra", "mujer", "Cargo"));

        service.actualizarProductoEnMemoria(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento", "indumentaria");

        List<Product> productos = service.getLastResult().productos();
        assertThat(productos).hasSize(2);
        Product intacto = productos.stream()
                .filter(p -> "https://site.com/otro".equals(p.url()))
                .findFirst().orElseThrow();
        assertThat(intacto.categoria()).isEqualTo("Pantalón");
        assertThat(intacto.marca()).isEqualTo("Otra");
    }

    @Test
    @DisplayName("es un no-op si no hay catálogo cargado o la url es nula")
    void isNoOpWithoutCatalogOrUrl() {
        ScraperConfig config = Mockito.mock(ScraperConfig.class);
        ResultAggregator aggregator = Mockito.mock(ResultAggregator.class);
        DatabaseService db = Mockito.mock(DatabaseService.class);
        ScraperService sinCatalogo = new ScraperService(config, aggregator,
                Mockito.mock(ar.scraper.scrape.ScrapeRunPort.class),
                Mockito.mock(ar.scraper.classification.SitiosPort.class),
                Mockito.mock(ar.scraper.ml.MlOutputPort.class),
                Mockito.mock(ar.scraper.classification.SiteRegistry.class),
                Mockito.mock(ar.scraper.catalog.ProductPort.class),
                Mockito.mock(ar.scraper.catalog.IndexadorDeAtributos.class));

        sinCatalogo.actualizarProductoEnMemoria(URL, "Remera", "M", "hombre", "Entrenamiento", "indumentaria");
        assertThat(sinCatalogo.getLastResult()).isNull();

        ScraperService conCatalogo = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));
        conCatalogo.actualizarProductoEnMemoria(null, "Remera", "M", "hombre", "Entrenamiento", "indumentaria");
        assertThat(conCatalogo.getLastResult().productos().get(0).categoria()).isEqualTo("Camisa");
    }

    @Test
    @DisplayName("recalcula las facetas para que los contadores del filtro no mientan")
    void recomputesFacetsSoFilterCountsStayHonest() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Remera", "Monkyforce", "hombre", "Entrenamiento", "indumentaria");

        assertThat(service.getLastResult().facets().categorias()).containsKey("Remera");
        assertThat(service.getLastResult().facets().categorias()).doesNotContainKey("Camisa");
    }

    @Test
    @DisplayName("un valor en blanco no borra el dato que ya estaba")
    void blankValuesDoNotWipeExistingData() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Remera", "", null, "  ", "");

        Product patched = service.getLastResult().productos().get(0);
        assertThat(patched.categoria()).isEqualTo("Remera");
        assertThat(patched.marca()).isEqualTo("Genérica");
        assertThat(patched.genero()).isEqualTo("unisex");
        assertThat(patched.subCategoria()).isEqualTo("Casual");
        assertThat(patched.rubro()).isEqualTo("indumentaria");
    }

    @Test
    @DisplayName("manual-classification-lock: patches rubro too, fixing the pre-existing stale-rubro bug")
    void patchesRubroToo() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Buzo", "Adidas", "mujer", "urbano", "indumentaria");

        Product patched = service.getLastResult().productos().get(0);
        assertThat(patched.rubro()).isEqualTo("indumentaria");
    }

    @Test
    @DisplayName("manual-classification-lock: a non-blank rubro actually overrides the prior one")
    void patchesRubroWhenItActuallyChanges() {
        ScraperService service = serviceCon(
                producto(URL, "Camisa", "Genérica", "unisex", "Casual"));

        service.actualizarProductoEnMemoria(URL, "Zapatilla", "Nike", "hombre", "running", "tecnologia");

        Product patched = service.getLastResult().productos().get(0);
        assertThat(patched.rubro()).isEqualTo("tecnologia");
    }
}
