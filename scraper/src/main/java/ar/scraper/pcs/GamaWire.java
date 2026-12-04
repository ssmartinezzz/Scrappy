package ar.scraper.pcs;

import ar.scraper.aggregator.text.AccentStripper;
import org.apache.commons.lang3.StringUtils;
import ar.scraper.model.atributos.tecnologia.Gama;

public final class GamaWire {

    private GamaWire() {}

    public static Gama parse(String valorWire) {
        if (StringUtils.isBlank(valorWire)) return null;
        String normalizado = AccentStripper.strip(valorWire.trim().toLowerCase());
        return switch (normalizado) {
            case "economica" -> Gama.BAJA;
            case "media" -> Gama.MEDIA;
            case "alta" -> Gama.ALTA;
            default -> throw new IllegalArgumentException("gama inválida: " + valorWire);
        };
    }

    public static String wire(Gama gama) {
        return switch (gama) {
            case BAJA -> "economica";
            case MEDIA -> "media";
            case ALTA -> "alta";
            case DESCONOCIDA -> throw new IllegalArgumentException(
                    "Gama.DESCONOCIDA es un centinela de abstención, nunca un valor de borde");
        };
    }
}
