package ar.scraper.catalog;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogSmallTypesTest {

    @Test
    void protectedFavoritesExceptionCarriesTheCount() {
        FavoritosProtegidosException e = new FavoritosProtegidosException(7);
        assertThat(e.getFavoritosBloqueantes()).isEqualTo(7L);
        assertThat(e.getMessage()).contains("7 producto(s) favorito(s)");
    }

    @Test
    void emptyPromoPortReturnsAnEmptyPage() {
        assertThat(PromoQueryPort.VACIO.buscar("s", "m", 0, 10)).isNotNull();
        assertThat(PromoQueryPort.VACIO.buscar("s", "m", 0, 10).promos()).isEmpty();
        assertThat(PromoQueryPort.VACIO.buscar("s", "m", 0, 10).total()).isZero();
        assertThat(PromoQueryPort.VACIO.paraProductos(List.of())).isEmpty();
    }

    @Test
    void productKeyIsTheFirst16HexOfMd5() {
        assertThat(ProductKey.of("")).isEmpty();
        assertThat(ProductKey.of(null)).isEmpty();
        assertThat(ProductKey.of("abc")).isEqualTo("900150983cd24fb0");
    }
}
