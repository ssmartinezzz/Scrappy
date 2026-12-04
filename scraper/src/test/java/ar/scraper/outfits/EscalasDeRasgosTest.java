package ar.scraper.outfits;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("EscalasDeRasgos: each bucket table puts real catalogue values where the distribution says")
class EscalasDeRasgosTest {

    private static String slug(EscalaDeRasgos escala, double valor) {
        return escala.de(valor).map(EscalaDeRasgos.Tramo::slug).orElse("");
    }

    @ParameterizedTest(name = "{0} GB -> {1}")
    @CsvSource({"32,64gb", "64,64gb", "128,128gb", "256,256gb", "512,512gb", "1024,1tb"})
    @DisplayName("phone storage")
    void celularAlmacenamiento(double gb, String esperado) {
        assertThat(slug(EscalasDeRasgos.CELULAR_ALMACENAMIENTO, gb)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} GB -> {1}")
    @CsvSource({"2,4gb", "4,4gb", "6,8gb", "8,8gb", "12,12gb", "16,16gb", "24,16gb"})
    @DisplayName("phone RAM")
    void celularRam(double gb, String esperado) {
        assertThat(slug(EscalasDeRasgos.CELULAR_RAM, gb)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} in -> {1}")
    @CsvSource({"4.7,menos-6-5", "6.3,menos-6-5", "6.56,6-5", "6.67,6-5", "6.7,6-7", "6.78,6-7", "6.9,6-8-o-mas"})
    @DisplayName("phone screen")
    void celularPulgadas(double pulgadas, String esperado) {
        assertThat(slug(EscalasDeRasgos.CELULAR_PULGADAS, pulgadas)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} in -> {1}")
    @CsvSource({"24,hasta-32", "32,hasta-32", "43,40-43", "50,50", "55,55", "65,65", "75,75", "85,85-o-mas", "100,85-o-mas"})
    @DisplayName("television screen")
    void televisorPulgadas(double pulgadas, String esperado) {
        assertThat(slug(EscalasDeRasgos.TELEVISOR_PULGADAS, pulgadas)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} L -> {1}")
    @CsvSource({"32,hasta-150", "142,hasta-150", "150,150-250", "254,250-350", "340,250-350", "414,350-450",
            "510,450-o-mas"})
    @DisplayName("fridge litres")
    void heladeraLitros(double litros, String esperado) {
        assertThat(slug(EscalasDeRasgos.HELADERA_LITROS, litros)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} kg -> {1}")
    @CsvSource({"5.5,6kg", "6,6kg", "6.5,8kg", "8,8kg", "10,10kg", "11,11kg-o-mas", "22,11kg-o-mas"})
    @DisplayName("washer load")
    void lavarropasKg(double kg, String esperado) {
        assertThat(slug(EscalasDeRasgos.LAVARROPAS_KG, kg)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} W -> {1}")
    @CsvSource({"60,hasta-600", "900,600-1200", "1400,1200-1800", "2000,1800-2100", "2200,2100-o-mas"})
    @DisplayName("appliance power")
    void electroWatts(double watts, String esperado) {
        assertThat(slug(EscalasDeRasgos.ELECTRO_WATTS, watts)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} L -> {1}")
    @CsvSource({"0.5,hasta-1", "1.7,1-3", "5,3-10", "12,10-25", "30,25-50", "76,50-o-mas"})
    @DisplayName("appliance litres")
    void electroLitros(double litros, String esperado) {
        assertThat(slug(EscalasDeRasgos.ELECTRO_LITROS, litros)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} cm -> {1}")
    @CsvSource({"80,80", "90,90", "100,100", "140,140", "160,160", "180,180", "200,200"})
    @DisplayName("mattress width: each standard width has its own bucket")
    void colchonAncho(double cm, String esperado) {
        assertThat(slug(EscalasDeRasgos.COLCHON_ANCHO, cm)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} L -> {1}")
    @CsvSource({"0.25,hasta-500ml", "0.5,hasta-500ml", "1,1l", "2,2l", "4,4l", "10,10l", "20,20l"})
    @DisplayName("paint litres")
    void pinturaLitros(double litros, String esperado) {
        assertThat(slug(EscalasDeRasgos.PINTURA_LITROS, litros)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} W -> {1}")
    @CsvSource({"3,hasta-5", "6,5-9", "12,9-15", "24,15-30", "50,30-60", "100,60-o-mas"})
    @DisplayName("lamp watts")
    void iluminacionWatts(double watts, String esperado) {
        assertThat(slug(EscalasDeRasgos.ILUMINACION_WATTS, watts)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} ml -> {1}")
    @CsvSource({"30,hasta-40", "50,50", "75,75-80", "100,100", "120,125", "150,150-o-mas"})
    @DisplayName("perfume volume")
    void perfumeMl(double ml, String esperado) {
        assertThat(slug(EscalasDeRasgos.PERFUME_ML, ml)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} ml -> {1}")
    @CsvSource({"5,hasta-90", "50,hasta-90", "123,90-140", "150,140-200", "250,200-o-mas"})
    @DisplayName("deodorant volume")
    void desodoranteMl(double ml, String esperado) {
        assertThat(slug(EscalasDeRasgos.DESODORANTE_ML, ml)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} g -> {1}")
    @CsvSource({"49,hasta-200g", "250,250-300g", "400,500g", "907.184,1kg", "1000,1kg", "2000,2kg", "2267.96,2kg",
            "5443,3kg-o-mas"})
    @DisplayName("supplement mass in grams")
    void suplementoMasa(double gramos, String esperado) {
        assertThat(slug(EscalasDeRasgos.SUPLEMENTO_MASA, gramos)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} ml -> {1}")
    @CsvSource({"50,hasta-150ml", "320,150-400ml", "500,400-750ml", "830,750ml-o-mas"})
    @DisplayName("supplement volume")
    void suplementoVolumen(double ml, String esperado) {
        assertThat(slug(EscalasDeRasgos.SUPLEMENTO_VOLUMEN, ml)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} units -> {1}")
    @CsvSource({"1,hasta-15", "20,30", "60,60", "120,90-o-mas"})
    @DisplayName("supplement count")
    void suplementoConteo(double unidades, String esperado) {
        assertThat(slug(EscalasDeRasgos.SUPLEMENTO_CONTEO, unidades)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} MHz -> {1}")
    @CsvSource({"800,hasta-2666", "2666,hasta-2666", "3200,3200", "4800,4800", "5600,5600-6000", "6000,5600-6000",
            "6400,6400-o-mas", "7200,6400-o-mas"})
    @DisplayName("RAM speed")
    void ramVelocidad(double mhz, String esperado) {
        assertThat(slug(EscalasDeRasgos.RAM_VELOCIDAD, mhz)).isEqualTo(esperado);
    }
}
