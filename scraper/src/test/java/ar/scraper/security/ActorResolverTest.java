package ar.scraper.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ActorResolverTest {

    private final ActorResolver resolver = new ActorResolver();

    @Test
    void currentIsNeverNull() {
        assertThat(resolver.current()).isNotNull();
    }

    @Test
    void currentIsNeverBlank() {
        assertThat(resolver.current()).isNotBlank();
    }

    @Test
    void currentIsTheLocalConstantToday() {
        assertThat(resolver.current()).isEqualTo("local");
    }
}
