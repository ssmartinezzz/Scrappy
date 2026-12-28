package ar.scraper.db.migration;

import org.junit.jupiter.api.DisplayName;

import java.util.Map;

@DisplayName("V129 — el SQL y el resolver Java coinciden")
class V129HogarAgreementTest extends AbstractSubcategoryBackfillTest {

    @Override
    protected String version() {
        return "V129";
    }

    @Override
    protected String migrationPath() {
        return "/db/migration/V129__subcategoria_iluminacion_mueble.sql";
    }

    @Override
    protected String fixturePath() {
        return "/v129/nombres-iluminacion-mueble.tsv";
    }

    @Override
    protected Muestra muestra() {
        return new Muestra("Velador Honguito E27 1 Luz Verde", "Iluminación", "Velador");
    }

    @Override
    protected Map<String, String> subsCambiadasDespues() {
        return Map.of("Combo Alacena Y Bajo Mesada Madesa Emilly Marrón", "Cocina Modular",
                "Combo Alacena Y Bajo Mesada Madesa Emilly", "Cocina Modular",
                "Mueble Organizador Porta Microondas MCR060 2 Puertas Blanco", "Portahorno");
    }

    @Override
    protected String categoriaAjena() {
        return "Otros";
    }
}
