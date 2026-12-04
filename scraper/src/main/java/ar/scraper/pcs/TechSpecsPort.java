package ar.scraper.pcs;

import java.util.List;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public interface TechSpecsPort {

    record SpecsDeProducto(String url, String categoria, TechSpecs specs) {

        public SpecsDeProducto(String url, TechSpecs specs) {
            this(url, "", specs);
        }
    }

    void upsertSpecs(List<SpecsDeProducto> specs);
}
