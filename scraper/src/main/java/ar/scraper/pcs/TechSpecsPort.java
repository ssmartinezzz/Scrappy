package ar.scraper.pcs;

import java.util.List;

public interface TechSpecsPort {

    record SpecsDeProducto(String url, String categoria, TechSpecs specs) {

        public SpecsDeProducto(String url, TechSpecs specs) {
            this(url, "", specs);
        }
    }

    void upsertSpecs(List<SpecsDeProducto> specs);
}
