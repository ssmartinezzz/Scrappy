package ar.scraper.aggregator.normalize;

import ar.scraper.aggregator.text.AccentStripper;
import ar.scraper.classification.CategoryGroups;
import ar.scraper.classification.SiteClassification;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public class GymratTagger {

    public boolean esGymrat(String nombre, String sitioKey, String cat, String rubro, String marca) {
        if (CategoryGroups.esCalzado(cat)) return false;
        if ("Suplemento".equals(cat) || "Alimentos".equals(cat)) return false;
        if ("Camisa".equals(cat) || "Chomba".equals(cat)) return false;
        if (StringUtils.isNotBlank(rubro) && !"indumentaria".equals(rubro)) return false;

        String n = AccentStripper.strip((nombre != null ? nombre : "").toLowerCase());

        if (GarmentTaxonomy.anyMatch(n, GarmentTaxonomy.KW_TRAINING_ROPA)) return true;
        if (marca != null && SiteClassification.GYM_MARCAS.contains(marca.trim().toLowerCase())) return true;
        if (SiteClassification.GYM_SITIOS.contains(sitioKey)) return true;
        if ("entreno".equals(sitioKey)) return true;
        return false;
    }
}
