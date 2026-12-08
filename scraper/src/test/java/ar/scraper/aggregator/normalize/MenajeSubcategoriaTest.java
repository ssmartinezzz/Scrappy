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
@DisplayName("Hogar: product type for Bazar, Decoración, Termo y Botella, Mesa, Cortina, Caja y Canasto, Sillón, Cama and Grifería")
class MenajeSubcategoriaTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "Bazar: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Vasos cónicos transparentes con tapa y sorbete surtido fuerte|Vaso y Copa",
            "Copa Barone Degustación Vidrio Nadir 600ml X24u|Vaso y Copa",
            "Set x 6 Copas de Cristal|Vaso y Copa",
            "Cuchillo de Cocina 8\" - 20 cm|Cuchillo",
            "Afilador Cuchillos 3 Niveles Manual Desmontable Filo Pulido|Cuchillo",
            "Tenedor de Acero con Mango de Silicona Azul|Cubiertos",
            "Juego De Cubiertos 12 Piezas Tenedor Y Cuchillo Jumbo Polywood Tramontina|Cubiertos",
            "Molde Para Huevo Doble Acero Inoxidable|Molde y Asadera",
            "Pizzera Aluminio 32 Cm|Molde y Asadera",
            "Molinillo Nouvelle Cuisine 01140571|Utensilio de Cocina",
            "Espátula de Silicona Hudson|Utensilio de Cocina",
            "Tabla de Corte Eucalipto 60x40cm|Utensilio de Cocina",
            "Contenedores de Vidrio Herméticos Electrolux con Tapa de Bambú x4 Unid|Contenedor y Frasco",
            "Kit x 5 Frascos Variados con Cierre Hermético Gadnic|Contenedor y Frasco",
            "Mate Térmico Kushiro Doble Pared Acero Inoxidable 235ml - Blanco|Mate y Accesorios",
            "Bombilla chata acero inoxidable lisa corta|Mate y Accesorios",
            "Porta Termo Matero Cuero|Mate y Accesorios",
            "Bolso Matero Cuero|Mate y Accesorios",
            "Olla Aluminio 26cm Inducción Antiadherente Línea Gala Hudson Rosa|Olla y Cacerola",
            "Nueva Olla 20 Cm Stone Aluminio C/ Antiadherente Hudson Gris|Olla y Cacerola",
            "Sarten De 20 Cm Con Antiadherente Bateria De Cocina Panelux|Sartén y Wok",
            "La Planchetta 2 Hornallas + Espátula|Sartén y Wok",
            "Juego de Vajilla Oxford Unni Merengue - Set X 6 Platos Postre 19 Cm|Vajilla y Servicio",
            "Set X6 Bowls 500 Ml Cónico Celeste - Oxford|Vajilla y Servicio",
            "Dallas - Set X2 Jarros 280 Cc Rosas|Taza y Jarro",
            "Bialetti Set X2 Tazas Doble Vidrio Firenze 300ml Original|Taza y Jarro",
            "Botella De Agua Deportiva Dehuka Eco 600ml|Jarra y Botella",
            "Petaca De Acero Inoxidable Lisa Bolsillo|Jarra y Botella",
    })
    void bazar(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Bazar")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Bazar without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Repasador Algodón Disney Minnie Mouse",
            "Temporizador Gadnic con Pantalla LED Digital",
            "Cafetera Italiana Bialetti Moka 6 Tazas",
    })
    void bazarSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Bazar")).isEmpty();
    }

    @ParameterizedTest(name = "Decoración: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Vela Candelabro Rojo 20X2 Cm 6 Un M+Design|Vela y Difusor",
            "Sahumerio Sagrada Madre Botánico Lavanda Rosas|Vela y Difusor",
            "Difusor Ambiental Lemon Fresh 250 Ml Seven Scents|Vela y Difusor",
            "mundo velas mundo 2 aqua.|Vela y Difusor",
            "Canvas Con Marco 3D 30x30 Cm Lino D1 M+Desing|Cuadro y Lámina",
            "lamina enmarcadas 50x70 d4|Cuadro y Lámina",
            "Marco para Foto Plástico Surtido 10X15 Cm M+Design|Portarretrato y Marco",
            "Portaretrato Beige 13x18 Cm Elkas Deco|Portarretrato y Marco",
            "Florero Cerámica 30,5x11,7x11,7 Cm D2 M+Design|Florero y Jarrón",
            "Reloj de Pared Negro Metal D18 M+Design|Reloj",
            "Adorno Navideño Cebolla Ambar 8X10 Cm M+Design|Adorno Navideño",
            "esfera brillos ambar nav26|Adorno Navideño",
            "Colgante Estrella Fugaz Gris 17,5X7,5 Cm Mágica M+Design|Adorno Navideño",
            "Bota de Navidad Santa Gorro Rojo 26X43 Cm M+Design|Adorno Navideño",
            "Figura Decorativa Gato Cerámica|Adorno y Figura",
    })
    void decoracion(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Decoración")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Decoración without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Alfombra Boucle Natural look - 140x200 cm",
            "Pizarra Magnética Colgante Vgo 34x44 + Fibrón + Imán",
            "farol f. nat natural",
    })
    void decoracionSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Decoración")).isEmpty();
    }

    @ParameterizedTest(name = "Termo y Botella: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Termo Broksol 1 Lt Classic Con Tapon Cebador Acero Bicapa Verde|Termo",
            "Mate Stanley System 236ml|Termo",
            "Botella Chako Lab Kada Bottle 888ml Plástico Tritan Color Rose Red|Botella",
            "Nike Recharge 24 OZ|Botella",
            "Botella Termica Infantil Philco Acero 550 ml Gris TG550PH-NS|Botella",
            "Vaso Termico Cervecero Broksol De 480ml Con Destapador Rosa|Vaso y Taza",
            "Jarra Termica Nouvelle Cuisine Nordica 1090120Ne|Vaso y Taza",
            "Cantimplora Single Wall Stitch 465ML|Bidón y Cantimplora",
            "Bidón Plástico Polietileno 5 Lts con Tapa y Pico Vertedor Match 1|Bidón y Cantimplora",
    })
    void termoYBotella(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Termo y Botella")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Termo y Botella without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Porta Botella Discipline Chimola R73 Nude",
            "Tapon Cebador Broksol Para Termo De Acero",
    })
    void termoYBotellaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Termo y Botella")).isEmpty();
    }

    @ParameterizedTest(name = "Mesa: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Juego De Comedor Mesa Tulip 120 Cm Simil Marmol + 4 Sillas Blanco Liso|Juego de Comedor",
            "Comedor Acacia 6 Personas Guara Outzen|Juego de Comedor",
            "Mesa + Bancos Keter Ktr-17202493Grb|Juego de Comedor",
            "Mesa Ratona 100x60x42 Cm Vidrio Negro/Transparente Elipse M+Design|Mesa Ratona",
            "Mesa Patria Muebles Euro 1.20 Cedro|Mesa de Comedor",
            "Mesa de Comedor Murano 160 Tapa De Madera Espácity|Mesa de Comedor",
            "Mesa de Arrime Delos Boston Dl875fc|Mesa Auxiliar",
            "Mesa Plegable Acero Negro 60x60 Cm Alpes|Mesa Plegable y de Exterior",
            "Mesa Didactica Bebesit Proyector 2008-A Jirafa|Mesa Infantil",
            "Mesada de Cocina con Bacha 140 Durafort Ma892|Mesada",
    })
    void mesa(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Mesa")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Mesa without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Biblioteca Mosconi Full Melamina Blanco",
            "Silla Barulich Color Algarrobo Tapizada",
            "Estantería Multiuso Madesa 2 Módulos 118 cm Marrón y Negro MDMU0200057K",
            "Mesa Inteligente Dellorean MiMu Parlante Bluetooth 60W",
            "Mesa TV Mosconi Blanca",
    })
    void mesaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Mesa")).isEmpty();
    }

    @ParameterizedTest(name = "Cortina: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Cortina Roller Sunscreen 8% Mesh 170x140 - Beige|Cortina Roller",
            "Roller 150x250 Cm. Daylight Paper Look|Cortina Roller",
            "Cortina de Baño Polietileno Blanco/Negro con Ganchos Videogame Amalfi|Cortina de Baño",
            "Cortinas Blackout Poliéster y Acrílico Blanco 140x220 Cm Fielderstadt|Cortina de Tela",
            "Persiana Vinílica Negro 140x165 Cm Cotidiana|Persiana",
            "Barral Metal Negro 240 Cm Innova Cotidiana|Barral y Accesorio",
            "Soporte para Cortina Madera Cedro 7x2x2 Cm Bochita Cotidiana|Barral y Accesorio",
    })
    void cortina(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cortina")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Cortina without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "cortina metalizada toy story",
            "Mosquitero Tul Camara 2 Plazas Con Aro Repelente",
            "Bandera Argentina Poliéster 75X120 Cm Welstar",
    })
    void cortinaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Cortina")).isEmpty();
    }

    @ParameterizedTest(name = "Caja y Canasto: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Caja Organizadora con Ruedas 100 Lts Polipropileno Transparente M+Design|Caja Organizadora",
            "caja plastica teen perritos 20lt|Caja Organizadora",
            "Canasto Plegable Textil Alto 30X30X30 Cm Hacks & Racks|Canasto",
            "Cesto Tacho 30 Litros New Tramontina Acero Inoxidable|Cesto y Tacho",
            "Hamper Trenzado Alto 105 Lt Hacks & Racks|Cesto y Tacho",
            "Carro Organizador Slim 4 Canastos Con Ruedas Colombraro|Organizador y Carro",
    })
    void cajaYCanasto(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Caja y Canasto")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Caja y Canasto without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Alfombra de cocina antideslizante de PVC",
            "Embudo plegable de silicona",
            "Escurridor de platos de metal y plástico",
    })
    void cajaYCanastoSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Caja y Canasto")).isEmpty();
    }

    @ParameterizedTest(name = "Sillón: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Sillón 2 Cuerpos Verona Tela Shot Mustang Antimanchas Espácity|Sofá",
            "Sofá Tempo 2 Cuerpos 170cm Lino Antimanchas Gris Interliving|Sofá",
            "Sillon Mecedor Futura Mama Mercedes Pana Negra|Butaca y Sillón Individual",
            "Sillón Individual 1 Cuerpo Nova Tapizado Inka Marfil Espácity|Butaca y Sillón Individual",
            "Puff Redondo Gadnic 30 X 35 Cm Tapizado Blanco En Terciopelo Holland|Puff",
            "pouf arnau 31x31x31cm gris|Puff",
            "Esquinero Torino chenille negro|Sillón Esquinero",
            "Sofa Cama Aimaretti Bucanero 1C 22316|Futón y Sofá Cama",
            "Sillón Director Madera y Tela 1 Plaza Map SDC|Sillón de Exterior",
            "Sillon Plegable Northland New Playera|Sillón de Exterior",
    })
    void sillon(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Sillón")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Sillón without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Sillón Togo Azulino",
            "Booster elevador con Isofix Starfix Infanti negro",
            "Butaca de seguridad Rodifix Pro 2 i-Size  Authentic Green",
            "Banqueta Baja Matera Martina Tapizado Shot Nickel Espácity",
            "Funda para Sillón Rieti",
    })
    void sillonSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Sillón")).isEmpty();
    }

    @ParameterizedTest(name = "Cama: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Sommier 2 Plazas y Media Resorte King Koil Eternity Euro (160x200)|Sommier y Colchón",
            "Conjunto Sommier y Colchón de Resortes Inducol Classic Pocket|Sommier y Colchón",
            "Base Sommier Universal White 2 plazas (140x190)|Base de Sommier",
            "Cama Baul 2 Plazas Squad Extra Space Otto (140x190)|Cama Nido y Box",
            "Cama Nido 1 Plaza 201x90x90 Cm Corsa Muebles|Cama Nido y Box",
            "Cama Diván 1 Plaza 198x86x72 Cm Ricchezze|Cama y Plataforma",
            "Plataforma con Cajones Mosconi 57246|Cama y Plataforma",
            "Cucheta Oculta Aimaretti Rebatible 14663|Cama Infantil",
            "Cama Montessori 1 Plaza Reversible|Cama Infantil",
    })
    void cama(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Cama")).isEqualTo(esperado);
    }

    @Test
    @DisplayName("Cama: a bed accessory that does not lead with a bed noun has no sub")
    void camaSinSub() {
        assertThat(subs.resolver("Carro Cama Mosconi 80949", "Cama")).isEmpty();
    }

    @ParameterizedTest(name = "Grifería: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Grifería Cocina Monocomando Cromado Cuina Peirano|Cocina",
            "Monocomando Cocina Eurogrif 26963/0|Cocina",
            "Grifería para Ducha Monocomando Cromado Epuyen FV|Ducha",
            "Soporte para Duchador Manual Grafito Piazza|Ducha",
            "Grifería para Bidet Bicomando Negro Mate Small 9512Negr Hidromet|Bidet",
            "Griferia Lavatorio Mesada Piazza Level Cierre Ceramico Bano|Lavatorio y Bañera",
            "Grifería para Bañera Bimando Cromo Margot Lever FV|Lavatorio y Bañera",
            "viva nova lavatorio pico alto|Lavatorio y Bañera",
            "Canilla Mariposa para Riego 1/2 Valforte|Canilla de Riego",
            "Flexible Duchador Manual 1,5mts Dorado Bano Manguera Piazza - Dorado|Repuesto de Grifería",
    })
    void griferia(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Grifería")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Grifería without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Griferia Negra Monocomando Rieti By Gadnic Pulida Pico Cisne",
            "Set de Accesorios de Baño Negro 3 Piezas Piazza",
            "Canilla Electrónica Lorenzetti Essence Cromada 5500w Grifo Color Blanco",
    })
    void griferiaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Grifería")).isEmpty();
    }

    @ParameterizedTest(name = "Maceta: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Maceta Cerámica 16x14 Cm Geo Blanco Outzen|Cerámica",
            "Maceta Plástico 24 Cm Petróleo Roma Outzen|Plástico",
            "Maceta Rotomoldeo 30x30 Cm Arena Moreno|Plástico",
            "Maceta Autorriego Uovo Chica Beruplast Negro 34x21cm|Plástico",
            "Maceta Arcilla 12x14 Cm Mostaza Agave Outzen|Barro y Terracota",
            "Maceta Fibrocemento 55x50 Cm Hueso Macetas Moreno|Fibrocemento",
            "maceta fc teruel 24cm|Fibrocemento",
            "Maceta Fibra de Vidrio 44 Cm Gris Vigo Outzen|Fibra de Vidrio",
            "Maceta Fiber Clay 24 Cm Negro Stripe Geo Outzen|Fibra de Vidrio",
            "Maceta Metal 25x11.5x13 Cm Blanco Oval Outzen|Metal",
            "Porta Macetas Hierro Plastificado 14 Cm Blanco Don Emilio|Metal",
            "Jardinera Madera 30X45X135 Cm Natural Con Celosía Outzen|Madera",
            "Maceta Hierba Totora 32.5 Cm Natural Canasto Outzen|Fibra Natural y Ratán",
            "Maceta Rattan 18x12 Cm Marrón Bondi Outzen|Fibra Natural y Ratán",
    })
    void maceta(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Maceta")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Maceta without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Maceta Artificial X Un",
            "Plato para Maceta Redondo",
            "Cerca Decorativa Negro 60X33 Cm Outzen",
    })
    void macetaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Maceta")).isEmpty();
    }

    @Test
    @DisplayName("every sub a resolver of these categories can emit is listed in subsPosibles")
    void subsPosibles() {
        assertThat(subs.subsPosibles("Bazar")).hasSize(12).contains("Vaso y Copa", "Mate y Accesorios", "Cuchillo");
        assertThat(subs.subsPosibles("Termo y Botella")).containsExactlyInAnyOrder("Termo", "Botella", "Vaso y Taza", "Bidón y Cantimplora");
        assertThat(subs.subsPosibles("Grifería")).hasSize(6);
        assertThat(subs.subsPosibles("Cama")).hasSize(5);
        assertThat(subs.subsPosibles("Maceta")).hasSize(8).contains("Plástico", "Cerámica");
        assertThat(subs.subsPosibles("Sillón")).hasSize(6).doesNotContain("running", "natación", "Silla de Auto", "Silla y Banqueta");
    }
}
