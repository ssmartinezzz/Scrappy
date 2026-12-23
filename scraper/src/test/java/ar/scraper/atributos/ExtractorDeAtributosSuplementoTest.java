package ar.scraper.atributos;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.Atributos;
import ar.scraper.model.atributos.AtributosSuplemento;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.model.atributos.suplemento.FamiliaDeTamanio;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosSuplemento — one subtipo taxonomy and the pack size, from name and categoria")
class ExtractorDeAtributosSuplementoTest {

    private final ExtractorDeAtributosSuplemento extractor = new ExtractorDeAtributosSuplemento();

    private AtributosSuplemento extraer(String categoria, String nombre) {
        Atributos a = extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre)
                .url("https://x.test/" + nombre).categoria(categoria).rubro("suplementos").build());
        return (AtributosSuplemento) a;
    }

    @Test
    @DisplayName("covers exactly the supplement categorias")
    void categorias() {
        assertThat(extractor.categorias()).containsAll(AtributosSuplemento.CATEGORIAS)
                .contains("Otros").hasSize(17);
    }

    @Test
    @DisplayName("a name keyword decides the subtipo over the categoria")
    void keywordManda() {
        AtributosSuplemento a = extraer("Proteína", "Barra Proteica Cookies 45g");
        assertThat(a.subtipo()).isEqualTo("Barra Proteica");
    }

    @Test
    @DisplayName("without a keyword the canonical categoria decides")
    void categoriaDeRespaldo() {
        assertThat(extraer("Proteína Vegetal", "ENA True Made").subtipo()).isEqualTo("Proteína Vegana");
        assertThat(extraer("Quemadores", "Lipo X").subtipo()).isEqualTo("Quemador");
    }

    @Test
    @DisplayName("a food veto blocks the powder subtipo and the categoria fallback")
    void vetoBloqueaElFallback() {
        assertThat(extraer("Proteína", "Leche proteica listo para tomar 330ml").subtipo())
                .isEqualTo("Bebida Proteica");
        assertThat(extraer("Suplemento", "Producto sin pistas").subtipo()).isEmpty();
    }

    @Test
    @DisplayName("size is normalized to g, ml or units and conteo wins over masa")
    void tamanio() {
        AtributosSuplemento kilos = extraer("Creatina", "Creatina monohidrato 1kg");
        assertThat(kilos.tamanioFamilia()).isEqualTo(FamiliaDeTamanio.MASA);
        assertThat(kilos.tamanioValor()).isEqualTo(1000.0);
        AtributosSuplemento caps = extraer("Creatina", "Creatina 300g 120 caps");
        assertThat(caps.tamanioFamilia()).isEqualTo(FamiliaDeTamanio.CONTEO);
        assertThat(caps.tamanioValor()).isEqualTo(120.0);
        AtributosSuplemento litros = extraer("Alimentos", "Agua proteica 1,5 lts");
        assertThat(litros.tamanioFamilia()).isEqualTo(FamiliaDeTamanio.VOLUMEN);
    }

    @Test
    @DisplayName("abstains for a categoria it does not cover and for Otros of another rubro")
    void abstencion() {
        Product remera = Product.builder().sitio("Sitio").nombre("Whey Protein 1kg").categoria("Remera").rubro("suplementos").build();
        assertThat(extractor.extraer(remera)).isSameAs(SinAtributos.INSTANCIA);
        assertThat(extraer("Otros", "Whey Protein 1kg").subtipo()).isEqualTo("Proteína en Polvo");
        Product ajeno = Product.builder().sitio("Sitio").nombre("Whey Protein 1kg").categoria("Otros").rubro("indumentaria").build();
        assertThat(extractor.extraer(ajeno)).isSameAs(SinAtributos.INSTANCIA);
    }
}
