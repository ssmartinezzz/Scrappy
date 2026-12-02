package ar.scraper.scrapers;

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
