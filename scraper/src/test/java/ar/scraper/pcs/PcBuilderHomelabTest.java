package ar.scraper.pcs;

import ar.scraper.model.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import ar.scraper.model.atributos.tecnologia.Gama;

class PcBuilderHomelabTest {

    private final PcBuilder builder = new PcBuilder();

    private Product producto(String nombre, double precio, String categoria, String url) {
        return ProductosConAtributos.de(Product.builder()
                .sitio("TestSitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("https://img/test.jpg")
                .categoria(categoria)
                .genero("")
                .talles(List.of())
                .ml(Product.MlScore.EMPTY)
                .marca("")
                .rubro("tecnologia")
                .gymrat(false)
                .build());
    }

    private List<Product> catalogoCompleto() {
        return List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto("Procesador Amd Ryzen 9 7900 Am5", 400_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 64GB (2x32GB) 6000MHz", 180_000, "RAM", "https://t/ram"),
                producto("Fuente Antec 750W 80 Plus Bronze ATX 3.1", 120_000, "Fuente", "https://t/fuente"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("SSD Kingston NV2 1TB", 60_000, "Almacenamiento", "https://t/nvme"),
                producto("HDD Seagate Ironwolf 4TB NAS", 200_000, "Almacenamiento", "https://t/hdd"));
    }

    @Test
    @DisplayName("el 6-arg overload de siempre sigue siendo GAMING, byte a byte")
    void elOverloadDeSiempreSigueSiendoGaming() {
        List<Product> catalogo = catalogoCompleto();

        PcBuild sinUso = builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA);
        PcBuild conGamingExplicito =
                builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA, Uso.GAMING);

        assertThat(conGamingExplicito.picks()).extracting(PcPick::url)
                .containsExactlyElementsOf(sinUso.picks().stream().map(PcPick::url).toList());
        assertThat(conGamingExplicito.sinCompatible()).isEqualTo(sinUso.sinCompatible());
        assertThat(conGamingExplicito.sinStock()).isEqualTo(sinUso.sinStock());
        assertThat(conGamingExplicito.totalEstimado()).isEqualTo(sinUso.totalEstimado());
    }

    @Test
    @DisplayName("GAMING sigue armando un solo slot de almacenamiento — no sistema+datos")
    void gamingArmaUnSoloSlotDeAlmacenamiento() {
        PcBuild build = builder.armar(catalogoCompleto(), 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.GAMING);

        assertThat(build.picks()).extracting(PcPick::slot).contains("almacenamiento")
                .doesNotContain("sistema", "datos");
    }

