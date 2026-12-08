package ar.scraper.aggregator.normalize;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Normalization")
@Feature("Sub-category")
@DisplayName("Hogar: product type for Toalla, Artículo de Limpieza, Accesorio de Auto, Estantería, Accesorio de Baño, Parrilla, mascotas and Máquina de Jardín")
class CasaYMascotaSubcategoriaTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "Toalla: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Juego De Toalla Y Toallón Espalma Candy 100 Algodón Color Agua 1165|Juego de Toallas",
            "Set De Toallas Atma Home Azul 100% Algodon 500 Grs|Juego de Toallas",
            "Toallas Toallones Juego 500gr Hotelero Clasico Setx2 Premium Gris|Juego de Toallas",
            "Toallón Arredo Línea Franca 90 x 150 cm Azul oscuro|Toallón",
            "Toallon 70x140 The Mandalorian - Fearless|Toallón",
            "Toallón Secado Rápido Driven Microfibra 140x80cm Con Bolsa Color Gris Topo|Toalla de Playa y Microfibra",
            "Toallón Playero Extra Large Macramé|Toalla de Playa y Microfibra",
            "Toalla de Baño Azul 45X75 Cm 450 Grs Seclar|Toalla de Baño",
            "Toalla Arredo con Rombos 48 x 80 cm Beige claro|Toalla de Baño",
            "Toalla de Rostro Blanco 48X90 Cm 550 Grs Seclar|Toalla de Mano y Rostro",
            "Toalla de Mano Algodón Blanco 50X70 Cm Color Trend Blanco M+Design|Toalla de Mano y Rostro",
            "Toallita de Mano Spidey Blue|Toalla de Mano y Rostro",
            "Toalla de Piso Algodón Rosa 40x60 Cm Cotidiana|Toalla de Piso y Alfombra de Baño",
            "Alfombra de baño Harry Potter|Toalla de Piso y Alfombra de Baño",
            "Bata de Toalla Paw Patrol Puppies|Bata",
            "Bata de Adulto Arredo Baby Skin Liso Talle M Gris claro|Bata",
            "Poncho de Toalla Mickey|Poncho",
    })
    void toalla(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Toalla")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Toalla without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Alfombra Simil Persa Rombo 2X1,30 Chocolate",
            "Carpeta Semirrigida Hawai 2x1,30",
            "Nike Club",
    })
    void toallaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Toalla")).isEmpty();
    }

    @ParameterizedTest(name = "Artículo de Limpieza: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Bolsas de Residuos Cierra Fácil 50X70 Cm 15 Un Glow|Bolsas",
            "pack 50 bolsas hd 120lt|Bolsas",
            "Mopa Microfibra Amarillo Vileda|Mopa y Trapeador",
            "Repuesto Mopa Plana Con Mango De Bambú Hacks & Racks|Mopa y Trapeador",
            "Trapeador Giratorio con Pedal Plástico Rojo/Gris Dansk|Mopa y Trapeador",
            "Escobillón Laqueado Interior Marrón La Gauchita|Escoba y Cepillo",
            "Plumero Telescópico 2,5 Mts Acero Inoxidable/Poliéster Gris Grafito Mr.Toc|Escoba y Cepillo",
            "Esponja Multiuso Antibacterial 11x7,5x2,5 Cm Verde/Amarillo La Gauchita|Esponja y Paño",
            "Paño de Piso Algodón Blanco 50x60 Cm Textil Doss|Esponja y Paño",
            "Lavandina Original 1 Lt Limpialin|Limpiador y Desinfectante",
            "Limpiador Desengrasante Pisos Recufloor Sinteplast 5 Lts|Limpiador y Desinfectante",
            "Aromatizante Flores Blancas 265 Ml Aromass|Aromatizante y Ambiente",
            "Disco Adhesivo Floral 38 Grs Pato Purific|Aromatizante y Ambiente",
            "Canasta Líquida Inodoro Citrus Verde 50 Ml Pato Purific|Aromatizante y Ambiente",
            "Secador de Piso Profesional 65 Cm Plástico Amarillo SuperPro|Balde y Secador",
            "Balde Redondo Con Asa 15 Lts Plástico Naranja Desesplast|Balde y Secador",
            "Papel Higiénico Doble Hoja 4 Rollos 30 Mts Blanco Felpita|Papel y Descartables",
            "Guantes de Limpieza Antideslizantes Rosa Bettanin|Guantes",
            "Cabezal Limpiavidrios Abatible para Vara Telescópica 29X24,5 Cm Grafito/Blanco Mr.Toc|Cabezal y Cabo",
            "Set Limpieza Onebox Mopa Extensible + Balde Centrifugador|Set de Limpieza",
            "Dispensador de Papel Higiénico SmartOne 27,9x27,9x16,5 Cm Plástico Blanco Tork|Soporte y Organizador",
    })
    void limpieza(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Artículo de Limpieza")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Artículo de Limpieza without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Tabla de planchar con soporte de hierro mediana",
            "Cartel Señalización -piso Mojado- Transito Peatonal Amarillo",
    })
    void limpiezaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Artículo de Limpieza")).isEmpty();
    }

    @ParameterizedTest(name = "Accesorio de Auto: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Neumatico Roadx 4S 205/55R16-94V Xl|Neumático y Rueda",
            "225/45 R18 YOKOHAMA ADVAN V105S 91Y RFT|Neumático y Rueda",
            "Tuerca antirrobo Ford Focus, Fiesta, Eco Sport|Neumático y Rueda",
            "Kit Funda Cubre Asiento Universal Cuero Ecológico Neo Negro Con Rojo|Funda y Cubreasiento",
            "Cubre Volante Negro 38 Cm IAEL|Funda y Cubreasiento",
            "Juego de Alfombras de Goma para Auto 4 Piezas Albocar|Funda y Cubreasiento",
            "Soporte Para Celular De Auto Con Ventosa Sopapa|Soporte de Celular",
            "Compresor Inflador de Aire Gadnic IN304 150PSI|Inflador y Compresor",
            "Cargador Celular Auto Skyway 2 Salidas Usbc Pd + Qc3.0 40w|Electrónica e Iluminación",
            "Kit Cree Led Luces Auto Chip Csp 12v 60000 Lm R8 Sin Cooler H7|Electrónica e Iluminación",
            "Pasta de Pulir Gruesa Trimas 1 Lt|Pulido y Carrocería",
            "Bloque Aromatizante Auto perfume Berry Punch|Limpieza y Aromatizante",
            "Chaleco vial pvc naranja|Seguridad y Emergencia",
            "Alarma para Auto X-28 con Sensor Volumétrico y Sirena Multitono|Seguridad y Emergencia",
            "Parasol parabrisas auto Brella Shade|Organizador y Portaequipaje",
            "Portabicicletas Para Auto Gadnic Trasero Universal Hasta 3 Bicicletas Carga Maxima 45 Kg|Organizador y Portaequipaje",
            "Baul Para Moto Cucyma 16 Litros Con Llave Reflector Trasero Plastico ABS Universal|Accesorio de Moto",
            "Alarma Universal Para Moto WPM Gadnic Con Control|Accesorio de Moto",
            "CRIQUE BOTELLA 4T|Herramienta y Taller",
    })
    void auto(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Accesorio de Auto")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Accesorio de Auto without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Espejo Retrovisor Panorámico Angel View",
            "Dehuka Cargador Para Auto Usb Tipo C Carga Rapida 4 Puertos Dehuka",
            "2Ganchos Elasticos De 120 Cm Amarillo",
    })
    void autoSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Accesorio de Auto")).isEmpty();
    }

    @Test
    @DisplayName("a lumbar support is not a phone holder")
    void soporteLumbar() {
        assertThat(subs.resolver("Soporte lumbar auto", "Accesorio de Auto")).isNotEqualTo("Soporte de Celular");
    }

    @ParameterizedTest(name = "Estantería: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Estante Flotante 60x20 Cm Melamina Marrón Centro Estant|Repisa y Estante Flotante",
            "Repisa Bambú 70x14.5x4.5 Cm Natural Cotidiana|Repisa y Estante Flotante",
            "Kit 2 Cubos Colgantes Estanteria 20X20X30 Color Natural|Cubos",
            "Combo 3 Cubos Colgantes Decorativos Profundidad 20 Sajo Color Cedro|Cubos",
            "Estanteria Turboblender Tb-Est1500|Estantería y Biblioteca",
            "Modulo Rack Tv Mosconi 81031|Módulo y Rack",
            "Gabinete 180x40x50 Cm Acero Blanco Robust|Módulo y Rack",
            "Perchero Colgante 40 Cm 3 Agarres Con Estante Sajo Color Nogal|Perchero",
            "CARRITO ORGANIZADOR DE 3 ESTANTES DMO-017|Organizador y Carro",
    })
    void estanteria(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Estantería")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Accesorio de Baño: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Set De Baño 4 Piezas Jabonera Dispenser Vaso Porta Cepillos|Set de Baño",
            "Set de Accesorios de Baño Cromado 5 Piezas Vessanti|Set de Baño",
            "Jabonera Cerámica Blanca Moderno Cotidiana|Jabonera y Dispenser",
            "Dispenser de Jabón Liquido Gadnic Metálico 800ml Baño y Cocina|Jabonera y Dispenser",
            "Portacepillo Cerámica Beige 11.3x8x7 Cm Columna M+Design|Portacepillos y Vaso",
            "Toallero Aro Cromado Venezia Van Goud|Toallero y Perchero",
            "Escobilla WC Beige Diamante Cotidiana|Escobilla y Sopapa",
            "Organizador Ducha Colgante Acero Inoxidable Baño 3 Estantes|Organizador y Repisa",
            "Porta Rollo Metal 30X10X3 Cm Negro Cotidiana|Organizador y Repisa",
            "Barra de Seguridad 40 Cm Gris Antideslizante Vessanti|Agarradera y Barra de Seguridad",
    })
    void bano(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Accesorio de Baño")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Accesorio de Baño without a sub (another categoria): {0}")
    @CsvSource(delimiter = '|', value = {
            "Alfombra de baño Rectangular de Poliéster Antideslizante Gris",
            "Cortina Baño 180x180 Le Drap Gris Amalfi",
            "Protector de cortina de baño",
            "Duchador De Mano 1 Funcion Bano Mango Metal Piazza Grafito",
            "Set X2 Flexibles Litium Mallados 1/2 Monocomando 30cm",
            "Sopapa Desague A Codo Para Baneras Y Receptaculos 40 Pvc",
            "Flexible Mallado Litium 1/2 X 80cm Agua Macho/Hembra Con Llave De Ajuste",
            "Descarga Flexible Lavatorio Metalico 50cm Desague 1-1/4 PuLG",
    })
    void banoSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Accesorio de Baño")).isEmpty();
    }

    @Test
    @DisplayName("Alfombra stays without a sub: a signal-based tree reaches only 43% and a default would be a catch-all")
    void alfombraSinSub() {
        assertThat(subs.resolver("Alfombra Polypropelene Ocre 160X230 Cm Indra Mito", "Alfombra")).isEmpty();
        assertThat(subs.resolver("Felpudo Fibra de Coco Beige 40x60 Cm Kinor", "Alfombra")).isEmpty();
        assertThat(subs.subsPosibles("Alfombra")).doesNotContain("Felpudo y Limpiapiés", "Alfombra de Baño", "Alfombra de Living y Dormitorio");
    }

    @ParameterizedTest(name = "Parrilla: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Parrilla a Carbón 36X43 Cm Char-Griller E82424|Parrilla a Carbón y Leña",
            "Parrilla A Leña/Carbón Tromen Duomo 800 Con Cruz|Parrilla a Carbón y Leña",
            "Original Kettle - Parrilla a Carbón 22\"|Parrilla a Carbón y Leña",
            "Master-Touch - Parrilla a Carbón 22\" -AZUL|Parrilla a Carbón y Leña",
            "Smokey Joe - Parrilla a Carbón 14\"|Parrilla a Carbón y Leña",
            "Parrilla a Gas Weber Spirit® E-310 – 3 Quemadores|Parrilla a Gas",
            "Asador De Gas Weber Spirit E-210 2 Quemadores Color Negro|Parrilla a Gas",
            "Parrilla Eléctrica Gazale sin humo Indoor NEGRO|Parrilla Eléctrica",
            "Kamado Asador Criollo Aqua 21|Kamado y Ahumador",
            "Parrilla Kamado Joe Jr 13.5 pulgadas|Kamado y Ahumador",
            "Fogonero Acero Bosca F60|Fogón y Brasero",
            "Brasero de Mesa Brogas Enlozado|Fogón y Brasero",
            "Chips Astillas De Leña Humos X500 Gr Ahumar Parrilla Sabor Manzano|Combustible y Ahumado",
            "PINZA PARA PARRILLA HOLZ HX-A001-16|Accesorio de Asado",
            "Kit Para Parrilla Gadnic 5 Piezas Acero inoxidable|Accesorio de Asado",
            "Set Para Parrilla 2 Piezas Linea Hudson Oficial Bbq|Accesorio de Asado",
            "Combo Hamburguesa Parrilla Smasher Espatula Molde Huevo|Accesorio de Asado",
            "Caja Ahumadora De Acero Inoxidable|Kamado y Ahumador",
            "Prensa Hamburguesa Smasher 11 Cm Diam|Accesorio de Asado",
    })
    void parrilla(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Parrilla")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Parrilla without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Base para Horno a Gas TRHG",
            "Sal Entrefina Especiada Humos Cerdo Sazonar",
            "Horno Bosca Leña Nahuen Portatil Gourmet Acero",
    })
    void parrillaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Parrilla")).isEmpty();
    }

    @ParameterizedTest(name = "Accesorio para Mascota: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Juguete para Gatos Sirena 10.8x8 Cm Gris Pet's Fun|Juguete",
            "Pack Juguetes Medianos X3 Dover Pets|Juguete",
            "Collar para Perro Talle S Celeste Pet's Fun|Collar",
            "Correa Retráctil para Perros 3 Mts Negra Pet'S Fun|Correa",
            "Arnés para Perros Talle L Piñas Pet's Fun|Arnés y Pretal",
            "Plato para Perro 350 Ml Azul Pet's Fun|Comedero y Bebedero",
            "Bebedero para Mascotas Silicona 250 Ml Surtido Pet's Fun|Comedero y Bebedero",
            "Contenedor Hermético Comida Mascota Waggs 25l Plegable Rueda Gris|Contenedor de Alimento",
            "Mochila Transportadora Para Perro Gato Extensible Negro|Transportadora y Mochila",
            "Chaleco para Mascotas 40 Cm Azul Pet's Fun|Ropa y Abrigo",
            "Peine Desenredante 20.5 Cm Negro Pet's Fun|Higiene y Limpieza",
            "Bozal Para Perros Talle M Negro Pet's Fun|Adiestramiento y Seguridad",
    })
    void accesorioMascota(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Accesorio para Mascota")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Accesorio para Mascota without a sub (a bed): {0}")
    @CsvSource(delimiter = '|', value = {
            "MKR Pets Colchón placa Cordura Melange 80 × 60 × 8 cm",
            "Cama Cueva Plush Para Gatos Y Perros Waggs Cucha Mascotas Marrón",
            "MKR Pets Manta cobertora 0,74 × 1,60 m",
    })
    void accesorioMascotaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Accesorio para Mascota")).isEmpty();
    }

    @ParameterizedTest(name = "Cama para Mascota: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cama Para Mascotas Proline 3 En 1 Talle S Gris|Cama y Almohadón",
            "Cama Perro Gato Sofa Ortopedica Lavable Viscoelastica Rosa - 40X35X10CM ROSA|Cama y Almohadón",
            "Cucha Eggys Mini|Cucha y Casa",
            "Casa para Perro 92x58 Cm Negro/Blanco Pet's Fun|Cucha y Casa",
            "Colchoneta Mascota 75x50 Cm Gris Pet's Fun|Colchoneta y Manta",
            "Manta Cama Gato Perro Antiestrés Suave Calmante Beepaw Gris Oscuro - 81X62 CM|Colchoneta y Manta",
            "Moisés Alaska Chico 48x48x23cm|Moisés y Catre",
            "Catre Cucha Cama para Mascotas Pequeñas Hierro Azul|Moisés y Catre",
    })
    void camaMascota(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cama para Mascota")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Máquina de Jardín: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cortadora de Cesped Severbon Gs 400 C/R|Cortadora de Césped",
            "Cort.Cesped Dibra R42Sr 3/4 Hp 1300W C/Freno Canast Rig.|Cortadora de Césped",
            "Tractor Daewoo Darm224 Cortacesped 5.9hp 224cc|Cortadora de Césped",
            "Bordeadora Eléctrica M1 290W|Bordeadora y Desmalezadora",
            "Desmalezadora Gamma G1856ar 52cc C/Arnés Simple|Bordeadora y Desmalezadora",
            "Motosierra Hessen 20\" 52cc|Motosierra y Electrosierra",
            "Electrosierra Philco Esr1600|Motosierra y Electrosierra",
            "Soplador Aspirador Eléctrico GE-CL3024E Einhell|Soplador y Aspiradora",
            "Sopladora inalámbrica Daewoo DAB2000Li de litio mediana|Soplador y Aspiradora",
            "Cortacercos a Nafta 22,3 Cc 60 Cm Niwa|Cortacerco y Podadora",
            "Tijera De Podar 730mm Profesional Corte 23mm 29 Pulgadas Rojo|Cortacerco y Podadora",
            "Tanza Redonda para Bordeadora 2,5Mm 10Mts Dibra|Repuesto y Accesorio",
    })
    void jardin(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Máquina de Jardín")).isEqualTo(esperado);
    }

    @Test
    @DisplayName("tin snips are not a pruning tool")
    void tijeraHojalatera() {
        assertThat(subs.resolver("Tijera Hojalatera Aviacion 250mm Worksite Corte Izquierdo", "Máquina de Jardín")).isEmpty();
    }

    @ParameterizedTest(name = "Alimento para Mascota: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Alimento Excellent Perro Senior Todos los Tamaños +7 3Kg|Perro",
            "Royal Canin Caniche Adulto 3Kg|Perro",
            "Alimento Nutrique Perro Puppy Large 15Kg|Perro",
            "Snack Golocan Palitos Carne 80gr|Perro",
            "Alimento Raza Pequeña Fawna Para Perro Cachorro 3kg|Perro",
            "Alimento Cat Chow Adulto Pescado y Pollo - 15 Kg|Gato",
            "Alimento Vitalcat Complete Kitten 1.5Kg|Gato",
            "Old Prince Equilibrium Gatito 3kg|Gato",
            "Alimento Royal Canin Indoor 1.5Kg|Gato",
            "Vital Can Lata Gato Balanced Souffle Pollo Cachorro 85 Grs|Gato",
            "Alimento Húmedo Whiskas Atún 340gr|Gato"})
    void alimentoPorAnimal(String nombre, String sub) {
        assertThat(subs.resolver(nombre, "Alimento para Mascota")).contains(sub);
    }

    @Test
    @DisplayName("Alimento para Mascota: no animal in the name means no sub, and a name with both animals is not guessed")
    void alimentoSinAnimal() {
        assertThat(subs.resolver("Snack para Mascotas 500 Grs Pet's Class", "Alimento para Mascota")).isEmpty();
        assertThat(subs.resolver("Sieger Wet Extra Recovery 90 Grs. - Perro y Gato -", "Alimento para Mascota")).isEmpty();
        assertThat(subs.subsPosibles("Alimento para Mascota")).containsExactlyInAnyOrder("Perro", "Gato");
    }

    @Test
    @DisplayName("every sub a resolver of these categories can emit is listed in subsPosibles, and none repeats its categoria")
    void subsPosibles() {
        assertThat(subs.subsPosibles("Toalla")).containsExactlyInAnyOrder("Juego de Toallas", "Toallón", "Toalla de Baño",
                "Toalla de Mano y Rostro", "Toalla de Playa y Microfibra", "Toalla de Piso y Alfombra de Baño", "Bata", "Poncho");
        assertThat(subs.subsPosibles("Artículo de Limpieza")).hasSize(12);
        assertThat(subs.subsPosibles("Accesorio de Auto")).hasSize(11).contains("Neumático y Rueda", "Accesorio de Moto");
        assertThat(subs.subsPosibles("Estantería")).hasSize(6);
        assertThat(subs.subsPosibles("Accesorio de Baño")).hasSize(7);
        assertThat(subs.subsPosibles("Parrilla")).hasSize(7);
        assertThat(subs.subsPosibles("Accesorio para Mascota")).hasSize(10).doesNotContain("Cama y Almohadón");
        assertThat(subs.subsPosibles("Cama para Mascota")).containsExactlyInAnyOrder("Cama y Almohadón", "Colchoneta y Manta", "Cucha y Casa", "Moisés y Catre");
        assertThat(subs.subsPosibles("Máquina de Jardín")).hasSize(6);
        assertThat(subs.subsPosibles("Alimento para Mascota")).hasSize(2);
        assertThat(subs.subsPosibles("Toalla")).doesNotContain("running", "natación");
    }
}
