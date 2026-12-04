package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosIluminacion;

import java.util.function.Consumer;

public final class RasgosIluminacion implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosIluminacion a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.ILUMINACION_WATTS, a.watts(), rasgos);
    }
}
