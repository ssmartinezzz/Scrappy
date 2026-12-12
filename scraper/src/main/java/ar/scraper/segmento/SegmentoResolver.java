package ar.scraper.segmento;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosTecnologia;
import ar.scraper.pcs.capacidad.CatalogoDeCapacidades;
import ar.scraper.pcs.capacidad.NivelCapacidad;
import org.apache.commons.lang3.StringUtils;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

public final class SegmentoResolver {

    private static final Pattern MARCAS_DIACRITICAS = Pattern.compile("\\p{M}+");
    private static final Pattern NO_ALFANUMERICO = Pattern.compile("[^a-z0-9]+");
    private static final Pattern GUIONES_DE_LOS_BORDES = Pattern.compile("^-+|-+$");
    private static final String SEPARADOR_DE_ETIQUETA = " · ";

    public record Hoja(String categoria, String sub, String capacidad, String capacidadEtiqueta) {

        public String slug() {
            List<String> partes = new ArrayList<>();
            partes.add(slugDe(categoria));
            if (sub != null) partes.add(slugDe(sub));
            if (capacidad != null) partes.add(capacidad);
            return String.join("/", partes);
        }

        public List<String> ruta() {
            List<String> ruta = new ArrayList<>();
            String categoriaSlug = slugDe(categoria);
            String base = sub != null ? categoriaSlug + "/" + slugDe(sub) : categoriaSlug;
            if (capacidad != null) ruta.add(base + "/" + capacidad);
            if (sub != null) ruta.add(base);
            ruta.add(categoriaSlug);
            return List.copyOf(ruta);
        }

        public String etiqueta() {
            return etiqueta(UnaryOperator.identity());
        }

        public String etiqueta(UnaryOperator<String> etiquetaDeSub) {
            List<String> partes = new ArrayList<>();
            partes.add(categoria);
            if (sub != null) partes.add(etiquetaDeSub.apply(sub));
            if (capacidadEtiqueta != null) partes.add(capacidadEtiqueta);
            return String.join(SEPARADOR_DE_ETIQUETA, partes);
        }
    }

    private final CatalogoDeCapacidades capacidades;

    public SegmentoResolver(CatalogoDeCapacidades capacidades) {
        this.capacidades = capacidades;
    }

    public static SegmentoResolver porDefecto() {
        return new SegmentoResolver(CatalogoDeCapacidades.porDefecto());
    }

    public Optional<Hoja> resolver(Product p) {
        String categoria = StringUtils.trimToNull(p.categoria());
        if (categoria == null) return Optional.empty();
        Optional<NivelCapacidad.Cubeta> cubeta = capacidades.de(categoria)
                .flatMap(nivel -> nivel.cubetaDe(nivel.valor(AtributosTecnologia.specsDe(p))));
        return Optional.of(new Hoja(categoria, subDe(p),
                cubeta.map(NivelCapacidad.Cubeta::slug).orElse(null),
                cubeta.map(NivelCapacidad.Cubeta::label).orElse(null)));
    }

    public static String subDe(Product p) {
        return StringUtils.trimToNull(p.subCategoria());
    }

    public static String slugDe(String texto) {
        String sinAcentos = MARCAS_DIACRITICAS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        String guionado = NO_ALFANUMERICO.matcher(sinAcentos.toLowerCase(Locale.ROOT)).replaceAll("-");
        return GUIONES_DE_LOS_BORDES.matcher(guionado).replaceAll("");
    }
}
