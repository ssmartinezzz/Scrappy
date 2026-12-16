package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeMotherboard extends ResolutorPorModelo {

    private static final Pattern DDR = Pattern.compile("(?<![a-z0-9])ddr\\s?([2-5])(?![0-9])");
    private static final Pattern CHIPSET = Pattern.compile("[a-z]\\d{3}[a-z]{0,3}");
    private static final Pattern SOCKET = Pattern.compile("lga\\d+|s\\d{4}|am\\d|wifi\\d.*|\\d+va|\\d+|gen|1[0-9]+th");
    private static final String LETRA_QUE_PARECE_CONJUNCION = "e";
    private static final Set<String> RUIDO = palabras(
            "mother motherboard placa madre lga socket intel amd wifi matx atx itx eatx mini pcie ddr4 ddr5 gen va "
                    + "sin ram s c p x mb nuevo");
    private static final Set<String> EXCLUIDAS = palabras("outlet usado combo");

    public TipoDeMotherboard() {
        super("Motherboard");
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
        return super.descarta(palabra) || SOCKET.matcher(palabra).matches();
    }

    @Override
    protected SortedSet<String> modelo(NombreNormalizado n) {
        SortedSet<String> modelo = super.modelo(n);
        if (n.tiene(LETRA_QUE_PARECE_CONJUNCION)) modelo.add(LETRA_QUE_PARECE_CONJUNCION);
        return modelo;
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        if (n.palabras().stream().noneMatch(w -> CHIPSET.matcher(w).matches())) return Optional.empty();
        Matcher ddr = DDR.matcher(n.texto());
        String memoria = ddr.find() ? "ddr" + ddr.group(1) : "";
        boolean wifi = n.palabras().stream().anyMatch(w -> w.startsWith("wifi"));
        return Optional.of(List.of(memoria, wifi ? "wifi" : ""));
    }
}
