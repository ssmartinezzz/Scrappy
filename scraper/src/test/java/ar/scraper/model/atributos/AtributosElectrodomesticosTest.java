package ar.scraper.model.atributos;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Celular, Televisor, Heladera, Lavarropas and Electro records — abstention is zero, never negative")
class AtributosElectrodomesticosTest {

    @Test
    @DisplayName("a negative measure collapses to the abstention value in every record")
    void normaliza() {
        assertThat(new AtributosCelular(-1, -2, -3.0)).isEqualTo(new AtributosCelular(0, 0, 0.0));
        assertThat(new AtributosTelevisor(-1.0)).isEqualTo(new AtributosTelevisor(0.0));
        assertThat(new AtributosHeladera(-5).litros()).isZero();
        assertThat(new AtributosLavarropas(-5.0).cargaKg()).isZero();
        assertThat(new AtributosElectro(-1, -1.0)).isEqualTo(new AtributosElectro(0, 0.0));
    }

    @Test
    @DisplayName("the four electro categorias are exactly the ones the extractor covers")
    void categoriasDeElectro() {
        assertThat(AtributosElectro.CATEGORIAS)
                .containsExactlyInAnyOrder("Pequeño Electrodoméstico", "Calefactor", "Aspiradora", "Cocina y Horno",
                        "Cafetera", "Licuadora y Procesadora", "Batidora y Mixer", "Freidora de Aire", "Pava Eléctrica",
                "Tostadora y Sandwichera", "Cuidado Personal", "Plancha y Costura", "Balanza", "Cocina", "Horno", "Anafe", "Microondas");
    }
}
