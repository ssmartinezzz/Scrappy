package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;

import java.util.Map;
import java.util.function.Consumer;

public final class RasgosDeAtributos implements ExtractorDeRasgos {

    private final Map<Class<? extends Atributos>, ExtractorDeRasgos> porFamilia;

    public RasgosDeAtributos() {
        this(RasgosTipados.porDefecto());
    }

    public RasgosDeAtributos(Map<Class<? extends Atributos>, ExtractorDeRasgos> porFamilia) {
        this.porFamilia = Map.copyOf(porFamilia);
    }

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        ExtractorDeRasgos extractor = porFamilia.get(p.atributos().getClass());
        if (extractor != null) extractor.agregar(p, rasgos);
    }
}
