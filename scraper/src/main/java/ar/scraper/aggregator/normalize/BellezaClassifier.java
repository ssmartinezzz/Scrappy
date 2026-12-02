package ar.scraper.aggregator.normalize;

final class BellezaClassifier implements FamiliaClassifier {

    @Override
    public String clasificar(TextoClasificable texto) {
        if (texto.contiene(GarmentTaxonomy.KW_BELLEZA_VETO)) return "";
        if (texto.contiene(GarmentTaxonomy.KW_PIEL_LABIAL)) return "Cuidado de la Piel";
        if ((texto.contiene(GarmentTaxonomy.KW_MAQUILLAJE) || texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_MAQUILLAJE_LIDER))
                && !texto.contiene(GarmentTaxonomy.KW_MAQUILLAJE_VETO))
            return "Maquillaje";
        if (texto.contiene(GarmentTaxonomy.KW_CABELLO) || texto.sinPrefijoDeVentaEmpiezaCon(GarmentTaxonomy.KW_CABELLO_LIDER))
            return "Cuidado del Cabello";
        if (texto.contiene(GarmentTaxonomy.KW_PIEL)) return "Cuidado de la Piel";
        return "";
    }
}
