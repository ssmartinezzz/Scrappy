package ar.scraper.catalog;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

public class IndexadorDeAtributos {

    private final AtributosPort port;

    public IndexadorDeAtributos(AtributosPort port) {
        this.port = port;
    }

    public static IndexadorDeAtributos inerte() {
        return new IndexadorDeAtributos(new AtributosPort() {
            @Override
            public int guardar(List<AtributosDeProducto> atributos) {
                return 0;
            }

            @Override
            public List<Product> productosSinAtributos(int limite) {
                return List.of();
            }
        });
    }

    public int indexar(List<Product> productos) {
        List<AtributosPort.AtributosDeProducto> filas = productos.stream()
                .filter(p -> StringUtils.isNotBlank(p.url()))
                .map(p -> new AtributosPort.AtributosDeProducto(p.url(), p.atributos()))
                .toList();
        if (filas.isEmpty()) return 0;
        return port.guardar(filas);
    }
}
