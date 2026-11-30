package ar.scraper.catalog;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogFilterTest {

    private static CatalogFilter filled() {
        return new CatalogFilter(List.of("M"), "mujer", List.of("Remera"), "q0", "sitio0", List.of("nike"), "badge0",
                "seg0", "rubro0", true, false, 1d, 2d, List.of("sub"), "fit0", "est0", "esc0", "rojo",
                List.of("Gorra"), "running", Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void todoHasNoFilterSet() {
        assertThat(CatalogFilter.todo()).isEqualTo(new CatalogFilter(null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null));
    }

    @Test
    void legacyConstructorLeavesStockFilterOff() {
        CatalogFilter f = new CatalogFilter(null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, "x");
        assertThat(f.excluirSinStockDesde()).isNull();
        assertThat(f.deporte()).isEqualTo("x");
    }

    @Test
    void eachWitherChangesOnlyItsField() {
        CatalogFilter base = filled();
        assertThat(base.conTalles(List.of("L"))).isEqualTo(copy(base, "talles", List.of("L")));
        assertThat(base.conMarcas(List.of("adidas"))).isEqualTo(copy(base, "marcas", List.of("adidas")));
        assertThat(base.conBadge("b")).isEqualTo(copy(base, "badge", "b"));
        assertThat(base.conGenero("hombre")).isEqualTo(copy(base, "genero", "hombre"));
        assertThat(base.conCategorias(List.of("Short"))).isEqualTo(copy(base, "categorias", List.of("Short")));
        assertThat(base.conQ("zap")).isEqualTo(copy(base, "q", "zap"));
        assertThat(base.conPack(true)).isEqualTo(copy(base, "pack", true));
        assertThat(base.conExcluirCategorias(List.of("X"))).isEqualTo(copy(base, "excluirCategorias", List.of("X")));
        assertThat(base.conDeporte("tenis")).isEqualTo(copy(base, "deporte", "tenis"));
        Instant corte = Instant.parse("2026-02-02T00:00:00Z");
        assertThat(base.conExcluirSinStock(corte)).isEqualTo(copy(base, "excluirSinStockDesde", corte));
        CatalogFilter rango = base.conRangoPrecio(5d, 9d);
        assertThat(rango.precioMin()).isEqualTo(5d);
        assertThat(rango.precioMax()).isEqualTo(9d);
        assertThat(rango.q()).isEqualTo("q0");
    }

    /** Rebuilds the filter field by field so a wither that drops or swaps another field is caught. */
    private static CatalogFilter copy(CatalogFilter f, String field, Object value) {
        return new CatalogFilter(
                v(f.talles(), "talles", field, value), v(f.genero(), "genero", field, value),
                v(f.categorias(), "categorias", field, value), v(f.q(), "q", field, value), f.sitio(),
                v(f.marcas(), "marcas", field, value), v(f.badge(), "badge", field, value), f.segment(), f.rubro(),
                f.gymrat(), v(f.pack(), "pack", field, value), f.precioMin(), f.precioMax(), f.subCategorias(),
                f.fit(), f.estampado(), f.escote(), f.colorDominante(),
                v(f.excluirCategorias(), "excluirCategorias", field, value), v(f.deporte(), "deporte", field, value),
                v(f.excluirSinStockDesde(), "excluirSinStockDesde", field, value));
    }

    @SuppressWarnings("unchecked")
    private static <T> T v(T current, String name, String field, Object value) {
        return name.equals(field) ? (T) value : current;
    }
}
