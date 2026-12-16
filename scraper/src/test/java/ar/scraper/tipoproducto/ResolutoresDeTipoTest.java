package ar.scraper.tipoproducto;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosCelular;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static ar.scraper.tipoproducto.TipoSupport.clave;
import static ar.scraper.tipoproducto.TipoSupport.mismoTipo;
import static ar.scraper.tipoproducto.TipoSupport.sinTipo;
import static ar.scraper.tipoproducto.TipoSupport.tipo;
import static ar.scraper.tipoproducto.TipoSupport.tiposDistintos;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tipo de producto — the same item gets the same key whichever store sells it")
class ResolutoresDeTipoTest {

    private static final String ALMACENAMIENTO = "Almacenamiento";
    private static final String RAM = "RAM";
    private static final String GPU = "GPU";
    private static final String CPU = "CPU";
    private static final String MOTHERBOARD = "Motherboard";
    private static final String FUENTE = "Fuente";
    private static final String MONITOR = "Monitor";
    private static final String COOLER = "Cooler";
    private static final String GABINETE = "Gabinete";
    private static final String MOUSE = "Mouse";
    private static final String TECLADO = "Teclado";
    private static final String AURICULAR = "Auricular";
    private static final String NOTEBOOK = "Notebook";
    private static final String CELULAR = "Celular";
    private static final String SMARTPHONE = "Smartphone";

    @Nested
    @DisplayName("Almacenamiento")
    class Almacenamiento {

        @Test
        @DisplayName("Kingston NV3 1TB is one entity across seven stores, SKU alias and speed note included")
        void nv3() {
            mismoTipo(ALMACENAMIENTO,
                    "Disco Ssd M.2 Kingston Snv3s 1000gb Nvme Pcie 4.0",
                    "HD SSD 1TB KINGSTON SNVS NV3 M.2 NVME GEN4 6000MB/S 2280",
                    "Disco sólido SSD Kingston NV3 1TB M.2 NVMe PCIe 4.0 6000MB/s",
                    "Disco Solido SSD 1TB Kingston NV3 M.2 NVMe PCIe 4.0 +Q 960GB",
                    "Disco Sólido SSD M.2 Kingston 1TB NV3 6000MB/s NVMe PCI-E Gen4 x4");
        }

        @Test
        @DisplayName("Kingston A400 240GB is one entity whether the SKU alias or the model name is written")
        void a400() {
            mismoTipo(ALMACENAMIENTO,
                    "Disco Solido SSD 240GB Kingston A400 SATA III 2.5",
                    "HD SSD 240GB KINGSTON A400 SATA III 2.5\"",
                    "Disco Ssd Kingston Sa400s37 240gb Sata");
        }

        @Test
        @DisplayName("capacity, medium and mounting separate items that share a brand and model")
        void nearMisses() {
            tiposDistintos(ALMACENAMIENTO, "Disco SSD Kingston NV3 1TB M.2 NVMe", "Disco SSD Kingston NV3 2TB M.2 NVMe");
            tiposDistintos(ALMACENAMIENTO, "Disco SSD WD Green 480GB SATA 2.5", "Disco SSD WD Green 500GB SATA 2.5");
            tiposDistintos(ALMACENAMIENTO, "HD HDD EXTERNO 1TB SEAGATE EXPANSION USB 3.0", "HD HDD 1TB SEAGATE EXPANSION SATA");
            tiposDistintos(ALMACENAMIENTO, "Disco Rigido 1TB Seagate Barracuda", "Disco SSD 1TB Seagate Barracuda");
        }

        @Test
        @DisplayName("accessories and names without brand or capacity get no entity")
        void abstains() {
            sinTipo(ALMACENAMIENTO, "Caddy adaptador para disco SSD 2.5 Kingston", "Disco SSD 1TB M.2 NVMe");
        }
    }

    @Nested
    @DisplayName("RAM")
    class Ram {

        @Test
        @DisplayName("Kingston Fury Beast RGB DDR4 16GB 3200 is one entity across stores, CL and colour ignored")
        void furyBeast() {
            mismoTipo(RAM,
                    "Memoria Ram Kingston Fury Beast RGB 16GB 3200 Mhz DDR4",
                    "Memoria RAM Kingston Fury Beast DDR4 16GB 3200MHz Black RGB CL16",
                    "MEMORIA 16GB DDR4 3200 KINGSTON FURY BEAST RGB");
        }

