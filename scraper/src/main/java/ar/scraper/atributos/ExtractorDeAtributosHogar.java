package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.SinAtributos;

import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ExtractorDeAtributosHogar implements ExtractorDeAtributos {

    static final double PINTURA_LITROS_MINIMOS = 0.01;
    static final double PINTURA_LITROS_MAXIMOS = 250;
    static final double ILUMINACION_WATTS_MINIMOS = 0.1;
    static final double ILUMINACION_WATTS_MAXIMOS = 2000;

    @Override
    public Set<String> categorias() {
        return Stream.concat(Stream.of(AtributosColchon.CATEGORIA, AtributosPintura.CATEGORIA),
                        AtributosIluminacion.CATEGORIAS.stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    @Override
    public Atributos extraer(Product p) {
        return switch (p.categoria()) {
            case AtributosColchon.CATEGORIA -> MedidasDeColchon.de(p.nombre());
            case AtributosPintura.CATEGORIA -> pintura(p.nombre());
            default -> AtributosIluminacion.CATEGORIAS.contains(p.categoria())
                    ? iluminacion(p.nombre()) : SinAtributos.INSTANCIA;
        };
    }

    private static AtributosPintura pintura(String nombre) {
        double ml = MedidasDeNombre.de(nombre)
                .primero("vol", PINTURA_LITROS_MINIMOS * 1000, PINTURA_LITROS_MAXIMOS * 1000);
        return new AtributosPintura(MedidasDeNombre.redondear(ml / 1000, 3));
    }

    private static AtributosIluminacion iluminacion(String nombre) {
        double watts = MedidasDeNombre.de(nombre).primero("pot", ILUMINACION_WATTS_MINIMOS, ILUMINACION_WATTS_MAXIMOS);
        return new AtributosIluminacion(MedidasDeNombre.redondear(watts, 2));
    }
}
