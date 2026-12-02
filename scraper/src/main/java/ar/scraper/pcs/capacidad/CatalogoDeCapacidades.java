package ar.scraper.pcs.capacidad;

import ar.scraper.model.Product;
import ar.scraper.pcs.TechSpecsParser;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Every {@link NivelCapacidad}, found by category. Read-only after construction. */
public final class CatalogoDeCapacidades {

    private final Map<String, NivelCapacidad> porCategoria;

    public CatalogoDeCapacidades(List<NivelCapacidad> niveles) {
        this.porCategoria = niveles.stream().collect(Collectors.toUnmodifiableMap(NivelCapacidad::categoria, Function.identity()));
    }

    /** For callers that build the pieces by hand; Spring wires the same levels from {@code PcsConfig}. */
    public static CatalogoDeCapacidades porDefecto() {
        return new CatalogoDeCapacidades(List.of(new NivelAlmacenamiento(), new NivelRam(), new NivelGpu(), new NivelFuente(), new NivelLiquida()));
    }

    public Optional<NivelCapacidad> de(String categoria) {
        return Optional.ofNullable(porCategoria.get(categoria));
    }

    /** The spec its category's level buckets, read off the name by the spec parser; 0 (abstention) when the category has no level. */
    public int valor(Product p) {
        return de(p.categoria()).map(n -> n.valor(TechSpecsParser.parse(p.nombre(), p.categoria()))).orElse(0);
    }
}
