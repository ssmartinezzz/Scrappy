package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ReposicionDeTipos — writes only the rows whose entity differs, in keyset batches")
class ReposicionDeTiposTest {

    private static final String NV3 = "Disco SSD Kingston NV3 1TB M.2 NVMe";
    private static final String ALMACENAMIENTO = "Almacenamiento";

    private static final class PortEnMemoria implements TiposPort {
        private final List<FilaDeTipo> filas = new ArrayList<>();
        private final List<Asignacion> escritas = new ArrayList<>();
        private int lecturas;

        @Override
        public List<FilaDeTipo> filasPorRevisar(Set<String> categorias, String despuesDeUrl, int limite) {
            lecturas++;
            return filas.stream().filter(f -> f.producto().url().compareTo(despuesDeUrl) > 0).limit(limite).toList();
        }

        @Override
        public int asignar(List<Asignacion> asignaciones) {
            escritas.addAll(asignaciones);
            return asignaciones.size();
        }
    }

    private static TiposPort.FilaDeTipo fila(String url, String nombre, String identidadActual) {
        return new TiposPort.FilaDeTipo(
                Product.builder().sitio("Sitio").nombre(nombre).url(url).categoria(ALMACENAMIENTO).subCategoria("").build(),
                identidadActual);
    }

    @Test
    @DisplayName("rows already on the right entity are not written, wrong or missing ones are, across batches")
    void escribeSoloLoQueDifiere() {
        PortEnMemoria port = new PortEnMemoria();
        RegistroDeResolutoresDeTipo registro = RegistroDeResolutoresDeTipo.porDefecto();
        String identidad = registro.resolver(fila("u", NV3, null).producto()).orElseThrow().identidad();
        port.filas.add(fila("https://a", NV3, identidad));
        port.filas.add(fila("https://b", NV3, null));
        port.filas.add(fila("https://c", NV3, "Almacenamiento/otra"));
        port.filas.add(fila("https://d", "Disco SSD 1TB", identidad));
        port.filas.add(fila("https://e", "Disco SSD 1TB", null));

        int escritas = new ReposicionDeTipos(port, registro, 2).reponer();

        assertThat(escritas).isEqualTo(3);
        assertThat(port.escritas).extracting(TiposPort.Asignacion::url).containsExactly("https://b", "https://c", "https://d");
        assertThat(port.escritas.get(2).tipo()).isEmpty();
        assertThat(port.lecturas).isEqualTo(4);
    }

    @Test
    @DisplayName("an empty table reads once and writes nothing")
    void nadaQueRevisar() {
        PortEnMemoria port = new PortEnMemoria();

        assertThat(new ReposicionDeTipos(port, RegistroDeResolutoresDeTipo.porDefecto()).reponer()).isZero();
        assertThat(port.lecturas).isEqualTo(1);
    }
}
