package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.pcs.TechSpecsParser;
import ar.scraper.pcs.capacidad.CatalogoDeCapacidades;
import ar.scraper.pcs.capacidad.NivelCapacidad;
import org.apache.commons.lang3.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class RasgosCapacidad implements ExtractorDeRasgos {

    private static final String PREFIJO = "k:";
    private static final String ESCALON = ">=";

    private final CatalogoDeCapacidades catalogo;

    public RasgosCapacidad() {
        this(CatalogoDeCapacidades.porDefecto());
    }

    public RasgosCapacidad(CatalogoDeCapacidades catalogo) {
        this.catalogo = catalogo;
    }

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (StringUtils.isBlank(p.categoria())) return;
        Optional<NivelCapacidad> nivel = catalogo.de(p.categoria());
        if (nivel.isEmpty()) return;
        NivelCapacidad n = nivel.get();
        int valor = n.valor(TechSpecsParser.parse(p.nombre(), p.categoria()));
        Optional<NivelCapacidad.Cubeta> propia = n.cubetaDe(valor);
        if (propia.isEmpty()) return;
        String categoria = TextSimilarityIndex.normalizar(p.categoria()).trim();
        rasgos.accept(PREFIJO + categoria + ":" + propia.get().slug());
        List<NivelCapacidad.Cubeta> cubetas = n.cubetas();
        for (NivelCapacidad.Cubeta c : cubetas) {
            rasgos.accept(PREFIJO + categoria + ":" + ESCALON + c.slug());
            if (c.slug().equals(propia.get().slug())) return;
        }
    }
}
