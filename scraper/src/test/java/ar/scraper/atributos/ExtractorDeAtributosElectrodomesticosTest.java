package ar.scraper.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosElectro;
import ar.scraper.model.atributos.AtributosHeladera;
import ar.scraper.model.atributos.AtributosLavarropas;
import ar.scraper.model.atributos.AtributosTelevisor;
import ar.scraper.model.atributos.SinAtributos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosElectrodomesticos — television, fridge, washer and appliance measures from the name")
class ExtractorDeAtributosElectrodomesticosTest {

    private final ExtractorDeAtributosElectrodomesticos extractor = new ExtractorDeAtributosElectrodomesticos();

    private Object extraer(String categoria, String sub, String nombre) {
        return extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre).url("https://x.test/" + nombre)
                .categoria(categoria).subCategoria(sub).rubro("hogar").build());
    }

    @Test
    @DisplayName("covers the three single-family categorias and the four electro categorias")
    void categorias() {
        assertThat(extractor.categorias()).containsExactlyInAnyOrder("TV y Audio", "Heladera", "Lavarropas",
                "Pequeño Electrodoméstico", "Calefactor", "Aspiradora", "Cocina y Horno",
                "Cafetera", "Licuadora y Procesadora", "Batidora y Mixer", "Freidora de Aire", "Pava Eléctrica",
                "Tostadora y Sandwichera", "Cuidado Personal", "Plancha y Costura", "Balanza", "Cocina", "Horno", "Anafe", "Microondas",
                "Freezer", "Cava y Exhibidora", "Secarropas", "Lavavajillas");
        assertThat(extraer("Perfume", "", "Perfume 100ml")).isEqualTo(SinAtributos.INSTANCIA);
    }

    @Test
    @DisplayName("a television reads its size in inches, with the unit glued to the brand or standing alone")
    void televisor() {
        assertThat(extraer("TV y Audio", "Televisor", "Smart TV Samsung QLED 4k UHD 75” QN75Q7FAAG"))
                .isEqualTo(new AtributosTelevisor(75.0));
        assertThat(extraer("TV y Audio", "Televisor", "Smart Tv 55\" Samsung 4k Crystal Uhd"))
                .isEqualTo(new AtributosTelevisor(55.0));
        assertThat(extraer("TV y Audio", "Televisor", "TV.LED 43\"NOBLEX DV43X7180 FHD SMART"))
                .isEqualTo(new AtributosTelevisor(43.0));
        assertThat(extraer("TV y Audio", "Televisor", "Smart TV Philips 32 Phd6910/77 LED HD Titan"))
                .isEqualTo(new AtributosTelevisor(32.0));
        assertThat(extraer("TV y Audio", "Televisor", "Smart Tv Hisense 50 Pulgadas Led 4k 60 Hz"))
                .isEqualTo(new AtributosTelevisor(50.0));
    }

    @Test
    @DisplayName("a bare number is a television size only when it is a size a television comes in")
    void televisorSinUnidad() {
        assertThat(extraer("TV y Audio", "Televisor", "Smart Tv Led 4k 123 Modelo X")).isEqualTo(new AtributosTelevisor(0.0));
        assertThat(extraer("TV y Audio", "Televisor", "Smart Tv Led 100 Hz Modelo X")).isEqualTo(new AtributosTelevisor(0.0));
    }

    @Test
    @DisplayName("an out-of-range size abstains and a power in the name is not read")
    void televisorFueraDeRango() {
        assertThat(extraer("TV y Audio", "Televisor", "Smart Tv 150\" Gigante")).isEqualTo(new AtributosTelevisor(0.0));
        assertThat(extraer("TV y Audio", "Televisor", "Smart Tv 32\" 90W")).isEqualTo(new AtributosTelevisor(32.0));
    }

    @Test
    @DisplayName("a speaker or a mount in TV y Audio carries no television fact")
    void noEsTelevisor() {
        assertThat(extraer("TV y Audio", "Parlante", "Parlante Bluetooth 500W 12\"")).isEqualTo(new AtributosTelevisor(0.0));
        assertThat(extraer("TV y Audio", "Soporte", "Soporte TV 32 a 55 pulgadas")).isEqualTo(new AtributosTelevisor(0.0));
        assertThat(extraer("TV y Audio", "", "Smart Tv 43\"")).isEqualTo(new AtributosTelevisor(0.0));
    }

    @Test
    @DisplayName("a fridge reads litres from every spelling, and in a gross/net pair takes the one that carries the unit")
    void heladera() {
        assertThat(extraer("Heladera", "Heladera", "Heladera Bgh 397L Brs400i1a Inoxidable")).isEqualTo(new AtributosHeladera(397));
        assertThat(extraer("Heladera", "Heladera", "Heladera Combi BGH No Frost 312 lt Inox")).isEqualTo(new AtributosHeladera(312));
        assertThat(extraer("Heladera", "Freezer", "Freezer Mihura 98 Lts Mif-100 Horizontal Gris")).isEqualTo(new AtributosHeladera(98));
        assertThat(extraer("Heladera", "Heladera", "Heladera Whirlpool Top Freezer 407 / 386 Lts")).isEqualTo(new AtributosHeladera(386));
        assertThat(extraer("Heladera", "Heladera", "Heladera Samsung RT38 407 L Con Freezer")).isEqualTo(new AtributosHeladera(407));
    }

    @Test
    @DisplayName("a wine cooler counted in bottles and a bar fridge under the floor abstain")
    void heladeraSinLitros() {
        assertThat(extraer("Heladera", "Cava", "Cava De Vino Electrolux 12 Botellas")).isEqualTo(new AtributosHeladera(0));
        assertThat(extraer("Heladera", "Heladera", "Heladera Conservadora Atma Vintage 6 Lts")).isEqualTo(new AtributosHeladera(0));
    }

    @Test
    @DisplayName("a washer reads its load in kilos with a decimal comma or point, and a washer-dryer takes the wash load")
    void lavarropas() {
        assertThat(extraer("Lavarropas", "Lavarropas", "Lavarropas Candy CSTG47 7kg 1400RPM")).isEqualTo(new AtributosLavarropas(7.0));
        assertThat(extraer("Lavarropas", "Lavarropas", "Lavarropas Carga Superior 6,5 Kg 800 RPM Drean")).isEqualTo(new AtributosLavarropas(6.5));
        assertThat(extraer("Lavarropas", "Lavarropas", "Lavarropas SmartLife WM26I0651200W 6.5KG 1200RPM")).isEqualTo(new AtributosLavarropas(6.5));
        assertThat(extraer("Lavarropas", "Lavarropas", "Lavasecarropas Candy 13+8Kg Inverter Carga Frontal")).isEqualTo(new AtributosLavarropas(13.0));
        assertThat(extraer("Lavarropas", "Lavavajillas", "Lavavajillas BGH 14 Cubiertos Silver")).isEqualTo(new AtributosLavarropas(0.0));
    }

    @Test
    @DisplayName("litres in a washer name are noise and a load outside the range abstains")
    void lavarropasRuido() {
        assertThat(extraer("Lavarropas", "Lavavajillas", "Lavavajillas Drean Dish 12.2 LTB 12 cubiertos")).isEqualTo(new AtributosLavarropas(0.0));
        assertThat(extraer("Lavarropas", "Lavarropas", "Lavarropas 50kg Industrial")).isEqualTo(new AtributosLavarropas(0.0));
        assertThat(extraer("Lavarropas", "Lavarropas", "Lavarropas 1kg Portatil")).isEqualTo(new AtributosLavarropas(0.0));
    }

    @Test
    @DisplayName("an appliance reads watts and litres, converting millilitres and ounces to litres")
    void electro() {
        assertThat(extraer("Pequeño Electrodoméstico", "Pava Eléctrica", "Pava Eléctrica Digital 1.7 lt 2200 W"))
                .isEqualTo(new AtributosElectro(2200, 1.7));
        assertThat(extraer("Pequeño Electrodoméstico", "Licuadora y Exprimidor", "Licuadora Personal 250W 22 oz Negro"))
                .isEqualTo(new AtributosElectro(250, 0.651));
        assertThat(extraer("Pequeño Electrodoméstico", "Batidora y Mixer", "Mixer 3 en 1 600ml 600W"))
                .isEqualTo(new AtributosElectro(600, 0.6));
        assertThat(extraer("Calefactor", "Panel", "Panel Calefactor Vidrio 2000 W Digital")).isEqualTo(new AtributosElectro(2000, 0.0));
        assertThat(extraer("Aspiradora", "", "Aspiradora Profesional NT 20/1 Karcher 1400 w Polvo Líquido")).isEqualTo(new AtributosElectro(1400, 0.0));
        assertThat(extraer("Cocina y Horno", "Horno", "Horno Florencia 7867e 63lts Empotable")).isEqualTo(new AtributosElectro(0, 63.0));
    }

    @Test
    @DisplayName("a model code that ends in W is not a power, and kcal is not watts")
    void electroRuido() {
        assertThat(extraer("Pequeño Electrodoméstico", "Cafetera", "Cafetera SmartLife SL-MF200W80WB")).isEqualTo(new AtributosElectro(0, 0.0));
        assertThat(extraer("Calefactor", "Sin Salida", "Calefactor Sin Salida Volcan 4000 Kcal/H")).isEqualTo(new AtributosElectro(0, 0.0));
        assertThat(extraer("Pequeño Electrodoméstico", "Freidora", "Freidora 90000W")).isEqualTo(new AtributosElectro(0, 0.0));
    }

    @Test
    @DisplayName("the electro record is the same for all four categorias")
    void mismasCuatroCategorias() {
        for (String categoria : AtributosElectro.CATEGORIAS) {
            assertThat(extraer(categoria, "", "Equipo 1500W 2 Lts")).isEqualTo(new AtributosElectro(1500, 2.0));
        }
    }
}
