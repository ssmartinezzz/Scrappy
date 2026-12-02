package ar.scraper.pcs;

public enum TipoAlmacenamiento {
    NVME, SSD, HDD, DESCONOCIDO;

    public boolean esConocido() {
        return this != DESCONOCIDO;
    }
}