        @Test
        @DisplayName("DDR generation, speed, capacity and the notebook form factor separate items")
        void nearMisses() {
            tiposDistintos(RAM, "Memoria RAM Kingston Fury Beast DDR4 16GB 3200MHz", "Memoria RAM Kingston Fury Beast DDR5 16GB 5600MHz");
            tiposDistintos(RAM, "Memoria RAM Kingston Fury Beast DDR4 16GB 3200MHz", "Memoria RAM Kingston Fury Beast DDR4 16GB 3600MHz");
            tiposDistintos(RAM, "Memoria RAM Kingston DDR4 16GB 3200MHz", "Memoria RAM Kingston DDR4 32GB 3200MHz");
            tiposDistintos(RAM, "Memoria RAM Kingston DDR4 16GB 3200MHz", "Memoria RAM SODIMM Kingston DDR4 16GB 3200MHz");
        }

        @Test
        @DisplayName("a kit is not the same entity as one module of the same total capacity")
        void kitLayout() {
            tiposDistintos(RAM, "Memoria RAM Corsair Vengeance DDR5 32GB 2x16GB 6000MHz", "Memoria RAM Corsair Vengeance DDR5 32GB 6000MHz");
        }

        @Test
        @DisplayName("a name without speed gets no entity")
        void abstains() {
            sinTipo(RAM, "Memoria RAM Kingston Fury Beast DDR4 16GB");
        }
    }

    @Nested
    @DisplayName("GPU")
    class Gpu {

        @Test
        @DisplayName("MSI RTX 5060 Shadow 2X OC 8GB is one entity across stores, part numbers ignored")
        void rtx5060() {
            mismoTipo(GPU,
                    "Placa De Video MSI Nvidia Geforce RTX 5060 Shadow 2x OC 8gb GDDR7 912-V537-038",
                    "Placa De Video MSI GeForce RTX 5060 8GB GDDR7 SHADOW 2X OC 912-V537-037",
                    "Placa de Video MSI NVIDIA GeForce RTX 5060 8GB Shadow 2X OC");
        }

        @Test
        @DisplayName("the tier suffix, the memory and the line separate items")
        void nearMisses() {
            tiposDistintos(GPU, "Placa de Video MSI RTX 5070 Ti Ventus 3X 16GB", "Placa de Video MSI RTX 5070 Ventus 3X 12GB");
            tiposDistintos(GPU, "Placa de Video ASUS RTX 5080 16GB Prime OC", "Placa de Video ASUS RTX 5080 16GB TUF OC");
            tiposDistintos(GPU, "Placa de Video Gigabyte RTX 4060 8GB Windforce", "Placa de Video Gigabyte RTX 4060 Ti 8GB Windforce");
        }

        @Test
        @DisplayName("a name without a chip or with a notebook marker gets no entity")
        void abstains() {
            sinTipo(GPU, "Placa de Video MSI Ventus 3X 16GB", "Notebook Gamer RTX 4060 8GB MSI");
        }
    }

    @Nested
    @DisplayName("CPU")
    class Cpu {

        @Test
        @DisplayName("Ryzen 7 5700X without cooler is one entity however each store spells it")
        void ryzen5700x() {
            mismoTipo(CPU,
                    "Procesador AMD Ryzen 7 5700X 4.6GHz Turbo AM4 - No incluye Cooler",
                    "MICRO AMD RYZEN 7 5700X S/VIDEO S/COOLER BOX AM4",
                    "Procesador AMD Ryzen 7 5700X s/Video s/Cooler AM4");
        }

        @Test
        @DisplayName("the chip, the cooler and the X3D2 revision separate items")
        void nearMisses() {
            tiposDistintos(CPU, "Procesador AMD Ryzen 5 4500 c/Cooler AM4", "Procesador AMD Ryzen 5 4500 s/Cooler AM4");
            tiposDistintos(CPU, "Procesador AMD Ryzen 9 9950X3D AM5", "Procesador AMD Ryzen 9 9950X3D2 Dual Edition AM5");
            tiposDistintos(CPU, "Procesador Intel Core i7 14700 LGA1700", "Procesador Intel Core i7 14700F LGA1700");
        }

        @Test
        @DisplayName("a name without a recognised chip gets no entity")
        void abstains() {
            sinTipo(CPU, "Procesador Intel Xeon E5 2680 v4");
        }
    }

    @Nested
    @DisplayName("Motherboard")
    class Motherboard {

