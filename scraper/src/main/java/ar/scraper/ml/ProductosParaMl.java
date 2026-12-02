package ar.scraper.ml;

import java.io.IOException;
import java.io.OutputStream;

@FunctionalInterface
public interface ProductosParaMl {

    void escribirEn(OutputStream out) throws IOException;
}
