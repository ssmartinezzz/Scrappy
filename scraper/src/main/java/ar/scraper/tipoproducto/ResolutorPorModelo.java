package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Pattern;

abstract class ResolutorPorModelo implements ResolutorDeTipo {

    private static final Pattern COMBO = Pattern.compile(" \\+ |\\+$");
    private static final Set<String> COMBOS = Set.of("combo", "kit", "pack", "bundle");
    private static final String SEPARADOR_DE_PALABRAS = ",";

    private final Set<String> categorias;

    ResolutorPorModelo(String... categorias) {
        this.categorias = Set.of(categorias);
    }

    @Override
    public final Set<String> categorias() {
        return categorias;
    }

    protected abstract Set<String> ruido();

    protected static Set<String> palabras(String lista) {
        return Set.copyOf(Arrays.asList(lista.split(" ")));
    }

    protected Optional<String> marca(NombreNormalizado n) {
        return n.marcas().size() == 1 ? Optional.of(n.marcas().iterator().next()) : Optional.empty();
    }

    protected boolean descarta(String palabra) {
        return ruido().contains(palabra);
    }

    protected Set<String> excluidas() {
        return Set.of();
    }

    protected boolean coloresSonLinea(NombreNormalizado n) {
        return false;
    }

    protected SortedSet<String> modelo(NombreNormalizado n) {
        return n.residuo(this::descarta, coloresSonLinea(n));
    }

    protected SortedSet<String> modelo(Product p, NombreNormalizado n) {
        return modelo(n);
    }

    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        return Optional.of(List.of());
    }

    protected boolean exigeModelo() {
        return true;
    }

    @Override
    public final Optional<TipoProducto> resolver(Product p) {
        NombreNormalizado n = NombreNormalizado.de(StringUtils.defaultString(p.nombre()));
        if (n.tieneAlguna(excluidas()) || n.tieneAlguna(COMBOS) || COMBO.matcher(n.texto()).find()) {
            return Optional.empty();
        }
        Optional<String> marcaDelNombre = marca(p, n);
        if (marcaDelNombre.isEmpty()) return Optional.empty();
        SortedSet<String> modelo = modelo(p, n);
        if (exigeModelo() && modelo.isEmpty()) return Optional.empty();
        Optional<List<String>> facetas = facetas(p, n);
        if (facetas.isEmpty()) return Optional.empty();
        String marca = marcaDelNombre.get();
        ClaveDeTipo clave = new ClaveDeTipo(marca, modelo, facetas.get());
        String palabras = String.join(SEPARADOR_DE_PALABRAS, modelo);
        String categoria = StringUtils.trimToEmpty(p.categoria());
        return Optional.of(new TipoProducto(categoria, etiquetaDeMarca(marca), palabras.isEmpty() ? null : palabras,
                clave.texto(), etiqueta(marca, modelo, facetas.get())));
    }

    protected Optional<String> marca(Product p, NombreNormalizado n) {
        return marca(n).or(() -> marcaDelProducto(p, n));
    }

    private Optional<String> marcaDelProducto(Product p, NombreNormalizado n) {
        return n.marcas().isEmpty() ? marca(NombreNormalizado.de(StringUtils.defaultString(p.marca()))) : Optional.empty();
    }

    private static String etiqueta(String marca, SortedSet<String> modelo, List<String> facetas) {
        List<String> partes = new ArrayList<>();
        partes.add(etiquetaDeMarca(marca));
        for (String w : modelo) partes.add(etiquetaDePalabra(w));
        for (String f : facetas) {
            if (!f.isEmpty()) partes.add(f.toUpperCase(Locale.ROOT));
        }
        return String.join(" ", partes);
    }

    static String etiquetaDeMarca(String marca) {
        return marca.length() <= 3 ? marca.toUpperCase(Locale.ROOT) : etiquetaDePalabra(marca);
    }

    private static String etiquetaDePalabra(String w) {
        for (int i = 0; i < w.length(); i++) {
            if (Character.isDigit(w.charAt(i))) return w.toUpperCase(Locale.ROOT);
        }
        return StringUtils.capitalize(w);
    }
}
