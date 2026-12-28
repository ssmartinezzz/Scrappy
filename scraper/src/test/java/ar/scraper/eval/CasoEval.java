package ar.scraper.eval;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
record CasoEval(int id, String url, String sitio, String sitioKey, String rubroForzado, String rubroPorDefecto,
                String nombre, Integer origenId, String ruta, String hoja, String hojaCategoria, String hojaSub,
                String estrato, int nEstrato, String particion, String etiqueta, List<String> alternativas,
                String origen, String categoriaDb) {

    static List<CasoEval> leer(Path archivo) {
        ObjectMapper mapper = new ObjectMapper();
        try {
            return Files.readAllLines(archivo).stream().map(linea -> parsear(mapper, linea)).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static CasoEval parsear(ObjectMapper mapper, String linea) {
        try {
            return mapper.readValue(linea, CasoEval.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    boolean puntuable() {
        return etiqueta != null;
    }

    boolean acepta(String categoria) {
        return etiqueta.equals(categoria) || alternativas.contains(categoria);
    }
}
