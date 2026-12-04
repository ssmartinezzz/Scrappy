package ar.scraper.model.atributos;

import ar.scraper.model.atributos.belleza.Concentracion;

public record AtributosPerfume(int volumenMl, Concentracion concentracion) implements Atributos {

    public static final String CATEGORIA = "Perfume";

    public AtributosPerfume {
        if (volumenMl < 0) volumenMl = 0;
        if (concentracion == null) concentracion = Concentracion.DESCONOCIDA;
    }
}
