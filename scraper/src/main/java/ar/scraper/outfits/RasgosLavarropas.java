package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosLavarropas;

import java.util.function.Consumer;

public final class RasgosLavarropas implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosLavarropas a)) return;
        RasgosTipados.numerico(RasgosTipados.categoria(p), EscalasDeRasgos.LAVARROPAS_KG, a.cargaKg(), rasgos);
    }
}
