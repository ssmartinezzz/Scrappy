package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosSuplemento;

import java.util.Set;

public final class ExtractorDeAtributosSuplemento implements ExtractorDeAtributos {

    @Override
    public Set<String> categorias() {
        return TaxonomiaDeSuplementos.CATEGORIAS_SUPLEMENTO;
    }

    @Override
    public Atributos extraer(Product p) {
        String subtipo = TaxonomiaDeSuplementos.clasificar(p.nombre(), p.categoria());
        SupplementSizeParser.Tamano tamano = SupplementSizeParser.parse(p.nombre());
        return new AtributosSuplemento(subtipo, tamano.familia(), tamano.magnitud());
    }
}
