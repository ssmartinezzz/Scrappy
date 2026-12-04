package ar.scraper.catalog;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ReposicionDeAtributos — backfills products without an attribute row in batches until none are left")
class ReposicionDeAtributosTest {

    private static final ExtractorDeAtributos EXTRACTOR = new ExtractorDeAtributos() {
        @Override public Set<String> categorias() { return Set.of("Fuente"); }
        @Override public Atributos extraer(Product p) { return new AtributosFuente(500, Certificacion.NINGUNA); }
    };

    private static final class PortEnMemoria implements AtributosPort {
        final List<Product> pendientes = new ArrayList<>();
        final List<AtributosDeProducto> guardadas = new ArrayList<>();
        int consultas;
        boolean rechazaTodo;

        @Override
        public int guardar(List<AtributosDeProducto> atributos) {
            if (rechazaTodo) return 0;
            guardadas.addAll(atributos);
            Set<String> urls = new java.util.HashSet<>();
            atributos.forEach(a -> urls.add(a.url()));
            pendientes.removeIf(p -> urls.contains(p.url()));
            return atributos.size();
        }

        @Override
        public List<Product> productosSinAtributos(int limite) {
            consultas++;
            return pendientes.stream().limit(limite).toList();
        }
    }

    private static Product producto(int i) {
        return Product.builder().sitio("S").nombre("Fuente " + i).precio(1).url("https://t/" + i)
                .categoria("Fuente").build();
    }

    @Test
    @DisplayName("nothing missing costs exactly one query and writes nothing")
    void nadaFaltante() {
        PortEnMemoria port = new PortEnMemoria();

        int repuestos = new ReposicionDeAtributos(port, new RegistroDeExtractoresDeAtributos(List.of(EXTRACTOR)))
                .reponer();

        assertThat(repuestos).isZero();
        assertThat(port.consultas).isEqualTo(1);
        assertThat(port.guardadas).isEmpty();
    }

    @Test
    @DisplayName("missing products are extracted and saved in batches until the query comes back empty")
    void reponeEnLotes() {
        PortEnMemoria port = new PortEnMemoria();
        for (int i = 0; i < 5; i++) port.pendientes.add(producto(i));

        int repuestos = new ReposicionDeAtributos(port, new RegistroDeExtractoresDeAtributos(List.of(EXTRACTOR)), 2)
                .reponer();

        assertThat(repuestos).isEqualTo(5);
        assertThat(port.guardadas).extracting(AtributosPort.AtributosDeProducto::url)
                .containsExactly("https://t/0", "https://t/1", "https://t/2", "https://t/3", "https://t/4");
        assertThat(port.consultas).isEqualTo(4);
    }

    @Test
    @DisplayName("a batch that cannot be saved stops the loop instead of spinning on the same rows")
    void sinProgresoCorta() {
        PortEnMemoria port = new PortEnMemoria();
        port.pendientes.add(producto(1));
        port.rechazaTodo = true;

        int repuestos = new ReposicionDeAtributos(port, new RegistroDeExtractoresDeAtributos(List.of(EXTRACTOR)))
                .reponer();

        assertThat(repuestos).isZero();
        assertThat(port.consultas).isEqualTo(1);
    }
}
