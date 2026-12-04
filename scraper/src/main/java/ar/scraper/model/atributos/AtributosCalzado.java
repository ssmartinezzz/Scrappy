package ar.scraper.model.atributos;

import ar.scraper.model.atributos.calzado.UsoDeCalzado;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public record AtributosCalzado(UsoDeCalzado uso, String modelo) implements Atributos {

    public static final Set<String> CATEGORIAS = Arrays.stream(UsoDeCalzado.values())
            .map(UsoDeCalzado::categoria).collect(Collectors.toUnmodifiableSet());

    public AtributosCalzado {
        if (uso == null) uso = UsoDeCalzado.DESCONOCIDO;
        modelo = modelo == null ? "" : modelo;
    }

    public boolean conModelo() {
        return !modelo.isEmpty();
    }
}
