package ar.scraper.pcs.specs;

import ar.scraper.model.atributos.tecnologia.TechSpecs;

public interface LectorDeSpecs {
    String categoria();
    TechSpecs leer(Tokens tokens);
}
