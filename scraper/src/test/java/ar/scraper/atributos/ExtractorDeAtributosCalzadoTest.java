package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ExtractorDeAtributosCalzado — use from the categoria, model from the GarmentTaxonomy model keywords")
class ExtractorDeAtributosCalzadoTest {

    private final ExtractorDeAtributosCalzado extractor = new ExtractorDeAtributosCalzado();

    private Object extraer(String categoria, String nombre) {
        return extractor.extraer(Product.builder().sitio("Sitio").nombre(nombre)
                .url("https://x.test/" + nombre).categoria(categoria).rubro("indumentaria").build());
    }

    @Test
    @DisplayName("covers the Zapatilla categorias and Sneaker only")
    void categorias() {
        assertThat(extractor.categorias()).isEqualTo(AtributosCalzado.CATEGORIAS);
    }

    @Test
    @DisplayName("a running shoe takes its use from the categoria and its model from the running keywords")
    void running() {
        assertThat(extraer("Zapatilla Running", "Zapatillas Adidas Ultraboost 22 Hombre"))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.RUNNING, "ultraboost"));
    }

    @Test
    @DisplayName("the longest matching keyword wins over a shorter one it contains")
    void masEspecifico() {
        assertThat(ModeloDeCalzado.de("Nike Free Metcon 5", UsoDeCalzado.ENTRENAMIENTO)).isEqualTo("free metcon");
        assertThat(ModeloDeCalzado.de("Nike Air Max 90 Retro", UsoDeCalzado.SNEAKER)).isEqualTo("air max 90");
    }

    @Test
    @DisplayName("accents and case do not matter and the model is stored without padding spaces")
    void normalizacion() {
        assertThat(ModeloDeCalzado.de("ZAPATILLA PUMA SUÉDE CLASSIC", UsoDeCalzado.URBANA)).isEqualTo("suede");
        assertThat(ModeloDeCalzado.de("Zapatilla Mach 5 Running", UsoDeCalzado.RUNNING)).isEqualTo("mach 5");
    }

    @Test
    @DisplayName("a model of another use is not borrowed: a running categoria never gets an urban model")
    void noPrestaModelosDeOtroUso() {
        assertThat(extraer("Zapatilla Running", "Zapatilla Adidas Superstar"))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.RUNNING, ""));
    }

    @Test
    @DisplayName("the plain Zapatilla abstains on both attributes")
    void zapatillaSinUso() {
        assertThat(extraer("Zapatilla", "Zapatilla Adidas Ultraboost"))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.DESCONOCIDO, ""));
    }

    @Test
    @DisplayName("a categoria outside the family yields the abstention record and a blank name no model")
    void fueraDeFamilia() {
        assertThat(extraer("Remera", "Remera Ultraboost"))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.DESCONOCIDO, ""));
        assertThat(ModeloDeCalzado.de("  ", UsoDeCalzado.RUNNING)).isEmpty();
        assertThat(ModeloDeCalzado.de(null, UsoDeCalzado.RUNNING)).isEmpty();
        assertThat(ModeloDeCalzado.de("Ultraboost", UsoDeCalzado.DESCONOCIDO)).isEmpty();
    }

    @Test
    @DisplayName("the vocabulary is exactly the trimmed union of the GarmentTaxonomy model keyword lists, no copy")
    void vocabulario() {
        Set<String> esperado = new LinkedHashSet<>();
        for (String[] lista : new String[][]{
                GarmentTaxonomy.KW_RUNNING_MODELO, GarmentTaxonomy.KW_RUNNING_X_ULTRA,
                GarmentTaxonomy.KW_RUNNING_ZAPATILLA, GarmentTaxonomy.KW_TRAINING_MODELO,
                GarmentTaxonomy.KW_TRAINING_ZAPATILLA, GarmentTaxonomy.KW_SKATE_MODELO,
                GarmentTaxonomy.KW_SKATE_ZAPATILLA, GarmentTaxonomy.KW_URBANA_MODELO,
                GarmentTaxonomy.KW_URBANA_ZAPATILLA, GarmentTaxonomy.KW_TREKKING_MODELO,
                GarmentTaxonomy.KW_SNEAKER_MODELO}) {
            Arrays.stream(lista).map(String::strip).forEach(esperado::add);
        }
        assertThat(ModeloDeCalzado.vocabularioCompleto()).containsExactlyInAnyOrderElementsOf(esperado);
        assertThat(ModeloDeCalzado.vocabularioCompleto()).allMatch(m -> m.equals(m.strip()) && !m.isEmpty());
    }
}
