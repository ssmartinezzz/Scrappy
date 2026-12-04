package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;

import java.util.Set;

public final class ExtractorDeAtributosCalzado implements ExtractorDeAtributos {

    @Override
    public Set<String> categorias() {
        return AtributosCalzado.CATEGORIAS;
    }

    @Override
    public Atributos extraer(Product p) {
        UsoDeCalzado uso = UsoDeCalzado.deCategoria(p.categoria());
        return new AtributosCalzado(uso, ModeloDeCalzado.de(p.nombre(), uso));
    }
}
