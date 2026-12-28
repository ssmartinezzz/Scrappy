package ar.scraper.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosColchon;
import ar.scraper.model.atributos.AtributosIluminacion;
import ar.scraper.model.atributos.AtributosPintura;
import ar.scraper.model.atributos.SinAtributos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosHogar — mattress dimensions in cm, paint litres, lamp watts")
class ExtractorDeAtributosHogarTest {

    private final ExtractorDeAtributosHogar extractor = new ExtractorDeAtributosHogar();

    private Object extraer(String categoria, String sub, String nombre) {
        return extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre).url("https://x.test/" + nombre)
                .categoria(categoria).subCategoria(sub).rubro("hogar").build());
    }

    private Object colchon(String nombre) {
        return extraer("Colchón", "", nombre);
    }

    @Test
    @DisplayName("covers Colchón, Pintura and the lighting categorias only")
    void categorias() {
        assertThat(extractor.categorias()).containsExactlyInAnyOrder("Colchón", "Pintura", "Iluminación",
                "Lámpara y Aplique", "Lamparita", "Reflector", "Iluminación de Exterior", "Tira LED y Accesorio de Iluminación");
        assertThat(extraer("Sillon", "", "Sillon 2x1 3 L 100W")).isEqualTo(SinAtributos.INSTANCIA);
    }

    @Test
    @DisplayName("a width by length name without a unit is centimetres, with the smaller side as the width")
    void anchoPorLargo() {
        assertThat(colchon("Colchon de Resortes King Koil Brighton 90X190")).isEqualTo(new AtributosColchon(90, 190, 0));
        assertThat(colchon("Colchón Compactado Zafiro Queen Size 160 x 200 cm")).isEqualTo(new AtributosColchon(160, 200, 0));
        assertThat(colchon("Colchón 1 Plaza y Media Resorte Inducol Delta (100x190)")).isEqualTo(new AtributosColchon(100, 190, 0));
        assertThat(colchon("Colchon 200 x 140 cm")).isEqualTo(new AtributosColchon(140, 200, 0));
    }

    @Test
    @DisplayName("three numbers give the smallest as the height, in any order and with any unit")
    void conAlto() {
        assertThat(colchon("Colchón + Sommier Reno 2 Plazas 140X190X59 Cm Kavanag")).isEqualTo(new AtributosColchon(140, 190, 59));
        assertThat(colchon("Colchon 1P Nimbus Firm 90X190X26")).isEqualTo(new AtributosColchon(90, 190, 26));
        assertThat(colchon("Colchón de Espuma Cannon 1 Plaza Tropical 190 x80 x18 cm")).isEqualTo(new AtributosColchon(80, 190, 18));
        assertThat(colchon("Sommier + Colchon Inducol Jubilo Fucsia 0.80X0.20X1.90")).isEqualTo(new AtributosColchon(80, 190, 20));
        assertThat(colchon("Colchon 1,40 x 1,90 x 0,25 m")).isEqualTo(new AtributosColchon(140, 190, 25));
        assertThat(colchon("Colchon 1400 x 1900 x 250 mm")).isEqualTo(new AtributosColchon(140, 190, 25));
    }

    @Test
    @DisplayName("a pair in metres whose small side is a thickness is width and height with no length")
    void anchoYAlto() {
        assertThat(colchon("Colchon Inducol Superman 0.80X0.18")).isEqualTo(new AtributosColchon(80, 0, 18));
        assertThat(colchon("Colchon Inducol Pyxis 1.00X0.24")).isEqualTo(new AtributosColchon(100, 0, 24));
    }

    @Test
    @DisplayName("the size class of the sub_categoria is never read from the name and never changes the dimensions")
    void noDerivaLaClase() {
        assertThat(extraer("Colchón", "King", "Colchon Zafiro 1 Plaza 80x190")).isEqualTo(new AtributosColchon(80, 190, 0));
        assertThat(colchon("Colchón de Resortes Inducol Le Mans 1 plaza")).isEqualTo(new AtributosColchon(0, 0, 0));
        assertThat(colchon("Colchon Matte Agua")).isEqualTo(new AtributosColchon(0, 0, 0));
    }

    @Test
    @DisplayName("numbers that cannot be a mattress abstain, and a later valid size is still found")
    void fueraDeRango() {
        assertThat(colchon("Colchon 5x5")).isEqualTo(new AtributosColchon(0, 0, 0));
        assertThat(colchon("Colchon 100x190x200")).isEqualTo(new AtributosColchon(0, 0, 0));
        assertThat(colchon("Colchon 600x900")).isEqualTo(new AtributosColchon(0, 0, 0));
        assertThat(colchon("Kit 3x3 Colchon 140x190")).isEqualTo(new AtributosColchon(140, 190, 0));
    }

    @Test
    @DisplayName("paint litres come from litres, millilitres, cc and cm3, and a kilo or gram paint has no litres")
    void pintura() {
        assertThat(extraer("Pintura", "", "Látex Cielorraso Tersuave 4 Lt")).isEqualTo(new AtributosPintura(4.0));
        assertThat(extraer("Pintura", "", "Cetol Classic Satinado 20 L Nogal")).isEqualTo(new AtributosPintura(20.0));
        assertThat(extraer("Pintura", "", "Esmalte Protector Metal Blanco 946 Ml Rust-Oleum")).isEqualTo(new AtributosPintura(0.946));
        assertThat(extraer("Pintura", "", "Barniz Transparente Brillante 400 Cc Krylon")).isEqualTo(new AtributosPintura(0.4));
        assertThat(extraer("Pintura", "", "Aerosol Alta Temperatura Blanco Tersuave 440 Cm3")).isEqualTo(new AtributosPintura(0.44));
        assertThat(extraer("Pintura", "", "Pintura Látex Interior Blanco Mate 25 Kg Venier")).isEqualTo(new AtributosPintura(0.0));
        assertThat(extraer("Pintura", "", "Aerosol Tuning Negro Brillante 310 Grs Krylon")).isEqualTo(new AtributosPintura(0.0));
    }

    @Test
    @DisplayName("a pack name takes the first volume and an absurd one abstains")
    void pinturaCasosBorde() {
        assertThat(extraer("Pintura", "", "Entonador Liquido Color Tone 50ml Sherwin Williams")).isEqualTo(new AtributosPintura(0.05));
        assertThat(extraer("Pintura", "", "Pintura 9000 L Industrial")).isEqualTo(new AtributosPintura(0.0));
        assertThat(extraer("Pintura", "", "Entonador para Pintura Tonalba 120 Cm X 3 Uni Cedro")).isEqualTo(new AtributosPintura(0.0));
    }

    @Test
    @DisplayName("lamp watts keep their decimals and ignore a model code that ends in W")
    void iluminacion() {
        assertThat(extraer("Iluminación", "Aplique", "Aplique Led Difusor Riel Magne Skyline 16w 2700k")).isEqualTo(new AtributosIluminacion(16.0));
        assertThat(extraer("Iluminación", "Lamparita", "Led Bulbo Cálida E27 7 W Ledvance")).isEqualTo(new AtributosIluminacion(7.0));
        assertThat(extraer("Iluminación", "Velador", "Lámpara Infantil Led Luz Cálida 2.5 W Táctil")).isEqualTo(new AtributosIluminacion(2.5));
        assertThat(extraer("Iluminación", "Lamparita", "Lámpara Foco Led 6w Luz Cálida Pack x4 Unidades")).isEqualTo(new AtributosIluminacion(6.0));
        assertThat(extraer("Iluminación", "", "Fuente Switching Dimerizable Dali 24v 60w Slim")).isEqualTo(new AtributosIluminacion(60.0));
        assertThat(extraer("Iluminación", "Plafón", "plafon cardanico 2l ar11 chapa negro")).isEqualTo(new AtributosIluminacion(0.0));
        assertThat(extraer("Iluminación", "Spot", "Spot Embutido GU10 AR11W Negro")).isEqualTo(new AtributosIluminacion(0.0));
        assertThat(extraer("Iluminación", "Reflector", "Reflector 5000W Industrial")).isEqualTo(new AtributosIluminacion(0.0));
    }
}