    @Test
    @DisplayName("homelab arma sistema (tech primero) y datos (capacidad primero, HDD preferido)")
    void homelabArmaSistemaYDatos() {
        PcBuild build = builder.armar(catalogoCompleto(), 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB);

        assertThat(build.picks()).extracting(PcPick::slot).contains("sistema", "datos")
                .doesNotContain("almacenamiento");
        assertThat(build.picks().stream().filter(p -> p.slot().equals("sistema")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/nvme");
        assertThat(build.picks().stream().filter(p -> p.slot().equals("datos")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/hdd");
    }

    @Test
    @DisplayName("con un solo disco en el catálogo, sistema lo elige y datos queda sinStock — nunca el mismo producto dos veces")
    void conUnSoloDiscoDatosQuedaSinStock() {
        List<Product> catalogo = List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto("Procesador Amd Ryzen 9 7900 Am5", 400_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 64GB (2x32GB) 6000MHz", 180_000, "RAM", "https://t/ram"),
                producto("Fuente Antec 750W 80 Plus Bronze ATX 3.1", 120_000, "Fuente", "https://t/fuente"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("SSD Kingston NV2 1TB", 60_000, "Almacenamiento", "https://t/nvme"));

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA, Uso.HOMELAB);

        assertThat(build.picks().stream().filter(p -> p.slot().equals("sistema")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/nvme");
        assertThat(build.sinStock()).contains("datos");
        assertThat(build.picks()).extracting(PcPick::url).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("T11: un disco externo no le gana el slot datos a un SSD interno, aunque tenga más capacidad")
    void unDiscoExternoNoLeGanaElSlotDatosAUnSsdInterno() {
        List<Product> catalogo = List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto("Procesador Amd Ryzen 9 7900 Am5", 400_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 64GB (2x32GB) 6000MHz", 180_000, "RAM", "https://t/ram"),
                producto("Fuente Antec 750W 80 Plus Bronze ATX 3.1", 120_000, "Fuente", "https://t/fuente"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("Disco Duro Externo 1Tb Seagate Portable Drive", 80_000, "Almacenamiento", "https://t/externo"),
                producto("HD HDD 4TB WD BLUE SATA III 3.5\"", 200_000, "Almacenamiento", "https://t/hdd"),
                producto("HD SSD 512GB LEXAR NQ100 SATA III 2.5\"", 60_000, "Almacenamiento", "https://t/ssd"));

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB);

        assertThat(build.picks().stream().filter(p -> p.slot().equals("sistema")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/ssd");
        assertThat(build.picks().stream().filter(p -> p.slot().equals("datos")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/hdd");
    }

    @Test
    @DisplayName("con dos discos, cada slot de storage elige uno distinto")
    void conDosDiscosCadaSlotEligeUnoDistinto() {
        PcBuild build = builder.armar(catalogoCompleto(), 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB);
        assertThat(build.picks()).extracting(PcPick::url).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("homelab elige la RAM de mayor capacidad, aunque sea más lenta")
    void homelabEligeLaRamDeMayorCapacidad() {
        List<Product> catalogo = List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto("Procesador Amd Ryzen 9 7900 Am5", 400_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 16GB 6000MHz", 60_000, "RAM", "https://t/rapida"),
                producto("Memoria RAM Kingston Fury DDR5 64GB 4800MHz", 150_000, "RAM", "https://t/grande"),
                producto("Fuente Antec 750W 80 Plus Bronze ATX 3.1", 120_000, "Fuente", "https://t/fuente"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("SSD Kingston NV2 1TB", 60_000, "Almacenamiento", "https://t/nvme"));

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA, Uso.HOMELAB);

        assertThat(build.picks().stream().filter(p -> p.slot().equals("ram")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/grande");
    }

    @Test
    @DisplayName("gaming, en el mismo catálogo, sigue eligiendo la RAM más rápida — no cambió")
    void gamingSigueEligiendoLaRamMasRapida() {
        List<Product> catalogo = List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto("Procesador Amd Ryzen 9 7900 Am5", 400_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 16GB 6000MHz", 60_000, "RAM", "https://t/rapida"),
                producto("Memoria RAM Kingston Fury DDR5 64GB 4800MHz", 150_000, "RAM", "https://t/grande"),
                producto("Fuente Antec 750W 80 Plus Bronze ATX 3.1", 120_000, "Fuente", "https://t/fuente"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("SSD Kingston NV2 1TB", 60_000, "Almacenamiento", "https://t/nvme"));

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA, Uso.GAMING);

        assertThat(build.picks().stream().filter(p -> p.slot().equals("ram")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/rapida");
    }

    @Test
    @DisplayName("los vetos existentes (DDR pedida) siguen corriendo en homelab, sin cambios")
    void losVetosExistentesSiguenCorriendoEnHomelab() {
        List<Product> catalogo = List.of(
                producto("Memoria RAM Corsair Vengeance DDR4 64GB", 60_000, "RAM", "https://t/ram"));
        PreferenciasDeArmado prefs = new PreferenciasDeArmado("DDR5", null, null, null, null, null);

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), null, prefs, Uso.HOMELAB);

        assertThat(build.sinCompatible()).contains("ram");
        assertThat(build.mensajes().get("ram")).contains("DDR5");
    }

    @Test
    @DisplayName("homelab sin conGpu no arma gpu")
    void homelabSinConGpuNoArmaGpu() {
        PcBuild build = builder.armar(catalogoCompleto(), 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB);
        assertThat(build.picks()).extracting(PcPick::slot).doesNotContain("gpu");
    }

    @Test
    @DisplayName("homelab con conGpu arma gpu")
    void homelabConConGpuArmaGpu() {
        List<Product> catalogo = new java.util.ArrayList<>(catalogoCompleto());
        catalogo.add(producto("Asus Dual RTX 4060 8GB", 500_000, "GPU", "https://t/gpu"));

        PcBuild build = builder.armar(catalogo, 0, true, Set.of(), null, PreferenciasDeArmado.NINGUNA, Uso.HOMELAB);
        assertThat(build.picks()).extracting(PcPick::slot).contains("gpu");
    }

    @Test
    @DisplayName("con presupuesto acotado, sistema y datos arman cada uno el suyo, sin repetir producto")
    void conPresupuestoAcotadoSistemaYDatosArmanSinRepetir() {
        List<Product> catalogo = List.of(
                producto("Motherboard ASUS TUF Gaming B850M-E WiFi AM5 DDR5", 250_000, "Motherboard", "https://t/mb"),
                producto("Procesador Amd Ryzen 9 7900 Am5", 400_000, "CPU", "https://t/cpu"),
                producto("Memoria RAM Corsair Vengeance DDR5 64GB (2x32GB) 6000MHz", 180_000, "RAM", "https://t/ram"),
                producto("Fuente Antec 750W 80 Plus Bronze ATX 3.1", 120_000, "Fuente", "https://t/fuente"),
                producto("Gabinete Corsair 4000D ATX", 90_000, "Gabinete", "https://t/gabinete"),
                producto("SSD Kingston NV2 1TB", 60_000, "Almacenamiento", "https://t/nvme"),
                producto("HDD Seagate Ironwolf 4TB NAS", 190_000, "Almacenamiento", "https://t/hdd"));

        PcBuild build = builder.armar(catalogo, 1_500_000, false, Set.of(), null, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB);

        assertThat(build.sinStock()).doesNotContain("sistema", "datos");
        assertThat(build.picks()).extracting(PcPick::url).doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("T13: en la torre homelab, gama BAJA también descarta la mother AM5 sin CPU compatible")
    void gamaBajaEnHomelabTambienRestringeLaMother() {
        List<Product> catalogo = List.of(
                producto("Motherboard MSI A620M-E PRO DDR5 AM5", 100_000, "Motherboard", "https://t/am5"),
                producto("Motherboard MSI PRO B760M-A WIFI DDR4", 90_000, "Motherboard", "https://t/lga1700"),
                producto("Procesador Intel Core i3 12100", 100_000, "CPU", "https://t/i3"));

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), Gama.BAJA, PreferenciasDeArmado.NINGUNA,
                Uso.HOMELAB);

        assertThat(build.picks().stream().filter(p -> p.slot().equals("mother")).findFirst().orElseThrow().url())
                .isEqualTo("https://t/lga1700");
        assertThat(build.sinCompatible()).doesNotContain("cpu", "mother");
    }

    @Test
    @DisplayName("homelab does not pick a bigger SAS disk over one that plugs into a consumer board")
    void homelabNoEligeUnDiscoSas() {
        List<Product> catalogo = new java.util.ArrayList<>(catalogoCompleto());
        catalogo.add(producto("Disco Rigido HDD SAS 12TB Seagate Constellation (NO SON COMPATIBLES CON SATA)",
                150_000, "Almacenamiento", "https://t/sas"));

        PcBuild build = builder.armar(catalogo, 0, false, Set.of(), null, PreferenciasDeArmado.NINGUNA, Uso.HOMELAB);

        assertThat(build.picks()).extracting(PcPick::url).contains("https://t/hdd").doesNotContain("https://t/sas");
    }

    @Test
    @DisplayName("a pendrive, a memory card or an external disk is never a disk, even as the only thing in budget")
    void loQueNoEsDiscoInternoNuncaOcupaElSlot() {
        List<Product> catalogo = new java.util.ArrayList<>(catalogoCompleto());
        catalogo.removeIf(p -> p.categoria().equals("Almacenamiento"));
        catalogo.add(producto("PENDRIVE 64GB ADATA UV240 RED", 15_000, "Almacenamiento", "https://t/pendrive"));
        catalogo.add(producto("Memoria Micro SDHC Team UHS-I 32GB Clase 10", 9_000, "Almacenamiento", "https://t/sd"));
        catalogo.add(producto("HD HDD EXTERNO 1TB ADATA USB 3.2", 90_000, "Almacenamiento", "https://t/externo"));

        for (Uso uso : Uso.values()) {
            for (double presupuesto : new double[] {0, 250_000, 2_000_000}) {
                PcBuild build = builder.armar(catalogo, presupuesto, false, Set.of(), null,
                        PreferenciasDeArmado.NINGUNA, uso);

                assertThat(build.picks()).extracting(PcPick::slot).doesNotContain("almacenamiento", "sistema", "datos");
                assertThat(build.sinCompatible()).contains(uso == Uso.HOMELAB ? "sistema" : "almacenamiento");
            }
        }
    }

    @Test
    @DisplayName("with little budget the cheapest internal disk wins over a cheaper pendrive")
    void conPocaPlataGanaElDiscoInternoMasBarato() {
        List<Product> catalogo = new java.util.ArrayList<>(catalogoCompleto());
        catalogo.add(producto("PENDRIVE 64GB ADATA UV240 RED", 15_000, "Almacenamiento", "https://t/pendrive"));

        PcBuild build = builder.armar(catalogo, 250_000, false, Set.of(), null, PreferenciasDeArmado.NINGUNA);

        assertThat(build.picks()).extracting(PcPick::url).contains("https://t/nvme").doesNotContain("https://t/pendrive");
    }
}
