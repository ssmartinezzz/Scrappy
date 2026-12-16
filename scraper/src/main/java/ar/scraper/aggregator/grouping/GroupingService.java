package ar.scraper.aggregator.grouping;

import ar.scraper.model.AgrupadorDeOfertas;
import ar.scraper.model.Product;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;

@Component
public class GroupingService {

    private final ProductIdentity productIdentity;
    private final JaccardSimilarity jaccardSimilarity;
    private final AgrupadorDeOfertas agrupadorPorTipo;

    public GroupingService(ProductIdentity productIdentity, JaccardSimilarity jaccardSimilarity) {
        this.productIdentity = productIdentity;
        this.jaccardSimilarity = jaccardSimilarity;
        this.agrupadorPorTipo = AgrupadorDeOfertas.NINGUNO;
    }

    @Autowired
    public GroupingService(ProductIdentity productIdentity, JaccardSimilarity jaccardSimilarity,
                           ObjectProvider<AgrupadorDeOfertas> agrupadorPorTipo) {
        this.productIdentity = productIdentity;
        this.jaccardSimilarity = jaccardSimilarity;
        this.agrupadorPorTipo = agrupadorPorTipo.getIfAvailable(() -> AgrupadorDeOfertas.NINGUNO);
    }

    public List<ProductGroup> agrupar(List<Product> productos, boolean soloMultiSitio) {
        AgrupadorDeOfertas.Reparto reparto = agrupadorPorTipo.repartir(productos);
        List<List<Product>> gruposFinales = new ArrayList<>(reparto.porTipo());
        gruposFinales.addAll(agrupadorPorTipo.reunir(agruparPorNombre(reparto.sinTipo())));

        return gruposFinales.stream()
                .filter(g -> !g.isEmpty())
                .map(ProductGroup::new)
                .filter(g -> !soloMultiSitio || g.sitiosDistintos() >= 2)
                .sorted(Comparator.comparingDouble(ProductGroup::precioMinimo))
                .collect(Collectors.toList());
    }

    private List<List<Product>> agruparPorNombre(List<Product> productos) {
        Map<String, List<Product>> preGrupos = new LinkedHashMap<>();
        for (Product p : productos) {
            String key = productIdentity.calcularIdentidad(p);
            preGrupos.computeIfAbsent(key, k -> new ArrayList<>()).add(p);
        }

        List<List<Product>> gruposFinales = new ArrayList<>();
        for (List<Product> preGrupo : preGrupos.values()) {
            if (preGrupo.size() == 1) {
                gruposFinales.add(preGrupo);
                continue;
            }
            gruposFinales.addAll(jaccardSimilarity.subAgruparPorJaccard(preGrupo));
        }
        return gruposFinales;
    }
}
