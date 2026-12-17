package ar.scraper.mercado;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Movimientos {

    private final GrupoMovimiento total;
    private final Map<String, GrupoMovimiento> porRubro = new HashMap<>();
    private final List<GrupoMovimiento> porCategoria = new ArrayList<>();
    private final Map<String, List<GrupoMovimiento>> porRubroYCategoria = new HashMap<>();

    private Movimientos(List<GrupoMovimiento> grupos) {
        GrupoMovimiento general = null;
        for (GrupoMovimiento g : grupos) {
            if (g.rubro() == null && g.categoria() == null) {
                general = g;
            } else if (g.categoria() == null) {
                porRubro.put(g.rubro(), g);
            } else if (g.rubro() == null) {
                porCategoria.add(g);
            } else {
                porRubroYCategoria.computeIfAbsent(g.rubro(), r -> new ArrayList<>()).add(g);
            }
        }
        this.total = general;
    }

    static Movimientos de(List<GrupoMovimiento> grupos) {
        return new Movimientos(grupos);
    }

    GrupoMovimiento total() {
        return total;
    }

    GrupoMovimiento rubro(String rubro) {
        return porRubro.get(rubro);
    }

    List<GrupoMovimiento> categorias() {
        return porCategoria;
    }

    List<GrupoMovimiento> categoriasDe(String rubro) {
        return porRubroYCategoria.getOrDefault(rubro, List.of());
    }

    List<GrupoMovimiento> rubros() {
        return List.copyOf(porRubro.values());
    }
}