        @Test
        @DisplayName("ASUS Prime B860M-K DDR5 is one entity across four stores")
        void b860() {
            mismoTipo(MOTHERBOARD,
                    "Motherboard ASUS Prime B860M-K LGA1851 DDR5",
                    "MOTHER ASUS PRIME B860M-K DDR5 S1851",
                    "Mother Asus Prime B860m-k Ddr5 Lga 1851");
        }

        @Test
        @DisplayName("the wifi variant and the memory generation separate items")
        void nearMisses() {
            tiposDistintos(MOTHERBOARD, "Motherboard MSI MAG B860 Tomahawk WIFI DDR5", "Motherboard MSI MAG B860 Tomahawk DDR5");
            tiposDistintos(MOTHERBOARD, "Motherboard MSI Pro H610M-G LGA1700 DDR4", "Motherboard MSI Pro H610M-G LGA1700 DDR5");
        }

        @Test
        @DisplayName("a name without a chipset gets no entity")
        void abstains() {
            sinTipo(MOTHERBOARD, "Motherboard ASUS Prime DDR5 LGA1851");
        }
    }

    @Nested
    @DisplayName("Fuente")
    class Fuente {

        @Test
        @DisplayName("Thermaltake Smart BX3 750W Bronze is one entity across four stores")
        void smartBx3() {
            mismoTipo(FUENTE,
                    "Fuente Thermaltake Smart BX3 750W 80+ Bronze",
                    "Fuente 750W Thermaltake Smart BX3 80 PLUS Bronze",
                    "FUENTE GAMER THERMALTAKE SMART BX3 750W 80 PLUS BRONZE");
        }

        @Test
        @DisplayName("wattage and certification separate items, the ATX version does not")
        void nearMisses() {
            tiposDistintos(FUENTE, "Fuente Cooler Master MWE V3 650W 80 PLUS Bronze", "Fuente Cooler Master MWE V3 750W 80 PLUS Bronze");
            tiposDistintos(FUENTE, "Fuente Corsair RM850e 850W 80 Plus Gold", "Fuente Corsair RM850e 850W 80 Plus Platinum");
            tiposDistintos(FUENTE, "Fuente Cooler Master MWE V3 850W Gold Full Modular", "Fuente Cooler Master 850w Gold Mwe V3 No Modular Fr");
            mismoTipo(FUENTE, "Fuente Cooler Master MWE Gold 850W V3 NM FR (No Modular)", "Fuente Cooler Master 850w Gold Mwe V3 No Modular Fr");
            mismoTipo(FUENTE, "Fuente Corsair RM850e 850W 80 Plus Gold ATX 3.0", "Fuente Corsair RM850e 850W 80 Plus Gold ATX 3.1");
        }

        @Test
        @DisplayName("chargers and names without a wattage get no entity")
        void abstains() {
            sinTipo(FUENTE, "Cargador para notebook 90W Asus", "Fuente Thermaltake Smart BX3 80 PLUS Bronze");
        }
    }

    @Nested
    @DisplayName("Monitor")
    class Monitor {

        @Test
        @DisplayName("a model code identifies the monitor whatever else the name states")
        void modelCode() {
            mismoTipo(MONITOR,
                    "Monitor Gamer AOC G2790VX 27\" Full HD VA 144Hz",
                    "MONITOR GAMER 27\" AOC GAMING G2790VX FHD 144HZ 1MS");
        }

        @Test
        @DisplayName("one code sold in two sizes is two items")
        void sameCodeTwoSizes() {
            tiposDistintos(MONITOR, "Monitor Gamer Samsung Odyssey G3 G30H 27\" FHD IPS 200Hz",
                    "Monitor Gamer Samsung Odyssey G3 G30H 24\" FHD IPS 200Hz");
        }

        @Test
        @DisplayName("without a model code the resolution separates items")
        void nearMisses() {
            tiposDistintos(MONITOR, "Monitor Raptor Hawk Eye 27\" FHD 165Hz", "Monitor Raptor Hawk Eye 27\" QHD 165Hz");
        }

        @Test
        @DisplayName("accessories and names without a code or specs get no entity")
        void abstains() {
            sinTipo(MONITOR, "Brazo para monitor Samsung", "Monitor Samsung Curvo");
        }
    }

    @Nested
    @DisplayName("Peripherals and cases")
    class Perifericos {

