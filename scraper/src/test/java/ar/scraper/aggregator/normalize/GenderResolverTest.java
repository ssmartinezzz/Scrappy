package ar.scraper.aggregator.normalize;

import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Gender")
@DisplayName("GenderResolver — gender inference from raw/nombre/categoria")
class GenderResolverTest {

    private final GenderResolver resolver = new GenderResolver();

    @Test
    void topSinSenalDevuelveMujer() {
        assertThat(resolver.resolver("", "TOP COZY", "Top")).isEqualTo("mujer");
        assertThat(resolver.resolver("", "Top Puma Training", "Top Deportivo")).isEqualTo("mujer");
    }

    @Test
    void topConSenalDeHombreDevuelveHombre() {
        assertThat(resolver.resolver("", "Top Compresion de Hombre", "Top Deportivo")).isEqualTo("hombre");
    }

    @Test
    void calzaConRawVtexHombreDevuelveMujer() {
        Allure.parameter("raw", "Hombre");
        Allure.parameter("nombre", "Calza Nike Training");
        Allure.parameter("categoria", "Calza");
        assertThat(resolver.resolver("Hombre", "Calza Nike Training", "Calza"))
                .isEqualTo("mujer");
    }

    @Test
    void calzaSinSenalDevuelveMujer() {
        Allure.parameter("raw", "");
        Allure.parameter("nombre", "Calza Sport Corta");
        Allure.parameter("categoria", "Calza");
        assertThat(resolver.resolver("", "Calza Sport Corta", "Calza"))
                .isEqualTo("mujer");
    }

    @Test
    void calzaConDeHombreEnNombreDevuelveHombre() {
        Allure.parameter("raw", "");
        Allure.parameter("nombre", "Calza adidas Techfit De Hombre");
        Allure.parameter("categoria", "Calza");
        assertThat(resolver.resolver("", "Calza adidas Techfit De Hombre", "Calza"))
                .isEqualTo("hombre");
    }

    @Test
    void calzaConHombreComoTokenEnNombreDevuelveHombre() {
        Allure.parameter("raw", "");
        Allure.parameter("nombre", "Calza Hombre Training");
        Allure.parameter("categoria", "Calza");
        assertThat(resolver.resolver("", "Calza Hombre Training", "Calza"))
                .isEqualTo("hombre");
    }

    @Test
    void leggingConRawHombreDevuelveMujer() {
        Allure.parameter("raw", "Hombre");
        Allure.parameter("nombre", "Legging Gym Pro");
        Allure.parameter("categoria", "Calza");
        assertThat(resolver.resolver("Hombre", "Legging Gym Pro", "Calza"))
                .isEqualTo("mujer");
    }

    @Test
    void polleraConRawHombreDevuelveMujer() {
        Allure.parameter("raw", "Hombre");
        Allure.parameter("nombre", "Pollera Mini Tiro Alto");
        Allure.parameter("categoria", "Pollera");
        assertThat(resolver.resolver("Hombre", "Pollera Mini Tiro Alto", "Pollera"))
                .isEqualTo("mujer");
    }

    @Test
    void vestidoConRawHombreDevuelveMujer() {
        Allure.parameter("raw", "Hombre");
        Allure.parameter("nombre", "Vestido Playero");
        Allure.parameter("categoria", "Vestido");
        assertThat(resolver.resolver("Hombre", "Vestido Playero", "Vestido"))
                .isEqualTo("mujer");
    }

    @Test
    void categoriaNoFemeninaConRawHombreDevuelveHombre() {
        Allure.parameter("raw", "Hombre");
        Allure.parameter("nombre", "Remera Deportiva");
        Allure.parameter("categoria", "Remera");
        assertThat(resolver.resolver("Hombre", "Remera Deportiva", "Remera"))
                .isEqualTo("hombre");
    }

    @Test
    void categoriaNoFemeninaConRawMujerDevuelveMujer() {
        Allure.parameter("raw", "mujer");
        Allure.parameter("nombre", "Remera Básica");
        Allure.parameter("categoria", "Remera");
        assertThat(resolver.resolver("mujer", "Remera Básica", "Remera"))
                .isEqualTo("mujer");
    }
}
