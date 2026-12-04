package ar.scraper.pcs;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosRam;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.tecnologia.TechSpecs;

import java.util.Set;

public final class ExtractorDeAtributosTecnologia implements ExtractorDeAtributos {

    public static final Set<String> CATEGORIAS = Set.of(
            "CPU", "Motherboard", "RAM", "GPU", "Fuente", "Gabinete", "Cooler", "Almacenamiento", "Mini PC");

    @Override
    public Set<String> categorias() {
        return CATEGORIAS;
    }

    @Override
    public Atributos extraer(Product p) {
        TechSpecs s = TechSpecsParser.parse(p.nombre(), p.categoria());
        return switch (p.categoria()) {
            case "CPU" -> new AtributosCpu(s.socket(), s.gama(), s.generacion(), s.marcaChip(), s.nivel(),
                    s.modelo(), s.rendimiento(), s.rendimientoGaming());
            case "Motherboard" -> new AtributosMotherboard(s.socket(), s.ddr(), s.formFactor(), s.marcaChip(),
                    s.tierChipset(), s.wifi(), s.anioChipset());
            case "RAM" -> new AtributosRam(s.ddr(), s.capacidadGb(), s.tipoMemoria(), s.velocidadMhz(),
                    s.modulos(), s.latenciaCl());
            case "GPU" -> new AtributosGpu(s.marcaChip(), s.gama(), s.generacion(), s.capacidadGb(), s.nivel(),
                    s.modelo(), s.rendimiento());
            case "Fuente" -> new AtributosFuente(s.watts(), s.certificacion());
            case "Gabinete" -> new AtributosGabinete(s.formFactor(), s.tamanioGabinete());
            case "Cooler" -> new AtributosCooler(s.tipoCooler(), s.radiadorMm(), s.claseDisipador(),
                    s.heatpipes(), s.socketsSoportados());
            case "Almacenamiento" -> new AtributosAlmacenamiento(s.capacidadGb(), s.tipoAlmacenamiento());
            case "Mini PC" -> new AtributosMiniPc(s.gama(), s.marcaChip(), s.nivel(), s.capacidadGb());
            default -> SinAtributos.INSTANCIA;
        };
    }
}
