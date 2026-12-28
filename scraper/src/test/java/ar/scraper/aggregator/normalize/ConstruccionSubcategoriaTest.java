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
@DisplayName("Construcción: product type for Pintura, Impermeabilizante, Revestimiento, fittings, fasteners and tool accessories")
class ConstruccionSubcategoriaTest {

    private final SubcategoryResolver subs = new SubcategoryResolver();

    @ParameterizedTest(name = "Pintura: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Esmalte Convertidor Brillante Marron Tersuave 1 L Tersilux|Esmalte Sintético",
            "Albalux esmalte sintetico 2 en 1 martillado gris plata 4 L|Esmalte Sintético",
            "Albalux Balance esmalte sintetico al agua verde noche brillante 1/2 L|Esmalte al Agua",
            "Hidroesmalte 30 secado rapido blanco satinado 1 l|Esmalte al Agua",
            "Esmalte Acrílico Blanco Semi Brillante 900 Ml Melamina y MDF Sherwin Williams|Esmalte al Agua",
            "Aerosol Azul Marino Brillante Ultra Cover 2X Rust Oleum 340 g|Aerosol",
            "Aerosol Esmalte 3 en 1 Marrón Africano 240 cc|Aerosol",
            "Pintura Látex Interior Blanco Mate 20 Lts Tersuave|Látex",
            "Latex lavable interior satinado blanco 10 l|Látex",
            "Pintura Cielorraso Casablanca 4L Blanco Mate Antisalpicaduras|Látex",
            "Entonador Universal Amarillo 120 Cc Tersuave|Entonador y Tinta",
            "Tinta Para Madera Petiribi Cetol 240 Ml|Entonador y Tinta",
            "Laca Transparente Satinado 1 Lts Eq|Barniz y Laca",
            "Foresta varnish barniz incoloro mate 4 l|Barniz y Laca",
            "Convertidor Verde Inglés Brillante 4 Lts Formula Zinc Venier|Antióxido y Convertidor",
            "Antioxido Rojo Proterox Sinteplast 4 Lt|Antióxido y Convertidor",
            "Fijador Al Aguarrás 2 En 1 Antisalitre Alba 1 Lt|Fondo y Sellador",
            "Impregnante Ladrillos Brikol Incoloro 4 Lts|Fondo y Sellador",
            "Fondo Para Madera Blanco Mate 500 Ml Tersuave|Fondo y Sellador",
            "Pintura Acrílica Azul Cyan Satinado 50 Cc Eq Artistica|Acrílico Decorativo",
            "Impregnante Roble Oscuro Satinado 4 Lts Interior/Exterior Venier|Impregnante y Protector de Madera",
            "Cetol Classic Brillante 1 L Natural|Impregnante y Protector de Madera",
            "Pintura para Pisos Verde Satinado 4Lts Alto Tránsito Brikol|Pintura para Pisos y Demarcación",
            "Pintura Vial Acrilica Blanca Sintevial 20 Lts|Pintura para Pisos y Demarcación",
            "Pintura Piletas Al Agua Azul Caribe 20 Lts Plavicon|Pintura para Pileta",
            "Baslac Diluyente Normal 60-20 5 Lts|Diluyente y Removedor",
            "Enduido Interior Blanco 25 Kg|Enduido y Masilla",
    })
    void pintura(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Pintura")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Pintura without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Autocera protectora Autopolish Blanco 450 cc",
            "Impermeabilizante para pisos Brikol",
            "Error: Error: no se pudo generar el enriquecimiento",
    })
    void pinturaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Pintura")).isEmpty();
    }

    @ParameterizedTest(name = "Accesorio de Herramienta stays without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Broca SDS Plus 10 x 260 Mm Venturo",
            "Disco de Corte para Metal 115 Mm Bosch",
            "Batería Ion Litio 20V 4.0 Ah Daihatsu",
            "Aceite Lubricante Motores 2t 200cc Motosierra Desmalezadora",
            "5000 Clavos 30mm Clavadora Neumatica Einhell Lusqtoff Total",
            "Anteojos De Seguridad Anti Rayadura Gafas Profesionales X20",
    })
    void accesoriodeHerramientaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Accesorio de Herramienta")).isEmpty();
    }

    @ParameterizedTest(name = "Impermeabilizante: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Membrana Asfaltica Bajo Piso Megaflex MGX Nor 35 Kg|Membrana Asfáltica",
            "Membrana Liquida Para Techos 10 Kg Verde Megaflex|Membrana Líquida y Acrílico",
            "Membrana Impermeabilizante Aerosol Antigoteras 284 Ml Hunter|Membrana Líquida y Acrílico",
            "Impermeabilizante Thermocontrol Fibrado 4 Kg Blanco|Membrana Líquida y Acrílico",
            "Impermeabilizante Duralba Frentes y Muros 20 Lts Blanco Alba|Impermeabilizante de Frentes y Ladrillo",
            "Impermeabilizante Ladrillos Siliconado Rakodray 10 Lts|Impermeabilizante de Frentes y Ladrillo",
            "Impermeabilizante Cementicio 8 Kg Sika|Hidrófugo y Cementicio",
            "Hidrofugo en Pasta 10 Kg Weber|Hidrófugo y Cementicio",
            "Pintura Asfáltica Impermeable Megaflex x 1 Lt|Pintura Asfáltica y Emulsión",
            "Venda Manta Sintetica 1 x 50 mts.|Venda y Manta",
    })
    void impermeabilizante(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Impermeabilizante")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Impermeabilizante without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Espuma De Poliuretano Expandido En Aerosol De 300ml Sellar",
            "Recufloor Recubrimiento para Pisos verde 4 l",
    })
    void impermeabilizanteSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Impermeabilizante")).isEmpty();
    }

    @ParameterizedTest(name = "Accesorio de Caño: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Codo Termofusión 90° 20 Mm Sigas|Codo y Curva",
            "Curva 90° Epoxi 3/4 Pulgadas Dema|Codo y Curva",
            "Cupla Epoxi 1 Dema|Cupla y Unión",
            "Unión Doble Roscada 1 1/2 Polipropileno Bairesplast|Cupla y Unión",
            "Tee Reducción 32x20 Mm Verde IPS|Tee y Ramal",
            "Ramal Simple 87° 40 Mm Polipropileno Duratop|Tee y Ramal",
            "Buje Reducción 50x32 Mm Polipropileno Tubofusión|Buje y Reducción",
            "Niple Polipropileno 3/4 X 15 Cm Bairesplast|Niple",
            "Tapón Roscado 3/4 Polipropileno Bairesplast|Tapa y Tapón",
            "Grampa Omega 1/2 Metal El Fontanero|Grampa y Soporte",
            "Pileta de Patio con Reja PVC 10x10 Cm Amanco|Pileta y Rejilla",
            "Tuerca Rosca Epoxi 3/4 Pulgadas Dema|Rosca, Tuerca y Teflón",
    })
    void accesoriodeCano(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Accesorio de Caño")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Accesorio de Caño without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Tubo Marrón 63 Mm X 1 Mts Tubohogar",
            "Dilatador Sanitario PVC 110 Mm Amanco",
    })
    void accesoriodeCanoSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Accesorio de Caño")).isEmpty();
    }

    @ParameterizedTest(name = "Herraje: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Tirador Aluminio 9.5x1.5x2.4 Cm Negro Sidañez|Tirador y Manija",
            "Manijón para Puerta Acero Cromado 37 Cm Gris Currao|Tirador y Manija",
            "Tapacanto Melamina Nogal 22 Mm 5 Mts Rehau|Tapacanto y Perfil",
            "Corredera Telescópica 500 Mm Negro Eurotecno|Corredera y Riel",
            "Kit Corredizo Para Mueble Aluminio 2x2,60 Mts Gris Grupo Euro|Corredera y Riel",
            "Ménsula 25x30 Cm Acero Blanco Sc Metalúrgica|Ménsula y Soporte",
            "Pata Regulable Acero 25 Mm 10 Cm Eurotecno|Pata y Rueda",
            "Regatón Silla 12 Mm 4 Un|Pata y Rueda",
            "Pasador Portacandado Acero 14,5x6 Cm Gris Sc Metalurgica|Pasador y Cierre",
            "Número 2 Acero Inoxidable Negro 0,2 Cm Sc Metalúrgica|Número y Letrero",
    })
    void herraje(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Herraje")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Herraje without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Perfil LED 3Mts 6 Terminales Eurotecno",
            "Error: No se pudo obtener la imagen",
    })
    void herrajeSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Herraje")).isEmpty();
    }

    @ParameterizedTest(name = "Herramienta Eléctrica: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Lijadora Orbital 115x110 Mm 250W|Lijadora y Pulidora",
            "Pulidora Rotativa Daihatsu Ll1400pro 1400w Deatailing Rojo|Lijadora y Pulidora",
            "Compresor de Aire 50 Litros 2hp Portátil Sincrolamp|Compresor",
            "Pistola De Pintar Hamilton Hvlp Profesional Con Accesorios|Pistola de Pintar",
            "Pistola de Calor Hamilton Hpc005|Pistola de Calor",
            "Pistola de Pegar 20v Daihatsu / Batería 4.0ah / Cargador|Pistola Encoladora y de Silicona",
            "Grupo Electrogeno 800w Portatil Lusqtoff Generador Electrico|Generador y Grupo Electrógeno",
            "Minitorno 32000 Rpm 130 W + Maletin 32 Accesorios 3000-2/30 Dremel|Fresadora y Minitorno",
            "Cepilladora De Banco Stanley Stp18 1800W|Cepilladora y Garlopa",
            "Termofusora 800W Digital c/ Boquillas – Maletín|Termofusora",
            "Aparejo Eléctrico Gadnic AP250 Hasta 250kg 550w Gancho Doble y Simple Reforzado|Aparejo y Polipasto",
            "Engrampadora Clavadora Inalambrica 20V Daihatsu HI-E20|Engrampadora y Clavadora",
            "Hormigonera Compact 130 Lts Deper|Mezclador y Hormigonera",
            "Martillo Demoledor Dck Potencia 1700w Fuerza 40j|Martillo y Rotomartillo",
            "Llave De Impacto Inalámbrica 450w 20v 4.0ah Motor Brushless Rojo Y Negro 50/60 Hgz|Atornillador y Llave de Impacto",
            "Detector de Metales Philco Inalámbrico 9V PDEMVE1-NS|Detector y Medidor",
            "Afilador Eléctrico Philco Multiuso 96W 1350 RPM PEAMVE1-NS|Amoladora y Cortadora",
    })
    void herramientaElectrica(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Herramienta Eléctrica")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Herramienta Eléctrica without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Mandril 13mm Dogo Con Llave Profesional 1,5 A 13mm 1/2 X 20",
            "Set Juego 25 Discos Abrasivos De Corte Metal 125mm 5 PuLG",
    })
    void herramientaElectricaSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Herramienta Eléctrica")).isEmpty();
    }

    @ParameterizedTest(name = "Revestimiento: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Revestimiento acrílico Shertex Medio Lino Medio 5 Kg|Texturado y Acrílico",
            "Vadex Texturado Romanica Medio Blanco Pastel 25 Kg Revestimiento|Texturado y Acrílico",
            "Revestimiento Nogal Simil Madera 0,75 Lts Venier|Efecto Piedra y Decorativo",
            "Placa PVC 20Cm x10Mm x4Mts Fresno 5 Un Fracas|Placa y Panel",
            "Guarda Cerámica Rojo 6.5X30 Cm Gruppo Pietrabella|Guarda y Cenefa",
            "Base Color Cafayate X 5 Kg Tarquini|Base para Revestimiento",
            "Revestimiento Varillado Azul 10x1x2.5 Mts Meu Rodape|Acústico y Varillado",
    })
    void revestimiento(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Revestimiento")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Revestimiento without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Enduplast Enduido Interior x 1 Lt",
            "Sellador Poliuretano Salchicha Adhesivo Pintable Pu50 600 Ml Blanco",
            "Tejido Plástico Malla Rombo N 5 Verde 1.07x10 Mts Terrax",
    })
    void revestimientoSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Revestimiento")).isEmpty();
    }

    @ParameterizedTest(name = "Tornillo: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Tornillo Mecha 4,2X14,2 Mm Steel Framing X 100 Un Tel|Tornillo para Drywall y Steel Framing",
            "Tornillo Deck 4,5x50,8 Mm Carpintería Cincado X 6 Un Tel|Tornillo para Madera",
            "Tornillo Hexagonal T2 Madera 12x2 1/2 X 1 Un Tel|Tornillo para Madera",
            "Tornillos Alas 4,8x50 Mm Metal X 15 Un Tel|Tornillo para Chapa",
            "Bulón Hexagonal 3/8X2 Cincado 5 Un Tel|Bulón y Perno",
            "Tirafondo Cincado 1/4X2 Carpintería 2 Un Tel|Tirafondo",
            "Kit de Tarugos con Tornillos para Pared S5/S6/S8 75 Un Fischer|Kit de Tornillos y Tarugos",
    })
    void tornillo(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Tornillo")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Tornillo without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Tapa Tornillo Plástica Gris 40 Un Tel",
            "Tornillo Luz 6X2 X 6 Un Tel",
    })
    void tornilloSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Tornillo")).isEmpty();
    }

    @ParameterizedTest(name = "Llave de Luz: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Línea Armada 1 Toma Blanco 20A Mito Jeluz|Línea Armada",
            "Módulo Toma Perno Chato Blanco 10 A Teclastar|Tomacorriente",
            "Interruptor de Luz 2 Módulos Gris 18 A Monaco Macroled|Interruptor y Pulsador",
            "Tapa Módulos Gris Piano Satin Teclastar|Tapa y Placa",
    })
    void llavedeLuz(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Llave de Luz")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Llave de Luz without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Llave Combinada 23 Mm Stanley",
            "Llave Combinada con Trinquete 3/4 Cromado Robust",
    })
    void llavedeLuzSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Llave de Luz")).isEmpty();
    }

    @ParameterizedTest(name = "Fijación: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Precinto Nylon 300x5 Mm Negro 25 Un Hellerman Tyton|Precinto y Abrazadera",
            "Piton Cerrado N°5 X 10 Un TEL|Pitón y Gancho",
            "Tuerca Mariposa 5/16 3 Un|Tuerca y Arandela",
            "Remache 3.5X10 Mm 325 Un Tel|Remache",
            "Alambre Negro Recocido N14 1Kg|Alambre y Cable",
            "Caja de Fijación Acero 2x5 Negro Sc Metalúrgica|Soporte, Grampa y Caja",
    })
    void fijacion(String nombre, String esperado) {
        assertThat(subs.resolver(nombre, "Fijación")).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "Fijación without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Sombrerete Ventilación Gris 75 Mm Aurelio Gundin",
            "Ramal 90° 100 Mm Chapa Galvanizada El Fontanero",
            "Curva Chapa Galvanizada 45° 75 Mm El Fontanero",
    })
    void fijacionSinSub(String nombre) {
        assertThat(subs.resolver(nombre, "Fijación")).isEmpty();
    }

    @ParameterizedTest(name = "Accesorio de Pintura tool: {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "Rodillo Poliester N40 Espuma 22 Cm El Cazador | Rodillo",
            "Pincel El Galgo Quick Cabo Naranja N 7 v1     | Pincel y Pinceleta",
    })
    void accesoriodePinturaTieneSub(String nombre, String sub) {
        assertThat(subs.resolver(nombre, "Accesorio de Pintura")).isEqualTo(sub);
    }

    @ParameterizedTest(name = "Accesorio de Pintura stays without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Esmalte Aerosol Sinteplast 3 en 1 Negro 440 cc",
            "Entonador Universal de Pintura Alba Tonalba Amarillo 120 ML",
    })
    void accesoriodePinturaNoTieneSub(String nombre) {
        assertThat(subs.resolver(nombre, "Accesorio de Pintura")).isEmpty();
        assertThat(subs.subsPosibles("{cat}")).isEmpty();
    }

    @ParameterizedTest(name = "Taladro stays without a sub: {0}")
    @CsvSource(delimiter = '|', value = {
            "Taladro Percutor Inalámbrico 18 V 13 Mm 44 Nm + Batería 2.5 Ah",
            "Rotomartillo Inalámbrico 20V 1,1j Sds plus Daihatsu con Batería 2Ah y Cargador",
            "Mecha Broca Widia Sds Plus 12 X 210 Mm Concreto 21cm Dormer",
    })
    void taladroNoTieneSub(String nombre) {
        assertThat(subs.resolver(nombre, "Taladro")).isEmpty();
        assertThat(subs.subsPosibles("{cat}")).isEmpty();
    }

    @Test
    @DisplayName("every sub of the nine categorias is listed in subsPosibles")
    void subsPosibles() {
        assertThat(subs.subsPosibles("Pintura")).contains("Látex", "Aerosol", "Esmalte Sintético");
        assertThat(subs.subsPosibles("Llave de Luz")).containsExactlyInAnyOrder("Línea Armada", "Tomacorriente", "Interruptor y Pulsador", "Tapa y Placa");
        assertThat(subs.subsPosibles("Tornillo")).hasSize(6);
    }
}
