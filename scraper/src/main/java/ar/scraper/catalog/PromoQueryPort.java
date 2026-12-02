package ar.scraper.catalog;

import ar.scraper.model.promo.PromoVigente;

import java.util.List;
import java.util.Map;

public interface PromoQueryPort {

    PromoQueryPort VACIO = new PromoQueryPort() {
        @Override
        public PromoPagina buscar(String sitio, String medio, int page, int size) {
            return new PromoPagina(List.of(), 0);
        }

        @Override
        public Map<String, List<PromoVigente>> paraProductos(List<ProductoRef> productos) {
            return Map.of();
        }
    };

    PromoPagina buscar(String sitio, String medio, int page, int size);

    Map<String, List<PromoVigente>> paraProductos(List<ProductoRef> productos);
}
