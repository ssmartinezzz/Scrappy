package ar.scraper.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCelular;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosCelular — storage, RAM, screen and battery of a smartphone, nothing for an accessory")
class ExtractorDeAtributosCelularTest {

    private final ExtractorDeAtributosCelular extractor = new ExtractorDeAtributosCelular();

    private Object extraer(String sub, String nombre) {
        return extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre).url("https://x.test/" + nombre)
                .categoria("Celular").subCategoria(sub).rubro("tecnologia").build());
    }

    private AtributosCelular smartphone(String nombre) {
        return (AtributosCelular) extraer("Smartphone", nombre);
    }

    @Test
    @DisplayName("covers Celular only")
    void categorias() {
        assertThat(extractor.categorias()).containsExactly("Celular");
    }

    @Test
    @DisplayName("storage and RAM are read from the labelled form")
    void formaEtiquetada() {
        assertThat(smartphone("Celular Xiaomi Poco X8 Pro 5G 512GB 12GB RAM 6.59 Pulgadas 50MP"))
                .isEqualTo(new AtributosCelular(512, 12, 6.59, 0));
        assertThat(smartphone("Celular Xiaomi Redmi Note 15 4G 8 Gb 256 Gb Dual Sim"))
                .isEqualTo(new AtributosCelular(256, 8, 0.0, 0));
        assertThat(smartphone("Celular Motorola G15 6.7'' 4GB 256GB Gris"))
                .isEqualTo(new AtributosCelular(256, 4, 6.7, 0));
    }

    @Test
    @DisplayName("the N/M form gives RAM first and storage second, with or without a unit on the first number")
    void formaConBarra() {
        assertThat(smartphone("Moto Motorola Razr70 Ultra Orient Blue 12/512gb")).isEqualTo(new AtributosCelular(512, 12, 0.0, 0));
        assertThat(smartphone("Celular Xiaomi Redmi Titan 14t 12/512 6.67\"")).isEqualTo(new AtributosCelular(512, 12, 6.67, 0));
        assertThat(smartphone("ZTE V60 DESIGN VIOLET 6/256GB")).isEqualTo(new AtributosCelular(256, 6, 0.0, 0));
        assertThat(smartphone("Celular Samsung Galaxy A07 Green 4gb+64gb")).isEqualTo(new AtributosCelular(64, 4, 0.0, 0));
    }

    @Test
    @DisplayName("the labelled form is order independent and a terabyte is 1024 GB")
    void ordenYTerabytes() {
        assertThat(smartphone("Celular XIAOMI POCO X8 PRO MAX 512gb/12gb nuevo")).isEqualTo(new AtributosCelular(512, 12, 0.0, 0));
        assertThat(smartphone("Celular Apple iPhone 17 Pro Max 1TB 12GB RAM")).isEqualTo(new AtributosCelular(1024, 12, 0.0, 0));
    }

    @Test
    @DisplayName("a lone small capacity is RAM only when the name says RAM, and a lone big one is storage")
    void capacidadSola() {
        assertThat(smartphone("Celular Samsung Galaxy A17 128GB Light Blue")).isEqualTo(new AtributosCelular(128, 0, 0.0, 0));
        assertThat(smartphone("Celular X 8GB RAM")).isEqualTo(new AtributosCelular(0, 8, 0.0, 0));
        assertThat(smartphone("Celular X 8GB")).isEqualTo(new AtributosCelular(0, 0, 0.0, 0));
    }

    @Test
    @DisplayName("battery is read in mAh, with a thousands dot")
    void bateria() {
        assertThat(smartphone("Celular Y 128GB 5000mAh").bateriaMah()).isEqualTo(5000);
        assertThat(smartphone("Celular Y 128GB 5.000 mAh").bateriaMah()).isEqualTo(5000);
        assertThat(smartphone("Celular Y 128GB 50 mAh").bateriaMah()).isZero();
    }

    @Test
    @DisplayName("an out-of-range storage, RAM or screen abstains instead of guessing")
    void fueraDeRango() {
        assertThat(smartphone("Celular Z 265GB 99GB RAM 12 Pulgadas")).isEqualTo(new AtributosCelular(0, 0, 0.0, 0));
        assertThat(smartphone("Celular Z 100/200gb")).isEqualTo(new AtributosCelular(0, 0, 0.0, 0));
    }

    @Test
    @DisplayName("a case, a cable or a charger never gets a battery or any other phone fact, whatever its sub or name says")
    void accesorios() {
        AtributosCelular nada = new AtributosCelular(0, 0, 0.0, 0);
        assertThat(extraer("Funda", "Funda Silicone Case iPhone 15 128GB 6.1\"")).isEqualTo(nada);
        assertThat(extraer("Cargador", "Cargador Rapido 20W Samsung")).isEqualTo(nada);
        assertThat(extraer("Batería Externa", "Power Bank 20000mAh")).isEqualTo(nada);
        assertThat(extraer("", "Celular Samsung 128GB")).isEqualTo(nada);
        assertThat(smartphone("Correa para celular gris de 1,5m y 8,5mm ajustable NISUTA")).isEqualTo(nada);
    }
}
