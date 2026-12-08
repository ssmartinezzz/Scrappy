package ar.scraper.model.atributos.belleza;

public enum Concentracion {
    EXTRACTO("Extracto"),
    EAU_DE_PARFUM("Eau de Parfum"),
    EAU_DE_TOILETTE("Eau de Toilette"),
    COLONIA("Colonia"),
    BODY_SPLASH("Body Splash"),
    DESCONOCIDA("");

    private final String etiqueta;

    Concentracion(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public boolean conocida() {
        return this != DESCONOCIDA;
    }

    public static Concentracion deEtiqueta(String etiqueta) {
        for (Concentracion c : values()) {
            if (c.conocida() && c.etiqueta.equals(etiqueta)) return c;
        }
        return DESCONOCIDA;
    }
}
