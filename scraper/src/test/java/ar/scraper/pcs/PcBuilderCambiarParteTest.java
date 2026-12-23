package ar.scraper.pcs;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PcBuilder: swapping one part keeps the others exactly as they are")
class PcBuilderCambiarParteTest {

    private static final String CPU_AM5 = "https://t/cpu-am5";
    private static final Map<String, String> TORRE_AM5 = Map.of(
            "mother", "https://t/mb-am5", "cpu", CPU_AM5, "cooler", "https://t/cooler-am5",
            "ram", "https://t/ddr5-32", "gabinete", "https://t/gab", "fuente", "https://t/fuente",
            "almacenamiento", "https://t/ssd");

    private final PcBuilder builder = new PcBuilder();

    private static Product producto(String nombre, double precio, String categoria, String url) {
        return ProductosConAtributos.de(Product.builder()
                .sitio("TestSitio").nombre(nombre).precio(precio).precioOriginal(null).url(url)
                .imagenUrl("https://img/test.jpg").categoria(categoria).genero("").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca("").rubro("tecnologia").gymrat(false).build());
    }

    private static List<Product> catalogo() {
        return new ArrayList<>(List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb-am5"),
                producto("Motherboard MSI PRO B650M-P AM5 DDR5", 200_000, "Motherboard", "https://t/mb-am5-b"),
                producto("Motherboard MSI B550M PRO-VDH AM4 DDR4", 120_000, "Motherboard", "https://t/mb-am4"),
                producto("Procesador AMD Ryzen 7 7800X3D AM5 - No incluye cooler", 600_000, "CPU", CPU_AM5),
                producto("Procesador AMD Ryzen 5 7600 AM5 + Wraith Stealth Cooler", 300_000, "CPU", "https://t/cpu-am5-b"),
                producto("Procesador AMD Ryzen 7 5700X AM4 S/Cooler", 250_000, "CPU", "https://t/cpu-am4"),
                producto("Cooler CPU Deepcool AK400 AM5", 60_000, "Cooler", "https://t/cooler-am5"),
                producto("Cooler CPU Deepcool AG400 AM4 AM5", 50_000, "Cooler", "https://t/cooler-dual"),
                producto("Memoria RAM Corsair Vengeance DDR5 32GB 6000MHz", 200_000, "RAM", "https://t/ddr5-32"),
                producto("Memoria RAM Kingston Fury DDR5 16GB 5600MHz", 90_000, "RAM", "https://t/ddr5-16"),
                producto("Memoria RAM Kingston Fury DDR4 16GB 3200MHz", 60_000, "RAM", "https://t/ddr4"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gab"),
                producto("Fuente Antec 1000W 80 Plus Gold ATX", 150_000, "Fuente", "https://t/fuente"),
                producto("SSD Kingston NV2 1TB NVMe", 60_000, "Almacenamiento", "https://t/ssd"),
                producto("HD HDD 4TB Seagate Barracuda SATA III", 150_000, "Almacenamiento", "https://t/hdd")));
    }

    private static Map<String, String> sin(String... slots) {
        Map<String, String> resto = new LinkedHashMap<>(TORRE_AM5);
        List.of(slots).forEach(resto::remove);
        return resto;
    }

    private PcBuild cambiar(List<Product> catalogo, double presupuesto, Set<String> excluir,
            Map<String, String> fijar, String excluirSocket) {
        return builder.armar(catalogo, presupuesto, false, excluir, null, PreferenciasDeArmado.NINGUNA, Uso.GAMING,
                ModoPresupuesto.AHORRAR, new CambioDeParte(fijar, excluirSocket));
    }

    private static Map<String, String> urls(PcBuild build) {
        return build.picks().stream().collect(Collectors.toMap(PcPick::slot, PcPick::url));
    }

    @Test
    @DisplayName("every single swap brings the other parts back identical and never returns the excluded one")
    void cadaCambioDejaElRestoIdentico() {
        for (String slot : List.of("mother", "cpu", "cooler", "ram")) {
            String actual = TORRE_AM5.get(slot);
            PcBuild build = cambiar(catalogo(), 0, Set.of(actual), sin(slot), "");

            assertThat(urls(build)).as(slot).containsAllEntriesOf(sin(slot));
            assertThat(urls(build).get(slot)).as(slot).isNotNull().isNotEqualTo(actual);
            assertThat(build.mensajes()).as(slot).isEmpty();
        }
    }

    @Test
    @DisplayName("swapping only the motherboard keeps the socket of the pinned CPU, even if another is better placed")
    void soloLaMotherConservaElSocket() {
        PcBuild build = cambiar(catalogo(), 5_000_000, Set.of("https://t/mb-am5"), sin("mother"), "");

        assertThat(urls(build)).containsEntry("mother", "https://t/mb-am5-b").containsEntry("cpu", CPU_AM5);
    }

    @Test
    @DisplayName("with no other board for the pinned parts it says so and does not switch platform")
    void sinOtraMotherLoInforma() {
        List<Product> unaSola = catalogo();
        unaSola.removeIf(p -> p.url().equals("https://t/mb-am5-b"));

        PcBuild build = cambiar(unaSola, 0, Set.of("https://t/mb-am5"), sin("mother"), "");

        assertThat(urls(build)).doesNotContainKey("mother").containsAllEntriesOf(sin("mother"));
        assertThat(build.sinCompatible()).contains("mother");
        assertThat(build.mensajes()).containsEntry("mother", "ninguna motherboard es compatible con las partes fijadas");
    }

