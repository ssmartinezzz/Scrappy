package ar.scraper.catalog;

import ar.scraper.catalog.ArbolDeSegmentos.Nodo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ArbolDeSegmentos — roll-up of direct counts into subtree counts")
class ArbolDeSegmentosTest {

    private static final List<Nodo> NODOS = List.of(
            new Nodo(1, null, "gpu", "GPU"),
            new Nodo(2, 1, "gpu/rtx", "GPU · RTX"),
            new Nodo(3, 2, "gpu/rtx/8gb", "8 GB"),
            new Nodo(4, 2, "gpu/rtx/16gb", "16 GB"),
            new Nodo(5, null, "ram", "RAM"),
            new Nodo(6, 5, "ram/ddr5", "DDR5"));

    @Test
    @DisplayName("a node counts its own products plus those of every descendant")
    void parentsAccumulateDescendants() {
        List<SegmentoFaceta> arbol = ArbolDeSegmentos.armar(NODOS, Map.of(3, 4L, 4, 7L, 2, 1L));

        assertThat(arbol).extracting(SegmentoFaceta::slug, SegmentoFaceta::n).containsExactly(
                org.assertj.core.api.Assertions.tuple("gpu", 12L),
                org.assertj.core.api.Assertions.tuple("gpu/rtx", 12L),
                org.assertj.core.api.Assertions.tuple("gpu/rtx/16gb", 7L),
                org.assertj.core.api.Assertions.tuple("gpu/rtx/8gb", 4L));
    }

    @Test
    @DisplayName("nodes without products are left out and siblings come biggest first, parent before children")
    void emptyNodesOutAndSiblingsBySize() {
        List<SegmentoFaceta> arbol = ArbolDeSegmentos.armar(NODOS, Map.of(3, 1L, 6, 5L));

        assertThat(arbol).extracting(SegmentoFaceta::slug)
                .containsExactly("ram", "ram/ddr5", "gpu", "gpu/rtx", "gpu/rtx/8gb");
        assertThat(arbol).extracting(SegmentoFaceta::padre).containsExactly(null, "ram", null, "gpu", "gpu/rtx");
    }

    @Test
    @DisplayName("no products, no tree")
    void noProductsNoTree() {
        assertThat(ArbolDeSegmentos.armar(NODOS, Map.of())).isEmpty();
    }

    @Test
    @DisplayName("a count for an unknown node is ignored")
    void unknownNodeIgnored() {
        assertThat(ArbolDeSegmentos.armar(NODOS, Map.of(99, 3L))).isEmpty();
    }
}
