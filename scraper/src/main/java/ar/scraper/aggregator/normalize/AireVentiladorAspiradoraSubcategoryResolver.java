package ar.scraper.aggregator.normalize;

import java.util.Map;

final class AireVentiladorAspiradoraSubcategoryResolver {

    private static final String VOCABULARIO =
        "as|| aspiradora , aspiradoras , asp., asp | piscina , pileta , piletas , limpiavidrios , vidrios , ventanas |;" +
        "as|Robot| aspiradora , aspiradoras , asp., asp , robot , robots | robot , robotica , robotizada , robotizado , robots |;" +
        "as|Polvo y Agua e Industrial| aspiradora , aspiradoras , asp., asp , aspirador | polvo y agua , agua y polvo , agua polvo , polvo agua , solidos y liquidos , solidos liquidos , seco liquido , seco y liquido , seco y humedo , seco humedo , industrial , tacho , liquido , liquidos , liguidos , humedo , wet and dry , wet dry , barril , profesional , wdl , wdl1s , davc90 | inalambrica , inalambrico , trapeadora , vertical , stick |;" +
        "as|Limpia Tapizados| aspiradora , aspiradoras , asp., asp , limpia | limpia tapizados , limpia tapizado , manchas , limpiatapizados , tapizados , tapizado , alfombras , lavadora |;" +
        "as|De Mano y Portátil| aspiradora , aspiradoras , asp., asp | portatil , de mano , handheld , handy , mini , auto , para auto , manual |;" +
        "as|Vertical e Inalámbrica| aspiradora , aspiradoras , asp., asp | vertical , escoba , stick , aspistick , inalambrica , inalambrico , inalambricas , inal , cordless , sin cable , fregona , trapeador , trapeadora , 2 en 1 , 2en1 , 3 en 1 , 3en1 , 2 en1 , recargable , wireless , a bateria , ergo , ergorapido , dreame |;" +
        "as|Trineo y Ciclónica| aspiradora , aspiradoras , asp., asp | trineo , ciclonica , ciclon , cyclone , multiciclonica , sin bolsa , con bolsa , bolsa , cilindrica , cilindro , de arrastre , arrastre , s bol , c b , lavable |;" +
        "ve|Turbo e Industrial| ventilador , ventiladores , turbo , turboventilador , turboventiladores , vent | turbo , turboventilador , turboventiladores , industrial | de pie , pie , pedestal , techo , de techo , de mesa , escritorio;" +
        "ve|De Techo| ventilador , ventiladores , vent , v.techo , cielorraso | techo , v.techo , de techo , cielorraso , plafon |;" +
        "ve|De Pared| ventilador , ventiladores , vent | pared , de pared | turbo , piso , pie , techo;" +
        "ve|De Pie| ventilador , ventiladores , vent , vent., pedestal | de pie , pie , pedestal |;" +
        "ve|De Mesa y Escritorio| ventilador , ventiladores | de mesa , mesa , escritorio , sobremesa |;" +
        "ve|Portátil y USB| ventilador , ventiladores | usb , portatil , portatiles , bateria , recargable , nuca , cuello , de mano , clip , baterias |;" +
        "aa|Portátil| aire , aires , a.a , a.a. , combo , aire acondicionado | portatil , portatiles , portable |;" +
        "aa|Ventana| aire , aires , a.a , a.a. , aire acondicionado | ventana , window |;" +
        "aa|Split| aire , aires , a.a , a.a. , a.a.sp , aa , split , aire acondicionado | split , spl , a.a.sp , multisplit , inverter , inv , frio calor , f c , fc , on off |";

    static final LeadingNounRules REGLAS = new LeadingNounRules(VOCABULARIO, Map.of(
        "Aspiradora", "as",
        "Ventilador", "ve",
        "Aire Acondicionado", "aa"), "");
}