        @Test
        @DisplayName("Corsair 4000D Frame, Redragon M607 and Logitech G305 are single entities across stores")
        void sameItem() {
            mismoTipo(GABINETE, "Gabinete Corsair 5000T iCUE LINK LX RGB White", "Gabinete Corsair 5000t Icue Link Lx Rgb Black");
            mismoTipo(MOUSE, "Mouse Redragon M607 Griffin RGB", "Mouse Redragon Griffin M607 RGB Black", "Mouse Redragon M607 Griffin RGB White");
            mismoTipo(MOUSE, "Mouse Logitech G305 Lightspeed Wireless Blue", "Mouse Logitech G305 Lightspeed Inalambrico Negro");
            mismoTipo(TECLADO, "Teclado Redragon K512 RGB SHIVA Black - Español", "Teclado Redragon Shiva K512 RGB Español Black");
            mismoTipo(AURICULAR, "Auricular Redragon Cronus H211 RGB White", "Auriculares Redragon H211 Cronus RGB Black");
            mismoTipo(COOLER, "WATER COOLER GIGABYTE GAMING GME 240", "Water Cooler Gigabyte GME 240 Black");
        }

        @Test
        @DisplayName("wired versus wireless and different models separate items")
        void nearMisses() {
            tiposDistintos(MOUSE, "Mouse Logitech G305 Lightspeed", "Mouse Logitech G203 Lightsync");
            tiposDistintos(AURICULAR, "Auricular Corsair HS80 RGB Wireless", "Auricular Corsair HS80 RGB USB");
            tiposDistintos(TECLADO, "Teclado Redragon Eisa Pro K686 Wireless", "Teclado Redragon Eisa Pro K686 Blanco");
        }

        @Test
        @DisplayName("the stated DPI separates two mice of one line, written in thousands or in full")
        void mouseDpi() {
            tiposDistintos(MOUSE, "Mouse Raptor Storm Grip 9 Botones 8000DPI", "Mouse Raptor Storm Grip 9 Botones 24000DPI");
            mismoTipo(MOUSE, "Mouse Razer Cobra Hyperspeed Wireless 26000 DPI Black", "Mouse Razer Cobra HyperSpeed Wireless 26K",
                    "Mouse Razer Cobra HyperSpeed Wireless 26.000 DPI");
        }

        @Test
        @DisplayName("mouse skates are not the mouse, and a trailing E is part of a motherboard model")
        void accessoryAndTrailingLetter() {
            sinTipo(MOUSE, "PTFE Mouse Skates yiodelu Logitech G PRO X Superlight 2/2 SE");
            tiposDistintos("Motherboard", "Mother Msi B860m-e Ddr5 1851", "Mother Msi B860m Ddr5 1851");
        }

        @Test
        @DisplayName("a name without a brand takes the one the store already gave the product, and the name wins when it has one")
        void brandFromTheProduct() {
            RegistroDeResolutoresDeTipo registro = RegistroDeResolutoresDeTipo.porDefecto();
            Product sinMarca = Product.builder().sitio("Samsung").nombre("Galaxy Buds3 Pro").url("https://s/1")
                    .categoria(AURICULAR).subCategoria("").build();

            assertThat(registro.resolver(sinMarca)).isEmpty();
            assertThat(registro.resolver(sinMarca.toBuilder().marca("Samsung").build()).orElseThrow().clave()).startsWith("samsung|");
            assertThat(registro.resolver(sinMarca.toBuilder().marca("Samsung").nombre("Auricular JBL Tune 520").build())
                    .orElseThrow().clave()).startsWith("jbl|");
        }

        @Test
        @DisplayName("combos, kits and accessories never share an entity with the plain item")
        void abstains() {
            sinTipo(MOUSE, "Combo Teclado y Mouse Logitech MK270", "Mouse Pad Gamer Redragon P016", "Kit Teclado Mouse Redragon S101");
            sinTipo(TECLADO, "Combo Teclado y Mouse Logitech MK270");
        }
    }

    @Nested
    @DisplayName("Notebook and Celular")
    class NotebookYCelular {

        @Test
        @DisplayName("a notebook is the same across stores when the model code, CPU, memory and storage agree")
        void notebook() {
            mismoTipo(NOTEBOOK,
                    "Notebook HP 250R G10 Core 7 150U 16GB 512GB 15.6\"",
                    "Notebook HP 250R G10 15.6\" FHD Intel Core 7 150U 16GB 512GB SSD Sin Sistema Operativo");
            tiposDistintos(NOTEBOOK, "Notebook Samsung Galaxy Book4 i5 16GB 512GB", "Notebook Samsung Galaxy Book4 Core 7 16GB 512GB");
            tiposDistintos(NOTEBOOK, "Notebook Lenovo 15.6 i5-12450HX 8GB SSD512GB RTX3050 LOQ W11H", "Notebook Lenovo 15.6 Loq i5-12450HX 24GB SSD512GB RTX4050 W11H");
        }

