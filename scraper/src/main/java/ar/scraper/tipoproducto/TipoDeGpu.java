package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeGpu extends ResolutorPorModelo {

    private static final Pattern CHIP = Pattern.compile(
            "(?<![a-z0-9])(rtx|gtx|gt|rx|gts|arc)\\s?-?\\s?([a-b]?\\d{3,4})\\s?((?:ti|super|xtx|xt|gre)(?:\\s?(?:ti|super|xtx|xt|gre))*)?(?![a-z0-9])");
    private static final Pattern CHIP_PEGADO = Pattern.compile(
            "(?<![a-z0-9])(rtx|gtx|gt|rx)\\s?-?\\s?(\\d{3,4})(ti|super|xtx|xt|gre)(?![a-z0-9])");
    private static final Pattern MEMORIA_PEGADA = Pattern.compile("(?<![a-z0-9.,])(\\d{1,2})\\s?g(?![a-z0-9])");
    private static final Set<String> RUIDO = palabras(
            "placa video de vga nvidia geforce radeon amd intel oc edition pcie gb gddr3 gddr5 gddr6 gddr6x gddr7 "
                    + "ddr3 ddr4 ddr5 rog graficos grafica tarjeta rtx gtx gt rx arc gts ti super xt xtx gre g s c p "
                    + "x gaming1 mhz boost");
    private static final Set<String> EXCLUIDAS = palabras("outlet usado combo notebook laptop");

    public TipoDeGpu() {
        super("GPU");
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
        return super.descarta(palabra) || palabra.matches("\\d+")
                || palabra.matches(".*\\d.*") && !palabra.matches("[23]x|v\\d");
    }

    @Override
    protected boolean exigeModelo() {
        return false;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        Set<String> chips = chips(n);
        if (chips.size() != 1) return Optional.empty();
        int memoria = memoria(n);
        if (memoria <= 0) return Optional.empty();
        return Optional.of(List.of(chips.iterator().next(), memoria + "gb"));
    }

    private static Set<String> chips(NombreNormalizado n) {
        Set<String> chips = new TreeSet<>();
        Matcher m = CHIP.matcher(n.texto());
        while (m.find()) chips.add(chip(m.group(1), m.group(2), m.group(3)));
        Matcher pegado = CHIP_PEGADO.matcher(n.texto());
        while (pegado.find()) chips.add(chip(pegado.group(1), pegado.group(2), pegado.group(3)));
        return chips;
    }

    private static String chip(String familia, String numero, String escalones) {
        SortedSet<String> tier = new TreeSet<>();
        if (escalones != null) tier.addAll(List.of(escalones.split("\\s+")));
        return familia + numero + String.join("", tier);
    }

    private static int memoria(NombreNormalizado n) {
        SortedSet<Integer> capacidades = n.capacidadesGb();
        if (capacidades.size() == 1) return capacidades.first();
        if (!capacidades.isEmpty()) return 0;
        Matcher m = MEMORIA_PEGADA.matcher(n.texto());
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
}
