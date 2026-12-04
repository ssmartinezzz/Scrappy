package ar.scraper.aggregator;

import ar.scraper.catalog.IndexadorDeAtributos;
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
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

    @Test
    @DisplayName("renormalizarCatalogo persists only the attributes that changed and reports how many")
    void renormalizarPersisteSoloLosCambiados() {
        NormalizerService normalizer = mock(NormalizerService.class);
        ProductPort productos = mock(ProductPort.class);
        IndexadorDeAtributos indexador = mock(IndexadorDeAtributos.class);
        RegistroDeExtractoresDeAtributos registro =
                new RegistroDeExtractoresDeAtributos(List.of(new ExtractorDeAtributosTecnologia()));
        ExtractorDeAtributosTecnologia extractor = new ExtractorDeAtributosTecnologia();
        Product cpuSin = producto("Micro AMD Ryzen 7 9700X AM5", "CPU");
        Product fuente = producto("Fuente Antec 750W 80 Plus Gold", "Fuente");
        Product fuenteAlDia = fuente.toBuilder().atributos(extractor.extraer(fuente)).build();
        List<Product> cargados = List.of(cpuSin, fuenteAlDia);
        when(productos.cargarProductos()).thenReturn(cargados);
        when(productos.cargarClasificacionBloqueada()).thenReturn(Map.of());
        when(productos.actualizarNormalizaciones(anyList())).thenReturn(Set.of());
        when(normalizer.normalizar(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(indexador.indexar(anyList())).thenAnswer(inv -> ((List<?>) inv.getArgument(0)).size());
        ResultAggregator agregador = new ResultAggregator(normalizer, mock(PythonRunner.class),
                mock(MlEnricher.class), mock(SenalEnricher.class), mock(FinanciacionEnricher.class),
                mock(MlOutputPort.class), mock(CategoriaStatsPort.class), productos, registro, indexador);

        Map<String, Integer> resultado = agregador.renormalizarCatalogo();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Product>> lote = ArgumentCaptor.forClass(List.class);
        verify(indexador).indexar(lote.capture());
        assertThat(lote.getValue()).extracting(Product::url).containsExactly(cpuSin.url());
        assertThat(lote.getValue().get(0).atributos()).isInstanceOf(AtributosCpu.class);
        assertThat(resultado).containsEntry("atributosEscritos", 1);
    }

    @Test
    @DisplayName("a failure while persisting attributes is reported as zero written, never thrown into the renormalization")
    void renormalizarNoSeCaeSiFallaElIndexado() {
        NormalizerService normalizer = mock(NormalizerService.class);
        ProductPort productos = mock(ProductPort.class);
        IndexadorDeAtributos indexador = mock(IndexadorDeAtributos.class);
        when(productos.cargarProductos()).thenReturn(List.of(producto("Micro AMD Ryzen 7 9700X AM5", "CPU")));
        when(productos.cargarClasificacionBloqueada()).thenReturn(Map.of());
        when(productos.actualizarNormalizaciones(anyList())).thenReturn(Set.of());
        when(normalizer.normalizar(anyList())).thenAnswer(inv -> inv.getArgument(0));
        when(indexador.indexar(anyList())).thenThrow(new IllegalStateException("db"));
        ResultAggregator agregador = new ResultAggregator(normalizer, mock(PythonRunner.class),
                mock(MlEnricher.class), mock(SenalEnricher.class), mock(FinanciacionEnricher.class),
                mock(MlOutputPort.class), mock(CategoriaStatsPort.class), productos,
                new RegistroDeExtractoresDeAtributos(List.of(new ExtractorDeAtributosTecnologia())), indexador);

        assertThat(agregador.renormalizarCatalogo()).containsEntry("atributosEscritos", 0);
    }
}
