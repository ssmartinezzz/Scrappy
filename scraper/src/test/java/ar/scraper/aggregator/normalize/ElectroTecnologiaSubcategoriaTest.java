package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Sub-category")
@DisplayName("Electro and tecnología: product type for Aspiradora, Ventilador and Aire Acondicionado, extra subs for Monitor, Gabinete, Cámara and Cable")
class ElectroTecnologiaSubcategoriaTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "Aspiradora: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Aspiradora Robot Smartlife con Sensor Láser SL-RVCL050|Robot",
            "Robot Aspiradora y Trapeador Roborock Qrevo 2 Pro 20000 Pa|Robot",
            "ASP.PHILCO RCVF25PI ROBOT|Robot",
            "Aspiradora Trapeadora Robot Blanca Gadnic AC800|Robot",
            "Aspiradora Inalámbrica Dyson V11 Torque Drive Azul|Vertical e Inalámbrica",
            "Aspiradora Vertical 2 en 1 18 Kpa Klauben|Vertical e Inalámbrica",
            "Aspiradora Liliana La962 3en1 Cordless Skye 210w|Vertical e Inalámbrica",
            "Aspiradora Para Solidos y Líquidos 23 LTS Dewalt 1150W|Polvo y Agua e Industrial",
            "Aspiradora Gamma 12lts Seco/liquido G2202ar 1000w|Polvo y Agua e Industrial",
            "Aspiradora Seco y Húmedo 12 Litros|Polvo y Agua e Industrial",
            "Aspiradora Tineco Seco y Húmedo Inalámbrica Floor ONE S5|Vertical e Inalámbrica",
            "Aspiradora Samsung VC20-BG Sin Bolsa 2000W Rojo|Trineo y Ciclónica",
            "Aspiradora de arrastre PHASC1921 1800W Philco|Trineo y Ciclónica",
            "ASPIRADORA PORTATIL INAL M2042|De Mano y Portátil",
            "Aspiradora de Mano para Auto Yelmo AS-3239|De Mano y Portátil",
            "Aspiradora Limpia Tapizados Gadnic 700W|Limpia Tapizados",
    })
    void aspiradora(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Aspiradora")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Aspiradora without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Bolsas para Aspiradora 31 Cm x 19 Cm Marrón Electrolux Trio x7 Domestic",
            "Filtro para Aspiradora Gris Te-Vc 1820 Einhell",
            "Manguera Extensora Electrolux 5 m",
            "Máquina De Coser Singer 4432 Heavy Duty 110v",
            "Aspiradora de piscina portátil WYBOT Hyson 100",
            "Aspiradora Limpiavidrios Leifheit Dry Clean Inalámbrica 360",
            "Aspiradora Ultracomb AS-4228 2000W",
    })
    void aspiradoraSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Aspiradora")).isEmpty();
    }

    @ParameterizedTest(name = "Ventilador: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Ventilador de Pie Liliana 24\" VphP2416 Negro 4 Aspas|De Pie",
            "Ventilador De Pie Mondial Super Turbo VTX-40C-8P|De Pie",
            "Ventilador de techo Moddo con control 300RPM|De Techo",
            "V.TECHO ADMIRAL MAD CEDRO REVERS|De Techo",
            "Ventilador Pared Liliana Vwoc20 Orbital|De Pared",
            "Turboventilador 18p Piso Pared 75w Vtf18p Liliana|Turbo e Industrial",
            "Ventilador Turbo Liliana 20” 90W Turbo Reclinable|Turbo e Industrial",
            "Ventilador Industrial Peabody Pe-Vi260M 3 Palas 26|Turbo e Industrial",
            "Ventilador de Mesa Liliana 16'' Vsop16|De Mesa y Escritorio",
            "Ventilador de escritorio ROSA batería recargable NISUTA|De Mesa y Escritorio",
            "Ventilador portátil de nuca NISUTA - NSFANUCA|Portátil y USB",
            "Ventilador USB metalico blanco NISUTA - NSFANUC|Portátil y USB",
    })
    void ventilador(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Ventilador")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Ventilador without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Aspa para Ventilador de Techo Liliana",
            "Enfriador de Aire 65 Lts 200 W 3 Velocidades Blanco/Gris Klauben",
            "Climatizador Evaporativo Portátil Gadnic 8 Litros",
            "Ventilador Sin Aspas 40 W 3 Velocidades Blanco Lusqtoff",
    })
    void ventiladorSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Ventilador")).isEmpty();
    }

    @ParameterizedTest(name = "Aire Acondicionado: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Aire Acondicionado Split Philco 5200W Inverter Frio/Calor|Split",
            "A.A.SP INV PHILCO PHIN37HA2AN|Split",
            "Split Alaska 3500w F/C Inver B Asi35wclw|Split",
            "Aire Acondicionado Philco Inverter 4700F 5500W PHIN55HA2AN|Split",
            "Aire Acondicionado Ventana Bgh 2967 F 3450 W Frio Bc35wfaw|Ventana",
            "Aire Ventana Midea 3400w Frio \"D\" Mvf12cfn81f|Ventana",
            "Aire Acondicionado Portátil Gadnic 9000 BTU Frio con Control Remoto|Portátil",
            "Aire Acondicionado Surrey Portátil 551PXQ12N81F|Portátil",
    })
    void aireAcondicionado(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Aire Acondicionado")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Aire Acondicionado without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Aire Acondicionado 12000 BTU",
            "Climatizador Frío Solo Midea AC100-20AR1",
            "Filtro para Aire Acondicionado Split",
    })
    void aireSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Aire Acondicionado")).isEmpty();
    }

    @ParameterizedTest(name = "Monitor keeps its old sub: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Monitor Gamer Curvo 27 Full HD 165hz|curvo",
            "Monitor Samsung Odyssey Gaming 27 Full HD 240hz|gaming",
            "Monitor LG 27 4k UHD IPS|4k",
    })
    void monitorConservaLaSubVieja(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Monitor")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Monitor gets no resolution sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Monitor Samsung Essential S3 27\" FHD IPS 100Hz",
            "MONITOR 27\" PHILIPS 272V8LA/55 FULL HD",
            "Monitor ASUS ProArt 27\" WQHD IPS PA278QV",
            "Monitor Raptor Hawk Eye 27\" Frameless QHD 200Hz IPS",
            "Monitor Portátil Lenovo ThinkVision M15 LCD 15.6 Pulgadas FHD 60 Hz",
            "Monitor UltraWide LG 34U650A 34-pulgadas IPS WQHD 100Hz",
    })
    void monitorSinSubDeResolucion(String nombre) {
        assertThat(subs.resolver(nombre, "Monitor")).isEmpty();
    }

    @ParameterizedTest(name = "Gabinete keeps its old sub and gets no feature sub: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Gabinete Panorámico Vidrio Templado RGB|Panorámico",
            "Gabinete Mini ITX Vidrio Templado|Mini / Micro",
            "Gabinete Full Tower E-ATX Vidrio Templado|Full Tower",
            "Gabinete Gamer Mesh Airflow Vidrio Templado RGB|Airflow / Mesh",
            "Gabinete Gamer 500W Vidrio Templado|Con fuente",
            "Gabinete Sentey H30 TG Vidrio Templado White|",
            "Gabinete Sentey Coyote Black - Fan x3 Argb|",
            "Gabinete Adata Xpg Invader Mid Tower White|",
    })
    void gabinete(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Gabinete")).isEqualTo(esperado == null ? "" : esperado);
    }

    @ParameterizedTest(name = "Cámara: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cámara instax Mini 13 Verde +10 fotos|Instantánea",
            "Cámara descartable Fujifilm QuickSnap un sólo uso 27 Fotos|Instantánea",
            "Camara de Accion SJCAM S10 4K 64GB Incluida Estabilizada Black|Acción y 360",
            "Insta360 GO 3S Standard Edition 64GB - Arctic White|Acción y 360",
            "Cámara Osmo Action 5 Pro DJI Adventure Combo|Acción y 360",
            "Camara de Seguridad WYZE Cam Pan v3 Full HD|Seguridad",
            "Domo Ptz Easy Tipo Mini Ptz Uniview Ipc6312lr-ax4-vg|Seguridad",
            "Camara Digital Kodak PIXPRO FZ45 16 MP Zoom Optico 4x|Digital y Fotográfica",
            "Cámara Digital Mirrorless Sony APS-C ILCE-6400 Lente 16-50mm|Digital y Fotográfica",
            "Camara Digital SJCAM ZV100 5K Zoom 18X Flash Filtros Vlog|Digital y Fotográfica",
            "Kit x4 Cámaras De Seguridad Gadnic SX39 IP66 360 Visión Nocturna|Seguridad",
    })
    void camara(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cámara")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Cámara keeps its old sub: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cámara de Seguridad Exterior Wifi 1080p|exterior",
            "Cámara IP Interior Wifi|interior",
            "Cámara Inteligente Wifi 360|wifi",
    })
    void camaraConservaLaSubVieja(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cámara")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Cámara without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Carcasa Sumergible SJCAM SJ10 Funda Acuatica 30m Buceo",
            "Cargador Doble Bateria SJCAM SJ8 Cable USB Tipo C Indicador LED",
            "Tripode de Escritorio SJCAM Base Mesa Soporte Camaras Accion 1/4",
            "Insta360 Mic Pro",
            "Dron 8K 360 Antigravity A1 Insta360 - Standard Bundle",
            "Sensor de movimiento Aqara P1 Blanco",
            "NVR 8 canales 60Mbps Hikvision NVR-108MH-D",
            "Insta360 Flow 2 Pro Standard Bundle - Stone Gray",
    })
    void camaraSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Cámara")).isEmpty();
    }

    @ParameterizedTest(name = "Cable: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cable Canon XLR M-H de 3m NISUTA - NSCAUXLR3|audio",
            "Cable Plug Para Guitarra 3 Metros|audio",
            "Cable Warwick Rcl20942 Rca A Rca De 1,5metros|audio",
            "Cable De Red Skyway Utp Interior Cat5 Rj45 10 Metros Gris|Cable de Red",
            "Cable Lightning Dekkin At-Acc-Ca-301|Tipo C y Lightning",
            "Cable de carga USB-C de 240 W (2 m) de Apple|Tipo C y Lightning",
            "Cable Sata Datos Para Disco Rigido Grabadora|Interno de PC",
            "Cable Riser Cooler Master PCIe 4.0 x16 300mm V2 White|Interno de PC",
            "Cable Sharkoon Shark Xtend 24 Pines Atx Mb Rgb|poder",
    })
    void cable(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cable")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Cable keeps its old sub: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cable HDMI 2.0 4K 3 metros|video",
            "Cable USB 2.0 A-B Impresora 1.8m|usb",
            "Cable de Poder Power 220V|poder",
    })
    void cableConservaLaSubVieja(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cable")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Cable without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Repuesto Cable Flex 14 Pines Touch Pad Joystick Compatible P4",
            "Kit de reparacion Cable Flex",
            "Adaptador Maxi-Cosi Coral Slide Pro para Fame y Fame Cabin",
    })
    void cableSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Cable")).isEmpty();
    }

    @ParameterizedTest(name = "Organización and Libro stay without a new sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Organización|Organizador de Cajón 23x8.5x5.5 Cm Plástico Blanco Ordene",
            "Organización|Organizador Cubiertos 35x11.5x5.5 Cm Plástico Blanco Ordene",
            "Libro|Libro El Arte De Hacer Dinero P.T. Barnum",
            "Libro|Libro Interactivo Mis Primeras Canciones Rosa",
    })
    void categoriasSinArbol(String categoria, String nombre) {
        assertThat(subs.resolver(nombre, categoria)).isEmpty();
    }

    @ParameterizedTest(name = "Libro keeps Manga: {0}")
    @CsvSource(delimiter = '|', value = {
            "Dandadan 07 Manga Ivrea",
            "Blue Lock 12",
    })
    void libroConservaManga(String nombre) {
        assertThat(subs.resolver(nombre, "Libro")).isEqualTo("Manga");
    }
}
