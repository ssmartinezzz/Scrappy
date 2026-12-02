package ar.scraper.scrape;

import java.util.Set;

public interface ScrapeControlPort {

    ScraperStatus estado();

    boolean iniciar(Set<String> sitiosSeleccionados, boolean forceRetrain);

    double precioMinimo();

    double precioMaximo();

    void aplicarBandaDePrecio(double minimo, double maximo);

    void usarGpu(boolean usar);
}
