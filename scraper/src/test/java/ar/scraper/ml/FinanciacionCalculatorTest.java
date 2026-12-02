package ar.scraper.ml;

import ar.scraper.model.Product.SenalFinanciacion;
import io.qameta.allure.Allure;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@Epic("ML Pipeline")
@Feature("Financiación")
@Story("Calculator")
@DisplayName("FinanciacionCalculator — present-value and savings classification")
class FinanciacionCalculatorTest {

    @Test
    void standardVpIsBelowNominalCuotasTotal() {
        Allure.parameter("precioContado", 100000);
        Allure.parameter("recargoPct", 40);
        Allure.parameter("cuotas", 12);
        Allure.parameter("iMensual", 0.035);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 12, 0.035);

        assertThat(result.cuota()).isCloseTo(11666.6667, within(0.01));
        assertThat(result.vp()).isLessThan(140000.0);
        assertThat(result.cuotas()).isEqualTo(12);
        assertThat(result.recargoPct()).isEqualTo(40);
    }

    @Test
    void zeroMonthlyInflationDoesNotThrowAndVpEqualsNominal() {
        Allure.parameter("recargoPct", 40);
        Allure.parameter("iMensual", 0.0);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 12, 0.0);

        assertThat(result.vp()).isCloseTo(140000.0, within(0.01));
    }

    @Test
    void negativeMonthlyInflationDoesNotThrowAndProducesVpAboveNominal() {
        Allure.parameter("iMensual", -0.02);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 12, -0.02);

        assertThat(result.vp()).isGreaterThan(140000.0);
    }

    @Test
    void highSavingsClassifiesAsConvieneCuotas() {
        Allure.parameter("recargoPct", -10);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, -10, 12, 0.0);

        assertThat(result.ahorroReal()).isCloseTo(10.0, within(0.01));
        assertThat(result.senal()).isEqualTo("conviene_cuotas");
    }

    @Test
    void lowSavingsClassifiesAsConvieneContado() {
        Allure.parameter("recargoPct", 40);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 12, 0.0);

        assertThat(result.ahorroReal()).isCloseTo(-40.0, within(0.01));
        assertThat(result.senal()).isEqualTo("conviene_contado");
    }

    @Test
    void midRangeSavingsClassifiesAsIndistinto() {
        Allure.parameter("recargoPct", 18);
        Allure.parameter("iMensual", 0.035);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 18, 12, 0.035);

        assertThat(result.ahorroReal()).isBetween(-5.0, 5.0);
        assertThat(result.senal()).isEqualTo("indistinto");
    }

    @Test
    void ahorroRealExactlyAtPositiveThresholdIsIndistinto() {
        Allure.parameter("recargoPct", -5);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, -5, 12, 0.0);

        assertThat(result.ahorroReal()).isCloseTo(5.0, within(0.0001));
        assertThat(result.senal()).isEqualTo("indistinto");
    }

    @Test
    void ahorroRealExactlyAtNegativeThresholdIsIndistinto() {
        Allure.parameter("recargoPct", 5);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 5, 12, 0.0);

        assertThat(result.ahorroReal()).isCloseTo(-5.0, within(0.0001));
        assertThat(result.senal()).isEqualTo("indistinto");
    }

    @Test
    void zeroPrecioContadoReturnsEmpty() {
        Allure.parameter("precioContado", 0);
        SenalFinanciacion result = FinanciacionCalculator.compute(0, 40, 12, 0.035);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
        assertThat(result.senal()).isEqualTo("sin_datos");
    }

    @Test
    void negativePrecioContadoReturnsEmpty() {
        Allure.parameter("precioContado", -100);
        SenalFinanciacion result = FinanciacionCalculator.compute(-100, 40, 12, 0.035);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }

    @Test
    void zeroCuotasReturnsEmptyWithoutDivisionByZero() {
        Allure.parameter("cuotas", 0);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 0, 0.035);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }

    @Test
    void negativeCuotasReturnsEmpty() {
        Allure.parameter("cuotas", -1);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, -1, 0.035);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }

    @Test
    void iMensualExactlyMinusOneReturnsEmptyWithoutDivisionByZero() {
        Allure.parameter("iMensual", -1.0);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 12, -1.0);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }

    @Test
    void iMensualBelowMinusOneReturnsEmpty() {
        Allure.parameter("iMensual", -1.5);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, 40, 12, -1.5);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }

    @Test
    void recargoPctAtNegative100ReturnsEmpty() {
        Allure.parameter("recargoPct", -100);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, -100, 12, 0.035);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }

    @Test
    void recargoPctBelowNegative100ReturnsEmpty() {
        Allure.parameter("recargoPct", -150);
        SenalFinanciacion result = FinanciacionCalculator.compute(100000, -150, 12, 0.035);

        assertThat(result).isEqualTo(SenalFinanciacion.EMPTY);
    }
}
