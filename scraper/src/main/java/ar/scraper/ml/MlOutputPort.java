package ar.scraper.ml;

import com.fasterxml.jackson.databind.JsonNode;


public interface MlOutputPort {

    void guardarMlOutput(JsonNode mlOutput);

    JsonNode cargarMlOutput();

    void limpiarMlOutput();
}
