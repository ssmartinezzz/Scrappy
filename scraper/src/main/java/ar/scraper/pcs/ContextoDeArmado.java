package ar.scraper.pcs;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosTecnologia;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.Certificacion;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ContextoDeArmado {

    private final TechSpecs motherSpecs;
    private final String motherDdr;
    private final int wattsMin;
    private final Gama gamaPedida;
    private final Certificacion certificacionMinima;
    private final PreferenciasDeArmado preferencias;
    private final Set<String> socketsConCpuElegible;
    private final Map<String, TechSpecs> mejorCpuPorSocket;
    private final boolean sinPresupuesto;
    private final Function<Product, TechSpecs> lectorDeSpecs;

    public static ContextoDeArmado inicial(int wattsMin) {
        return inicial(wattsMin, null, Certificacion.NINGUNA, PreferenciasDeArmado.NINGUNA);
    }

    public static ContextoDeArmado inicial(int wattsMin, Gama gamaPedida, Certificacion certificacionMinima) {
        return inicial(wattsMin, gamaPedida, certificacionMinima, PreferenciasDeArmado.NINGUNA);
    }

    public static ContextoDeArmado inicial(int wattsMin, Gama gamaPedida, Certificacion certificacionMinima,
            PreferenciasDeArmado preferencias) {
        return inicial(wattsMin, gamaPedida, certificacionMinima, preferencias, Set.of());
    }

    public static ContextoDeArmado inicial(int wattsMin, Gama gamaPedida, Certificacion certificacionMinima,
            PreferenciasDeArmado preferencias, Set<String> socketsConCpuElegible) {
        return inicial(wattsMin, gamaPedida, certificacionMinima, preferencias, socketsConCpuElegible, false);
    }

    public static ContextoDeArmado inicial(int wattsMin, Gama gamaPedida, Certificacion certificacionMinima,
            PreferenciasDeArmado preferencias, Set<String> socketsConCpuElegible, boolean sinPresupuesto) {
        return inicial(wattsMin, gamaPedida, certificacionMinima, preferencias, socketsConCpuElegible,
                sinPresupuesto, memoPorArmado());
    }

    public static ContextoDeArmado inicial(int wattsMin, Gama gamaPedida, Certificacion certificacionMinima,
            PreferenciasDeArmado preferencias, Set<String> socketsConCpuElegible, boolean sinPresupuesto,
            Function<Product, TechSpecs> lectorDeSpecs) {
        return new ContextoDeArmado(TechSpecs.EMPTY, "", wattsMin, gamaPedida, certificacionMinima, preferencias,
                socketsConCpuElegible, Map.of(), sinPresupuesto, lectorDeSpecs);
    }

    private static Function<Product, TechSpecs> memoPorArmado() {
        Map<Product, TechSpecs> memo = new IdentityHashMap<>();
        return p -> memo.computeIfAbsent(p, EspecificacionesDeProducto::de);
    }

    public ContextoDeArmado conMother(TechSpecs motherSpecs) {
        return new ContextoDeArmado(motherSpecs, derivarMotherDdr(motherSpecs), wattsMin, gamaPedida,
                certificacionMinima, preferencias, socketsConCpuElegible, mejorCpuPorSocket, sinPresupuesto,
                lectorDeSpecs);
    }

    public ContextoDeArmado conSocketsConCpuElegible(Set<String> sockets) {
        return new ContextoDeArmado(motherSpecs, motherDdr, wattsMin, gamaPedida,
                certificacionMinima, preferencias, sockets, mejorCpuPorSocket, sinPresupuesto, lectorDeSpecs);
    }

    public ContextoDeArmado conMejorCpuPorSocket(Map<String, TechSpecs> mejorCpu) {
        return new ContextoDeArmado(motherSpecs, motherDdr, wattsMin, gamaPedida,
                certificacionMinima, preferencias, socketsConCpuElegible, Map.copyOf(mejorCpu), sinPresupuesto,
                lectorDeSpecs);
    }

    public ContextoDeArmado conSinPresupuesto(boolean sinPresupuesto) {
        return new ContextoDeArmado(motherSpecs, motherDdr, wattsMin, gamaPedida,
                certificacionMinima, preferencias, socketsConCpuElegible, mejorCpuPorSocket, sinPresupuesto,
                lectorDeSpecs);
    }

    public TechSpecs specsDe(Product producto) {
        return lectorDeSpecs.apply(producto);
    }

    public TechSpecs motherSpecs() {
        return motherSpecs;
    }

    public String motherDdr() {
        return motherDdr;
    }

    public int wattsMin() {
        return wattsMin;
    }

    public Gama gamaPedida() {
        return gamaPedida;
    }

    public Certificacion certificacionMinima() {
        return certificacionMinima;
    }

    public PreferenciasDeArmado preferencias() {
        return preferencias;
    }

    public Set<String> socketsConCpuElegible() {
        return socketsConCpuElegible;
    }

    public Map<String, TechSpecs> mejorCpuPorSocket() {
        return mejorCpuPorSocket;
    }

    public boolean sinPresupuesto() {
        return sinPresupuesto;
    }

    public static String derivarMotherDdr(TechSpecs mother) {
        if (!mother.ddr().isEmpty()) return mother.ddr();
        return switch (mother.socket()) {
            case "AM5", "LGA1851" -> "DDR5";
            case "AM4", "LGA1200" -> "DDR4";
            default -> "";
        };
    }
}
