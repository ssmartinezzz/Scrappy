package ar.scraper.web.dto;

import ar.scraper.mercado.Mercado;
import ar.scraper.mercado.Percentiles;
import ar.scraper.mercado.PrecioDeCategoria;
import ar.scraper.mercado.Rango;
import ar.scraper.mercado.Semana;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

public final class MercadoDtos {

    private MercadoDtos() {}

    public record Precios(@JsonProperty("p10") double p10, @JsonProperty("p25") double p25,
                          @JsonProperty("p50") double p50, @JsonProperty("p75") double p75,
                          @JsonProperty("p90") double p90) {

        static Precios de(Percentiles p) {
            return new Precios(p.p10(), p.p25(), p.p50(), p.p75(), p.p90());
        }
    }

    public record Dolar(@JsonProperty("actual") double actual, @JsonProperty("anterior") double anterior,
                        @JsonProperty("variacionPct") double variacionPct, @JsonProperty("fecha") String fecha,
                        @JsonProperty("fechaAnterior") String fechaAnterior) {

        static Dolar de(Mercado.Dolar d) {
            return d == null ? null
                    : new Dolar(d.actual(), d.anterior(), d.variacionPct(), d.fecha().toString(),
                            d.fechaAnterior().toString());
        }
    }

    public record Inflacion(@JsonProperty("mensualPct") double mensualPct, @JsonProperty("fecha") String fecha) {

        static Inflacion de(Mercado.Inflacion i) {
            return i == null ? null : new Inflacion(i.mensualPct(), i.fecha().toString());
        }
    }

    public record SemanaDto(@JsonProperty("fin") String fin, @JsonProperty("comparables") int comparables,
                            @JsonProperty("subenPct") double subenPct, @JsonProperty("bajanPct") double bajanPct) {

        static SemanaDto de(Semana s) {
            return new SemanaDto(s.fin().toString(), s.comparables(), s.subenPct(), s.bajanPct());
        }
    }

    public record RangoDto(@JsonProperty("categoria") String categoria, @JsonProperty("rubro") String rubro,
                           @JsonProperty("productos") int productos, @JsonProperty("tiendas") int tiendas,
                           @JsonProperty("precios") Precios precios) {

        static RangoDto de(Rango r) {
            return new RangoDto(r.categoria(), r.rubro(), r.productos(), r.tiendas(), Precios.de(r.precios()));
        }
    }

    public record Fila(@JsonProperty("clave") String clave, @JsonProperty("cambioPct") double cambioPct,
                       @JsonProperty("subenPct") double subenPct, @JsonProperty("comparables") int comparables,
                       @JsonProperty("tiendas") int tiendas) {

        static Fila de(Mercado.Fila f) {
            return new Fila(f.clave(), f.cambioPct(), f.subenPct(), f.comparables(), f.tiendas());
        }
    }

    public record Tienda(@JsonProperty("sitio") String sitio, @JsonProperty("tachados") int tachados,
                         @JsonProperty("confirmados") int confirmados,
                         @JsonProperty("confirmadosPct") double confirmadosPct) {

        static Tienda de(Mercado.TiendaDescuento t) {
            return new Tienda(t.sitio(), t.tachados(), t.confirmados(), t.confirmadosPct());
        }
    }

    public record Descuentos(@JsonProperty("tachados") int tachados, @JsonProperty("confirmados") int confirmados,
                             @JsonProperty("dudosos") int dudosos, @JsonProperty("sinConfirmar") int sinConfirmar,
                             @JsonProperty("enMinimo") int enMinimo, @JsonProperty("tiendas") List<Tienda> tiendas) {

        static Descuentos de(Mercado.Descuentos d) {
            return new Descuentos(d.tachados(), d.confirmados(), d.dudosos(), d.sinConfirmar(), d.enMinimo(),
                    lista(d.tiendas(), Tienda::de));
        }
    }

    public record Vista(@JsonProperty("historialSuficiente") boolean historialSuficiente,
                        @JsonProperty("comparables") int comparables, @JsonProperty("cambioPct") Double cambioPct,
                        @JsonProperty("subenPct") Double subenPct, @JsonProperty("bajanPct") Double bajanPct,
                        @JsonProperty("igualPct") Double igualPct, @JsonProperty("subaTipicaPct") Double subaTipicaPct,
                        @JsonProperty("bajaTipicaPct") Double bajaTipicaPct, @JsonProperty("semanas") List<SemanaDto> semanas,
                        @JsonProperty("filas") List<Fila> filas,
                        @JsonProperty("masSuben") List<Fila> masSuben, @JsonProperty("masBajan") List<Fila> masBajan,
                        @JsonProperty("descuentos") Descuentos descuentos) {

        static Vista de(Mercado.Vista v) {
            return new Vista(v.historialSuficiente(), v.comparables(), v.cambioPct(), v.subenPct(), v.bajanPct(),
                    v.igualPct(), v.subaTipicaPct(), v.bajaTipicaPct(), lista(v.semanas(), SemanaDto::de),
                    lista(v.filas(), Fila::de),
                    lista(v.masSuben(), Fila::de), lista(v.masBajan(), Fila::de), Descuentos.de(v.descuentos()));
        }
    }

    public record MercadoDto(@JsonProperty("dias") int dias, @JsonProperty("generado") String generado,
                             @JsonProperty("precios") String precios,
                             @JsonProperty("historialSuficiente") boolean historialSuficiente,
                             @JsonProperty("dolar") Dolar dolar, @JsonProperty("inflacion") Inflacion inflacion,
                             @JsonProperty("rangos") List<RangoDto> rangos,
                             @JsonProperty("rubrosSinHistorial") List<String> rubrosSinHistorial,
                             @JsonProperty("total") Vista total, @JsonProperty("rubros") Map<String, Vista> rubros) {

        public static MercadoDto de(Mercado m) {
            Map<String, Vista> rubros = new TreeMap<>();
            m.rubros().forEach((clave, vista) -> rubros.put(clave, Vista.de(vista)));
            return new MercadoDto(m.dias(), m.generado().toString(), m.precios().toString(), m.historialSuficiente(),
                    Dolar.de(m.dolar()), Inflacion.de(m.inflacion()),
                    lista(m.rangos(), RangoDto::de), m.rubrosSinHistorial(), Vista.de(m.total()), rubros);
        }
    }

    public record PrecioDto(@JsonProperty("categoria") String categoria, @JsonProperty("precio") double precio,
                            @JsonProperty("productos") int productos, @JsonProperty("tiendas") int tiendas,
                            @JsonProperty("masCarosPct") double masCarosPct,
                            @JsonProperty("precios") Precios precios) {

        public static PrecioDto de(PrecioDeCategoria p, double precio) {
            return new PrecioDto(p.categoria(), precio, p.productos(), p.tiendas(), p.masCarosPct(),
                    Precios.de(p.precios()));
        }
    }

    private static <T, R> List<R> lista(List<T> origen, Function<T, R> mapa) {
        return origen.stream().map(mapa).toList();
    }
}
