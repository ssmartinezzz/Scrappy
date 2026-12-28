package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosTelevisor;
import ar.scraper.model.atributos.SinAtributos;

import java.util.HashSet;
import java.util.Set;

public final class ExtractorDeAtributosElectrodomesticos implements ExtractorDeAtributos {

    @Override
    public Set<String> categorias() {
        Set<String> categorias = new HashSet<>(AtributosElectro.CATEGORIAS);
        categorias.add(AtributosTelevisor.CATEGORIA);
        categorias.addAll(AtributosHeladera.CATEGORIAS);
        categorias.addAll(AtributosLavarropas.CATEGORIAS);
        return Set.copyOf(categorias);
    }

    @Override
    public Atributos extraer(Product p) {
        String categoria = p.categoria();
        if (AtributosTelevisor.CATEGORIA.equals(categoria)) {
            return AtributosTelevisor.SUB_TELEVISOR.equals(p.subCategoria())
                    ? EspecificacionesDeElectrodomestico.televisor(p.nombre())
                    : new AtributosTelevisor(0.0);
        }
        if (AtributosHeladera.CATEGORIAS.contains(categoria)) return EspecificacionesDeElectrodomestico.heladera(p.nombre());
        if (AtributosLavarropas.CATEGORIAS.contains(categoria)) return EspecificacionesDeElectrodomestico.lavarropas(p.nombre());
        if (AtributosElectro.CATEGORIAS.contains(categoria)) return EspecificacionesDeElectrodomestico.electro(p.nombre());
        return SinAtributos.INSTANCIA;
    }
}
