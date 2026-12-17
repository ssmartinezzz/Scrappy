package ar.scraper.mercado;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record Mercado(
        int dias,
        Instant generado,
        LocalDate precios,
        boolean historialSuficiente,
        Dolar dolar,
        Inflacion inflacion,
        List<Rango> rangos,
        List<String> rubrosSinHistorial,
        Vista total,
        Map<String, Vista> rubros
) {

    public record Dolar(double actual, double anterior, double variacionPct, LocalDate fecha, LocalDate fechaAnterior) {}

    public record Inflacion(double mensualPct, LocalDate fecha) {}

    public record Fila(String clave, double cambioPct, double subenPct, int comparables, int tiendas) {}

    public record TiendaDescuento(String sitio, int tachados, int confirmados, double confirmadosPct) {}

    public record Descuentos(int tachados, int confirmados, int dudosos, int sinConfirmar, int enMinimo,
                             List<TiendaDescuento> tiendas) {}

    public record Vista(
            boolean historialSuficiente,
            int comparables,
            Double cambioPct,
            Double subenPct,
            Double bajanPct,
            Double igualPct,
            Double subaTipicaPct,
            Double bajaTipicaPct,
            List<Semana> semanas,
            List<Fila> filas,
            List<Fila> masSuben,
            List<Fila> masBajan,
            Descuentos descuentos
    ) {}
}
