package ar.scraper.aggregator;

import ar.scraper.catalog.ProductPort;
import ar.scraper.catalog.RegistroDeExtractoresDeAtributos;
import ar.scraper.ml.CategoriaStatsPort;
import ar.scraper.ml.FinanciacionEnricher;
import ar.scraper.ml.MlEnricher;
import ar.scraper.ml.MlOutputPort;
import ar.scraper.ml.PythonRunner;
import ar.scraper.ml.SenalEnricher;
import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.SinAtributos;
import ar.scraper.pcs.ExtractorDeAtributosTecnologia;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

@DisplayName("ResultAggregator.conAtributos — the registry runs over the final categoria")
class ResultAggregatorAtributosTest {

    private static ResultAggregator agregador(RegistroDeExtractoresDeAtributos registro) {
        return new ResultAggregator(mock(NormalizerService.class), mock(PythonRunner.class),
                mock(MlEnricher.class), mock(SenalEnricher.class), mock(FinanciacionEnricher.class),
                mock(MlOutputPort.class), mock(CategoriaStatsPort.class), mock(ProductPort.class), registro);
    }

    private static Product producto(String nombre, String categoria) {
        return Product.builder().sitio("S").nombre(nombre).precio(1).url("https://t/" + nombre)
                .categoria(categoria).rubro("tecnologia").build();
    }

    @Test
    @DisplayName("covered categorias get a typed record and the others stay without attributes")
    void aplicaElRegistro() {
        ResultAggregator agregador = agregador(
                new RegistroDeExtractoresDeAtributos(List.of(new ExtractorDeAtributosTecnologia())));

        List<Product> out = agregador.conAtributos(List.of(
                producto("Micro AMD Ryzen 7 9700X AM5", "CPU"), producto("Remera Lisa", "Remera")));

        assertThat(out.get(0).atributos()).isInstanceOf(AtributosCpu.class);
        assertThat(((AtributosCpu) out.get(0).atributos()).socket()).isEqualTo("AM5");
        assertThat(out.get(1).atributos()).isSameAs(SinAtributos.INSTANCIA);
    }

    @Test
    @DisplayName("an aggregator built without a registry leaves every product without attributes")
    void sinRegistroNoCambiaNada() {
        ResultAggregator agregador = new ResultAggregator(mock(NormalizerService.class), mock(PythonRunner.class),
                mock(MlEnricher.class), mock(SenalEnricher.class), mock(FinanciacionEnricher.class),
                mock(MlOutputPort.class), mock(CategoriaStatsPort.class), mock(ProductPort.class));

        List<Product> out = agregador.conAtributos(List.of(producto("Micro AMD Ryzen 7 9700X AM5", "CPU")));

        assertThat(out.get(0).atributos()).isSameAs(SinAtributos.INSTANCIA);
    }
}
