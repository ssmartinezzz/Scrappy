package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeNotebook extends ResolutorPorModelo {

    private static final Pattern RYZEN = Pattern.compile("ryzen\\s?([3579])\\s?(\\d{4}[a-z]{0,2})");
    private static final Pattern INTEL = Pattern.compile("(?<![a-z0-9])i([3579])[\\s-]*(\\d{4,5}[a-z]{0,2})(?![a-z0-9])");
    private static final Pattern ULTRA = Pattern.compile("ultra\\s?([3579])\\s?(\\d{3}[a-z]{0,2})");
    private static final Pattern CODIGO = Pattern.compile("(?=.*[a-z])(?=.*\\d)[a-z0-9]{4,}");
    private static final Pattern GAMA = Pattern.compile("(?<![a-z0-9])(ultra|i|(?:core|ryzen)\\s?i?)\\s?([3579])(?![0-9])");
    private static final Set<String> RUIDO = palabras(
            "notebook notebooks laptop portatil pc computadora gamer gaming ultrabook pulgadas fhd hd ips led lcd touch "
                    + "tactil windows win11 win10 w11 w10 freedos dos linux sin sistema operativo os free ssd hdd ram "
                    + "ddr4 ddr5 lpddr4 lpddr4x lpddr5 lpddr5x intel amd nvidia geforce radeon graphics integrada "
                    + "procesador core ryzen ultra i3 i5 i7 i9 mb s c p x nuevo teclado espanol retroiluminado "
                    + "rtx gtx wuxga win home pantalla ampliable ufs nucleos emmc graficos so hasta oled qhd uhd wqxga nvme celeron adreno snapdragon npu ai full ial hd wifi bluetooth hdmi usb camara webcam bateria mah 2p4 pulg");
    private static final Set<String> TACTIL = palabras("touch tactil touchscreen");
    private static final Set<String> EXCLUIDAS = palabras(
            "outlet usado combo kit funda mochila bolso cargador bateria adaptador base soporte repuesto");

    public TipoDeNotebook() {
        super("Notebook");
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
        return super.descarta(palabra) || INTEL.matcher(palabra).matches() || palabra.matches("\\d{4,5}[a-z]{0,2}h?|\\d+(p\\d)?|w1[01][a-z]?");
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        if (n.palabras().stream().noneMatch(w -> CODIGO.matcher(w).matches() && !descarta(w))) return Optional.empty();
        SortedSet<Integer> capacidades = n.capacidadesGb();
        String pulgadas = n.medida("pulg").isEmpty() ? "" : Math.round(n.medida("pulg").get(0)) + "in";
        return Optional.of(List.of(gama(n), procesador(n), String.join("+", capacidades.stream().map(c -> c + "gb").toList()), pulgadas,
                n.tieneAlguna(TACTIL) ? "touch" : ""));
    }

    private static String gama(NombreNormalizado n) {
        Matcher m = GAMA.matcher(n.texto());
        if (!m.find()) return "";
        return (m.group(1).equals("ultra") ? "ultra" : "gama") + m.group(2);
    }

    private static String procesador(NombreNormalizado n) {
        String texto = n.texto();
        Matcher ryzen = RYZEN.matcher(texto);
        if (ryzen.find()) return "ryzen" + ryzen.group(1) + "-" + ryzen.group(2);
        Matcher ultra = ULTRA.matcher(texto);
        if (ultra.find()) return "ultra" + ultra.group(1) + "-" + ultra.group(2);
        Matcher intel = INTEL.matcher(texto);
        return intel.find() ? "i" + intel.group(1) + "-" + intel.group(2) : "";
    }
}
