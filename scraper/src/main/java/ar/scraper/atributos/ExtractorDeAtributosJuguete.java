package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosJuguete;

import java.util.Set;

public final class ExtractorDeAtributosJuguete implements ExtractorDeAtributos {

    @Override
    public Set<String> categorias() {
        return AtributosJuguete.CATEGORIAS;
    }

    @Override
    public Atributos extraer(Product p) {
        return new AtributosJuguete(FranquiciaDeJuguete.de(p.nombre()));
    }
}
