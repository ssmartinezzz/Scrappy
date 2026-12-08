package ar.scraper.catalog;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("IndexadorDeAtributos — persists what the aggregator already extracted, never parses")
class IndexadorDeAtributosTest {

    private AtributosPort port;
    private IndexadorDeAtributos indexador;

    @BeforeEach
    void setUp() {
        port = mock(AtributosPort.class);
        indexador = new IndexadorDeAtributos(port);
    }

    private static Product producto(String url, boolean conAtributos) {
        Product.ProductBuilder b = Product.builder().sitio("S").nombre("Fuente 750W").precio(1).url(url)
                .categoria("Fuente").rubro("tecnologia");
        if (conAtributos) b.atributos(new AtributosFuente(750, Certificacion.GOLD));
        return b.build();
    }

    @Test
    @DisplayName("products without attributes still reach the port, so rows of a family they left are cleaned")
    void sinAtributosLlegaAlPort() {
        indexador.indexar(List.of(producto("https://t/a", false)));

        verify(port).guardar(List.of(new AtributosPort.AtributosDeProducto("https://t/a", SinAtributos.INSTANCIA)));
    }

    @Test
    @DisplayName("a product with a blank url is skipped")
    void sinUrlSeSalta() {
        indexador.indexar(List.of(producto("", true), producto(null, true)));

        verify(port, never()).guardar(anyList());
    }

    @Test
    @DisplayName("the attributes reach the port exactly as the product carries them")
    void llegaTalCual() {
        when(port.guardar(anyList())).thenReturn(1);
        Product p = producto("https://t/fuente", true);

        int escritas = indexador.indexar(List.of(p, producto("https://t/otro", false)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<AtributosPort.AtributosDeProducto>> lote = ArgumentCaptor.forClass(List.class);
        verify(port).guardar(lote.capture());
        assertThat(escritas).isEqualTo(1);
        assertThat(lote.getValue()).containsExactly(
                new AtributosPort.AtributosDeProducto("https://t/fuente", p.atributos()),
                new AtributosPort.AtributosDeProducto("https://t/otro", SinAtributos.INSTANCIA));
    }
}
