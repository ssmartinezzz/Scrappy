package ar.scraper.pages;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class ServicioPorNombreDeCategoria implements CriterioDeServicio {

    private static final Pattern SERVICIO = Pattern.compile(
            "^\\s*(instalaci[oó]n(es)?|armados?|servicios?|colocaci[oó]n"
                    + "|gift\\s*cards?|tarjetas?\\s+de\\s+regalo)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private static final Map<String, Set<String>> NODOS_EXCLUIDOS_POR_SITIO = Map.of(
            "elmundodeljuguete", Set.of("bolsas"),
            "equus", Set.of("prueba", "testingids"),
            "samsung", Set.of("samsung care", "membership", "members", "evouchers", "hidden", "teste"),
            "prestigio", Set.of("colores"),
            "cetrogar", Set.of("garantias", "garantia extendida", "compra protegida"),
            "oncity", Set.of("supermercado"),
            "fravega", Set.of("cotillón no usar", "bolsas de sucursal", "prueba de categoría", "sugerencias", "mens"));

    private final Set<String> nodosExcluidos;

    public ServicioPorNombreDeCategoria() {
        this(Set.of());
    }

    private ServicioPorNombreDeCategoria(Set<String> nodosExcluidos) {
        this.nodosExcluidos = nodosExcluidos;
    }

    public static ServicioPorNombreDeCategoria para(String sitio) {
        String clave = sitio == null ? "" : sitio.toLowerCase(Locale.ROOT);
        return new ServicioPorNombreDeCategoria(NODOS_EXCLUIDOS_POR_SITIO.getOrDefault(clave, Set.of()));
    }

    @Override
    public boolean esServicio(String nombreCategoria) {
        if (nombreCategoria == null) return false;
        return SERVICIO.matcher(nombreCategoria).find()
                || nodosExcluidos.contains(nombreCategoria.strip().toLowerCase(Locale.ROOT));
    }
}
