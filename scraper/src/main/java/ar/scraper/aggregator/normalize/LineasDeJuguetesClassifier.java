package ar.scraper.aggregator.normalize;

final class LineasDeJuguetesClassifier implements FamiliaClassifier {

    private static final String JUGUETE = "Juguete";
    private static final String FIGURA = "Figura Coleccionable";

    @Override
    public String clasificar(TextoClasificable texto) {
        if (texto.contiene(GarmentTaxonomy.KW_LINEA_VETO)) return "";
        if (texto.contiene(GarmentTaxonomy.KW_LINEA_DE_JUGUETES)) return JUGUETE;
        if (texto.contiene(GarmentTaxonomy.KW_FABRICANTE_DE_AUTOS)
                && texto.contiene(GarmentTaxonomy.KW_ESCALA_DE_AUTO)) return JUGUETE;
        if (texto.contiene(GarmentTaxonomy.KW_LINEA_DE_FIGURAS)) return FIGURA;
        if (texto.contiene(GarmentTaxonomy.KW_FRANQUICIA_DE_FIGURAS)
                && texto.contiene(GarmentTaxonomy.KW_FABRICANTE_DE_FIGURAS)) return FIGURA;
        if (texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_FABRICANTE_DE_AUTOS)) return JUGUETE;
        if (texto.lideraConCalificador(GarmentTaxonomy.KW_RADIO_CONTROL_LIDER, GarmentTaxonomy.KW_RADIO_CONTROL)) return JUGUETE;
        return "";
    }
}