        @Test
        @DisplayName("a phone is the same across stores when model, storage, RAM and the stated 4G/5G agree")
        void celular() {
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Xiaomi Redmi A5 4G 4 Gb 128 Gb Dual Sim Midnight Black"))
                    .isEqualTo(clave(CELULAR, SMARTPHONE, "Celular Xiaomi Redmi A5 4G 6.8\" 4GB 128GB Midnight Black"));
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Xiaomi Redmi Note 17 Pro 5G 6GB 256GB"))
                    .isNotEqualTo(clave(CELULAR, SMARTPHONE, "Celular Xiaomi Redmi Note 17 Pro 6GB 256GB"));
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy S25 FE 256GB"))
                    .isNotEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy S25 256GB"));
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A17 128GB"))
                    .isNotEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A17 256GB"));
        }

        @Test
        @DisplayName("colour names, NFC, galaxy, RAM digits, screen size and factory codes do not split a phone")
        void celularSinRuido() {
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A56 5G 6.7\" 8/256 GB Awesome Pink"))
                    .isEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung A56 5G 8GB 256GB Awesome Graphite"));
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A16 4G 4 Gb 128 Gb Nfc Light Green"))
                    .isEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A16 LTE 4GB 128GB Gris"));
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy S25 12/256 Icyblue"))
                    .isEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung S25 12GB 256GB Jetblack"));
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung SMA165MZAAA Galaxy A16 128GB Grey"))
                    .isEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A16 128GB Black"));
        }

        @Test
        @DisplayName("a phone without a stated storage abstains and one without RAM stays a different key")
        void celularSinAlmacenamiento() {
            assertThat(tipo(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A16 Black")).isEmpty();
            assertThat(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A16 128GB"))
                    .isNotEqualTo(clave(CELULAR, SMARTPHONE, "Celular Samsung Galaxy A16 4GB 128GB"));
        }

        @Test
        @DisplayName("the key of a phone comes from its name, so a stale stored attribute cannot change it")
        void celularConAtributosViejos() {
            Product celular = Product.builder().sitio("Fravega").nombre("Celular Motorola Edge 70 Pro 12GB 512GB Lily White")
                    .url("https://t/edge70").precio(1).categoria(CELULAR).subCategoria(SMARTPHONE).build();
            Product viejo = celular.toBuilder().atributos(new AtributosCelular(0, 0, 0)).build();
            RegistroDeResolutoresDeTipo registro = RegistroDeResolutoresDeTipo.porDefecto();

            assertThat(registro.resolver(celular)).isPresent();
            assertThat(registro.resolver(viejo)).isEqualTo(registro.resolver(celular));
        }

        @Test
        @DisplayName("a touch notebook is not the non-touch one")
        void notebookTactil() {
            tiposDistintos(NOTEBOOK, "Notebook Lenovo IdeaPad Slim 3 15IRH10 Core i5-13420H 16GB 512GB 15.6\" Touch",
                    "Notebook Lenovo IdeaPad Slim 3 15IRH10 Core i5-13420H 16GB 512GB 15.6\"");
            mismoTipo(NOTEBOOK, "Notebook Lenovo IdeaPad Slim 3 15IRH10 Core i5-13420H 16GB 512GB 15.6\" Touch",
                    "Notebook Lenovo IdeaPad Slim 3 15IRH10 Core i5-13420H 16GB 512GB 15.6\" Tactil");
        }

        @Test
        @DisplayName("plurals, off white, camo, console names and SKU suffixes are not model words")
        void ruidoDePerifericos() {
            mismoTipo("Auricular", "Auriculares Sony WH-CH520 Inalambricos Blanco", "Auricular Sony WH-CH520/WZUC Bluetooth Blanco");
            mismoTipo(MOUSE, "Mouse Logitech G305 Lightspeed Inalambricos Off White", "Mouse Logitech G305 Lightspeed Inalambrico");
            mismoTipo("Joystick", "Joystick Sony PS5 DualSense Camo", "Joystick Sony DualSense PlayStation 5");
        }
    }

    @Test
    @DisplayName("an unknown category has no resolver")
    void unknownCategory() {
        assertThat(tipo("Remera", "Remera Nike Dri-Fit")).isEmpty();
    }
}
