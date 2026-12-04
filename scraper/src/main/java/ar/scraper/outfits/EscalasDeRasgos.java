package ar.scraper.outfits;

import static ar.scraper.outfits.EscalaDeRasgos.cubetas;
import static ar.scraper.outfits.EscalaDeRasgos.desde;
import static ar.scraper.outfits.EscalaDeRasgos.escalera;
import static ar.scraper.outfits.EscalaDeRasgos.hasta;
import static ar.scraper.outfits.EscalaDeRasgos.tramo;

public final class EscalasDeRasgos {

    public static final EscalaDeRasgos CELULAR_ALMACENAMIENTO = escalera("almacenamiento",
            hasta("64gb", 100), tramo("128gb", 100, 200), tramo("256gb", 200, 400),
            tramo("512gb", 400, 800), desde("1tb", 800));

    public static final EscalaDeRasgos CELULAR_RAM = escalera("ram",
            hasta("4gb", 6), tramo("8gb", 6, 10), tramo("12gb", 10, 16), desde("16gb", 16));

    public static final EscalaDeRasgos CELULAR_PULGADAS = cubetas("pulgadas",
            hasta("menos-6-5", 6.5), tramo("6-5", 6.5, 6.7), tramo("6-7", 6.7, 6.8), desde("6-8-o-mas", 6.8));

    public static final EscalaDeRasgos TELEVISOR_PULGADAS = escalera("pulgadas",
            hasta("hasta-32", 36), tramo("40-43", 36, 47), tramo("50", 47, 52), tramo("55", 52, 60),
            tramo("65", 60, 70), tramo("75", 70, 80), desde("85-o-mas", 80));

    public static final EscalaDeRasgos HELADERA_LITROS = escalera("litros",
            hasta("hasta-150", 150), tramo("150-250", 150, 250), tramo("250-350", 250, 350),
            tramo("350-450", 350, 450), desde("450-o-mas", 450));

    public static final EscalaDeRasgos LAVARROPAS_KG = escalera("carga",
            hasta("6kg", 6.5), tramo("8kg", 6.5, 9), tramo("10kg", 9, 11), desde("11kg-o-mas", 11));

    public static final EscalaDeRasgos ELECTRO_WATTS = cubetas("watts",
            hasta("hasta-600", 600), tramo("600-1200", 600, 1200), tramo("1200-1800", 1200, 1800),
            tramo("1800-2100", 1800, 2100), desde("2100-o-mas", 2100));

    public static final EscalaDeRasgos ELECTRO_LITROS = escalera("litros",
            hasta("hasta-1", 1), tramo("1-3", 1, 3), tramo("3-10", 3, 10), tramo("10-25", 10, 25),
            tramo("25-50", 25, 50), desde("50-o-mas", 50));

    public static final EscalaDeRasgos COLCHON_ANCHO = cubetas("ancho",
            hasta("80", 85), tramo("90", 85, 95), tramo("100", 95, 120), tramo("140", 120, 150),
            tramo("160", 150, 170), tramo("180", 170, 190), desde("200", 190));

    public static final EscalaDeRasgos PINTURA_LITROS = escalera("litros",
            hasta("hasta-500ml", 0.75), tramo("1l", 0.75, 1.5), tramo("2l", 1.5, 3), tramo("4l", 3, 7),
            tramo("10l", 7, 15), desde("20l", 15));

    public static final EscalaDeRasgos ILUMINACION_WATTS = cubetas("watts",
            hasta("hasta-5", 5), tramo("5-9", 5, 9), tramo("9-15", 9, 15), tramo("15-30", 15, 30),
            tramo("30-60", 30, 60), desde("60-o-mas", 60));

    public static final EscalaDeRasgos PERFUME_ML = cubetas("volumen",
            hasta("hasta-40", 40), tramo("50", 40, 70), tramo("75-80", 70, 90), tramo("100", 90, 110),
            tramo("125", 110, 140), desde("150-o-mas", 140));

    public static final EscalaDeRasgos DESODORANTE_ML = cubetas("volumen",
            hasta("hasta-90", 90), tramo("90-140", 90, 140), tramo("140-200", 140, 200), desde("200-o-mas", 200));

    public static final EscalaDeRasgos SUPLEMENTO_MASA = escalera("tamanio",
            hasta("hasta-200g", 200), tramo("250-300g", 200, 350), tramo("500g", 350, 600),
            tramo("1kg", 600, 1200), tramo("2kg", 1200, 2500), desde("3kg-o-mas", 2500));

    public static final EscalaDeRasgos SUPLEMENTO_VOLUMEN = escalera("tamanio",
            hasta("hasta-150ml", 150), tramo("150-400ml", 150, 400), tramo("400-750ml", 400, 750),
            desde("750ml-o-mas", 750));

    public static final EscalaDeRasgos SUPLEMENTO_CONTEO = escalera("tamanio",
            hasta("hasta-15", 15), tramo("30", 15, 45), tramo("60", 45, 90), desde("90-o-mas", 90));

    public static final EscalaDeRasgos RAM_VELOCIDAD = escalera("velocidad",
            hasta("hasta-2666", 3000), tramo("3200", 3000, 4000), tramo("4800", 4000, 5200),
            tramo("5600-6000", 5200, 6200), desde("6400-o-mas", 6200));

    private EscalasDeRasgos() {}
}
