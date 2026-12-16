package ar.scraper.tipoproducto;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class ReposicionDeTipos {

    private static final Logger LOG = LoggerFactory.getLogger(ReposicionDeTipos.class);

    static final int LOTE = 2000;

    private final TiposPort port;
    private final RegistroDeResolutoresDeTipo registro;
    private final int lote;

    public ReposicionDeTipos(TiposPort port, RegistroDeResolutoresDeTipo registro) {
        this(port, registro, LOTE);
    }

    ReposicionDeTipos(TiposPort port, RegistroDeResolutoresDeTipo registro, int lote) {
        this.port = port;
        this.registro = registro;
        this.lote = lote;
    }

    public int reponer() {
        int escritas = 0;
        String ultima = "";
        while (true) {
            List<TiposPort.FilaDeTipo> filas = port.filasPorRevisar(registro.categorias(), ultima, lote);
            if (filas.isEmpty()) break;
            ultima = filas.get(filas.size() - 1).producto().url();
            List<TiposPort.Asignacion> cambios = new ArrayList<>();
            for (TiposPort.FilaDeTipo f : filas) {
                Optional<TipoProducto> tipo = registro.resolver(f.producto());
                if (!Objects.equals(f.claveActual(), tipo.map(TipoProducto::identidad).orElse(null))) {
                    cambios.add(new TiposPort.Asignacion(f.producto().url(), tipo));
                }
            }
            if (!cambios.isEmpty()) escritas += port.asignar(cambios);
        }
        if (escritas > 0) LOG.info("[TIPOS] Repuesto el tipo de {} productos", escritas);
        return escritas;
    }
}
