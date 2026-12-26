package ar.scraper.pages;

import com.microsoft.playwright.Page;

import java.util.List;

public class FlintPage extends TiendanubePage {

    public FlintPage(Page page, int timeoutMs, String sitio, String baseUrl,
                     double precioMin, double precioMax, List<String> extraUrls,
                     int maxPaginas) {
        super(page, timeoutMs, sitio, baseUrl, precioMin, precioMax, extraUrls, maxPaginas);
    }

    @Override
    protected String nombreSelectorJs() {
        return "(el.querySelector('a[title]')?null:" + super.nombreSelectorJs() + ")";
    }

    @Override
    protected String imagenPreferidaJs() {
        return "(function(){try{"
             + "var i=JSON.parse(el.querySelector('script[type=\"application/ld+json\"]').textContent).image;"
             + "i=Array.isArray(i)?i[0]:i;"
             + "return typeof i==='string'?i:'';"
             + "}catch(e){return '';}})()";
    }
}
