package ar.scraper.ml;

import ar.scraper.catalog.HistorialEntry;
import ar.scraper.model.Product.SenalCompra;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("ML Pipeline")
@Feature("Señales de Compra")
@Story("Calculator")
@DisplayName("SenalCalculator — purchase-signal classification thresholds")
class SenalCalculatorTest {

    @Step("Build historial entry: {fecha} @ {precio}")
    private HistorialEntry h(String fecha, double precio) {
        return new HistorialEntry(fecha, precio);
    }

    @Test
    void emptyHistorialReturnsSinDatos() {
        SenalCompra result = SenalCalculator.compute(List.of(), 1.0);

        assertThat(result.senal()).isEqualTo("sin_datos");
        assertThat(result.scoreCompra()).isEqualTo(50);
    }

    @Test
    void nullHistorialReturnsSinDatos() {
        SenalCompra result = SenalCalculator.compute(null, 1.0);

        assertThat(result.senal()).isEqualTo("sin_datos");
        assertThat(result.scoreCompra()).isEqualTo(50);
    }

    @Test
    void singleDataPointDoesNotCrashAndProducesAClassification() {
        SenalCompra result = SenalCalculator.compute(List.of(h("2026-01-01", 1000.0)), 1.0);

        assertThat(result.senal()).isEqualTo("precio_normal");
        assertThat(result.scoreCompra()).isEqualTo(50);
    }

    @Test
    void priceAtHistoricalMinimumIsComprarAhora() {
        List<HistorialEntry> historial = List.of(
                h("2026-01-01", 1000.0),
                h("2026-02-01", 1200.0),
                h("2026-03-01", 800.0)
        );

        SenalCompra result = SenalCalculator.compute(historial, 1.0);

        assertThat(result.senal()).isEqualTo("comprar_ahora");
        assertThat(result.scoreCompra()).isEqualTo(95);
    }

    @Test
    void strongRealDropWithDownwardTrendIsMuyBuenMomento() {
        List<HistorialEntry> historial = List.of(
                h("2026-01-01", 1500.0),
                h("2026-01-08", 2000.0),
                h("2026-01-15", 2000.0),
                h("2026-01-22", 2000.0),
                h("2026-01-29", 2000.0),
                h("2026-02-05", 2000.0),
                h("2026-02-12", 2000.0),
                h("2026-02-19", 2000.0),
                h("2026-02-26", 2000.0),
                h("2026-03-05", 2000.0),
                h("2026-03-12", 2000.0),
                h("2026-03-19", 2000.0),
                h("2026-03-26", 1900.0),
                h("2026-04-02", 1800.0),
                h("2026-04-09", 1750.0),
                h("2026-04-16", 1700.0)
        );

        SenalCompra result = SenalCalculator.compute(historial, 1.0);

        assertThat(result.senal()).isEqualTo("muy_buen_momento");
        assertThat(result.scoreCompra()).isEqualTo(85);
    }

    @Test
    void moderateRealDropWithStableTrendIsBuenMomento() {
        List<HistorialEntry> historial = List.of(
                h("2026-01-01", 1700.0),
                h("2026-01-08", 2300.0),
                h("2026-01-15", 2000.0),
                h("2026-01-22", 2000.0),
                h("2026-01-29", 2000.0),
                h("2026-02-05", 2000.0),
                h("2026-02-12", 2000.0),
                h("2026-02-19", 2000.0),
                h("2026-02-26", 2000.0),
                h("2026-03-05", 2000.0),
                h("2026-03-12", 2000.0),
                h("2026-03-19", 2000.0),
                h("2026-03-26", 1940.0),
                h("2026-04-02", 1940.0),
                h("2026-04-09", 1940.0),
                h("2026-04-16", 1930.0)
        );

        SenalCompra result = SenalCalculator.compute(historial, 1.04);

        assertThat(result.senal()).isEqualTo("buen_momento");
        assertThat(result.scoreCompra()).isEqualTo(70);
    }

    @Test
    void strongRealIncreaseWithUpwardTrendIsEsperar() {
        List<HistorialEntry> isolated = List.of(
                h("2026-01-01", 1500.0),
                h("2026-01-05", 2400.0),
                h("2026-01-08", 1800.0),
                h("2026-01-15", 1800.0),
                h("2026-01-22", 1800.0),
                h("2026-01-29", 1800.0),
                h("2026-02-05", 1800.0),
                h("2026-02-12", 1800.0),
                h("2026-02-19", 1800.0),
                h("2026-02-26", 1800.0),
                h("2026-03-05", 1800.0),
                h("2026-03-12", 1800.0),
                h("2026-03-19", 1900.0),
                h("2026-03-26", 2000.0),
                h("2026-04-02", 2100.0),
                h("2026-04-09", 2150.0),
                h("2026-04-16", 2200.0)
        );
        SenalCompra result = SenalCalculator.compute(isolated, 1.0);

        assertThat(result.senal()).isEqualTo("esperar");
        assertThat(result.scoreCompra()).isEqualTo(20);
    }

    @Test
    void priceNearHistoricalMaximumIsCaro() {
        List<HistorialEntry> historial = List.of(
                h("2026-01-01", 1000.0),
                h("2026-02-01", 1200.0),
                h("2026-03-01", 1950.0)
        );

        SenalCompra result = SenalCalculator.compute(historial, 1.0);

        assertThat(result.senal()).isEqualTo("caro");
        assertThat(result.scoreCompra()).isEqualTo(15);
    }

    @Test
    void midRangeStablePriceIsPrecioNormal() {
        List<HistorialEntry> reordered = List.of(
                h("2026-01-01", 1000.0),
                h("2026-02-01", 2000.0),
                h("2026-03-01", 1500.0)
        );
        SenalCompra result = SenalCalculator.compute(reordered, 1.0);

        assertThat(result.senal()).isEqualTo("precio_normal");
        assertThat(result.scoreCompra()).isEqualTo(50);
    }

    @Test
    void unsortedHistorialIsSortedByFechaBeforeClassification() {
        List<HistorialEntry> shuffled = List.of(
                h("2026-03-01", 800.0),
                h("2026-01-01", 1000.0),
                h("2026-02-01", 1200.0)
        );

        SenalCompra result = SenalCalculator.compute(shuffled, 1.0);

        assertThat(result.senal()).isEqualTo("comprar_ahora");
        assertThat(result.scoreCompra()).isEqualTo(95);
    }
}
