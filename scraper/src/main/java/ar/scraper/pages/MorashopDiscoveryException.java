package ar.scraper.pages;

public class MorashopDiscoveryException extends RuntimeException {
    public MorashopDiscoveryException(String seccionUrl) {
        super("Morashop: no se descubrio ninguna categoria hoja bajo " + seccionUrl
                + " — probablemente cambio el markup del landing. El catalogo entero "
                + "cuelga de esas hojas, asi que esto habria dado 0 productos en silencio.");
    }
}
