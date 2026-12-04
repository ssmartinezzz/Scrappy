package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosElectro;

import java.util.function.Consumer;

public final class RasgosElectro implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosElectro a)) return;
        String c = RasgosTipados.categoria(p);
        RasgosTipados.numerico(c, EscalasDeRasgos.ELECTRO_WATTS, a.watts(), rasgos);
        RasgosTipados.numerico(c, EscalasDeRasgos.ELECTRO_LITROS, a.litros(), rasgos);
    }
}
