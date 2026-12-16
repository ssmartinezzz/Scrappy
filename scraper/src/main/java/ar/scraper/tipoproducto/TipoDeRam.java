package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeRam extends ResolutorPorModelo {

    private static final Pattern DDR = Pattern.compile("(?<![a-z0-9])ddr\\s?([2-5])(?![0-9])");
    private static final Pattern KIT = Pattern.compile("(?<![a-z0-9])(\\d)\\s?x\\s?(\\d{1,3})\\s?(?:gb)?(?![a-z0-9])");
    private static final Pattern MEGAHERTZ = Pattern.compile(
            "(?<![a-z0-9.,])(\\d{3,4})\\s?(?:mhz|mt|mts|mt/s)?(?![a-z0-9])");
    private static final Pattern CODIGO_LARGO = Pattern.compile("[a-z0-9]{7,}");
    private static final Set<String> RUIDO = palabras(
            "memoria memorias ram pc notebook laptop sodimm udimm dimm ddr2 ddr3 ddr4 ddr5 mhz mt mts cl xmp expo amd "
                    + "intel heatsink disipador dissipador kit dual channel non ecc rgb low profile 1p35v 1p2v 1p1v "
                    + "1p25v gamer gaming escritorio desktop so s c p x mb v1 sdram no 3p0");
    private static final Set<String> EXCLUIDAS = palabras("outlet usado");
    private static final Set<String> NOTEBOOK = palabras("sodimm notebook laptop");

    public TipoDeRam() {
        super("RAM");
    }

    @Override
    protected Set<String> ruido() {
        return RUIDO;
    }

    @Override
    protected boolean exigeModelo() {
        return false;
    }

    @Override
    protected Set<String> excluidas() {
        return EXCLUIDAS;
    }

    @Override
    protected boolean descarta(String palabra) {
        return super.descarta(palabra) || palabra.matches("cl\\d+") || palabra.matches("\\d+x?")
                || CODIGO_LARGO.matcher(palabra).matches() && palabra.matches(".*\\d.*");
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        Matcher ddr = DDR.matcher(n.texto());
        if (!ddr.find()) return Optional.empty();
        Matcher kit = KIT.matcher(n.texto());
        int modulos = 1;
        int porModulo = 0;
        if (kit.find()) {
            modulos = Integer.parseInt(kit.group(1));
            porModulo = Integer.parseInt(kit.group(2));
        }
        int total = porModulo > 0 ? modulos * porModulo : unico(n);
        if (total <= 0) return Optional.empty();
        String disposicion = porModulo > 0 ? modulos + "x" + porModulo : "";
        String formato = n.tieneAlguna(NOTEBOOK) || n.contiene(Pattern.compile("so-?dimm")) ? "sodimm" : n.tiene("udimm") || n.tiene("dimm") ? "dimm" : "";
        String rgb = n.tiene("rgb") ? "rgb" : "";
        String ecc = n.tiene("ecc") && !n.tiene("non") ? "ecc" : "";
        String velocidad = velocidad(n);
        if (velocidad.isEmpty()) return Optional.empty();
        return Optional.of(List.of("ddr" + ddr.group(1), total + "gb", disposicion, velocidad, formato, rgb, ecc));
    }

    private static int unico(NombreNormalizado n) {
        List<Integer> capacidades = List.copyOf(n.capacidadesGb());
        return capacidades.size() == 1 ? capacidades.get(0) : 0;
    }

    private static String velocidad(NombreNormalizado n) {
        List<Double> mhz = n.medida("mhz");
        if (!mhz.isEmpty()) return Math.round(mhz.get(0)) + "mhz";
        Matcher m = MEGAHERTZ.matcher(n.texto());
        while (m.find()) {
            int v = Integer.parseInt(m.group(1));
            if (v >= 800 && v <= 9000 && !n.capacidadesGb().contains(v)) return v + "mhz";
        }
        return "";
    }
}
