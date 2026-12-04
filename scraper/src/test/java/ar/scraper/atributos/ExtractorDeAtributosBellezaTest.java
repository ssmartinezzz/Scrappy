package ar.scraper.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosDesodorante;
import ar.scraper.model.atributos.AtributosPerfume;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.belleza.Concentracion;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosBelleza — volume in ml and concentration for perfumes, volume for deodorants")
class ExtractorDeAtributosBellezaTest {

    private final ExtractorDeAtributosBelleza extractor = new ExtractorDeAtributosBelleza();

    private Object extraer(String categoria, String nombre) {
        return extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre)
                .url("https://x.test/" + nombre).categoria(categoria).rubro("belleza").build());
    }

    @Test
    @DisplayName("covers Perfume and Desodorante only")
    void categorias() {
        assertThat(extractor.categorias()).containsExactlyInAnyOrder("Perfume", "Desodorante");
        assertThat(extraer("Crema", "Crema 100ml")).isEqualTo(SinAtributos.INSTANCIA);
    }

    @Test
    @DisplayName("each concentration word and its synonyms map to one canonical value")
    void concentraciones() {
        assertThat(ConcentracionDePerfume.de("Perfume X EDP 100ml")).isEqualTo(Concentracion.EAU_DE_PARFUM);
        assertThat(ConcentracionDePerfume.de("Perfume X Eau de Parfum 100ml")).isEqualTo(Concentracion.EAU_DE_PARFUM);
        assertThat(ConcentracionDePerfume.de("Perfume X EDT 100ml")).isEqualTo(Concentracion.EAU_DE_TOILETTE);
        assertThat(ConcentracionDePerfume.de("Perfume X Eau de Toilette")).isEqualTo(Concentracion.EAU_DE_TOILETTE);
        assertThat(ConcentracionDePerfume.de("Agua de Colonia Lavanda 170ml")).isEqualTo(Concentracion.COLONIA);
        assertThat(ConcentracionDePerfume.de("Perfume X Eau de Cologne")).isEqualTo(Concentracion.COLONIA);
        assertThat(ConcentracionDePerfume.de("Perfume X Extrait de Parfum")).isEqualTo(Concentracion.EXTRACTO);
        assertThat(ConcentracionDePerfume.de("Perfume Hero Parfum 50ml")).isEqualTo(Concentracion.EXTRACTO);
        assertThat(ConcentracionDePerfume.de("Body Mist Cotton Candy 135ml")).isEqualTo(Concentracion.BODY_SPLASH);
        assertThat(ConcentracionDePerfume.de("Body Splash Vainilla")).isEqualTo(Concentracion.BODY_SPLASH);
    }

    @Test
    @DisplayName("eau de parfum is not read as a bare parfum, and a word that merely contains a keyword does not match")
    void precedenciaYLimites() {
        assertThat(ConcentracionDePerfume.de("Perfume X Eau de Parfum Intense")).isEqualTo(Concentracion.EAU_DE_PARFUM);
        assertThat(ConcentracionDePerfume.de("Perfume Mistral 100ml")).isEqualTo(Concentracion.DESCONOCIDA);
        assertThat(ConcentracionDePerfume.de("Perfume Odyssey Mandarin Sky 100ml Armaf")).isEqualTo(Concentracion.DESCONOCIDA);
        assertThat(ConcentracionDePerfume.de("  ")).isEqualTo(Concentracion.DESCONOCIDA);
    }

    @Test
    @DisplayName("volume is read in ml, cc, litres and fluid ounces, and a combo takes the first one")
    void volumen() {
        assertThat(VolumenEnMl.de("Perfume X 100 ML")).isEqualTo(100);
        assertThat(VolumenEnMl.de("Colonia 1,5 L")).isEqualTo(1500);
        assertThat(VolumenEnMl.de("Perfume X 1.7 oz")).isEqualTo(50);
        assertThat(VolumenEnMl.de("Combo Stone Blue Perfume 100ml + Desodorante 150ml")).isEqualTo(100);
        assertThat(VolumenEnMl.de("Perfume sin medida")).isZero();
        assertThat(VolumenEnMl.de("Perfume 9000 ml")).isZero();
    }

    @Test
    @DisplayName("the extractor builds a perfume record and a deodorant record")
    void registros() {
        assertThat(extraer("Perfume", "Perfume Mia EDT 50ml"))
                .isEqualTo(new AtributosPerfume(50, Concentracion.EAU_DE_TOILETTE));
        assertThat(extraer("Perfume", "Perfume Mia")).isEqualTo(new AtributosPerfume(0, Concentracion.DESCONOCIDA));
        assertThat(extraer("Desodorante", "Desodorante Aerosol 150ml")).isEqualTo(new AtributosDesodorante(150));
    }
}
