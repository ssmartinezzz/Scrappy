package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.SinAtributos;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ExtractorDeAtributosSuplemento implements ExtractorDeAtributos {

    private static final Set<String> CATEGORIAS = Stream.concat(
                    AtributosSuplemento.CATEGORIAS.stream(), Stream.of(AtributosSuplemento.CATEGORIA_SIN_CLASIFICAR))
            .collect(Collectors.toUnmodifiableSet());

    @Override
    public Set<String> categorias() {
        return CATEGORIAS;
    }

    @Override
    public Atributos extraer(Product p) {
        if (!AtributosSuplemento.aplicaA(p.categoria(), p.rubro())) return SinAtributos.INSTANCIA;
        String subtipo = TaxonomiaDeSuplementos.clasificar(p.nombre(), p.categoria(), p.rubro());
        SupplementSizeParser.Tamano tamano = SupplementSizeParser.parse(p.nombre());
        return new AtributosSuplemento(subtipo, tamano.familia(), tamano.magnitud());
    }
}
