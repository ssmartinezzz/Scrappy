package ar.scraper.pcs;

public enum Gama {
    BAJA, MEDIA, ALTA, DESCONOCIDA;

    public boolean esConocida() {
        return this != DESCONOCIDA;
    }
}
