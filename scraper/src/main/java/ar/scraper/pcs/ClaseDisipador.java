package ar.scraper.pcs;

public enum ClaseDisipador {
    DOBLE_TORRE, TORRE, DESCONOCIDA;

    public boolean esConocida() {
        return this != DESCONOCIDA;
    }
}
