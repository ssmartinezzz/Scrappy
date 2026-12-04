package ar.scraper.model.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public sealed interface AtributosTecnologia extends Atributos
        permits AtributosCpu, AtributosMotherboard, AtributosRam,
                AtributosGpu, AtributosFuente, AtributosGabinete, AtributosCooler,
                AtributosAlmacenamiento, AtributosMiniPc {

    TechSpecs specs();

    static TechSpecs specsDe(Product p) {
        return p.atributos() instanceof AtributosTecnologia tecnologia ? tecnologia.specs() : TechSpecs.EMPTY;
    }
}
