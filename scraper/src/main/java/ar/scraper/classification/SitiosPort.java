package ar.scraper.classification;

import java.util.List;
import java.util.Map;

public interface SitiosPort {

    void guardarSitio(String nombre, String url, String plataforma);

    void eliminarSitio(String nombre);

    List<Map<String, String>> cargarSitiosDinamicos();
}
