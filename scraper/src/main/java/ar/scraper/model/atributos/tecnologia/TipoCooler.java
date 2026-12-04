package ar.scraper.model.atributos.tecnologia;

public enum TipoCooler {
    LIQUIDO, AIRE, DESCONOCIDO;

    public boolean esConocido() {
        return this != DESCONOCIDO;
    }
}
