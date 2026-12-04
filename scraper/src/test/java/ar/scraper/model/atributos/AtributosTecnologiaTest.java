package ar.scraper.model.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("AtributosTecnologia — family records assemble a TechSpecs and consumers read it through specsDe")
class AtributosTecnologiaTest {

    private static Product conAtributos(Atributos atributos) {
        return Product.builder().sitio("S").nombre("n").precio(1).url("u").atributos(atributos).build();
    }

    @Test
    @DisplayName("a product without technology attributes reads TechSpecs.EMPTY")
    void sinAtributosLeeEmpty() {
        assertThat(AtributosTecnologia.specsDe(conAtributos(SinAtributos.INSTANCIA))).isSameAs(TechSpecs.EMPTY);
    }

    @Test
    @DisplayName("a CPU record assembles exactly its family fields and leaves the rest as abstention")
    void cpuArmaSusCampos() {
        AtributosCpu cpu = new AtributosCpu("AM5", Gama.ALTA, 9, "AMD", 7, "ryzen 7 9700x", 1200, 900);

        TechSpecs esperado = TechSpecs.builder().socket("AM5").gama(Gama.ALTA).generacion(9).marcaChip("AMD")
                .nivel(7).modelo("ryzen 7 9700x").rendimiento(1200).rendimientoGaming(900).build();

        assertThat(AtributosTecnologia.specsDe(conAtributos(cpu))).isEqualTo(esperado);
    }

    @Test
    @DisplayName("a PSU record carries watts and certification only")
    void fuenteArmaSusCampos() {
        AtributosFuente fuente = new AtributosFuente(750, Certificacion.GOLD);

        assertThat(fuente.specs()).isEqualTo(TechSpecs.builder().watts(750).certificacion(Certificacion.GOLD).build());
    }

    @Test
    @DisplayName("a cooler record sorts and de-duplicates its sockets so equal coolers are equal")
    void coolerNormalizaLosSockets() {
        AtributosCooler a = new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4,
                List.of("LGA1700", "AM4", "AM4"));
        AtributosCooler b = new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.TORRE, 4,
                List.of("AM4", "LGA1700"));

        assertThat(a.socketsSoportados()).containsExactly("AM4", "LGA1700");
        assertThat(a).isEqualTo(b);
    }

    @Test
    @DisplayName("a cooler record copies its socket list defensively and treats null as empty")
    void coolerCopiaLaLista() {
        List<String> origen = new ArrayList<>(List.of("AM4"));
        AtributosCooler cooler = new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.DESCONOCIDA, 6, origen);
        origen.add("AM5");

        assertThat(cooler.socketsSoportados()).containsExactly("AM4");
        assertThat(new AtributosCooler(TipoCooler.AIRE, 0, ClaseDisipador.DESCONOCIDA, 0, null).socketsSoportados())
                .isEmpty();
    }
}
