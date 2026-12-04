package ar.scraper.atributos;

import ar.scraper.model.atributos.AtributosCelular;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class EspecificacionesDeCelular {

    static final double RAM_MINIMA_GB = 1;
    static final double RAM_MAXIMA_GB = 24;
    static final double PULGADAS_MINIMAS = 4;
    static final double PULGADAS_MAXIMAS = 8;
    static final double BATERIA_MINIMA_MAH = 1000;
    static final double BATERIA_MAXIMA_MAH = 10000;

    private static final Set<Integer> RAM_HABITUAL = Set.of(1, 2, 3, 4, 6, 8, 10, 12, 16, 18, 24);
    private static final Set<Integer> ALMACENAMIENTO_HABITUAL = Set.of(32, 64, 128, 256, 512, 1000, 1024, 2048);

    private static final Pattern RAM_Y_ALMACENAMIENTO = Pattern.compile(
            "(?<![a-z0-9.,])(\\d{1,2})\\s?(?:gb)?\\s?[/+]\\s?(\\d{2,4})\\s?(gb|tb)?(?![a-z0-9])");

    private static final Pattern PALABRA_RAM = Pattern.compile("\\bram\\b");

    private EspecificacionesDeCelular() {
    }

    static AtributosCelular de(String nombre) {
        MedidasDeNombre medidas = MedidasDeNombre.de(nombre);
        int[] memoria = memoria(medidas);
        return new AtributosCelular(memoria[0], memoria[1],
                MedidasDeNombre.redondear(medidas.primero("pulg", PULGADAS_MINIMAS, PULGADAS_MAXIMAS), 2),
                (int) Math.round(medidas.primero("mah", BATERIA_MINIMA_MAH, BATERIA_MAXIMA_MAH)));
    }

    private static int[] memoria(MedidasDeNombre medidas) {
        Matcher m = RAM_Y_ALMACENAMIENTO.matcher(medidas.texto());
        while (m.find()) {
            int ram = Integer.parseInt(m.group(1));
            int almacenamiento = Integer.parseInt(m.group(2)) * ("tb".equals(m.group(3)) ? 1024 : 1);
            if (RAM_HABITUAL.contains(ram) && ALMACENAMIENTO_HABITUAL.contains(almacenamiento)) {
                return new int[]{almacenamiento, ram};
            }
        }
        double almacenamiento = 0;
        double ram = 0;
        for (double gb : medidas.valores("cap")) {
            if (almacenamiento == 0 && ALMACENAMIENTO_HABITUAL.contains((int) gb) && gb == Math.rint(gb)) {
                almacenamiento = gb;
            } else if (ram == 0 && MedidasDeNombre.acotar(gb, RAM_MINIMA_GB, RAM_MAXIMA_GB) > 0) {
                ram = gb;
            }
        }
        if (almacenamiento == 0 && !PALABRA_RAM.matcher(medidas.texto()).find()) ram = 0;
        return new int[]{(int) almacenamiento, (int) ram};
    }
}
