package ar.scraper.model.atributos.tecnologia;

public enum Gama {
    BAJA, MEDIA, ALTA, DESCONOCIDA;

    public boolean esConocida() {
        return this != DESCONOCIDA;
    }
}
