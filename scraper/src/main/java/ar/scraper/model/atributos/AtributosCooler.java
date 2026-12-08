package ar.scraper.model.atributos;

import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import java.util.List;

public record AtributosCooler(
        TipoCooler tipoCooler,
        int radiadorMm,
        ClaseDisipador claseDisipador,
        int heatpipes,
        List<String> socketsSoportados) implements AtributosTecnologia {

    public AtributosCooler {
        socketsSoportados = socketsSoportados == null
                ? List.of()
                : socketsSoportados.stream().distinct().sorted().toList();
    }

    @Override
    public TechSpecs specs() {
        return TechSpecs.builder()
                .tipoCooler(tipoCooler)
                .radiadorMm(radiadorMm)
                .claseDisipador(claseDisipador)
                .heatpipes(heatpipes)
                .socketsSoportados(socketsSoportados)
                .build();
    }
}
