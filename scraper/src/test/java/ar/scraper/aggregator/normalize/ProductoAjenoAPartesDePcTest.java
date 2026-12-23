package ar.scraper.aggregator.normalize;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Products that only mention a PC part do not become one")
class ProductoAjenoAPartesDePcTest {

    private final CategoryClassifier classifier = new CategoryClassifier();

    @ParameterizedTest(name = "{2} -> {1}")
    @CsvSource(delimiter = '|', textBlock = """
            CPU            | Pequeño Electrodoméstico      | Recortadora Corporal Masculina Gillette i7 Impermeable con Luz LED
            CPU            | Reloj                         | Smartwatch FILIEKEU I9 Pantalla 1.3 Pulgadas Llamadas Bluetooth
            CPU            | Pequeño Electrodoméstico      | Mini Procesador de Alimentos KitchenAid 830 Ml Black
            CPU            | Pequeño Electrodoméstico      | Mini Multiprocesadora Liliana Am115 Licuad+Botel 400w
            CPU            | Repuesto de Electrodoméstico  | Amasador para Procesadora Philips
            CPU            | PC                            | Dell Optiplex 7020 Sff I5 12500 8gb 512gb Ssd W11
            CPU            | PC                            | All In One Touch 3nstar 15.6" I5 8GB 240SSD Negro BT Wifi Sin Sistema Operativo
            RAM            | TV y Audio                    | Convertidor Onn Full Hd Streaming Google Tv 8gb 1.5 Gb Ram Negro De Voz Certificado
            RAM            | TV y Audio                    | Reproductor de Streaming Google TV Streamer 4K GRS6B 32GB 4GB RAM
            Fuente         | Bazar                         | Lamina Tapete Placa Silicona Antiadherente Amasar
            Fuente         | Otros                         | Conectores Corsair Icue Link Juego De Conectores X5 Act Y Pas
            Cooler         | Otros                         | Modulo Pantalla Nautilus Rs Lcd Black
            GPU            | Otros                         | Vertical Graphics Card Holder Kit V3 Cooler Master Soporte VGA c/Cable Riser PCIe 4.0 White
            Almacenamiento | Cable                         | Carry Disk Hiksemi Md202 P/ Ssd M2 Sata Nvme Usb 3.1 Tipo C Gris Oscuro
            Almacenamiento | Cable                         | Gaveta SATA carry disk 2.5" USB 3.1 NISUTA - NSGASA253P
            Almacenamiento | Cable                         | Carcasa Disco Duro 3.5 USB 3.0 con Adaptador para HDD
            Almacenamiento | Otros                         | Funda GWCASE para Samsung T9/T7/T7 Shield SSD Negra
            """)
    void elNombreMandaSobreLaCategoriaGuardada(String guardada, String esperada, String nombre) {
        assertThat(classifier.normalizarCategoria(guardada, nombre)).isEqualTo(esperada);
    }

    @ParameterizedTest(name = "{1} stays {0}")
    @CsvSource(delimiter = '|', textBlock = """
            CPU            | Micro Intel I7 14700F S1700
            CPU            | Procesador Intel Core i3-14100F -3.50GHz up to 4.70GHz 4 nucleos Sin Video
            CPU            | Outlet Procesador Intel Core I7 14700f S/video Integrada S/cooler S1700
            RAM            | Memoria RAM Kingston Fury Beast DDR5 32GB 6000MHz Negra CL36
            Fuente         | Fuente Corsair 1500W 80 Plus Platinum Modular HX1500i
            Cooler         | Water Cooler Corsair Icue Link Titan 420 RX RGB 4X 420mm Black
            Cooler         | Water Cooler Corsair Nautilus 360 RS ARGB
            Almacenamiento | Disco Solido SSD SanDisk Extreme 2TB M.2 NVMe PCIe 4.0 5150MB/s
            Almacenamiento | Disco Duro Externo 2.5 Toshiba Canvio Advanced 1tb Portatil Color Rojo
            """)
    void lasPartesDeVerdadNoSeMueven(String esperada, String nombre) {
        assertThat(classifier.normalizarCategoria("", nombre)).isEqualTo(esperada);
    }
}
