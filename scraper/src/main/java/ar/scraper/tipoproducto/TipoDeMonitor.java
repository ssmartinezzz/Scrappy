package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TipoDeMonitor extends ResolutorPorModelo {

    private static final Pattern PULGADAS_SUELTAS = Pattern.compile("(?<![a-z0-9.,])(1[3-9]|[2-5]\\d)(?:[.,]\\d)?(?![a-z0-9.,])");
    private static final Pattern UHD = Pattern.compile("(?<![a-z0-9])(uhd|4k|2160p|3840)(?![a-z0-9])");
    private static final Pattern QHD = Pattern.compile("(?<![a-z0-9])(qhd|wqhd|2k|1440p|2560)(?![a-z0-9])");
    private static final Pattern FHD = Pattern.compile("(?<![a-z0-9])(fhd|full\\s?hd|1080p|1920)(?![a-z0-9])");
    private static final Pattern CODIGO = Pattern.compile("(?=.*[a-z])(?=.*\\d)[a-z0-9]{4,}");
    private static final Pattern RESOLUCION = Pattern.compile("\\d+ms|\\d+p|\\d+x\\d+|\\dk|\\d+hz|\\d+w|\\d+mp");
    private static final Set<String> RUIDO = palabras(
            "monitor monitores gamer gaming pulgadas pulgada pantalla led lcd ips va tn oled qled full fhd uhd qhd wqhd "
                    + "hd 4k 2k hdmi dp displayport vga usb type c plano curvo curva hz ms freesync gsync sync g premium "
                    + "hdr hdr10 widescreen panel nuevo dvi vesa soporte base s p x w profesional oficina 1ms 3ms "
                    + "compatible displayhdr amd borderless bordes frameless flat fast eye rapid adaptive adaptative srgb fullhd uwfhd uwqhd wfhd wuxga dci mhd 5ms 4ms 2ms 0p5ms 0p1ms brillo con sin angulo visualizacion ficha usa usado edge mprt");
    private static final Set<String> EXCLUIDAS = palabras(
            "outlet usado filtro funda brazo soporte base cable adaptador protector limpiador kit combo");

    public TipoDeMonitor() {
        super("Monitor");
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
        return super.descarta(palabra) || palabra.matches("\\d+(p\\d)?") || RESOLUCION.matcher(palabra).matches();
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        boolean conCodigo = n.palabras().stream().anyMatch(w -> CODIGO.matcher(w).matches() && !descarta(w));
        String pulgadas = pulgadas(n);
        if (conCodigo) return Optional.of(List.of(pulgadas));
        String resolucion = resolucion(n);
        if (pulgadas.isEmpty() || resolucion.isEmpty() || n.medida("hz").isEmpty()) return Optional.empty();
        return Optional.of(List.of(pulgadas, resolucion, Math.round(n.medida("hz").get(0)) + "hz"));
    }

    private static String resolucion(NombreNormalizado n) {
        String texto = n.texto();
        if (UHD.matcher(texto).find()) return "uhd";
        if (QHD.matcher(texto).find()) return "qhd";
        return FHD.matcher(texto).find() ? "fhd" : "";
    }

    private static String pulgadas(NombreNormalizado n) {
        if (!n.medida("pulg").isEmpty()) return trim(n.medida("pulg").get(0));
        Matcher m = PULGADAS_SUELTAS.matcher(n.texto());
        return m.find() ? trim(Double.parseDouble(m.group(1))) : "";
    }

    private static String trim(double v) {
        return Long.toString(Math.round(v));
    }
}
