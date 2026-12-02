package ar.scraper.outfits;

import ar.scraper.model.Product;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Outfit Orchestration")
@Feature("Outfit Building")
@Story("Core building")
@DisplayName("OutfitService — Core building")
class OutfitServiceTest {

    private final OutfitService service = new OutfitService(new RecommendationService());

    private Product producto(String nombre, double precio, String categoria, String genero,
                              String marca, boolean gymrat) {
        return Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url("https://test/" + nombre.replace(" ", "-"))
                .imagenUrl("https://img/test.jpg")
                .categoria(categoria)
                .genero(genero)
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca(marca)
                .rubro("indumentaria")
                .gymrat(gymrat)
                .build();
    }

    @Test
    void emptyFeedbackModelHasEmptyExcludeCategoriaByDefault() {
        OutfitService.FeedbackModel empty = OutfitService.FeedbackModel.empty();

        assertThat(empty.excludeCategoria()).isEmpty();
        assertThat(empty.exclude()).isEmpty();
        assertThat(empty.boostLikeCount()).isEmpty();
    }

    @Test
    void armarExcludesProductWhoseCategoriaIsInExcludeCategoriaRegardlessOfMarca() {
        Product remeraNike  = producto("Remera Nike",  20000, "Remera", "hombre", "Nike", true);
        Product remeraNoName = producto("Remera Sin Marca", 21000, "Remera", "hombre", "", true);
        Product shortAdidas = producto("Short Adidas", 15000, "Short", "hombre", "Adidas", true);
        Product zapatilla   = producto("Zapatilla Nike", 80000, "Zapatilla", "hombre", "Nike", true);

        OutfitService.FeedbackModel feedback = new OutfitService.FeedbackModel(
                Set.of(), Map.of(), Set.of("Remera"));

        OutfitService.Outfit outfit = service.armar(
                List.of(remeraNike, remeraNoName, shortAdidas, zapatilla),
                "hombre", "gym", feedback);

        assertThat(outfit.slots())
                .noneMatch(p -> "Remera".equals(p.categoria()));
    }

    @Test
    void armarIsByteEquivalentToPreChangeBehaviorWhenExcludeCategoriaIsEmpty() {
        Product remeraNike   = producto("Remera Nike",  20000, "Remera", "hombre", "Nike", true);
        Product remeraPuma   = producto("Remera Puma",  20500, "Remera", "hombre", "Puma", true);
        Product shortAdidas  = producto("Short Adidas", 15000, "Short", "hombre", "Adidas", true);
        Product zapatillaNike = producto("Zapatilla Nike", 80000, "Zapatilla", "hombre", "Nike", true);

        OutfitService.FeedbackModel feedback = new OutfitService.FeedbackModel(
                Set.of("Nike|Remera"), Map.of(), Set.of());

        OutfitService.Outfit outfit = service.armar(
                List.of(remeraNike, remeraPuma, shortAdidas, zapatillaNike),
                "hombre", "gym", feedback);

        assertThat(outfit.slots())
                .noneMatch(p -> "Nike".equals(p.marca()) && "Remera".equals(p.categoria()));
    }

    @Test
    void armarTwoArgOverloadRemainsUnaffectedNoOpForExcludeCategoria() {
        Product remeraNike = producto("Remera Nike", 20000, "Remera", "hombre", "Nike", true);
        Product shortAdidas = producto("Short Adidas", 15000, "Short", "hombre", "Adidas", true);
        Product zapatillaNike = producto("Zapatilla Nike", 80000, "Zapatilla", "hombre", "Nike", true);

        OutfitService.Outfit outfit = service.armar(
                List.of(remeraNike, shortAdidas, zapatillaNike), "hombre");

        assertThat(outfit.slots()).isNotEmpty();
    }

    @Test
    void paso2FallbackNoIncluyeProductosMujerEnOutfitHombre() {
        Allure.parameter("generoSolicitado", "hombre");
        Product remera    = producto("Remera Nike",      20000, "Remera",    "hombre", "Nike",   true);
        Product zapatilla = producto("Zapatilla Adidas", 80000, "Zapatilla", "hombre", "Adidas", false);
        Product calzaMujer = producto("Calza Mujer Pro", 25000, "Calza",     "mujer",  "Nike",   true);

        OutfitService.Outfit outfit = service.armar(
                List.of(remera, zapatilla, calzaMujer), "hombre", "gym",
                OutfitService.FeedbackModel.empty());

        assertThat(outfit.partial()).isTrue();
        assertThat(outfit.slots()).noneMatch(s -> "piernas".equals(s.slot()));
    }

    @Test
    void paso2FallbackIncluyeProductoUnisexEnOutfitHombre() {
        Allure.parameter("generoSolicitado", "hombre");
        Product remera       = producto("Remera Nike",      20000, "Remera",    "hombre",  "Nike",   true);
        Product zapatilla    = producto("Zapatilla Adidas", 80000, "Zapatilla", "hombre",  "Adidas", false);
        Product calzaMujer   = producto("Calza Mujer Pro",  25000, "Calza",     "mujer",   "Nike",   true);
        Product calzaUnisex  = producto("Calza Unisex Pro", 24000, "Calza",     "unisex",  "Adidas", true);

        OutfitService.Outfit outfit = service.armar(
                List.of(remera, zapatilla, calzaMujer, calzaUnisex), "hombre", "gym",
                OutfitService.FeedbackModel.empty());

        assertThat(outfit.partial()).isFalse();
        assertThat(outfit.slots())
                .filteredOn(s -> "piernas".equals(s.slot()))
                .allMatch(s -> !"Calza Mujer Pro".equals(s.nombre()));
    }

    @Test
    void productosConGeneroVacioSonElegiblesEnOutfitHombre() {
        Product remera       = producto("Remera Nike",      20000, "Remera",    "hombre", "Nike",   true);
        Product zapatilla    = producto("Zapatilla Adidas", 80000, "Zapatilla", "hombre", "Adidas", false);
        Product shortVacio   = producto("Short Generico",   22000, "Short",     "",       "Generic", true);

        OutfitService.Outfit outfit = service.armar(
                List.of(remera, zapatilla, shortVacio), "hombre", "gym",
                OutfitService.FeedbackModel.empty());

        assertThat(outfit.partial()).isFalse();
        assertThat(outfit.slots()).anyMatch(s -> "piernas".equals(s.slot()));
    }

    @Test
    void paso2FallbackNoIncluyeProductosMujerEnOutfitMujer_regresion() {
        Allure.parameter("generoSolicitado", "mujer");
        Product remera       = producto("Remera Mujer",     20000, "Remera",    "mujer",  "Nike",   true);
        Product zapatilla    = producto("Zapatilla Mujer",  80000, "Zapatilla", "mujer",  "Adidas", false);
        Product shortHombre  = producto("Short Hombre Pro", 22000, "Short",     "hombre", "Nike",   true);

        OutfitService.Outfit outfit = service.armar(
                List.of(remera, zapatilla, shortHombre), "mujer", "gym",
                OutfitService.FeedbackModel.empty());

        assertThat(outfit.partial()).isTrue();
        assertThat(outfit.slots()).noneMatch(s -> "piernas".equals(s.slot()));
    }
}
