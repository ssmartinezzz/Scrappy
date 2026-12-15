package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("RegistroDeResolutoresDeTipo — one resolver per category, a new family only adds a class")
class RegistroDeResolutoresDeTipoTest {

    private static final String RAM = "RAM";

    private static ResolutorDeTipo fijo(String categoria, String clave) {
        return new ResolutorDeTipo() {
            @Override
            public Set<String> categorias() {
                return Set.of(categoria);
            }

            @Override
            public Optional<TipoProducto> resolver(Product p) {
                return Optional.of(new TipoProducto(categoria, null, null, clave, clave));
            }
        };
    }

    private static Product producto(String categoria) {
        return Product.builder().sitio("Sitio").nombre("Algo").url("https://t/x").categoria(categoria).build();
    }

    @Test
    @DisplayName("two resolvers for the same category are rejected at construction")
    void rejectsDuplicates() {
        assertThatThrownBy(() -> new RegistroDeResolutoresDeTipo(List.of(fijo(RAM, "a"), fijo(RAM, "b"))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining(RAM);
    }

    @Test
    @DisplayName("a resolver without categories is rejected")
    void rejectsEmpty() {
        ResolutorDeTipo vacio = new ResolutorDeTipo() {
            @Override
            public Set<String> categorias() {
                return Set.of();
            }

            @Override
            public Optional<TipoProducto> resolver(Product p) {
                return Optional.empty();
            }
        };
        assertThatThrownBy(() -> new RegistroDeResolutoresDeTipo(List.of(vacio)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("the registry routes by category and answers empty for a category nobody resolves")
    void routesByCategory() {
        RegistroDeResolutoresDeTipo registro = new RegistroDeResolutoresDeTipo(List.of(fijo(RAM, "a"), fijo("GPU", "b")));

        assertThat(registro.resolver(producto(RAM))).map(TipoProducto::clave).contains("a");
        assertThat(registro.resolver(producto("GPU"))).map(TipoProducto::clave).contains("b");
        assertThat(registro.resolver(producto("Remera"))).isEmpty();
        assertThat(registro.categorias()).containsExactlyInAnyOrder(RAM, "GPU");
    }

    @Test
    @DisplayName("the default registry builds: no category is claimed twice")
    void defaultRegistryBuilds() {
        assertThat(RegistroDeResolutoresDeTipo.porDefecto().categorias()).contains("Almacenamiento", RAM, "GPU", "CPU");
    }

    @Test
    @DisplayName("TipoProducto requires category, key and label, and trims blanks to null")
    void tipoProductoValidates() {
        assertThatThrownBy(() -> new TipoProducto(RAM, null, null, " ", "etiqueta")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TipoProducto(RAM, null, null, "clave", null)).isInstanceOf(IllegalArgumentException.class);
        TipoProducto tipo = new TipoProducto(RAM, " ", " modelo ", "clave", "etiqueta");
        assertThat(tipo.marca()).isNull();
        assertThat(tipo.modelo()).isEqualTo("modelo");
        assertThat(tipo.identidad()).isEqualTo("RAM/clave");
    }
}
