package ar.scraper.pages;

import ar.scraper.model.Product;
import ar.scraper.model.SitioCategoriaNodo;
import com.microsoft.playwright.Page;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmpretiendaPageTest {

    private static final String SITIO = "Tazas Rayuela";
    private static final String DOMINIO = "https://tazasrayuela.com.ar";
    private static final String CONFIG_JSON = """
            {"cdn":"https://d22fxaf9t8d39k.cloudfront.net/","categorias":[
              {"idCategorias":3997007,"c_nombre":"Mates de calabaza","c_link_full":"/mates-de-calabaza","c_padre":null},
              {"idCategorias":3997016,"c_nombre":"Termos","c_link_full":"/termos","c_padre":null},
              {"idCategorias":2466300,"c_nombre":"Tazones","c_link_full":"/termos/tazones","c_padre":3997016}
            ]}
            """;
    private static final EmpretiendaPage.Configuracion CONFIG = EmpretiendaPage.parseConfiguracion(CONFIG_JSON);

    private static String variante(int cantidad, int ilimitado, double precio) {
        return "{\"s_cantidad\":" + cantidad + ",\"s_ilimitado\":" + ilimitado
                + ",\"s_precio\":" + precio + ",\"s_oferta\":0,\"s_precio_oferta\":0}";
    }

    private static String producto(String stock) {
        return """
                {"idProductos":30194622,"p_nombre":"Torpedo Roma cuero crudo","p_precio":77000,
                 "p_link":"torpedo-roma-cuero-crudo","p_oferta":0,"p_precio_oferta":0,
                 "p_desactivado":0,"Categorias_idCategorias":3997007,
                 "imagenes":[{"i_link":"f9e6cd55d5244d5dfb87c476717eb15293aae9c872806b5e75f4e3ddcfcfc70796527.jpg"}],
                 "stock":[%s]}
                """.formatted(stock);
    }

    private static List<Product> parse(String... productos) {
        String json = "{\"status\":200,\"data\":[" + String.join(",", productos) + "]}";
        return EmpretiendaPage.parseListado(json, SITIO, DOMINIO, CONFIG, 0, 5_000_000).productos();
    }

    private static String listadoCompleto(int primerId) {
        String data = IntStream.range(primerId, primerId + 12)
                .mapToObj(id -> producto(variante(1, 0, 77000))
                        .replace("30194622", Integer.toString(id))
                        .replace("Torpedo Roma cuero crudo", "Producto " + id)
                        .replace("torpedo-roma-cuero-crudo", "producto-" + id))
                .collect(Collectors.joining(","));
        return "{\"status\":200,\"data\":[" + data + "]}";
    }

    private static EmpretiendaPage scraper(Page browser) {
        return new EmpretiendaPage(browser, 1000, SITIO, DOMINIO + "/productos/", 0, 5_000_000);
    }

    @Test
    void mapeaProductoAgotadoConUrlCategoriaPrecioEImagen() {
        assertThat(parse(producto(variante(0, 0, 77000)))).singleElement().satisfies(p -> {
            assertThat(p.nombre()).isEqualTo("Torpedo Roma cuero crudo");
            assertThat(p.precio()).isEqualTo(77000);
            assertThat(p.precioOriginal()).isNull();
            assertThat(p.url()).isEqualTo(DOMINIO + "/mates-de-calabaza/torpedo-roma-cuero-crudo");
            assertThat(p.imagenUrl()).isEqualTo("https://d22fxaf9t8d39k.cloudfront.net/f9e6cd55d5244d5dfb87c476717eb15293aae9c872806b5e75f4e3ddcfcfc70796527.jpg");
            assertThat(p.categoria()).isEqualTo("Mates de calabaza");
            assertThat(p.enStock()).isFalse();
        });
    }

    @Test
    void cantidadPositivaMarcaStock() {
        assertThat(parse(producto(variante(1, 0, 77000)))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isTrue());
    }

    @Test
    void stockIlimitadoMarcaStockAunqueCantidadSeaCero() {
        assertThat(parse(producto(variante(0, 1, 9500)))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isTrue());
    }

    @Test
    void unaVarianteDisponibleBastaAunqueOtraEsteAgotada() {
        String stock = variante(0, 0, 72500) + "," + variante(2, 0, 72500);
        assertThat(parse(producto(stock))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isTrue());
    }

    @Test
    void todasLasVariantesAgotadasMarcanSinStock() {
        String stock = variante(0, 0, 20000) + "," + variante(0, 0, 20000) + "," + variante(0, 0, 20000);
        assertThat(parse(producto(stock))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isFalse());
    }

    @Test
    void stockVacioOIncompletoQuedaDesconocido() {
        assertThat(parse(producto(""))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isNull());
        assertThat(parse(producto("{\"s_precio\":77000,\"s_oferta\":0}"))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isNull());
        assertThat(parse(producto(variante(0, 0, 77000) + ",{\"s_precio\":77000}"))).singleElement()
                .satisfies(p -> assertThat(p.enStock()).isNull());
    }

    @Test
    void precioSaleDeLaVarianteDisponibleMasBarata() {
        String stock = variante(2, 0, 45000) + "," + variante(1, 0, 42500);
        assertThat(parse(producto(stock))).singleElement().satisfies(p -> {
            assertThat(p.precio()).isEqualTo(42500);
            assertThat(p.enStock()).isTrue();
        });
    }

    @Test
    void varianteAgotadaMasBarataNoDefineElPrecio() {
        String stock = variante(0, 0, 39000) + "," + variante(3, 0, 49900);
        assertThat(parse(producto(stock))).singleElement().satisfies(p -> {
            assertThat(p.precio()).isEqualTo(49900);
            assertThat(p.enStock()).isTrue();
        });
    }

    @Test
    void ofertaUsaPrecioPromocionalYConservaElOriginal() {
        String oferta = variante(1, 0, 95000).replace("\"s_oferta\":0,\"s_precio_oferta\":0",
                "\"s_oferta\":1,\"s_precio_oferta\":85000");
        assertThat(parse(producto(oferta))).singleElement().satisfies(p -> {
            assertThat(p.precio()).isEqualTo(85000);
            assertThat(p.precioOriginal()).isEqualTo(95000);
        });
    }

    @Test
    void productoSinVariantesUsaPrecioBaseYStockDesconocido() {
        String sinStock = producto("")
                .replace("\"p_oferta\":0,\"p_precio_oferta\":0", "\"p_oferta\":1,\"p_precio_oferta\":65000");
        assertThat(parse(sinStock)).singleElement().satisfies(p -> {
            assertThat(p.precio()).isEqualTo(65000);
            assertThat(p.precioOriginal()).isEqualTo(77000);
            assertThat(p.enStock()).isNull();
        });
    }

    @Test
    void payloadDeSesionExpiradaFallaEnVezDeDevolverVacio() {
        assertThatThrownBy(() -> EmpretiendaPage.parseListado(
                "{\"status\":401,\"data\":[]}", SITIO, DOMINIO, CONFIG, 0, 5_000_000))
                .isInstanceOf(EmpretiendaPayloadException.class)
                .hasMessageContaining("401");
    }

    @Test
    void productoConCategoriaDesconocidaSeSalteaSinPerderElRestoDeLaPagina() {
        String sinCategoria = producto(variante(1, 0, 77000)).replace("3997007", "9999999")
                .replace("Torpedo Roma cuero crudo", "Mate oculto");
        EmpretiendaPage.Listado listado = EmpretiendaPage.parseListado(
                "{\"status\":200,\"data\":[" + sinCategoria + "," + producto(variante(1, 0, 77000)) + "]}",
                SITIO, DOMINIO, CONFIG, 0, 5_000_000);

        assertThat(listado.productos()).extracting(Product::nombre).containsExactly("Torpedo Roma cuero crudo");
        assertThat(listado.sinCategoria()).containsExactly("Mate oculto");
        assertThat(listado.crudos()).isEqualTo(2);
    }

    @Test
    void categoriaDesconocidaEnLaPrimeraPaginaNoCortaLasSiguientes() {
        Page browser = mock(Page.class);
        when(browser.evaluate(anyString())).thenReturn(CONFIG_JSON);
        when(browser.evaluate(anyString(), any())).thenAnswer(inv -> {
            int pagina = inv.getArgument(1, Integer.class);
            if (pagina == 0) return listadoCompleto(0).replaceFirst("3997007", "9999999");
            return pagina == 1 ? listadoCompleto(12) : "{\"status\":200,\"data\":[]}";
        });
        EmpretiendaPage pagina = scraper(browser);

        assertThat(pagina.scrapeAll()).hasSize(23);
        assertThat(pagina.truncamiento()).isNull();
    }

    @Test
    void corridaSinNingunaCategoriaConocidaFallaEnVezDeDevolverVacio() {
        Page browser = mock(Page.class);
        when(browser.evaluate(anyString())).thenReturn(CONFIG_JSON);
        when(browser.evaluate(anyString(), any())).thenReturn(
                "{\"status\":200,\"data\":[" + producto(variante(1, 0, 77000)).replace("3997007", "9999999") + "]}");
        EmpretiendaPage pagina = scraper(browser);

        assertThatThrownBy(pagina::scrapeAll).isInstanceOf(EmpretiendaPayloadException.class);
    }

    @Test
    void catalogoVacioEnLaPrimeraPaginaFalla() {
        Page browser = mock(Page.class);
        when(browser.evaluate(anyString())).thenReturn(CONFIG_JSON);
        when(browser.evaluate(anyString(), any())).thenReturn("{\"status\":200,\"data\":[]}");
        EmpretiendaPage pagina = scraper(browser);

        assertThatThrownBy(pagina::scrapeAll).isInstanceOf(EmpretiendaPayloadException.class);
    }

    @Test
    void exponeElArbolDeLaTiendaYEnlazaCadaProductoConSuHoja() {
        Page browser = mock(Page.class);
        when(browser.evaluate(anyString())).thenReturn(CONFIG_JSON);
        when(browser.evaluate(anyString(), any())).thenReturn(
                "{\"status\":200,\"data\":[" + producto(variante(1, 0, 77000)) + "]}");
        EmpretiendaPage pagina = scraper(browser);

        assertThat(pagina.scrapeAll()).singleElement()
                .satisfies(p -> assertThat(p.sitioCategoriaOrigenId()).isEqualTo(3997007));
        assertThat(pagina.arbolDeCategorias()).containsExactly(
                new SitioCategoriaNodo(3997007, null, "Mates de calabaza", false),
                new SitioCategoriaNodo(3997016, null, "Termos", false),
                new SitioCategoriaNodo(2466300, 3997016, "Tazones", false));
    }

    @Test
    void ultimaPaginaParcialConservaSuCantidadCruda() {
        EmpretiendaPage.Listado listado = EmpretiendaPage.parseListado(
                "{\"status\":200,\"data\":[" + producto(variante(1, 0, 77000)) + "]}",
                SITIO, DOMINIO, CONFIG, 0, 5_000_000);
        assertThat(listado.crudos()).isEqualTo(1);
        assertThat(listado.productos()).hasSize(1);
    }

    @Test
    void paginaRepetidaCortaYMarcaTruncamiento() {
        Page browser = mock(Page.class);
        when(browser.evaluate(anyString())).thenReturn(CONFIG_JSON);
        when(browser.evaluate(anyString(), any())).thenReturn(listadoCompleto(0));
        EmpretiendaPage pagina = scraper(browser);

        assertThat(pagina.scrapeAll()).hasSize(12);
        assertThat(pagina.truncamiento()).contains("p2").contains("repetida");
        verify(browser, times(2)).evaluate(anyString(), any());
    }

    @Test
    void limiteDePaginasMarcaTruncamiento() {
        Page browser = mock(Page.class);
        when(browser.evaluate(anyString())).thenReturn(CONFIG_JSON);
        when(browser.evaluate(anyString(), any()))
                .thenAnswer(inv -> listadoCompleto(12 * inv.getArgument(1, Integer.class)));
        EmpretiendaPage pagina = scraper(browser);

        assertThat(pagina.scrapeAll()).hasSize(720);
        assertThat(pagina.truncamiento()).contains("p60").contains("límite");
        verify(browser, times(60)).evaluate(anyString(), any());
    }
}
