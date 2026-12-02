package ar.scraper.ml;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

public interface HistorialParaMl {

    void preparar(Path hist, String productosJson);

    default void preparar(Path hist, Path productos) {
        try {
            preparar(hist, Files.readString(productos));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void descartar(Path hist);

    HistorialParaMl NINGUNO = new HistorialParaMl() {
        @Override public void preparar(Path hist, String productosJson) {}
        @Override public void descartar(Path hist) {}
    };
}
