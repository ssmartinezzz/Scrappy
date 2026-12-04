package ar.scraper.catalog;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CatalogCursorTest {

    private static String enc(String raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void admitsOnlyPriceOrders() {
        assertThat(CatalogCursor.admite("precio_asc")).isTrue();
        assertThat(CatalogCursor.admite("precio_desc")).isTrue();
        assertThat(CatalogCursor.admite("nombre")).isFalse();
        assertThat(CatalogCursor.admite(null)).isFalse();
    }

    @Test
    void encodesAsBase64UrlOfRankPipePrecioPipeUrl() {
        assertThat(new CatalogCursor(1, 1234.5, "https://x.test/a").codificar())
                .isEqualTo(enc("1|1234.5|https://x.test/a"));
    }

    @Test
    void twoPartConstructorIsRankZero() {
        assertThat(new CatalogCursor(5d, "u")).isEqualTo(new CatalogCursor(0, 5d, "u"));
    }

    @Test
    void roundTripsTheRank() {
        CatalogCursor c = new CatalogCursor(1, 99.0, "https://x.test/a|b|c");
        assertThat(CatalogCursor.decodificar(c.codificar())).isEqualTo(c);
    }

    @Test
    void aLegacyTwoPartCursorDecodesAsRankZero() {
        assertThat(CatalogCursor.decodificar(enc("1234.5|https://x.test/a")))
                .isEqualTo(new CatalogCursor(0, 1234.5, "https://x.test/a"));
        assertThat(CatalogCursor.decodificar(enc("99.0|https://x.test/a|b")))
                .isEqualTo(new CatalogCursor(0, 99.0, "https://x.test/a|b"));
    }

    @Test
    void roundTripsAndOnlyTheFirstPipeSplits() {
        CatalogCursor c = new CatalogCursor(99.0, "https://x.test/a|b?c=d|e");
        assertThat(CatalogCursor.decodificar(c.codificar())).isEqualTo(c);
    }

    @Test
    void acceptsAOneCharacterPriceAndUrl() {
        assertThat(CatalogCursor.decodificar(enc("7|u"))).isEqualTo(new CatalogCursor(7d, "u"));
    }

    @Test
    void rejectsMalformedCursors() {
        for (String raw : new String[] {"nopipe", "|url", "12|", "NaN|u", "Infinity|u", "-Infinity|u"}) {
            assertThatThrownBy(() -> CatalogCursor.decodificar(enc(raw)))
                    .as(raw).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void rejectsANonNumericPrice() {
        assertThatThrownBy(() -> CatalogCursor.decodificar(enc("abc|u")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
