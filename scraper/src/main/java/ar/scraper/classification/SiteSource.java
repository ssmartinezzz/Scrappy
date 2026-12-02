package ar.scraper.classification;

import java.util.Map;

public interface SiteSource {

    Map<String, SiteRegistry.Sitio> cargar();
}
