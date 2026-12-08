package ar.scraper.pcs;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosTecnologia;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.pcs.specs.TablaDeRendimiento;
import ar.scraper.pcs.specs.TablaDeRendimientoCsv;

public final class EspecificacionesDeProducto {

    private static final TablaDeRendimiento CPU = TablaDeRendimientoCsv.cpu();
    private static final TablaDeRendimiento CPU_GAMING = TablaDeRendimientoCsv.cpuGaming();
    private static final TablaDeRendimiento GPU = TablaDeRendimientoCsv.gpu();

    private EspecificacionesDeProducto() {
    }

    public static TechSpecs de(Product producto) {
        TechSpecs specs = AtributosTecnologia.specsDe(producto);
        if (specs.modelo() == null || specs.modelo().isEmpty()) return specs;
        if (producto.atributos() instanceof AtributosCpu) {
            return specs.toBuilder()
                    .rendimiento(CPU.puntaje(specs.modelo()))
                    .rendimientoGaming(CPU_GAMING.puntaje(specs.modelo()))
                    .build();
        }
        if (producto.atributos() instanceof AtributosGpu) {
            return specs.toBuilder().rendimiento(GPU.puntaje(specs.modelo())).build();
        }
        return specs;
    }
}
