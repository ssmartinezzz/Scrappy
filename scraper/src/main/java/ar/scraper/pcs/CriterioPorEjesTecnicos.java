package ar.scraper.pcs;

import ar.scraper.model.Product;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

public class CriterioPorEjesTecnicos implements CriterioDeSeleccion {

    private final Comparator<TechSpecs> ejesFijos;
    private final Function<ContextoDeArmado, Comparator<TechSpecs>> ejesPorContexto;

    public CriterioPorEjesTecnicos(Comparator<TechSpecs> ejes) {
        this.ejesFijos = ejes;
        this.ejesPorContexto = null;
    }

    public CriterioPorEjesTecnicos(Function<ContextoDeArmado, Comparator<TechSpecs>> ejesPorContexto) {
        this.ejesFijos = null;
        this.ejesPorContexto = ejesPorContexto;
    }

    @Override
    public Product elegir(List<Product> candidatos, ContextoDeArmado contexto) {
        Comparator<TechSpecs> ejes = ejesFijos != null ? ejesFijos : ejesPorContexto.apply(contexto);
        Comparator<Product> precio = contexto.sinPresupuesto()
                ? Comparator.comparingDouble(Product::precio).reversed()
                : Comparator.comparingDouble(Product::precio);
        return candidatos.stream()
                .min(Comparator
                        .comparing(contexto::specsDe, ejes)
                        .thenComparing(precio)
                        .thenComparing(CriterioPorEjesTecnicos::urlDe))
                .orElseThrow();
    }

    private static String urlDe(Product p) {
        return p.url() != null ? p.url() : "";
    }
}
