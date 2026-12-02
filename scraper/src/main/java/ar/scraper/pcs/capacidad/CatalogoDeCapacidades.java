package ar.scraper.pcs.capacidad;

import ar.scraper.model.Product;
import ar.scraper.pcs.TechSpecsParser;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class CatalogoDeCapacidades {

    private final Map<String, NivelCapacidad> porCategoria;

    public CatalogoDeCapacidades(List<NivelCapacidad> niveles) {
        this.porCategoria = niveles.stream().collect(Collectors.toUnmodifiableMap(NivelCapacidad::categoria, Function.identity()));
    }

    public static CatalogoDeCapacidades porDefecto() {
        return new CatalogoDeCapacidades(List.of(new NivelAlmacenamiento(), new NivelRam(), new NivelGpu(), new NivelFuente(), new NivelLiquida()));
    }

    public Optional<NivelCapacidad> de(String categoria) {
        return Optional.ofNullable(porCategoria.get(categoria));
    }

    public int valor(Product p) {
        return de(p.categoria()).map(n -> n.valor(TechSpecsParser.parse(p.nombre(), p.categoria()))).orElse(0);
    }
}
