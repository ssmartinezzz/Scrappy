package ar.scraper.eval;

import ar.scraper.classification.CategoryGroups;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category eval")
@DisplayName("Category accuracy over the labelled gold set does not drop below its baseline")
class CategoriasEvalTest {

    private static final Path RECURSOS = Path.of("src/test/resources/eval");
    private static final Path BASELINE = RECURSOS.resolve("baseline-fallos.tsv");
    private static final Path SALIDA = Path.of("target/eval");

    private static List<CasoEval> casos;
    private static ReporteEval reporte;

    @BeforeAll
    static void evaluar() throws IOException {
        casos = CasoEval.leer(RECURSOS.resolve("categorias.jsonl"));
        ClasificadorBajoEval clasificador = new ClasificadorBajoEval(casos);
        List<Product> scrape = clasificador.comoScrape(casos);
        Map<String, Map<Integer, String>> salidas = new LinkedHashMap<>();
        salidas.put("scrape", porId(scrape));
        salidas.put("renormalizado", porId(clasificador.renormalizar(scrape)));
        reporte = new ReporteEval(casos, salidas);
        Files.createDirectories(SALIDA);
        Files.writeString(SALIDA.resolve("categorias.md"), reporte.markdown());
        Files.write(SALIDA.resolve("salidas.tsv"), casos.stream()
                .map(c -> c.id() + "\t" + salidas.get("scrape").get(c.id()) + "\t" + salidas.get("renormalizado").get(c.id()))
                .toList());
        if (Boolean.getBoolean("eval.actualizar")) Files.write(BASELINE, fallosActuales());
    }

    private static Map<Integer, String> porId(List<Product> productos) {
        Map<Integer, String> salida = new TreeMap<>();
        for (int i = 0; i < casos.size(); i++) salida.put(casos.get(i).id(), productos.get(i).categoria());
        return salida;
    }

    private static List<String> fallosActuales() {
        return reporte.salidas().keySet().stream()
                .flatMap(etapa -> reporte.fallos(etapa).stream().map(c -> clave(etapa, c)))
                .toList();
    }

    private static String clave(String etapa, CasoEval c) {
        return etapa + "\t" + c.particion() + "\t" + c.id();
    }

    @ParameterizedTest(name = "{0} / {1}")
    @CsvSource({"scrape,dev", "scrape,test", "renormalizado,dev", "renormalizado,test"})
    @DisplayName("no more misses than the baseline, and the message names the products that broke")
    void noEmpeora(String etapa, String particion) throws IOException {
        Set<String> conocidos = Files.readAllLines(BASELINE).stream()
                .filter(l -> l.startsWith(etapa + "\t" + particion + "\t")).collect(Collectors.toSet());
        List<CasoEval> fallos = reporte.fallos(etapa).stream().filter(c -> particion.equals(c.particion())).toList();
        List<String> nuevos = fallos.stream().filter(c -> !conocidos.contains(clave(etapa, c)))
                .map(c -> c.id() + " " + c.nombre() + ": esperaba " + c.etiqueta() + ", dio "
                        + reporte.salidas().get(etapa).get(c.id())).toList();
        assertThat(fallos.size()).as("fallos nuevos:%n%s", String.join(System.lineSeparator(), nuevos))
                .isLessThanOrEqualTo(conocidos.size());
    }

    @Test
    @DisplayName("every label and alternative is a canonical category")
    void etiquetasCanonicas() {
        Set<String> canon = CategoryGroups.canonicalCategories();
        assertThat(casos).filteredOn(CasoEval::puntuable).allSatisfy(c -> {
            assertThat(canon).contains(c.etiqueta());
            assertThat(canon).containsAll(c.alternativas());
        });
        assertThat(casos).extracting(CasoEval::id).doesNotHaveDuplicates();
    }
}
