package ar.scraper.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LogSafeBoundaryTest {

    @Test
    void exactlyTheLimitIsKeptWhole() {
        String s = "a".repeat(120);
        assertThat(LogSafe.of(s)).isEqualTo(s);
    }

    @Test
    void oneOverTheLimitIsCutWithAnEllipsis() {
        assertThat(LogSafe.of("a".repeat(121))).isEqualTo("a".repeat(120) + "…");
    }

    @Test
    void theSpaceCharacterAndDelAreTheBoundariesOfTheControlRange() {
        assertThat(LogSafe.of(" ")).isEqualTo(" ");
        assertThat(LogSafe.of("\u001f")).isEqualTo("␢");
        assertThat(LogSafe.of("\u007f")).isEqualTo("␢");
        assertThat(LogSafe.of("~")).isEqualTo("~");
    }
}
