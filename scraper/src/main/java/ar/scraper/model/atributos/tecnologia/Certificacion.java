package ar.scraper.model.atributos.tecnologia;

public enum Certificacion {
    NINGUNA, WHITE, BRONZE, SILVER, GOLD, PLATINUM, TITANIUM;

    public boolean alcanza(Certificacion minimo) {
        return this.ordinal() >= minimo.ordinal();
    }
}
