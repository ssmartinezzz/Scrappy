package ar.scraper.pages;

import com.microsoft.playwright.BrowserContext;

@FunctionalInterface
public interface CloudflareSolver {
    boolean refrescar(BrowserContext ctx);
}
