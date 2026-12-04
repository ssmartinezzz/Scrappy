package ar.scraper.model.atributos.tecnologia;

public enum TamanioGabinete {
    MINI, MID, FULL, DESCONOCIDO;

    public boolean esConocido() {
        return this != DESCONOCIDO;
    }
}
