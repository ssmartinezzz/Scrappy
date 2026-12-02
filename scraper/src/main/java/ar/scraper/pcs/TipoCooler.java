package ar.scraper.pcs;

public enum TipoCooler {
    LIQUIDO, AIRE, DESCONOCIDO;

    public boolean esConocido() {
        return this != DESCONOCIDO;
    }
}
