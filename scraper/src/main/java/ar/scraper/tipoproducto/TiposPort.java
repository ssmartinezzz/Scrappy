package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface TiposPort {

    record FilaDeTipo(Product producto, String claveActual) {
    }

    record Asignacion(String url, Optional<TipoProducto> tipo) {
    }

    List<FilaDeTipo> filasPorRevisar(Set<String> categorias, String despuesDeUrl, int limite);

    int asignar(List<Asignacion> asignaciones);
}
