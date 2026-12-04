package ar.scraper.json;

import ar.scraper.pcs.PcBuild;
import ar.scraper.pcs.PcPick;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PcBuildJson — tamanioGabinete y radiadorMm viajan al cliente (fase 9)")
class PcBuildJsonFase9Test {

    private static ObjectNode specsDe(TechSpecs specs) {
        PcPick pick = new PcPick("gabinete", "sitio", "Gabinete", 1000, "https://t/x", "", "", specs);
        ObjectNode json = PcBuildJson.toJson(
                new PcBuild(List.of(pick), List.of(), List.of(), 0, 1000, Map.of()));
        return (ObjectNode) json.get("picks").get(0).get("specs");
    }

    @Test
    void serializaLosDosCamposNuevos() {
        TechSpecs specs = TechSpecs.builder()
                .formFactor("ATX")
                .tipoCooler(TipoCooler.LIQUIDO)
                .tamanioGabinete(TamanioGabinete.FULL)
                .radiadorMm(360)
                .build();

        ObjectNode json = specsDe(specs);

        assertThat(json.get("tamanioGabinete").asText()).isEqualTo("FULL");
        assertThat(json.get("radiadorMm").asInt()).isEqualTo(360);
    }

    @Test
    void laAbstencionViajaComoTalYNoComoAusencia() {
        ObjectNode json = specsDe(TechSpecs.EMPTY);

        assertThat(json.get("tamanioGabinete").asText()).isEqualTo("DESCONOCIDO");
        assertThat(json.get("radiadorMm").asInt()).isZero();
    }
}
