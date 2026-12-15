package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

final class TipoSupport {

    private static final RegistroDeResolutoresDeTipo REGISTRO = RegistroDeResolutoresDeTipo.porDefecto();

    private TipoSupport() {
    }

    static Optional<TipoProducto> tipo(String categoria, String nombre) {
        return tipo(categoria, "", nombre);
    }

    static Optional<TipoProducto> tipo(String categoria, String subCategoria, String nombre) {
        return REGISTRO.resolver(Product.builder().sitio("test").nombre(nombre).url("https://t/" + nombre)
                .categoria(categoria).subCategoria(subCategoria).build());
    }

    static String clave(String categoria, String nombre) {
        return clave(categoria, "", nombre);
    }

    static String clave(String categoria, String subCategoria, String nombre) {
        return tipo(categoria, subCategoria, nombre).map(TipoProducto::clave)
                .orElseThrow(() -> new AssertionError("abstained: " + nombre));
    }

    static void mismoTipo(String categoria, String... nombres) {
        assertThat(Stream.of(nombres).map(n -> clave(categoria, n)).distinct().toList())
                .as(String.join(" | ", nombres)).hasSize(1);
    }

    static void tiposDistintos(String categoria, String uno, String otro) {
        assertThat(clave(categoria, uno)).as(uno + " vs " + otro).isNotEqualTo(clave(categoria, otro));
    }

    static void sinTipo(String categoria, String... nombres) {
        for (String nombre : nombres) {
            assertThat(tipo(categoria, nombre)).as(nombre).isEmpty();
        }
    }
}
