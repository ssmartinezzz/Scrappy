package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;

abstract class ResolutorDePeriferico extends ResolutorPorModelo {

    private static final java.util.regex.Pattern CODIGO = java.util.regex.Pattern.compile(
            "(?=.*[a-z])(?=.*\\d)[a-z0-9]{3,}");
    private static final java.util.regex.Pattern SUFIJO_DE_CATALOGO = java.util.regex.Pattern.compile(
            "\\d{5,}|0+|\\d+hs|\\d+p\\d+(?:mm)?|\\d[a-z]\\d[a-z0-9]*");
    private static final Set<String> RUIDO_COMUN = palabras(
            "gamer gaming usb optico optica botones boton dpi hz ghz bt iluminacion retroiluminado retroiluminada "
                    + "led nuevo oficina pc notebook computadora cable cableado alambrico alambrica inalambrico "
                    + "inalambrica wireless wired bluetooth 2p4 original mb s c p x tipo type version modelo "
                    + "ergonomico ergonomica full size lightspeed swift quiet varios colores stereo surround comic");
    private static final Set<String> INALAMBRICO = palabras("inalambrico inalambrica wireless bluetooth bt");
    private static final Set<String> ALAMBRICO = palabras("alambrico alambrica cableado wired cable");
    private static final Set<String> EXCLUIDAS_COMUN = palabras(
            "outlet usado combo kit pad mousepad alfombrilla funda cable adaptador soporte repuesto protector "
                    + "estuche limpiador");

    private final Set<String> ruidoPropio;
    private final Set<String> excluidas;

    ResolutorDePeriferico(String categoria, Set<String> ruidoPropio, Set<String> excluidasPropias) {
        super(categoria);
        this.ruidoPropio = ruidoPropio;
        Set<String> todas = new java.util.HashSet<>(EXCLUIDAS_COMUN);
        todas.addAll(excluidasPropias);
        this.excluidas = Set.copyOf(todas);
    }

    @Override
    protected final Set<String> ruido() {
        return ruidoPropio;
    }

    @Override
    protected final Set<String> excluidas() {
        return excluidas;
    }

    @Override
    protected boolean descarta(String palabra) {
        return RUIDO_COMUN.contains(palabra) || ruidoPropio.contains(palabra) || SUFIJO_DE_CATALOGO.matcher(palabra).matches();
    }

    protected boolean tieneCodigo(NombreNormalizado n) {
        return n.palabras().stream().anyMatch(w -> CODIGO.matcher(w).matches() && !descarta(w));
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        String conexion = n.tieneAlguna(INALAMBRICO) ? "inalambrico" : "";
        if (tieneCodigo(n)) return Optional.of(List.of(conexion));
        return Optional.of(List.of(n.tieneAlguna(ALAMBRICO) && conexion.isEmpty() ? "alambrico" : conexion));
    }
}
