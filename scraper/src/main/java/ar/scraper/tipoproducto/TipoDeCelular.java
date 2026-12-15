package ar.scraper.tipoproducto;

import ar.scraper.atributos.ExtractorDeAtributosCelular;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosCelular;
import ar.scraper.model.atributos.SinAtributos;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.regex.Pattern;

public final class TipoDeCelular extends ResolutorPorModelo {

    private static final ExtractorDeAtributosCelular EXTRACTOR = new ExtractorDeAtributosCelular();
    private static final Set<String> RUIDO = palabras(
            "moto celular celulares smartphone telefono movil liberado libre dual sim android pulgadas gb ram rom camara mp "
                    + "mah nuevo pantalla amoled lcd hd fhd s c p x mb tipo version con sin galaxy nfc lte net4g net5g card prepaid pantone "
                    + "awesome icyblue jetblack shadow silverblue whitesilver blueberry bluberry pistachio violet lime "
                    + "graygreen lightgray olive space fuchsia ice icy glacier glaciar sage peach orient mist mocha sky "
                    + "spruce alaskan arabesque artic atoll chicory coal cocoa cafe coffee cofee evening fuzz hematite "
                    + "martini overture purpura smoke stellar tendril travertine tapestry lily shamrock zinfandel "
                    + "starlit twilight oyster plum nautical nile moonlight laurel koala indigo guava grape dill "
                    + "cuarzo celest bordeaux blackened amazonite ambrosia alcantara oliva petroleo zarzamora sandy "
                    + "seal shaded submarine storm trail wood orange gold deep mountain marine eclipse dazzling cloud "
                    + "coronet dancer country sparking glow gibraltar gribralta horizon intenso lightest navigator "
                    + "neal opal orion palm pure rr neg sm supervooc vintage voyage zephyr");
    private static final Set<String> EXCLUIDAS = palabras(
            "outlet usado combo kit funda vidrio protector cargador cable soporte auricular repuesto reacondicionado "
                    + "pop estabilizador gimbal billetera magsafe acolchado acrilica gabinete puerta bateria cerradura "
                    + "finewoven");
    private static final Pattern PANTALLA = Pattern.compile("\\d{1,2}p\\d{1,2}");
    private static final Pattern CODIGO_DE_FABRICA = Pattern.compile(
            "sm[a-z]?\\d{3}[a-z0-9]*|s\\d{3}[a-z]|xt\\d{4}[a-z]*|(?=.*[a-z])(?=.*\\d)[a-z0-9]{9,}");

    public TipoDeCelular() {
        super("Celular");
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
    protected SortedSet<String> modelo(Product p, NombreNormalizado n) {
        Set<String> capacidades = new HashSet<>();
        if (atributos(p) instanceof AtributosCelular celular) {
            capacidades.add(String.valueOf(celular.ramGb()));
            capacidades.add(String.valueOf(celular.almacenamientoGb()));
        }
        SortedSet<String> modelo = n.residuo(w -> descarta(w) || PANTALLA.matcher(w).matches() || CODIGO_DE_FABRICA.matcher(w).matches(), false);
        for (String c : capacidades) {
            if (Collections.frequency(n.palabras(), c) == 1) modelo.remove(c);
        }
        return modelo;
    }

    private static String red(NombreNormalizado n) {
        boolean cuarta = n.tiene("net4g") || n.tiene("lte");
        boolean quinta = n.tiene("net5g");
        if (cuarta == quinta) return "";
        return cuarta ? "4g" : "5g";
    }

    private static Atributos atributos(Product p) {
        return p.atributos() instanceof SinAtributos ? EXTRACTOR.extraer(p) : p.atributos();
    }

    @Override
    protected Optional<List<String>> facetas(Product p, NombreNormalizado n) {
        if (!(atributos(p) instanceof AtributosCelular celular)) return Optional.empty();
        if (celular.almacenamientoGb() <= 0) return Optional.empty();
        String almacenamiento = celular.almacenamientoGb() + "gb";
        String ram = celular.ramGb() > 0 ? celular.ramGb() + "gbram" : "";
        return Optional.of(List.of(almacenamiento, ram, red(n)));
    }
}
