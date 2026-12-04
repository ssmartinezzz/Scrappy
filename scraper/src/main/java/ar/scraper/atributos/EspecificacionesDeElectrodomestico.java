package ar.scraper.atributos;

import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosTelevisor;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class EspecificacionesDeElectrodomestico {

    static final double TELEVISOR_PULGADAS_MINIMAS = 15;
    static final double TELEVISOR_PULGADAS_MAXIMAS = 100;
    static final double TELEVISOR_WATTS_MINIMOS = 5;
    static final double TELEVISOR_WATTS_MAXIMOS = 1500;
    static final double HELADERA_LITROS_MINIMOS = 30;
    static final double HELADERA_LITROS_MAXIMOS = 1500;
    static final double LAVARROPAS_KG_MINIMOS = 2;
    static final double LAVARROPAS_KG_MAXIMOS = 30;
    static final double ELECTRO_WATTS_MINIMOS = 5;
    static final double ELECTRO_WATTS_MAXIMOS = 6000;
    static final double ELECTRO_LITROS_MINIMOS = 0.1;
    static final double ELECTRO_LITROS_MAXIMOS = 300;

    private static final Set<Integer> PULGADAS_HABITUALES_DE_TELEVISOR = Set.of(
            19, 22, 24, 28, 32, 39, 40, 42, 43, 45, 48, 49, 50, 55, 58, 60, 65, 70, 75, 77, 82, 83, 85, 86, 98);
    private static final Pattern PULGADAS_PEGADAS_A_LA_MARCA = Pattern.compile(
            "(?<![a-z0-9.,])(\\d{2,3})(?:\"|''|\u201d)");
    private static final Pattern PULGADAS_SUELTAS = Pattern.compile(
            "(?<![a-z0-9.,/+-])(\\d{2,3})(?![a-z0-9.,/+-])(?!\\s?(?:hz|w\\b|cm|mm|k\\b|gb|pulg))");
    private static final Pattern CARGA_DE_LAVASECARROPAS = Pattern.compile(
            "(?<![a-z0-9.,])(\\d+(?:[.,]\\d+)?)\\s?\\+\\s?\\d+(?:[.,]\\d+)?\\s?(?:kg|kgs|kilos?)(?![a-z0-9])");

    private EspecificacionesDeElectrodomestico() {
    }

    static AtributosTelevisor televisor(String nombre) {
        MedidasDeNombre medidas = MedidasDeNombre.de(nombre);
        double pulgadas = medidas.primero("pulg", TELEVISOR_PULGADAS_MINIMAS, TELEVISOR_PULGADAS_MAXIMAS);
        if (pulgadas == 0.0) {
            pulgadas = pulgadasSinUnidad(medidas.texto());
        }
        return new AtributosTelevisor(MedidasDeNombre.redondear(pulgadas, 2),
                (int) Math.round(medidas.primero("pot", TELEVISOR_WATTS_MINIMOS, TELEVISOR_WATTS_MAXIMOS)));
    }

    private static double pulgadasSinUnidad(String texto) {
        Matcher pegadas = PULGADAS_PEGADAS_A_LA_MARCA.matcher(texto);
        if (pegadas.find()) {
            return MedidasDeNombre.acotar(Double.parseDouble(pegadas.group(1)),
                    TELEVISOR_PULGADAS_MINIMAS, TELEVISOR_PULGADAS_MAXIMAS);
        }
        Matcher sueltas = PULGADAS_SUELTAS.matcher(texto);
        while (sueltas.find()) {
            int valor = Integer.parseInt(sueltas.group(1));
            if (PULGADAS_HABITUALES_DE_TELEVISOR.contains(valor)) return valor;
        }
        return 0.0;
    }

    static AtributosHeladera heladera(String nombre) {
        double litros = litros(MedidasDeNombre.de(nombre), HELADERA_LITROS_MINIMOS, HELADERA_LITROS_MAXIMOS);
        return new AtributosHeladera((int) Math.round(litros));
    }

    static AtributosLavarropas lavarropas(String nombre) {
        MedidasDeNombre medidas = MedidasDeNombre.de(nombre);
        Matcher doble = CARGA_DE_LAVASECARROPAS.matcher(medidas.texto());
        double kg = doble.find() ? Double.parseDouble(doble.group(1).replace(',', '.'))
                : medidas.primero("peso", LAVARROPAS_KG_MINIMOS * 1000, LAVARROPAS_KG_MAXIMOS * 1000) / 1000;
        return new AtributosLavarropas(MedidasDeNombre.redondear(
                MedidasDeNombre.acotar(kg, LAVARROPAS_KG_MINIMOS, LAVARROPAS_KG_MAXIMOS), 2));
    }

    static AtributosElectro electro(String nombre) {
        MedidasDeNombre medidas = MedidasDeNombre.de(nombre);
        return new AtributosElectro(
                (int) Math.round(medidas.primero("pot", ELECTRO_WATTS_MINIMOS, ELECTRO_WATTS_MAXIMOS)),
                MedidasDeNombre.redondear(litros(medidas, ELECTRO_LITROS_MINIMOS, ELECTRO_LITROS_MAXIMOS), 3));
    }

    private static double litros(MedidasDeNombre medidas, double minimo, double maximo) {
        return medidas.primero("vol", minimo * 1000, maximo * 1000) / 1000;
    }
}
