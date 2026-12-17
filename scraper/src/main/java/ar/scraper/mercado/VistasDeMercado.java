package ar.scraper.mercado;

import ar.scraper.mercado.Mercado.Descuentos;
import ar.scraper.mercado.Mercado.Fila;
import ar.scraper.mercado.Mercado.TiendaDescuento;
import ar.scraper.mercado.Mercado.Vista;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

final class VistasDeMercado {

    static final String OTROS = "Otros";

    private static final int RUBRO_MIN_COMPARABLES = 500;
    private static final int RUBRO_MIN_PCT_DE_ACTIVOS = 25;
    private static final int CATEGORIA_MIN_COMPARABLES = 300;
    private static final int CATEGORIA_MIN_TIENDAS = 7;
    private static final int CATEGORIA_MIN_COMPARABLES_REDUCIDO = 100;
    private static final int CATEGORIA_MIN_TIENDAS_REDUCIDO = 3;
    private static final int FILAS_MINIMAS_ANTES_DE_REDUCIR = 3;
    private static final int MOVEDORES_POR_LADO = 6;
    private static final int TIENDAS_CON_DESCUENTO = 6;
    private static final int DESCUENTO_MIN_TOTAL = 500;
    private static final int DESCUENTO_MIN_RUBRO = 100;
    private static final int SEMANA_MIN_COMPARABLES_RUBRO = 100;

    private static final Comparator<Fila> POR_CAMBIO_DESCENDENTE =
            Comparator.comparingDouble(Fila::cambioPct).reversed();

    private final Movimientos movimientos;
    private final Map<String, Integer> activos;
    private final List<GrupoDescuento> descuentos;
    private final List<GrupoSemana> semanas;

    VistasDeMercado(Movimientos movimientos, Map<String, Integer> activos, List<GrupoDescuento> descuentos,
                    List<GrupoSemana> semanas) {
        this.movimientos = movimientos;
        this.activos = activos;
        this.descuentos = descuentos;
        this.semanas = semanas;
    }

    boolean rubroElegible(String rubro) {
        GrupoMovimiento g = movimientos.rubro(rubro);
        return g != null
                && g.comparables() >= RUBRO_MIN_COMPARABLES
                && g.comparables() * 100L >= (long) RUBRO_MIN_PCT_DE_ACTIVOS * activos.getOrDefault(rubro, 0);
    }

    Vista total() {
        List<Fila> filas = movimientos.rubros().stream()
                .filter(g -> rubroElegible(g.rubro()))
                .map(VistasDeMercado::fila)
                .sorted(POR_CAMBIO_DESCENDENTE)
                .toList();
        return vista(movimientos.total(), true, filas, movimientos.categorias(), descuentosDe(null), semanasDe(null));
    }

    Vista rubro(String rubro) {
        List<GrupoMovimiento> categorias = movimientos.categoriasDe(rubro);
        return vista(movimientos.rubro(rubro), rubroElegible(rubro), filasDeCategorias(categorias), categorias,
                descuentosDe(rubro), semanasDe(rubro));
    }

    Vista sinHistorial(String rubro) {
        return vista(null, false, List.of(), List.of(), descuentosDe(rubro), semanasDe(rubro));
    }

    private static Vista vista(GrupoMovimiento g, boolean suficiente, List<Fila> filas,
                               List<GrupoMovimiento> categorias, Descuentos descuentos,
                               List<Semana> semanas) {
        if (g == null) {
            return new Vista(false, 0, null, null, null, null, null, null, semanas, List.of(), List.of(), List.of(),
                    descuentos);
        }
        List<GrupoMovimiento> candidatas = categorias.stream()
                .filter(c -> !OTROS.equals(c.categoria()))
                .filter(cumple(CATEGORIA_MIN_COMPARABLES, CATEGORIA_MIN_TIENDAS))
                .toList();
        List<Fila> suben = candidatas.stream().filter(c -> c.cambioPct() > 0).map(VistasDeMercado::fila)
                .sorted(POR_CAMBIO_DESCENDENTE).limit(MOVEDORES_POR_LADO).toList();
        List<Fila> bajan = candidatas.stream().filter(c -> c.cambioPct() < 0).map(VistasDeMercado::fila)
                .sorted(POR_CAMBIO_DESCENDENTE.reversed()).limit(MOVEDORES_POR_LADO).toList();
        double igual = 100.0 - g.subenPct() - g.bajanPct();
        return new Vista(suficiente, g.comparables(), g.cambioPct(), g.subenPct(), g.bajanPct(), igual,
                g.subaTipicaPct(), g.bajaTipicaPct(), semanas, filas, suben, bajan, descuentos);
    }

    private static List<Fila> filasDeCategorias(List<GrupoMovimiento> categorias) {
        List<GrupoMovimiento> sinOtros = categorias.stream().filter(c -> !OTROS.equals(c.categoria())).toList();
        List<GrupoMovimiento> firmes = sinOtros.stream()
                .filter(cumple(CATEGORIA_MIN_COMPARABLES, CATEGORIA_MIN_TIENDAS)).toList();
        List<GrupoMovimiento> elegidas = firmes.size() >= FILAS_MINIMAS_ANTES_DE_REDUCIR
                ? firmes
                : sinOtros.stream()
                        .filter(cumple(CATEGORIA_MIN_COMPARABLES_REDUCIDO, CATEGORIA_MIN_TIENDAS_REDUCIDO)).toList();
        return elegidas.stream().map(VistasDeMercado::fila).sorted(POR_CAMBIO_DESCENDENTE).toList();
    }

    private static Predicate<GrupoMovimiento> cumple(int comparables, int tiendas) {
        return g -> g.comparables() >= comparables && g.tiendas() >= tiendas;
    }

    private static Fila fila(GrupoMovimiento g) {
        String clave = g.categoria() != null ? g.categoria() : g.rubro();
        return new Fila(clave, g.cambioPct(), g.subenPct(), g.comparables(), g.tiendas());
    }

    private List<Semana> semanasDe(String rubro) {
        int minimo = rubro == null ? 0 : SEMANA_MIN_COMPARABLES_RUBRO;
        return semanas.stream()
                .filter(s -> Objects.equals(s.rubro(), rubro) && s.semana().comparables() >= minimo)
                .map(GrupoSemana::semana)
                .sorted(Comparator.comparing(Semana::fin))
                .toList();
    }

    private Descuentos descuentosDe(String rubro) {
        int minimoPorTienda = rubro == null ? DESCUENTO_MIN_TOTAL : DESCUENTO_MIN_RUBRO;
        GrupoDescuento base = descuentos.stream()
                .filter(d -> Objects.equals(d.rubro(), rubro) && d.sitio() == null)
                .findFirst().orElse(null);
        List<TiendaDescuento> tiendas = descuentos.stream()
                .filter(d -> Objects.equals(d.rubro(), rubro) && d.sitio() != null && d.tachados() >= minimoPorTienda)
                .map(d -> new TiendaDescuento(d.sitio(), d.tachados(), d.confirmados(),
                        100.0 * d.confirmados() / d.tachados()))
                .sorted(Comparator.comparingDouble(TiendaDescuento::confirmadosPct).reversed())
                .limit(TIENDAS_CON_DESCUENTO)
                .toList();
        if (base == null) return new Descuentos(0, 0, 0, 0, 0, tiendas);
        return new Descuentos(base.tachados(), base.confirmados(), base.dudosos(),
                base.tachados() - base.confirmados() - base.dudosos(), base.enMinimo(), tiendas);
    }
}
