package ar.scraper.model.atributos.calzado;

public enum UsoDeCalzado {
    RUNNING("Running", "Zapatilla Running"),
    ENTRENAMIENTO("Entrenamiento", "Zapatilla Entrenamiento"),
    SKATE("Skate", "Zapatilla Skate"),
    URBANA("Urbana", "Zapatilla Urbana"),
    TREKKING("Trekking", "Zapatilla Trekking"),
    SNEAKER("Sneaker", "Sneaker"),
    DESCONOCIDO("", "Zapatilla");

    private final String etiqueta;
    private final String categoria;

    UsoDeCalzado(String etiqueta, String categoria) {
        this.etiqueta = etiqueta;
        this.categoria = categoria;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public String categoria() {
        return categoria;
    }

    public boolean conocido() {
        return this != DESCONOCIDO;
    }

    public static UsoDeCalzado deCategoria(String categoria) {
        for (UsoDeCalzado u : values()) {
            if (u.conocido() && u.categoria.equals(categoria)) return u;
        }
        return DESCONOCIDO;
    }

    public static UsoDeCalzado deEtiqueta(String etiqueta) {
        for (UsoDeCalzado u : values()) {
            if (u.conocido() && u.etiqueta.equals(etiqueta)) return u;
        }
        return DESCONOCIDO;
    }
}
