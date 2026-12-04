package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosCelular;

import java.util.Set;

public final class ExtractorDeAtributosCelular implements ExtractorDeAtributos {

    @Override
    public Set<String> categorias() {
        return Set.of(AtributosCelular.CATEGORIA);
    }

    @Override
    public Atributos extraer(Product p) {
        if (!AtributosCelular.SUB_SMARTPHONE.equals(p.subCategoria())) return new AtributosCelular(0, 0, 0.0, 0);
        return EspecificacionesDeCelular.de(p.nombre());
    }
}
