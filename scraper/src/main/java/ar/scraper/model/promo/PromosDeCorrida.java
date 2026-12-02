package ar.scraper.model.promo;


import java.util.List;
import java.util.Map;
import java.util.Set;

public record PromosDeCorrida(Map<String, List<PromoFinanciacion>> delSitio, Set<String> sitiosLeidos) {

    public static final PromosDeCorrida VACIO = new PromosDeCorrida(Map.of(), Set.of());

    public PromosDeCorrida {
        delSitio = Map.copyOf(delSitio);
        sitiosLeidos = Set.copyOf(sitiosLeidos);
    }

    public boolean esVacio() {
        return delSitio.isEmpty() && sitiosLeidos.isEmpty();
    }
}
