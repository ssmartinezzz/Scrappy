package ar.scraper.db;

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
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Presets / Pack Pricing / Category Dismiss")
@Story("Category dismiss")
@DisplayName("DatabaseService — categoria dismiss CRUD")
class DatabaseServiceCategoriaDismissTest extends PostgresTestBase {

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
    void obtenerCategoriaDismissIsEmptyWhenNothingDismissedYet() {
        Set<String> dismissed = db.obtenerCategoriaDismiss(yo());

        assertThat(dismissed).isEmpty();
    }

    @Test
    void guardarCategoriaDismissRoundTripsThroughObtener() {
        db.guardarCategoriaDismiss(yo(), "Antiparras");

        Set<String> dismissed = db.obtenerCategoriaDismiss(yo());

        assertThat(dismissed).containsExactly("Antiparras");
    }

    @Test
    void guardarCategoriaDismissIsIdempotentForTheSameCategoria() {
        Allure.parameter("categoria", "Lentes");
        db.guardarCategoriaDismiss(yo(), "Lentes");
        db.guardarCategoriaDismiss(yo(), "Lentes");

        Set<String> dismissed = db.obtenerCategoriaDismiss(yo());

        assertThat(dismissed).containsExactly("Lentes");
    }

    @Test
    void borrarCategoriaDismissRemovesItAndObtenerReturnsEmptyAgain() {
        db.guardarCategoriaDismiss(yo(), "Antiparras");

        db.borrarCategoriaDismiss(yo(), "Antiparras");

        assertThat(db.obtenerCategoriaDismiss(yo())).isEmpty();
    }

    @Test
    void borrarCategoriaDismissOnNonExistentCategoriaIsSafeNoOp() {
        db.guardarCategoriaDismiss(yo(), "Lentes");

        Allure.parameter("categoria", "NoExiste");
        db.borrarCategoriaDismiss(yo(), "NoExiste");

        assertThat(db.obtenerCategoriaDismiss(yo())).containsExactly("Lentes");
    }

    @Test
    void multipleDismissedCategoriasAreAllReturned() {
        db.guardarCategoriaDismiss(yo(), "Antiparras");
        db.guardarCategoriaDismiss(yo(), "Lentes");
        db.guardarCategoriaDismiss(yo(), "Gorras");

        Set<String> dismissed = db.obtenerCategoriaDismiss(yo());

        assertThat(dismissed).containsExactlyInAnyOrder("Antiparras", "Lentes", "Gorras");
    }

    private UUID yo() {
        return UsuarioDePrueba.yo(dataSource());
    }
}
