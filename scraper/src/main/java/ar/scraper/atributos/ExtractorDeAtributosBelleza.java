package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.SinAtributos;

import java.util.Set;

public final class ExtractorDeAtributosBelleza implements ExtractorDeAtributos {

    @Override
    public Set<String> categorias() {
        return Set.of(AtributosPerfume.CATEGORIA, AtributosDesodorante.CATEGORIA);
    }

    @Override
    public Atributos extraer(Product p) {
        int volumen = VolumenEnMl.de(p.nombre());
        return switch (p.categoria()) {
            case AtributosPerfume.CATEGORIA -> new AtributosPerfume(volumen, ConcentracionDePerfume.de(p.nombre()));
            case AtributosDesodorante.CATEGORIA -> new AtributosDesodorante(volumen);
            default -> SinAtributos.INSTANCIA;
        };
    }
}
