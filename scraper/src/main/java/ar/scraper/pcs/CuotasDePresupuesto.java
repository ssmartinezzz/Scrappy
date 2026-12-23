package ar.scraper.pcs;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class CuotasDePresupuesto {

    private static final Map<String, Double> SHARES_GAMING = Map.of(
            "mother", 0.12,
            "cpu", 0.20,
            "cooler", 0.06,
            "ram", 0.10,
            "gabinete", 0.06,
            "fuente", 0.10,
            "gpu", 0.30,
            "almacenamiento", 0.12);

    private static final Map<String, Double> SHARES_HOMELAB = Map.of(
            "mother", 0.12,
            "cpu", 0.18,
            "ram", 0.18,
            "gabinete", 0.06,
            "fuente", 0.08,
            "sistema", 0.08,
            "datos", 0.20,
            "gpu", 0.20);

    private final Map<String, Double> normalizadas;
    private final Map<String, Double> shares;
    private final double media;
    private final double total;

    public static CuotasDePresupuesto para(List<SlotDeArmado> slots) {
        return para(slots, Uso.GAMING);
    }

    public static CuotasDePresupuesto para(List<SlotDeArmado> slots, Uso uso) {
        Map<String, Double> shares = uso == Uso.HOMELAB ? SHARES_HOMELAB : SHARES_GAMING;
        double media = shares.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double total = slots.stream().mapToDouble(s -> shares.getOrDefault(s.nombre(), media)).sum();
        if (total <= 0) return new CuotasDePresupuesto(Map.of(), shares, media, 1);
        return new CuotasDePresupuesto(slots.stream().collect(java.util.stream.Collectors.toMap(
                SlotDeArmado::nombre, s -> shares.getOrDefault(s.nombre(), media) / total, (a, b) -> a)),
                shares, media, total);
    }

    public CuotasDePresupuesto agregando(String slot, Set<String> resueltos) {
        double nueva = shares.getOrDefault(slot, SHARES_GAMING.getOrDefault(slot, media)) / total;
        double libre = normalizadas.entrySet().stream()
                .filter(e -> !resueltos.contains(e.getKey())).mapToDouble(Map.Entry::getValue).sum();
        double factor = libre / (libre + nueva);
        Map<String, Double> repartidas = new HashMap<>(normalizadas);
        repartidas.replaceAll((nombre, cuota) -> resueltos.contains(nombre) ? cuota : cuota * factor);
        repartidas.put(slot, nueva * factor);
        return new CuotasDePresupuesto(repartidas, shares, media, total);
    }

    public CuotasDePresupuesto conFijados(Map<String, Double> precios, double presupuesto) {
        if (precios.isEmpty() || presupuesto <= 0) return this;
        double libre = normalizadas.entrySet().stream()
                .filter(e -> !precios.containsKey(e.getKey())).mapToDouble(Map.Entry::getValue).sum();
        double gastado = precios.values().stream().mapToDouble(Double::doubleValue).sum() / presupuesto;
        double factor = libre > 0 ? Math.max(0, 1 - gastado) / libre : 0;
        Map<String, Double> repartidas = new HashMap<>(normalizadas);
        repartidas.replaceAll((nombre, cuota) -> precios.containsKey(nombre)
                ? precios.get(nombre) / presupuesto : cuota * factor);
        return new CuotasDePresupuesto(repartidas, shares, media, total);
    }

    public double cuota(String slot, double presupuesto) {
        return normalizadas.getOrDefault(slot, 0.0) * presupuesto;
    }
}
