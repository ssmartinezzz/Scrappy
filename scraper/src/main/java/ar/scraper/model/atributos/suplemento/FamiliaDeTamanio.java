package ar.scraper.model.atributos.suplemento;

public enum FamiliaDeTamanio {
    MASA, VOLUMEN, CONTEO, DESCONOCIDA;

    public boolean conocida() {
        return this != DESCONOCIDA;
    }
}
