package ar.scraper.db;

import ar.scraper.feedback.OutfitItemRow;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.db.support.UsuarioDePrueba;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Outfit Feedback / Saved Outfits")
@Story("Feedback slot-agnostic")
@DisplayName("DatabaseService — outfit feedback slot-agnostic")
class DatabaseServiceOutfitFeedbackSlotAgnosticTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        abrirBaseDeDatosTemporal();
    }

    @Step("Open temp-file SQLite DB and initialize schema")
    private void abrirBaseDeDatosTemporal() {
        db = TestDatabaseServices.create(dataSource());
    }


    @Test
    void catalogSlotRowsAreAcceptedAndReadBackAlongsideOutfitBuilderSlots() {
        Allure.parameter("slot", "torso");
        db.guardarOutfitFeedbackItem(yo(), "hombre", "torso", "https://site/torso-item", true);
        Allure.parameter("slot", "catalog");
        db.guardarOutfitFeedbackItem(yo(), "", "catalog", "https://site/catalog-item", false);

        List<OutfitItemRow> rows = db.obtenerOutfitFeedback(yo());

        assertThat(rows).hasSize(2);
        assertThat(rows).anySatisfy(r -> {
            assertThat(r.slot()).isEqualTo("torso");
            assertThat(r.url()).isEqualTo("https://site/torso-item");
            assertThat(r.liked()).isTrue();
        });
        assertThat(rows).anySatisfy(r -> {
            assertThat(r.slot()).isEqualTo("catalog");
            assertThat(r.url()).isEqualTo("https://site/catalog-item");
            assertThat(r.liked()).isFalse();
        });
    }

    private UUID yo() {
        return UsuarioDePrueba.yo(dataSource());
    }
}
