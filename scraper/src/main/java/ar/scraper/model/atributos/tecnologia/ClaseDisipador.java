package ar.scraper.model.atributos.tecnologia;

public enum ClaseDisipador {
    DOBLE_TORRE, TORRE, DESCONOCIDA;

    public boolean esConocida() {
        return this != DESCONOCIDA;
    }
}
