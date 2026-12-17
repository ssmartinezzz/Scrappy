package ar.scraper.mercado;

import ar.scraper.indices.Indice;
import ar.scraper.indices.IndiceService;
import ar.scraper.indices.PuntoIndice;
import ar.scraper.indices.ResumenIndice;
import ar.scraper.mercado.Mercado.Dolar;
import ar.scraper.mercado.Mercado.Inflacion;
import ar.scraper.mercado.Mercado.Vista;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

@RequiredArgsConstructor
public class MercadoService {

    public static final int PERIODO_CORTO = 7;
    public static final int PERIODO_LARGO = 30;
    public static final List<Integer> PERIODOS = List.of(PERIODO_CORTO, PERIODO_LARGO);

    private static final Logger LOG = LoggerFactory.getLogger(MercadoService.class);

    private final MercadoPort port;
    private final IndiceService indices;

    private final AtomicBoolean enCurso = new AtomicBoolean();
    private final AtomicBoolean pendiente = new AtomicBoolean();
    private volatile Map<Integer, Mercado> vigentes = Map.of();

    public Optional<Mercado> vigente(int dias) {
        return Optional.ofNullable(vigentes.get(dias));
    }

    public Optional<PrecioDeCategoria> precioDeCategoria(String categoria, double precio) {
        return port.precioDeCategoria(categoria, precio);
    }

    public void refrescar() {
        pendiente.set(true);
        while (pendiente.get() && enCurso.compareAndSet(false, true)) {
            try {
                while (pendiente.getAndSet(false)) {
                    reconstruir();
                }
            } finally {
                enCurso.set(false);
            }
        }
    }

    private void reconstruir() {
        long inicio = System.nanoTime();
        try {
            vigentes = construir();
            LOG.info("[MERCADO] foto lista en {} ms", (System.nanoTime() - inicio) / 1_000_000);
        } catch (RuntimeException e) {
            LOG.warn("[MERCADO] no se pudo actualizar, se conserva la foto anterior: {}", e.getMessage());
        }
    }

    private Map<Integer, Mercado> construir() {
        Optional<LocalDate> ultima = port.ultimaFechaDePrecios();
        Optional<LocalDate> primera = port.primeraFechaDePrecios();
        if (ultima.isEmpty() || primera.isEmpty()) return Map.of();
        LocalDate hoy = ultima.get();
        Compartido compartido = new Compartido(hoy, Instant.now(), ChronoUnit.DAYS.between(primera.get(), hoy),
                port.semanas(hoy), port.rangos(),
                port.activosPorRubro().stream()
                        .collect(Collectors.toMap(ActivosDeRubro::rubro, ActivosDeRubro::activos, Integer::sum,
                                TreeMap::new)),
                port.descuentos());

        Map<Integer, Mercado> nuevas = new TreeMap<>();
        for (int dias : PERIODOS) {
            nuevas.put(dias, mercado(dias, compartido));
        }
        return Map.copyOf(nuevas);
    }

    private Mercado mercado(int dias, Compartido c) {
        boolean suficiente = c.diasDeHistorial() >= dias;
        Movimientos movimientos = Movimientos.de(suficiente ? port.movimiento(c.hoy(), dias) : List.of());
        VistasDeMercado vistas = new VistasDeMercado(movimientos, c.activos(), c.descuentos(), c.semanas());
        Map<String, Vista> porRubro = new TreeMap<>();
        List<String> sinHistorial = new ArrayList<>();
        for (String rubro : c.activos().keySet()) {
            porRubro.put(rubro, suficiente ? vistas.rubro(rubro) : vistas.sinHistorial(rubro));
            if (!suficiente || !vistas.rubroElegible(rubro)) sinHistorial.add(rubro);
        }
        Vista total = suficiente ? vistas.total() : vistas.sinHistorial(null);
        return new Mercado(dias, c.generado(), c.hoy(), suficiente, dolar(c.hoy(), dias), inflacion(dias),
                c.rangos(), List.copyOf(sinHistorial), total, porRubro);
    }

    private Dolar dolar(LocalDate hoy, int dias) {
        Optional<PuntoIndice> ahora = indices.valorEn(Indice.USD_OFICIAL, hoy);
        Optional<PuntoIndice> antes = indices.valorEn(Indice.USD_OFICIAL, hoy.minusDays(dias));
        if (ahora.isEmpty() || antes.isEmpty()) return null;
        PuntoIndice a = ahora.get();
        PuntoIndice b = antes.get();
        return new Dolar(a.valor(), b.valor(), (a.valor() / b.valor() - 1.0) * 100.0, a.fecha(), b.fecha());
    }

    private Inflacion inflacion(int dias) {
        if (dias != PERIODO_LARGO) return null;
        ResumenIndice resumen = indices.resumen(Indice.IPC);
        if (resumen.variacionMensual() == null || resumen.ultimaFecha() == null) return null;
        return new Inflacion(resumen.variacionMensual(), resumen.ultimaFecha());
    }

    private record Compartido(LocalDate hoy, Instant generado, long diasDeHistorial, List<GrupoSemana> semanas,
                              List<Rango> rangos, Map<String, Integer> activos, List<GrupoDescuento> descuentos) {}
}
