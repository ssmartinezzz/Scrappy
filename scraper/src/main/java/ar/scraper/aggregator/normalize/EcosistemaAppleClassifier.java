package ar.scraper.aggregator.normalize;

import java.util.regex.Pattern;

final class EcosistemaAppleClassifier implements FamiliaClassifier {

    static final Pattern CAJA_DE_RELOJ = Pattern.compile(" caja de \\d{2} ?mm");

    private static final String ACCESORIO_APPLE = "Accesorio Apple";

    @Override
    public String clasificar(TextoClasificable texto) {
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_MINIPC_LIDER))  return "Mini PC";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_PC_LIDER))      return "PC";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_MONITOR_LIDER)) return "Monitor";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_TABLET_LIDER))  return "Tablet";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_AURICULAR_LIDER)) return "Auricular";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_RELOJ_LIDER))   return "Reloj";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_TV_LIDER))      return "TV y Audio";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_PARLANTE_MODELO_LIDER)) return "TV y Audio";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_AURICULAR_MODELO_LIDER)) return "Auricular";
        if (texto.contiene(" trackpad "))                                              return "Mouse";
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_APPLE_ACCESORIO_LIDER)
                && !texto.contiene(GarmentTaxonomy.KW_ACCESORIO_DE_EQUIPO_VETO))
            return ACCESORIO_APPLE;
        boolean correaDeReloj = texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_CORREA_RELOJ_LIDER)
                && (texto.contiene(" apple watch ") || CAJA_DE_RELOJ.matcher(texto.normalizado()).find());
        boolean accesorioDeEquipo = texto.contiene(GarmentTaxonomy.KW_ACCESORIO_DE_EQUIPO)
                && (texto.contiene(GarmentTaxonomy.KW_APPLE_EQUIPO_REF) || CAJA_DE_RELOJ.matcher(texto.normalizado()).find());
        if ((correaDeReloj || accesorioDeEquipo) && !texto.contiene(GarmentTaxonomy.KW_ACCESORIO_DE_EQUIPO_VETO))
            return ACCESORIO_APPLE;
        return "";
    }
}
