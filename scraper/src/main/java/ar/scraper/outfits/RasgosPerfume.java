package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosPerfume;

import java.util.function.Consumer;

public final class RasgosPerfume implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosPerfume a)) return;
        String c = RasgosTipados.categoria(p);
        RasgosTipados.enumerado(c, "concentracion", a.concentracion(), rasgos);
        RasgosTipados.numerico(c, EscalasDeRasgos.PERFUME_ML, a.volumenMl(), rasgos);
    }
}
