package ar.scraper.model.atributos;

import java.util.Set;

public record AtributosJuguete(String franquicia) implements Atributos {

    public static final Set<String> CATEGORIAS = Set.of(
            "Juguete", "LEGO", "Peluche", "Figura Coleccionable", "Juego de Mesa", "Rompecabezas", "TCG");

    public AtributosJuguete {
        franquicia = franquicia == null ? "" : franquicia;
    }

    public boolean conFranquicia() {
        return !franquicia.isEmpty();
    }
}
