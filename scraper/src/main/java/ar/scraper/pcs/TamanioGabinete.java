package ar.scraper.pcs;

public enum TamanioGabinete {
    MINI, MID, FULL, DESCONOCIDO;

    public boolean esConocido() {
        return this != DESCONOCIDO;
    }
}
