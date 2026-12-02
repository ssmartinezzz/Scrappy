package ar.scraper.scrape;

@FunctionalInterface
public interface CloudflareListener {

    void reportar(StatusEvent.ScrapeCloudflare evento);

    CloudflareListener NOOP = evento -> { };
}
