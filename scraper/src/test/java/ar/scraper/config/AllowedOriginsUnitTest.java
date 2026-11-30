package ar.scraper.config;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AllowedOriginsUnitTest {

    private static AllowedOrigins init(String raw) {
        AllowedOrigins a = new AllowedOrigins();
        ReflectionTestUtils.setField(a, "allowedOrigins", raw);
        a.inicializar();
        return a;
    }

    @Test
    void parsesTrimsAndExposesTheList() {
        AllowedOrigins a = init(" http://a.test , ,http://b.test:5173");
        assertThat(a.comoLista()).containsExactly("http://a.test", "http://b.test:5173");
        assertThat(a.comoArray()).containsExactly("http://a.test", "http://b.test:5173");
    }

    @Test
    void matchesExactlyAndRejectsNull() {
        AllowedOrigins a = init("http://a.test:5173");
        assertThat(a.esPermitido("http://a.test:5173")).isTrue();
        assertThat(a.esPermitido("http://a.test")).isFalse();
        assertThat(a.esPermitido(null)).isFalse();
    }

    @Test
    void initialisationValidates() {
        assertThatThrownBy(() -> init("  ,")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("está vacía");
        assertThatThrownBy(() -> init("http://a.test,*")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no puede ser '*'");
    }

    @Test
    void parseDropsBlankEntriesAndNull() {
        assertThat(AllowedOrigins.parsear(null)).isEmpty();
        assertThat(AllowedOrigins.parsear("a, ,b")).containsExactly("a", "b");
        assertThat(AllowedOrigins.parsear("   ")).isEmpty();
    }

    @Test
    void validateAcceptsAnExactList() {
        AllowedOrigins.validar(List.of("http://a.test"));
    }
}
