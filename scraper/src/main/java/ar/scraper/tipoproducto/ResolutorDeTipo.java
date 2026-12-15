package ar.scraper.tipoproducto;

import ar.scraper.model.Product;

import java.util.Optional;
import java.util.Set;

public interface ResolutorDeTipo {

    Set<String> categorias();

    Optional<TipoProducto> resolver(Product p);
}
