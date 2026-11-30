package ar.scraper.scrapers;

/** The site's Chromium died mid-attempt; unlike a site error, a fresh browser can succeed. */
public final class BrowserCrashedException extends RuntimeException {

    private final String sitio;

    public BrowserCrashedException(String sitio, Throwable causa) {
        super(causa.getMessage(), causa);
        this.sitio = sitio;
    }

    public String sitio() {
        return sitio;
    }
}
