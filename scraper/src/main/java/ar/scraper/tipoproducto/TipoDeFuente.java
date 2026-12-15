package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeFuente extends ResolutorPorModelo {

    private static final Pattern ATX = Pattern.compile("atx\\s?(?:ver\\w*\\s)?(3\\.[01])");
    private static final Pattern PCIE = Pattern.compile("pcie?\\s?-?e?\\s?(5\\.[01])");
    private static final Set<String> CERTIFICACIONES = palabras("white bronze silver gold platinum titanium");
    private static final Set<String> RUIDO = palabras(
            "fuente fuentes alimentacion gamer power supply psu de modular full semi atx pcie plus 80 mas cybenetics "
                    + "cable incluye poder ventilador sfx itx oem ar fm bl fla s c p w x mb nuevo sff mini aire certificada certificacion real");
    private static final Set<String> EXCLUIDAS = palabras("outlet usado combo kit cargador notebook laptop");

    public TipoDeFuente() {
        super("Fuente");
    }

    @Override
    protected Set<String> ruido() {
        return RUIDO;
    }

    @Override
    protected Set<String> excluidas() {
        return EXCLUIDAS;
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || CERTIFICACIONES.contains(palabra) || palabra.matches("\\d+(p\\d)?|\\d+w")
                || palabra.matches("pcie\\d.*|atx\\d.*|80.*");
    }

    private static String version(Pattern patron, NombreNormalizado n) {
        Matcher m = patron.matcher(n.texto());
        return m.find() ? m.group(1) : "";
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        SortedSet<Integer> watts = n.potenciasW();
        if (watts.size() != 1) return Optional.empty();
        String certificacion = n.palabras().stream().filter(CERTIFICACIONES::contains).findFirst().orElse("");
        return Optional.of(List.of(watts.first() + "w", certificacion, version(ATX, n), version(PCIE, n)));
    }
}
