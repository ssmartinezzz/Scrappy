package ar.scraper.model.atributos.tecnologia;

public enum TipoAlmacenamiento {
    NVME, SSD, HDD, DESCONOCIDO;

    public boolean esConocido() {
        return this != DESCONOCIDO;
    }
}
