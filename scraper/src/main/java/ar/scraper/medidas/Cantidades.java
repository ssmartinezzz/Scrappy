package ar.scraper.medidas;

import java.util.function.ObjDoubleConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Cantidades {

    private static final Pattern CANTIDAD = Pattern.compile(
            "(?<![a-wyz0-9.,])" + Numeros.NUM + "\\s?([a-z]+|''|\"|\u201d)(?![a-z0-9])");

    private Cantidades() {
    }

    public static String extraer(String texto, ObjDoubleConsumer<String> destino) {
        Matcher m = CANTIDAD.matcher(texto);
        StringBuilder sb = null;
        int ultimo = 0;
        while (m.find()) {
            Unidad u = Unidades.de(m.group(2));
            if (u == null) continue;
            destino.accept(u.dimension(), Numeros.parsear(m.group(1)) * u.factor());
            if (sb == null) sb = new StringBuilder();
            sb.append(texto, ultimo, m.start()).append(' ');
            ultimo = m.end();
        }
        return sb == null ? texto : sb.append(texto, ultimo, texto.length()).toString();
    }
}
