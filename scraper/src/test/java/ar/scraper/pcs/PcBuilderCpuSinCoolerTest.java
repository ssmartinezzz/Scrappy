package ar.scraper.pcs;

import ar.scraper.model.Product;
import ar.scraper.pcs.specs.CpuSpecsReader;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PcBuilder: a CPU sold without a cooler gets one")
class PcBuilderCpuSinCoolerTest {

    private static final String SIN = "Procesador AMD Ryzen 7 7800X3D 5.0GHz Turbo AM5 - No incluye cooler";
    private static final String CON = "Procesador AMD Ryzen 7 7800X3D c/Video c/Cooler AM5";
    private static final String CALLA = "Procesador AMD Ryzen 7 7800X3D AM5";

    private final PcBuilder builder = new PcBuilder();

    private static Product producto(String nombre, double precio, String categoria, String url) {
        return ProductosConAtributos.de(Product.builder()
                .sitio("TestSitio").nombre(nombre).precio(precio).precioOriginal(null).url(url)
                .imagenUrl("https://img/test.jpg").categoria(categoria).genero("").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca("").rubro("tecnologia").gymrat(false).build());
    }

    private static List<Product> catalogo(String cpu) {
        return new ArrayList<>(List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto(cpu, 600_000, "CPU", "https://t/cpu"),
                producto("Cooler CPU Deepcool AK400 AM5", 60_000, "Cooler", "https://t/am5"),
                producto("Cooler CPU Deepcool AK620 LGA1700", 90_000, "Cooler", "https://t/1700"),
                producto("Fan Cooler 120mm Sentey F75", 9_000, "Cooler", "https://t/fan"),
                producto("Memoria RAM Corsair Vengeance DDR5 32GB 6000MHz", 90_000, "RAM", "https://t/ram"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("Fuente Antec 1000W 80 Plus Gold ATX", 150_000, "Fuente", "https://t/fuente"),
                producto("SSD Kingston NV2 1TB", 60_000, "Almacenamiento", "https://t/ssd")));
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" -> {1}")
    @CsvSource(delimiter = '|', value = {
        "Procesador AMD Ryzen 7 7800X3D 8/16 4.2GHz AM5 (No incluye cooler) | true",
        "MICRO AMD RYZEN 7 7800X3D C/VIDEO S/COOLER BOX AM5 | true",
        "Procesador Amd Ryzen 5 8400f Am5 S/video Tray (sin Cooler Y Sin Caja) | true",
        "PROCESADOR AMD (AM5) RYZEN 5 9600X (S/COOLER) | true",
        "MICRO AMD RYZEN 5 5500 S/VIDEO C/COOLER BOX AM4 | false",
        "Procesador AMD Ryzen 5 7600 5.1GHz Turbo AM5 + Wraith Stealth Cooler | false",
        "Micro AMD Ryzen 5 3400G 4.2 Ghz MPK Con Cooler AM4 | false",
        "Procesador AMD Ryzen 7 7800X3D AM5 | false",
    })
    void leeSiLaCpuVieneSinCooler(String nombre, boolean esperado) {
        assertThat(CpuSpecsReader.diceSinCooler(nombre)).isEqualTo(esperado);
    }

    @Test
    @DisplayName("without a requested tier the build adds a cooler that fits the socket, right after the CPU")
    void agregaUnCoolerDelSocket() {
        PcBuild build = builder.armar(catalogo(SIN), 0, false, Set.of());

        assertThat(build.picks()).extracting(PcPick::slot).containsSubsequence("mother", "cpu", "cooler", "ram");
        assertThat(build.picks()).filteredOn(p -> p.slot().equals("cooler"))
                .extracting(PcPick::url).containsExactly("https://t/am5");
        assertThat(build.totalEstimado()).isEqualTo(1_300_000);
    }

    @Test
    @DisplayName("homelab adds it too, and with a budget")
    void homelabTambien() {
        PcBuild build = builder.armar(catalogo(SIN), 3_000_000, false, Set.of(), null,
                PreferenciasDeArmado.NINGUNA, Uso.HOMELAB);

        assertThat(build.picks()).extracting(PcPick::slot).contains("cooler");
    }

    @Test
    @DisplayName("a CPU that brings one, or says nothing, keeps the cooler slot closed")
    void siTraeOCallaNoSeAgrega() {
        for (String cpu : List.of(CON, CALLA)) {
            PcBuild build = builder.armar(catalogo(cpu), 0, false, Set.of());

            assertThat(build.picks()).as(cpu).extracting(PcPick::slot).contains("cpu").doesNotContain("cooler");
            assertThat(build.sinCompatible()).as(cpu).doesNotContain("cooler");
        }
    }

    @Test
    @DisplayName("high tier already has the slot: it is not added twice")
    void noSeDuplicaEnGamaAlta() {
        PcBuild build = builder.armar(catalogo(SIN), 0, false, Set.of(),
                ar.scraper.model.atributos.tecnologia.Gama.ALTA);

        assertThat(build.picks()).filteredOn(p -> p.slot().equals("cooler")).hasSize(1);
    }

    @Test
    @DisplayName("the added cooler spends its own share only, not what the other parts left unspent")
    void elCoolerAgregadoNoSeLlevaElSobrante() {
        List<Product> conAio = catalogo("Procesador AMD Ryzen 5 9600X AM5 - No incluye cooler");
        conAio.replaceAll(p -> p.categoria().equals("CPU")
                ? p.toBuilder().precio(100_000).build() : p);
        conAio.add(producto("Water Cooler CPU Gamdias Chione E4 420 Negro", 200_000, "Cooler", "https://t/aio"));

        PcBuild build = builder.armar(conAio, 1_500_000, false, Set.of());

        assertThat(build.picks()).filteredOn(p -> p.slot().equals("cooler"))
                .extracting(PcPick::url).containsExactly("https://t/am5");
    }

    @Test
    @DisplayName("with no cooler in stock the missing part is reported")
    void sinStockLoInforma() {
        List<Product> sinCoolers = catalogo(SIN);
        sinCoolers.removeIf(p -> p.categoria().equals("Cooler"));

        PcBuild build = builder.armar(sinCoolers, 0, false, Set.of());

        assertThat(build.sinStock()).contains("cooler");
    }
}
