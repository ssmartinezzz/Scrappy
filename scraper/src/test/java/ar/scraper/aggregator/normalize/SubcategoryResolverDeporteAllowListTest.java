package ar.scraper.aggregator.normalize;

import ar.scraper.classification.CategoryGroups;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SubcategoryResolver - the sport fallback only applies to sport goods")
class SubcategoryResolverDeporteAllowListTest {

    private final SubcategoryResolver resolver = new SubcategoryResolver();

    @Test
    void nonSportCategoriasGetNoSportSub() {
        assertThat(resolver.resolver("Pintura Latex Interior Natacion Pileta", "Pintura")).isEqualTo("Pintura para Pileta");
        assertThat(resolver.resolver("Juguete Pelota Futbol Infantil", "Juguete")).isEmpty();
        assertThat(resolver.resolver("Juego de Mesa Basket Familiar", "Juego de Mesa")).isEmpty();
        assertThat(resolver.resolver("Termo Acero Running 1 litro", "Termo y Botella")).isEqualTo("Termo");
        assertThat(resolver.resolver("Toalla Natacion Microfibra", "Toalla")).isNotEqualTo("natación");
        assertThat(resolver.resolver("Set Bazar Golf", "Bazar")).isEmpty();
    }

    @Test
    void sportGoodsKeepTheSportSub() {
        assertThat(resolver.resolver("Remera Running Dry Fit", "Remera")).isEqualTo("running");
        assertThat(resolver.resolver("Short Futbol Titular", "Short")).isEqualTo("fútbol");
        assertThat(resolver.resolver("Zapatillas Topper Basquet Mujer", "Zapatilla")).isEqualTo("básquet");
        assertThat(resolver.resolver("Pelota Handball N2", "Pelota")).isEqualTo("handball");
        assertThat(resolver.resolver("Paleta Padel Carbono", "Paleta")).isEqualTo("pádel");
        assertThat(resolver.resolver("Pieza Hockey", "Otros")).isEqualTo("hockey");
    }

    @Test
    void subsPosiblesOffersSportOnlyWhereTheResolverEmitsIt() {
        assertThat(resolver.subsPosibles("Pintura")).doesNotContain("natación", "fútbol", "running");
        assertThat(resolver.subsPosibles("Juguete")).doesNotContain("fútbol", "básquet");
        assertThat(resolver.subsPosibles("Remera")).contains("fútbol", "running", "natación");
        assertThat(resolver.subsPosibles("Pelota")).contains("fútbol", "básquet");
    }

    @Test
    void everyCategoriaOfTheSportAndApparelGroupsKeepsTheFallback() {
        List<String> sample = List.of("Remera", "Zapatilla", "Zapatilla Running", "Botines", "Gorro", "Lentes",
            "Pelota", "Paleta", "Equipamiento Deportivo", "Bicicleta", "Accesorio Deportivo", "Sneaker", "Otros", "Conjunto");
        for (String categoria : sample) {
            assertThat(SubcategoryResolver.admiteDeporte(categoria)).as(categoria).isTrue();
        }
        for (String categoria : List.of("Pintura", "Juguete", "Bazar", "Celular", "Notebook", "Perfume", "Libro")) {
            assertThat(SubcategoryResolver.admiteDeporte(categoria)).as(categoria).isFalse();
        }
        assertThat(CategoryGroups.esCategoriaOtras("Otros")).isTrue();
    }
}
