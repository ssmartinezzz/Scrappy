package ar.scraper.pcs;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record PcBuild(
        List<PcPick> picks, List<String> sinStock, List<String> sinCompatible,
        double presupuesto, double totalEstimado, Map<String, String> mensajes,
        Map<String, ReferenciaDeRendimiento> referencias, Optional<CambioMasBarato> cambioMasBarato) {

    public PcBuild(List<PcPick> picks, List<String> sinStock, List<String> sinCompatible,
            double presupuesto, double totalEstimado, Map<String, String> mensajes,
            Map<String, ReferenciaDeRendimiento> referencias) {
        this(picks, sinStock, sinCompatible, presupuesto, totalEstimado, mensajes, referencias, Optional.empty());
    }

    public PcBuild(List<PcPick> picks, List<String> sinStock, List<String> sinCompatible,
            double presupuesto, double totalEstimado, Map<String, String> mensajes) {
        this(picks, sinStock, sinCompatible, presupuesto, totalEstimado, mensajes, Map.of());
    }

    public PcBuild(List<PcPick> picks, List<String> sinStock, List<String> sinCompatible,
            double presupuesto, double totalEstimado) {
        this(picks, sinStock, sinCompatible, presupuesto, totalEstimado, Map.of());
    }

    public double excedente() {
        return presupuesto > 0 ? Math.max(0, totalEstimado - presupuesto) : 0;
    }
}
