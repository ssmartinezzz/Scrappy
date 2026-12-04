package ar.scraper.atributos;

import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.SinAtributos;

import java.util.Set;

public final class ExtractorDeAtributosHogar implements ExtractorDeAtributos {

    static final double PINTURA_LITROS_MINIMOS = 0.01;
    static final double PINTURA_LITROS_MAXIMOS = 250;
    static final double ILUMINACION_WATTS_MINIMOS = 0.1;
    static final double ILUMINACION_WATTS_MAXIMOS = 2000;

    @Override
    public Set<String> categorias() {
        return Set.of(AtributosColchon.CATEGORIA, AtributosPintura.CATEGORIA, AtributosIluminacion.CATEGORIA);
    }

    @Override
    public Atributos extraer(Product p) {
        return switch (p.categoria()) {
            case AtributosColchon.CATEGORIA -> MedidasDeColchon.de(p.nombre());
            case AtributosPintura.CATEGORIA -> pintura(p.nombre());
            case AtributosIluminacion.CATEGORIA -> iluminacion(p.nombre());
            default -> SinAtributos.INSTANCIA;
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
