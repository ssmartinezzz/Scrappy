package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Keyword matching")
@DisplayName("TextoClasificable — weight indicator and keyword lookups")
class TextoClasificableTest {

    private static final String[] AD_HOC = {" cloro ", " alguicida "};

    @Test
    void aTrailingAmountMarksAWeightedProduct() {
        assertThat(TextoClasificable.tieneIndicadorPeso("Whey Protein 2 kg")).isTrue();
        assertThat(TextoClasificable.tieneIndicadorPeso("Gomitas Frutales 250g")).isTrue();
        assertThat(TextoClasificable.tieneIndicadorPeso("Aceite De Oliva 1 L")).isTrue();
        assertThat(TextoClasificable.tieneIndicadorPeso("Zapatilla Running 42")).isFalse();
        assertThat(TextoClasificable.tieneIndicadorPeso("500 g Gomitas")).isFalse();
        assertThat(TextoClasificable.tieneIndicadorPeso("")).isFalse();
        assertThat(TextoClasificable.tieneIndicadorPeso("   ")).isFalse();
        assertThat(TextoClasificable.tieneIndicadorPeso(null)).isFalse();
        assertThat(TextoClasificable.de("Creatina Monohidrato 300 g").tieneIndicadorPeso()).isTrue();
        assertThat(TextoClasificable.de("Creatina Monohidrato").tieneIndicadorPeso()).isFalse();
    }

    @Test
    void anArrayOutsideTheIndexIsMatchedByPlainPrefix() {
        TextoClasificable t = TextoClasificable.de("Cloro Granulado Pileta 10 Kg");

        assertThat(t.empiezaCon(AD_HOC)).isTrue();
        assertThat(t.empiezaLiteralmenteCon(AD_HOC)).isTrue();
        assertThat(t.sinPrefijoDeVentaEmpiezaCon(AD_HOC)).isTrue();
        assertThat(t.contiene(AD_HOC)).isTrue();
        assertThat(TextoClasificable.de("Pileta Cloro Granulado").empiezaCon(AD_HOC)).isFalse();
        assertThat(TextoClasificable.de("Pileta Cloro Granulado").empiezaLiteralmenteCon(AD_HOC)).isFalse();
        assertThat(TextoClasificable.de("Pileta Cloro Granulado").contiene(AD_HOC)).isTrue();
        assertThat(TextoClasificable.de("Pileta Piscina Granulado").contiene(AD_HOC)).isFalse();
    }

    @Test
    void anOutletPrefixIsSkippedWhenMatchingALeadingKeyword() {
        assertThat(TextoClasificable.de("Outlet - Cloro Granulado").empiezaCon(AD_HOC)).isTrue();
        assertThat(TextoClasificable.de("Outlet Cloro Granulado").empiezaCon(AD_HOC)).isTrue();
        assertThat(TextoClasificable.de("Outlet Cloro Granulado").empiezaLiteralmenteCon(AD_HOC)).isFalse();
        assertThat(TextoClasificable.de("Outlet Pileta Cloro").empiezaCon(AD_HOC)).isFalse();
    }

    @Test
    void aSalePrefixIsIgnoredByTheLeadingNounChecks() {
        TextoClasificable t = TextoClasificable.de("Pack x3 Cloro Granulado");

        assertThat(t.sinPrefijoDeVentaEmpiezaCon(AD_HOC)).isTrue();
        assertThat(t.empiezaCon(AD_HOC)).isFalse();
    }

    @Test
    void aLeaderNeedsMoreThanItselfToLeadACompoundName() {
        String[] lideres = {" cloro "};
        String[] vetos = {" para auto "};

        assertThat(TextoClasificable.de("Cloro").lideraUnNombreCompuestoSinVeto(lideres, vetos)).isFalse();
        assertThat(TextoClasificable.de("Pack x2 Cloro").lideraUnNombreCompuestoSinVeto(lideres, vetos)).isFalse();
        assertThat(TextoClasificable.de("Cloro Granulado").lideraUnNombreCompuestoSinVeto(lideres, vetos)).isTrue();
        assertThat(TextoClasificable.de("Cloro Granulado Para Auto").lideraUnNombreCompuestoSinVeto(lideres, vetos)).isFalse();
        assertThat(TextoClasificable.de("Cloro").lideraSinVeto(lideres, vetos)).isTrue();
    }
}
