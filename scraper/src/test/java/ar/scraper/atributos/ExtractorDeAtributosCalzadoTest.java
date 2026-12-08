package ar.scraper.atributos;

import ar.scraper.aggregator.normalize.GarmentTaxonomy;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCalzado;
import ar.scraper.model.atributos.calzado.UsoDeCalzado;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
    @DisplayName("a running shoe takes its use from the categoria and its canonical model from the running keywords")
    void running() {
        assertThat(extraer("Zapatilla Running", "Zapatillas Adidas Ultraboost 22 Hombre"))
                .isEqualTo(new AtributosCalzado(UsoDeCalzado.RUNNING, "Ultraboost"));
    }

    @Test
    @DisplayName("the most specific (longest canonical) model wins over a shorter one it contains")
    void masEspecifico() {
        assertThat(ModeloDeCalzado.de("Nike Free Metcon 5", UsoDeCalzado.ENTRENAMIENTO)).isEqualTo("Free Metcon");
        assertThat(ModeloDeCalzado.de("Nike Air Max 90 Retro", UsoDeCalzado.SNEAKER)).isEqualTo("Air Max 90");
        assertThat(ModeloDeCalzado.de("Nike Air Jordan 1 Retro", UsoDeCalzado.SNEAKER)).isEqualTo("Air Jordan 1");
    }

    @Test
    @DisplayName("accents and case do not matter and the model is stored display-cased without padding")
    void normalizacion() {
        assertThat(ModeloDeCalzado.de("ZAPATILLA PUMA SUÉDE CLASSIC", UsoDeCalzado.URBANA)).isEqualTo("Suede");
        assertThat(ModeloDeCalzado.de("Zapatilla Mach 5 Running", UsoDeCalzado.RUNNING)).isEqualTo("Hoka Mach");
    }

    @Test
    @DisplayName("synonym keywords collapse into one canonical model")
    void sinonimos() {
        assertThat(ModeloDeCalzado.de("Nike AF1 Blanca", UsoDeCalzado.URBANA)).isEqualTo("Air Force 1");
        assertThat(ModeloDeCalzado.de("Nike Air Force One", UsoDeCalzado.URBANA)).isEqualTo("Air Force 1");
        assertThat(ModeloDeCalzado.de("Nike Air Force 1 Low", UsoDeCalzado.URBANA)).isEqualTo("Air Force 1");
        assertThat(ModeloDeCalzado.de("Converse Chuck Taylor", UsoDeCalzado.URBANA)).isEqualTo("Chuck Taylor All Star");
        assertThat(ModeloDeCalzado.de("Converse All Star", UsoDeCalzado.URBANA)).isEqualTo("Chuck Taylor All Star");
        assertThat(ModeloDeCalzado.de("New Balance 1080v12", UsoDeCalzado.RUNNING)).isEqualTo("New Balance 1080");
        assertThat(ModeloDeCalzado.de("New Balance 990v5", UsoDeCalzado.SNEAKER)).isEqualTo("New Balance 990");
        assertThat(ModeloDeCalzado.de("New Balance 990v5", UsoDeCalzado.RUNNING)).isEqualTo("New Balance 990");
        assertThat(ModeloDeCalzado.de("Adidas Terrex X-Ultra", UsoDeCalzado.TREKKING)).isEqualTo("X Ultra");
        assertThat(ModeloDeCalzado.de("Adidas Terrex X Ultra 4", UsoDeCalzado.TREKKING)).isEqualTo("X Ultra");
    }

    @Test
    @DisplayName("brands, colorways and collaborations are not models: they never become the model")
    void noEsModelo() {
        assertThat(ModeloDeCalzado.de("Zapatilla Vans", UsoDeCalzado.SKATE)).isEmpty();
        assertThat(ModeloDeCalzado.de("Zapatilla Merrell Moab", UsoDeCalzado.TREKKING)).isEmpty();
        assertThat(ModeloDeCalzado.de("Air Jordan 1 Chicago", UsoDeCalzado.SNEAKER)).isEqualTo("Air Jordan 1");
        assertThat(ModeloDeCalzado.de("Zapatilla Travis Scott", UsoDeCalzado.SNEAKER)).isEmpty();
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
    @DisplayName("the vocabulary is display-cased, has no duplicate spelling and drops no GarmentTaxonomy keyword silently")
    void vocabulario() {
        Set<String> vocabulario = ModeloDeCalzado.vocabularioCompleto();
        assertThat(vocabulario).isNotEmpty().allMatch(m -> m.equals(m.strip()) && !m.isEmpty());
        assertThat(vocabulario).contains("Air Force 1", "Chuck Taylor All Star", "New Balance 990")
                .doesNotContain("Af1", "Air Force One", "1080v", "Chuck Taylor", "All Star");
        assertThat(vocabulario).doesNotHaveDuplicates();

        Set<String> sinModelo = new LinkedHashSet<>();
        for (String[] lista : new String[][]{
                GarmentTaxonomy.KW_RUNNING_MODELO, GarmentTaxonomy.KW_RUNNING_X_ULTRA,
                GarmentTaxonomy.KW_RUNNING_ZAPATILLA, GarmentTaxonomy.KW_TRAINING_MODELO,
                GarmentTaxonomy.KW_TRAINING_ZAPATILLA, GarmentTaxonomy.KW_SKATE_MODELO,
                GarmentTaxonomy.KW_SKATE_ZAPATILLA, GarmentTaxonomy.KW_URBANA_MODELO,
                GarmentTaxonomy.KW_URBANA_ZAPATILLA, GarmentTaxonomy.KW_TREKKING_MODELO,
                GarmentTaxonomy.KW_SNEAKER_MODELO}) {
            for (String keyword : lista) {
                String canonico = ModeloDeCalzado.canonicoDe(keyword);
                if (canonico.isEmpty()) sinModelo.add(keyword.strip());
                else assertThat(vocabulario).as(keyword).contains(canonico);
            }
        }
        assertThat(sinModelo).containsExactlyInAnyOrder("dc shoes", "etnies", "emerica", "vans", "columbia",
                "merrell", "lacoste", "converse", "outdoor", "max cushioning", "chicago", "bred", "royal",
                "university blue", "travis scott", "off-white", "fragment", "union la");
    }
}
