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
        assertThat(resolver.resolver("Juego de Mesa Basket Familiar", "Juego de Mesa")).isEqualTo("Mesa de Juego");
        assertThat(resolver.resolver("Termo Acero Running 1 litro", "Termo y Botella")).isEqualTo("Termo");
        assertThat(resolver.resolver("Toalla Natacion Microfibra", "Toalla")).isNotEqualTo("natación");
        assertThat(resolver.resolver("Set Bazar Golf", "Bazar")).isEmpty();
    }

    @Test
    void sportGearKeepsTheSportSub() {
        assertThat(resolver.resolver("Pelota Handball N2", "Pelota")).isEqualTo("handball");
        assertThat(resolver.resolver("Pelota Futbol N5", "Pelota")).isEqualTo("fútbol");
        assertThat(resolver.resolver("Paleta Padel Carbono", "Paleta")).isEqualTo("pádel");
        assertThat(resolver.resolver("Pieza Hockey", "Otros")).isEqualTo("hockey");
    }

    @Test
    void apparelAndFootwearNeverGetASportSub() {
        assertThat(resolver.resolver("Remera Running Dry Fit", "Remera")).isNotEqualTo("running");
        assertThat(resolver.resolver("Short Futbol Titular", "Short")).isNotEqualTo("fútbol");
        assertThat(resolver.resolver("Zapatillas Topper Basquet Mujer", "Zapatilla")).isEmpty();
        assertThat(resolver.resolver("Calza Running Termica", "Calza")).isNotEqualTo("running");
        assertThat(resolver.resolver("Campera Running Rompevientos", "Campera")).isEqualTo("rompevientos");
        assertThat(resolver.resolver("Campera Running Liviana", "Campera")).isEmpty();
        assertThat(resolver.resolver("Gorro Natacion Silicona", "Gorro")).isEmpty();
        assertThat(resolver.resolver("Gorro Ski Nieve", "Gorro")).isEmpty();
        assertThat(resolver.resolver("Short Natacion Swim", "Short")).isEmpty();
        assertThat(resolver.resolver("Conjunto Running Mujer", "Conjunto")).isEqualTo("deportivo");
        assertThat(resolver.resolver("Conjunto Tenis Mujer", "Conjunto")).isEmpty();
        assertThat(resolver.resolver("Guantes Ciclismo Gel", "Guantes")).isEmpty();
        assertThat(resolver.resolver("Botas Snowboard Burton", "Botas")).isEmpty();
    }

    @Test
    void garmentTypeSubsOfApparelSurvive() {
        assertThat(resolver.resolver("Remera Manga Larga Running", "Remera")).isEqualTo("manga larga");
        assertThat(resolver.resolver("Remera Compresion Running", "Remera")).isEqualTo("compresión");
        assertThat(resolver.resolver("Calza Ciclista Lycra", "Calza")).isEqualTo("ciclista");
        assertThat(resolver.resolver("Botines Futsal Papi", "Botines")).isEqualTo("futsal");
    }

    @Test
    void subsPosiblesOffersSportOnlyWhereTheResolverEmitsIt() {
        assertThat(resolver.subsPosibles("Pintura")).doesNotContain("natación", "fútbol", "running");
        assertThat(resolver.subsPosibles("Juguete")).doesNotContain("fútbol", "básquet");
        assertThat(resolver.subsPosibles("Remera")).doesNotContain("fútbol", "running", "natación", "tenis", "pádel");
        assertThat(resolver.subsPosibles("Zapatilla")).isEmpty();
        assertThat(resolver.subsPosibles("Gorro")).doesNotContain("natación", "ski");
        assertThat(resolver.subsPosibles("Calza")).doesNotContain("running");
        assertThat(resolver.subsPosibles("Pelota")).contains("fútbol", "básquet");
    }

    @Test
    void onlySportGearAndOtrosKeepTheFallback() {
        for (String categoria : List.of("Pelota", "Paleta", "Equipamiento Deportivo", "Bicicleta", "Otros")) {
            assertThat(SubcategoryResolver.admiteDeporte(categoria)).as(categoria).isTrue();
        }
        for (String categoria : List.of("Remera", "Zapatilla", "Zapatilla Running", "Botines", "Gorro", "Lentes",
                "Accesorio Deportivo", "Sneaker", "Conjunto", "Pintura", "Juguete", "Bazar", "Celular", "Notebook",
                "Perfume", "Libro")) {
            assertThat(SubcategoryResolver.admiteDeporte(categoria)).as(categoria).isFalse();
        }
        assertThat(CategoryGroups.esCategoriaOtras("Otros")).isTrue();
    }
}
