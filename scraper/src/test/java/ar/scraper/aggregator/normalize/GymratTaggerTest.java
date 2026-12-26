package ar.scraper.aggregator.normalize;

import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Gymrat Tagging")
@DisplayName("GymratTagger — gym-only site tagging")
class GymratTaggerTest {

    private final GymratTagger tagger = new GymratTagger();

    @Test
    void ropaDeMonkyforceEsGymrat() {
        Allure.parameter("nombre", "Epic Polo Negro");
        Allure.parameter("sitioKey", "monkyforce");
        Allure.parameter("cat", "Remera");
        assertThat(tagger.esGymrat("Epic Polo Negro", "monkyforce", "Remera", "", null))
                .isTrue();
    }

    @Test
    void ropaDeFurstenEsGymrat() {
        Allure.parameter("nombre", "Benie Basic");
        Allure.parameter("sitioKey", "fursten");
        Allure.parameter("cat", "Remera");
        assertThat(tagger.esGymrat("Benie Basic", "fursten", "Remera", "", null))
                .isTrue();
    }

    @Test
    void ropaDeBaesicsEsGymrat() {
        Allure.parameter("nombre", "Boxy Mesh Rust");
        Allure.parameter("sitioKey", "baesics");
        Allure.parameter("cat", "Remera");
        assertThat(tagger.esGymrat("Boxy Mesh Rust", "baesics", "Remera", "", null))
                .isTrue();
    }

    @Test
    void ropaDeLufitEsGymrat() {
        assertThat(tagger.esGymrat("Top Savage Seamless Negro", "lufit", "Top", "", null)).isTrue();
    }

    @Test
    void ropaDeAyrunEsGymrat() {
        Allure.parameter("nombre", "Musculosa Seamless Animal Rbrn (Rosa)");
        Allure.parameter("sitioKey", "ayrun");
        Allure.parameter("cat", "Musculosa");
        assertThat(tagger.esGymrat("Musculosa Seamless Animal Rbrn (Rosa)", "ayrun", "Musculosa", "", null))
                .isTrue();
    }

    @Test
    void calzadoDeSitioGymNoEsGymrat() {
        Allure.parameter("nombre", "Urbanas Retro");
        Allure.parameter("sitioKey", "monkyforce");
        Allure.parameter("cat", "Zapatilla");
        assertThat(tagger.esGymrat("Urbanas Retro", "monkyforce", "Zapatilla", "", null))
                .isFalse();
    }

    @Test
    void ropaDeSitioNoGymSinSenalNoEsGymrat() {
        Allure.parameter("nombre", "Remera Basica Lisa");
        Allure.parameter("sitioKey", "tussy");
        Allure.parameter("cat", "Remera");
        assertThat(tagger.esGymrat("Remera Basica Lisa", "tussy", "Remera", "", null))
                .isFalse();
    }

    @Test
    void sitioQueContieneUnaEntradaDeGymSitiosComoSubstringNoEsGymrat() {
        Allure.parameter("nombre", "Remera Basica Lisa");
        Allure.parameter("sitioKey", "bulksupplements");
        Allure.parameter("cat", "Remera");
        assertThat(tagger.esGymrat("Remera Basica Lisa", "bulksupplements", "Remera", "", null))
                .isFalse();
    }

    @Test
    void productoDeTecnologiaConKeywordDeTrainingNoEsGymrat() {
        assertThat(tagger.esGymrat("Monitor LED 24\" Performance PF236U VGA HDMI",
                "maximus", "Monitor", "tecnologia", null)).isFalse();
    }

    @Test
    void productoDeTecnologiaDeMarcaGymNoEsGymrat() {
        assertThat(tagger.esGymrat("Joystick Inalámbrico Gamesir G7 Pro",
                "armytech", "Joystick", "tecnologia", "Champion")).isFalse();
    }

    @Test
    void ropaConRubroIndumentariaExplicitoSigueSiendoGymrat() {
        assertThat(tagger.esGymrat("Calza Performance", "dexter", "Calza", "indumentaria", null))
                .isTrue();
    }
}
