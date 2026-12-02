package ar.scraper.pages;

public class CloudflareBlockedException extends RuntimeException {

    public CloudflareBlockedException(String message) {
        super(message);
    }
}