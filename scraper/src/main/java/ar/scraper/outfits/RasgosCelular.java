package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCelular;

import java.util.function.Consumer;

public final class RasgosCelular implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosCelular a)) return;
        String c = RasgosTipados.categoria(p);
        RasgosTipados.numerico(c, EscalasDeRasgos.CELULAR_ALMACENAMIENTO, a.almacenamientoGb(), rasgos);
        RasgosTipados.numerico(c, EscalasDeRasgos.CELULAR_RAM, a.ramGb(), rasgos);
        RasgosTipados.numerico(c, EscalasDeRasgos.CELULAR_PULGADAS, a.pulgadas(), rasgos);
    }
}
