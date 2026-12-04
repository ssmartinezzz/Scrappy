package ar.scraper.catalog;

import ar.scraper.model.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class ReposicionDeAtributos {

    private static final Logger LOG = LoggerFactory.getLogger(ReposicionDeAtributos.class);

    static final int LOTE = 2000;

    private final AtributosPort port;
    private final RegistroDeExtractoresDeAtributos registro;
    private final int lote;

    public ReposicionDeAtributos(AtributosPort port, RegistroDeExtractoresDeAtributos registro) {
        this(port, registro, LOTE);
    }

    ReposicionDeAtributos(AtributosPort port, RegistroDeExtractoresDeAtributos registro, int lote) {
        this.port = port;
        this.registro = registro;
        this.lote = lote;
    }

    public int reponer() {
        int repuestos = 0;
        while (true) {
            List<Product> faltantes = port.productosSinAtributos(lote);
            if (faltantes.isEmpty()) break;
            List<AtributosPort.AtributosDeProducto> filas = faltantes.stream()
                    .map(p -> new AtributosPort.AtributosDeProducto(p.url(), registro.extraer(p)))
                    .toList();
            int guardadas = port.guardar(filas);
            if (guardadas == 0) {
                LOG.error("[ATRIBUTOS] Reposicion detenida: {} productos sin atributos y ninguno se pudo guardar",
                        faltantes.size());
                break;
            }
            repuestos += guardadas;
        }
        if (repuestos > 0) LOG.info("[ATRIBUTOS] Repuestos los atributos de {} productos", repuestos);
        return repuestos;
    }
}
