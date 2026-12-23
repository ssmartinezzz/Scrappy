package ar.scraper.pcs;

import ar.scraper.json.PcBuildJson;
import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PcBuilder: going over budget reports the excess and one change that fits")
class PcBuilderExcedenteTest {

    private final PcBuilder builder = new PcBuilder();

    private static Product producto(String nombre, double precio, String categoria, String url) {
        return ProductosConAtributos.de(Product.builder()
                .sitio("TestSitio").nombre(nombre).precio(precio).precioOriginal(null).url(url)
                .imagenUrl("https://img/test.jpg").categoria(categoria).genero("").talles(List.of())
                .ml(Product.MlScore.EMPTY).marca("").rubro("tecnologia").gymrat(false).build());
    }

    private static List<Product> base() {
        return new ArrayList<>(List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 200_000, "Motherboard", "https://t/mb"),
                producto("Procesador AMD Ryzen 5 7600 AM5", 200_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 32GB 6000MHz", 200_000, "RAM", "https://t/ram32"),
                producto("Gabinete Corsair 4000D ATX", 200_000, "Gabinete", "https://t/gabinete"),
                producto("Fuente Antec 1000W 80 Plus Gold ATX", 200_000, "Fuente", "https://t/fuente")));
    }

    private PcBuild armar(List<Product> catalogo, double presupuesto) {
        return builder.armar(catalogo, presupuesto, false, Set.of());
    }

    @Test
    @DisplayName("within budget, or with none, there is no excess and no change")
    void dentroDelPresupuestoNoInformaNada() {
        for (double presupuesto : new double[]{0, 1_000_000, 5_000_000}) {
            PcBuild build = armar(base(), presupuesto);

            assertThat(build.excedente()).as("%s", presupuesto).isZero();
            assertThat(build.cambioMasBarato()).as("%s", presupuesto).isEmpty();
        }
    }

    @Test
    @DisplayName("with no cheaper part the excess is reported and the change is empty")
    void sinAlternativaInformaSoloElExcedente() {
        PcBuild build = armar(base(), 900_000);

        assertThat(build.totalEstimado()).isEqualTo(1_000_000);
        assertThat(build.excedente()).isEqualTo(100_000);
        assertThat(build.cambioMasBarato()).isEmpty();
    }

    @Test
    @DisplayName("the change fits the budget and is the one that stays closest to it")
    void proponeElCambioQueQuedaMasCerca() {
        List<Product> catalogo = base();
        catalogo.replaceAll(p -> p.categoria().equals("Motherboard") ? p.toBuilder().precio(20_000).build() : p);
        catalogo.replaceAll(p -> p.categoria().equals("CPU") ? p.toBuilder().precio(700_000).build() : p);
        catalogo.replaceAll(p -> p.categoria().equals("RAM") ? p.toBuilder().precio(100_000).build() : p);
        catalogo.add(producto("SSD Kingston NV2 1TB NVMe", 60_000, "Almacenamiento", "https://t/ssd"));
        PcBuild sinCambio = armar(catalogo, 1_250_000);
        assertThat(sinCambio.excedente()).isEqualTo(30_000);
        assertThat(sinCambio.cambioMasBarato()).isEmpty();

        List<Product> soloRam = new ArrayList<>(catalogo);
        soloRam.add(producto("Memoria RAM Kingston Fury DDR5 16GB 5600MHz", 65_000, "RAM", "https://t/ram16"));
        PcBuild build = armar(soloRam, 1_250_000);
        assertThat(build.excedente()).isEqualTo(30_000);
        CambioMasBarato cambio = build.cambioMasBarato().orElseThrow();
        assertThat(cambio.pick().slot()).isEqualTo("ram");
        assertThat(cambio.pick().url()).isEqualTo("https://t/ram16");
        assertThat(cambio.total()).isEqualTo(1_245_000).isLessThanOrEqualTo(1_250_000);
    }

    @Test
    @DisplayName("a pendrive or an empty enclosure is never proposed as the cheaper disk")
    void noProponeUnPendriveComoDisco() {
        List<Product> catalogo = base();
        catalogo.add(producto("SSD Kingston NV2 1TB NVMe", 200_000, "Almacenamiento", "https://t/ssd"));
        catalogo.add(producto("Pendrive 128Gb Kingston Dtx Exodia M Verde Usb 3.2", 15_000, "Almacenamiento", "https://t/pen"));

        assertThat(armar(catalogo, 1_100_000).cambioMasBarato()).isEmpty();
    }

    @Test
    @DisplayName("a part whose key figure cannot be read is never proposed")
    void noProponeUnaParteSinSuDatoClave() {
        List<Product> catalogo = base();
        catalogo.add(producto("SSD Kingston NV2 1TB NVMe", 200_000, "Almacenamiento", "https://t/ssd"));
        catalogo.add(producto("Carry Disk Hiksemi Md202 P/ Ssd M2 Sata Nvme Usb 3.1", 15_000, "Almacenamiento", "https://t/carry"));
        catalogo.add(producto("Lamina Tapete Placa Silicona Antiadherente Amasar", 9_000, "Fuente", "https://t/lamina"));

        assertThat(armar(catalogo, 1_100_000).cambioMasBarato()).isEmpty();
    }

    @Test
    @DisplayName("the JSON always carries excedente and cambioMasBarato, null when there is none")
    void elJsonLlevaLosDosCampos() {
        ObjectNode sin = PcBuildJson.toJson(armar(base(), 900_000));
        assertThat(sin.get("excedente").asDouble()).isEqualTo(100_000);
        assertThat(sin.get("cambioMasBarato").isNull()).isTrue();

        PcPick pick = new PcPick("ram", "TestSitio", "RAM 16GB", 65_000, "https://t/ram16", "", "",
                ar.scraper.model.atributos.tecnologia.TechSpecs.builder().capacidadGb(16).build());
        ObjectNode con = PcBuildJson.toJson(new PcBuild(List.of(), List.of(), List.of(), 100, 200,
                java.util.Map.of(), java.util.Map.of(), java.util.Optional.of(new CambioMasBarato(pick, 90))));
        assertThat(con.get("cambioMasBarato").get("total").asDouble()).isEqualTo(90);
        assertThat(con.get("cambioMasBarato").get("pick").get("slot").asText()).isEqualTo("ram");
        assertThat(con.get("cambioMasBarato").get("pick").get("specs").get("capacidadGb").asInt()).isEqualTo(16);
    }
}
