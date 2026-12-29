package ar.scraper.eval;

import ar.scraper.classification.CategoryGroups;
import ar.scraper.classification.SiteClassification;
import ar.scraper.config.ScraperConfig;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Category eval")
@DisplayName("Every site has labelled products and keeps its category accuracy")
class SitiosEvalTest {

    private static final Path RECURSOS = Path.of("src/test/resources/eval");
    private static final Path SITIOS = RECURSOS.resolve("sitios");
    private static final Path BASELINE = RECURSOS.resolve("baseline-sitios.txt");
    private static final Path BAJO_MINIMO = RECURSOS.resolve("sitios-bajo-minimo.txt");
    private static final Path SALIDA = Path.of("target/eval");

    private static List<CasoEval> casos;
    private static ReporteSitios reporte;
    private static List<String> inestables;

    @BeforeAll
    static void evaluar() throws IOException {
        try (Stream<Path> archivos = Files.list(SITIOS)) {
            casos = archivos.sorted().flatMap(a -> CasoEval.leer(a).stream()).toList();
        }
        ClasificadorBajoEval clasificador = new ClasificadorBajoEval(casos);
        List<Product> productos = clasificador.renormalizar(clasificador.comoScrape(casos));
        List<Product> otraVez = clasificador.renormalizar(productos);
        inestables = IntStream.range(0, casos.size())
                .filter(i -> !clasificacion(productos.get(i)).equals(clasificacion(otraVez.get(i))))
                .mapToObj(i -> casos.get(i).nombre() + ": " + clasificacion(productos.get(i)) + " -> " + clasificacion(otraVez.get(i)))
                .toList();
        Map<Integer, String> salida = new TreeMap<>();
        for (int i = 0; i < casos.size(); i++) salida.put(casos.get(i).id(), productos.get(i).categoria());
        reporte = new ReporteSitios(casos, salida);
        Files.createDirectories(SALIDA);
        Files.writeString(SALIDA.resolve("sitios.md"), reporte.markdown());
        Files.write(SALIDA.resolve("salidas-sitios.tsv"), salida.entrySet().stream().map(e -> e.getKey() + "\t" + e.getValue()).toList());
        if (Boolean.getBoolean("eval.actualizar")) actualizar();
    }

    private static List<String> clasificacion(Product p) {
        return Arrays.asList(p.categoria(), p.subCategoria(), p.rubro());
    }

    private static void actualizar() throws IOException {
        Files.write(BASELINE, reporte.porSitio().values().stream()
                .flatMap(grupo -> reporte.fallos(grupo).stream()).map(c -> String.valueOf(c.id())).toList());
        Files.write(BAJO_MINIMO, sitiosBajoMinimo());
    }

    private static List<String> sitiosBajoMinimo() {
        return reporte.porSitio().entrySet().stream().filter(e -> reporte.bajoMinimo(e.getValue())).map(Map.Entry::getKey).toList();
    }

    @Test
    @DisplayName("no labelled product that was right is now wrong")
    void noEmpeora() throws IOException {
        Set<String> conocidos = Set.copyOf(Files.readAllLines(BASELINE));
        assertThat(reporte.porSitio().values().stream().flatMap(grupo -> reporte.fallos(grupo).stream())
                .filter(c -> !conocidos.contains(String.valueOf(c.id()))).map(reporte::describir)).isEmpty();
    }

    @Test
    @DisplayName("renormalizing twice gives the same category, sub and rubro as renormalizing once")
    void renormalizarEsEstable() {
        assertThat(inestables).isEmpty();
    }

    @Test
    @DisplayName("every site reaches 90%, except the ones already listed as below it")
    void llegaAlMinimo() throws IOException {
        assertThat(Files.readAllLines(BAJO_MINIMO)).containsAll(sitiosBajoMinimo());
    }

    @Test
    @DisplayName("every active site in config.properties has labelled products")
    void todoSitioTieneEval() {
        assertThat(new ScraperConfig().getSitiosActivos()).extracting(s -> SiteClassification.sitioKey(s.nombre()))
                .isSubsetOf(reporte.porSitio().keySet());
    }

    @Test
    @DisplayName("labels are decided, canonical and uniquely numbered")
    void etiquetasValidas() {
        Set<String> canon = CategoryGroups.canonicalCategories();
        assertThat(casos).extracting(CasoEval::origen).doesNotContain("pendiente");
        assertThat(casos).extracting(CasoEval::id).doesNotHaveDuplicates();
        assertThat(casos).filteredOn(CasoEval::puntuable).allSatisfy(c -> {
            assertThat(canon).contains(c.etiqueta());
            assertThat(canon).containsAll(c.alternativas());
        });
    }
}