    @Test
    @DisplayName("another platform changes board, CPU, cooler and RAM to a different socket and keeps the rest")
    void otraPlataforma() {
        Map<String, String> resto = sin("mother", "cpu", "cooler", "ram");
        PcBuild build = cambiar(catalogo(), 0, Set.of(), resto, "AM5");

        assertThat(urls(build)).containsAllEntriesOf(resto)
                .containsEntry("mother", "https://t/mb-am4").containsEntry("cpu", "https://t/cpu-am4")
                .containsEntry("cooler", "https://t/cooler-dual").containsEntry("ram", "https://t/ddr4");
    }

    @Test
    @DisplayName("with a single platform in stock, another platform is reported as not available")
    void sinOtraPlataformaLoInforma() {
        List<Product> soloAm5 = catalogo();
        soloAm5.removeIf(p -> p.nombre().contains("AM4") && !p.categoria().equals("Cooler"));

        PcBuild build = cambiar(soloAm5, 0, Set.of(), sin("mother", "cpu", "cooler", "ram"), "AM5");

        assertThat(build.sinStock()).contains("mother", "cpu");
        assertThat(urls(build)).doesNotContainKeys("mother", "cpu");
    }

    @Test
    @DisplayName("the swapped part gets the budget the pinned ones leave")
    void usaElPresupuestoQueDejanLasFijas() {
        double fijas = 250_000 + 600_000 + 60_000 + 90_000 + 150_000 + 60_000;

        assertThat(urls(cambiar(catalogo(), fijas + 200_000, Set.of(), sin("ram"), "")))
                .containsEntry("ram", "https://t/ddr5-32");
        PcBuild justo = cambiar(catalogo(), fijas + 100_000, Set.of(), sin("ram"), "");
        assertThat(urls(justo)).containsEntry("ram", "https://t/ddr5-16");
        assertThat(justo.excedente()).isZero();
    }

    @Test
    @DisplayName("no other option left: the slot is reported, the excluded part does not come back")
    void sinOtraOpcionNoDevuelveLaMisma() {
        PcBuild build = cambiar(catalogo(), 0, Set.of("https://t/gab"), sin("gabinete"), "");

        assertThat(urls(build)).doesNotContainKey("gabinete");
        assertThat(build.sinStock()).containsExactly("gabinete");
        assertThat(build.mensajes()).containsEntry("gabinete", "no quedan otras opciones en la categoría Gabinete");
    }

    @Test
    @DisplayName("a pinned part that left the catalog, or that does not fit, is reported and not replaced")
    void unaFijaImposibleSeInforma() {
        Map<String, String> perdida = sin("cpu");
        perdida.put("ram", "https://t/ya-no-esta");
        PcBuild sinStock = cambiar(catalogo(), 0, Set.of(), perdida, "");
        assertThat(urls(sinStock)).doesNotContainKey("ram");
        assertThat(sinStock.sinStock()).containsExactly("ram");
        assertThat(sinStock.mensajes()).containsEntry("ram", "la parte fijada ya no está disponible");

        Map<String, String> choca = sin("cpu");
        choca.put("ram", "https://t/ddr4");
        PcBuild incompatible = cambiar(catalogo(), 0, Set.of(), choca, "");
        assertThat(urls(incompatible)).doesNotContainKey("ram");
        assertThat(incompatible.sinCompatible()).containsExactly("ram");
    }

    @Test
    @DisplayName("homelab: pinning one of the two disks leaves it in its own slot")
    void homelabDistingueLosDosDiscos() {
        PcBuild build = builder.armar(catalogo(), 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB, ModoPresupuesto.AHORRAR, new CambioDeParte(Map.of("datos", "https://t/ssd"), ""));

        assertThat(urls(build)).containsEntry("datos", "https://t/ssd").containsEntry("sistema", "https://t/hdd");
    }

    @Test
    @DisplayName("spending everything does not upgrade a pinned motherboard")
    void gastarTodoNoTocaLaMotherFija() {
        PcBuild build = builder.armar(catalogo(), 9_000_000, false, Set.of("https://t/ddr5-32"), null,
                PreferenciasDeArmado.NINGUNA, Uso.GAMING, ModoPresupuesto.GASTAR_TODO,
                new CambioDeParte(Map.of("mother", "https://t/mb-am5-b", "cpu", CPU_AM5), ""));

        assertThat(urls(build)).containsEntry("mother", "https://t/mb-am5-b");
    }

    @Test
    void parseaLosPares() {
        CambioDeParte cambio = CambioDeParte.parse(List.of("ram:https://t/a:b", "cpu:https://t/c"), " am5 ");
        assertThat(cambio.fijar()).containsEntry("ram", "https://t/a:b").containsEntry("cpu", "https://t/c");
        assertThat(cambio.excluirSocket()).isEqualTo("AM5");
        assertThat(CambioDeParte.parse(List.of(), "").pedido()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://t/a", "teclado:https://t/a", "ram:", "ram"})
    void rechazaUnParMalFormado(String par) {
        List<String> pares = List.of(par);
        assertThatThrownBy(() -> CambioDeParte.parse(pares, "")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaUnSlotRepetidoYUnSocketInvalido() {
        List<String> repetido = List.of("ram:https://t/a", "ram:https://t/b");
        List<String> vacio = List.of();
        assertThatThrownBy(() -> CambioDeParte.parse(repetido, "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CambioDeParte.parse(vacio, "AM5;DROP")).isInstanceOf(IllegalArgumentException.class);
    }
}
