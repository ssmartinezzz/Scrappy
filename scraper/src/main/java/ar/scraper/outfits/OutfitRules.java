package ar.scraper.outfits;

import ar.scraper.model.Product;

import java.util.Map;
import org.apache.commons.lang3.StringUtils;

final class OutfitRules {

    private OutfitRules() {}

    static final double PRICE_BAND_PCT = 0.30;

    static final double ML_SCORE_NEUTRO = 50.0;
    static final double ML_FACTOR_MIN   = 0.5;
    static final double ML_FACTOR_MAX   = 2.5;

    static final double FEEDBACK_BOOST_STEP = 1.0;
    static final int    FEEDBACK_BOOST_CAP  = 3;

    static final double PENALIZACION_MARCA_REPETIDA = 0.7;

    static double mlFactor(double baseMlScore) {
        return Math.clamp(baseMlScore / ML_SCORE_NEUTRO, ML_FACTOR_MIN, ML_FACTOR_MAX);
    }

    static double boostFactor(Product p, Map<String, Integer> boostLikeCount) {
        if (boostLikeCount == null || boostLikeCount.isEmpty()) return 1.0;
        int likes = boostLikeCount.getOrDefault(OutfitService.FeedbackModel.keyOf(p), 0);
        return 1.0 + Math.min(likes, FEEDBACK_BOOST_CAP) * FEEDBACK_BOOST_STEP;
    }

    static double cercaniaDePrecio(double precio, double centro, double mitadBanda) {
        if (!Double.isFinite(centro) || !Double.isFinite(mitadBanda) || mitadBanda <= 0) return 1.0;
        return 1.0 / (1.0 + Math.abs(precio - centro) / mitadBanda);
    }

    static double diversidadDeMarca(Product candidato, Map<String, Product> elegidos) {
        if (candidato == null || elegidos == null || elegidos.isEmpty()) return 1.0;
        String marca = candidato.marca() != null ? candidato.marca().trim() : "";
        if (marca.isEmpty()) return 1.0;

        double factor = 1.0;
        for (Product elegido : elegidos.values()) {
            if (elegido == null || elegido == candidato) continue;
            String otra = elegido.marca() != null ? elegido.marca().trim() : "";
            if (!otra.isEmpty() && otra.equalsIgnoreCase(marca)) {
                factor *= PENALIZACION_MARCA_REPETIDA;
            }
        }
        return factor;
    }

    static boolean generoElegible(Product p, String generoSolicitado) {
        if (!EligibilityPolicy.elegible(p)) return false;
        String g = p.genero() != null ? p.genero().trim() : "";
        if (g.isEmpty()) return true;
        if ("unisex".equalsIgnoreCase(g)) return true;
        if (StringUtils.isBlank(generoSolicitado)) return true;
        if ("unisex".equalsIgnoreCase(generoSolicitado)) return true;
        return g.equalsIgnoreCase(generoSolicitado);
    }

    static boolean pasaEstiloGate(Product p, String slot, String estilo) {
        boolean esRopaGateada = slot.startsWith(OutfitService.SLOT_TORSO)
                || OutfitService.SLOT_PIERNAS.equals(slot);
        if (!esRopaGateada) return true;
        if ("casual".equalsIgnoreCase(estilo)) return !p.gymrat();
        return p.gymrat();
    }

    static OutfitService.SlotPick toSlotPick(String slot, Product p) {
        String img = StringUtils.defaultString(p.imagenUrl());
        if (img.startsWith("//")) img = "https:" + img;
        return new OutfitService.SlotPick(
                slot,
                StringUtils.defaultString(p.sitio()),
                StringUtils.defaultString(p.nombre()),
                p.precio(),
                StringUtils.defaultString(p.url()),
                img,
                StringUtils.defaultString(p.categoria()),
                StringUtils.defaultString(p.marca()));
    }
}
