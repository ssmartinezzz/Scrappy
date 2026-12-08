package ar.scraper.json;

import ar.scraper.pcs.PcBuild;
import ar.scraper.pcs.PcPick;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PcBuildJsonTest {

    @Test
    @DisplayName("null pick/spec strings serialize as empty strings, specs block nested")
    void nullStringsBecomeEmpty() {
        PcPick pick = new PcPick("mother", null, "Board X", 100_000, null, null, null,
                TechSpecs.builder().socket("AM5").ddr("DDR5").formFactor("MATX").build());
        PcBuild build = new PcBuild(List.of(pick), List.of("gpu"), List.of("cpu"), 500_000, 100_000);

        ObjectNode json = PcBuildJson.toJson(build);

        ObjectNode p = (ObjectNode) json.get("picks").get(0);
        assertThat(p.get("sitio").asText()).isEqualTo("");
        assertThat(p.get("url").asText()).isEqualTo("");
        assertThat(p.get("img").asText()).isEqualTo("");
        assertThat(p.get("marca").asText()).isEqualTo("");
        assertThat(p.get("specs").get("socket").asText()).isEqualTo("AM5");
        assertThat(p.get("specs").get("ddr").asText()).isEqualTo("DDR5");
        assertThat(json.get("sinStock").get(0).asText()).isEqualTo("gpu");
        assertThat(json.get("sinCompatible").get(0).asText()).isEqualTo("cpu");
        assertThat(json.get("presupuesto").asDouble()).isEqualTo(500_000);
        assertThat(json.get("totalEstimado").asDouble()).isEqualTo(100_000);
    }

    @Test
    @DisplayName("mensajes serializes as an object keyed by slot, empty object when none (pc-builder-gama T6)")
    void mensajesSerializesAsObjectKeyedBySlot() {
        PcBuild sinMensajes = new PcBuild(List.of(), List.of("gpu"), List.of("cpu"), 0, 0);
        ObjectNode json = PcBuildJson.toJson(sinMensajes);
        assertThat(json.get("mensajes").isObject()).isTrue();
        assertThat(json.get("mensajes").size()).isEqualTo(0);

        PcBuild conMensajes = new PcBuild(List.of(), List.of(), List.of("cpu"), 0, 0,
                Map.of("cpu", "ninguna CPU alcanza la gama pedida"));
        ObjectNode jsonConMensajes = PcBuildJson.toJson(conMensajes);
        assertThat(jsonConMensajes.get("mensajes").get("cpu").asText())
                .isEqualTo("ninguna CPU alcanza la gama pedida");
    }

    @Test
    @DisplayName("specs block includes gama, certificacion, velocidadMhz and tipoAlmacenamiento (pc-builder-gama T6)")
    void specsIncludesTheFourNewFields() {
        PcPick pick = new PcPick("cpu", "Sitio", "CPU X", 400_000, "https://t/cpu", "https://img/x.jpg", "Marca",
                TechSpecs.builder()
                        .gama(Gama.ALTA)
                        .certificacion(Certificacion.GOLD)
                        .velocidadMhz(6000)
                        .tipoAlmacenamiento(TipoAlmacenamiento.NVME)
                        .build());
        PcBuild build = new PcBuild(List.of(pick), List.of(), List.of(), 0, 400_000);

        ObjectNode specs = (ObjectNode) PcBuildJson.toJson(build).get("picks").get(0).get("specs");

        assertThat(specs.get("gama").asText()).isEqualTo("ALTA");
        assertThat(specs.get("certificacion").asText()).isEqualTo("GOLD");
        assertThat(specs.get("velocidadMhz").asInt()).isEqualTo(6000);
        assertThat(specs.get("tipoAlmacenamiento").asText()).isEqualTo("NVME");
    }

    @Test
    @DisplayName("specs block includes marcaChip, generacion, tierChipset, modulos and wifi (pc-builder-deep-taxonomy T3c)")
    void specsIncludesTheFiveNewFields() {
        PcPick pick = new PcPick("mother", "Sitio", "Mother X", 200_000, "https://t/m", "https://img/m.jpg", "Marca",
                TechSpecs.builder()
                        .socket("AM5")
                        .ddr("DDR5")
                        .formFactor("MATX")
                        .socketsSoportados(java.util.List.of())
                        .marcaChip("AMD")
                        .generacion(5)
                        .tierChipset(1)
                        .modulos(2)
                        .wifi(true)
                        .build());
        PcBuild build = new PcBuild(List.of(pick), List.of(), List.of(), 0, 200_000);

        ObjectNode specs = (ObjectNode) PcBuildJson.toJson(build).get("picks").get(0).get("specs");

        assertThat(specs.get("marcaChip").asText()).isEqualTo("AMD");
        assertThat(specs.get("generacion").asInt()).isEqualTo(5);
        assertThat(specs.get("tierChipset").asInt()).isEqualTo(1);
        assertThat(specs.get("modulos").asInt()).isEqualTo(2);
        assertThat(specs.get("wifi").asBoolean()).isTrue();
    }

    @Test
    @DisplayName("specs block includes tipoCooler (pc-builder-deep-taxonomy T4d-2)")
    void specsIncludesTipoCooler() {
        PcPick pick = new PcPick("cooler", "Sitio", "Cooler X", 30_000, "https://t/c", "https://img/c.jpg", "Marca",
                TechSpecs.builder().socketsSoportados(java.util.List.of()).tipoCooler(TipoCooler.LIQUIDO).build());
        PcBuild build = new PcBuild(List.of(pick), List.of(), List.of(), 0, 30_000);

        ObjectNode specs = (ObjectNode) PcBuildJson.toJson(build).get("picks").get(0).get("specs");

        assertThat(specs.get("tipoCooler").asText()).isEqualTo("LIQUIDO");
    }

    @Test
    @DisplayName("modelo, rendimiento, rendimientoGaming, latenciaCl and anioChipset are serialized per pick")
    void benchmarkSpecsAreSerialized() {
        PcPick pick = new PcPick("cpu", "S", "CPU X", 1, "u", "i", "m",
                TechSpecs.builder().modelo("ryzen-7-9800x3d").rendimiento(3339).rendimientoGaming(970)
                        .latenciaCl(30).anioChipset(2024).build());

        ObjectNode specs = (ObjectNode) PcBuildJson.toJson(
                new PcBuild(List.of(pick), List.of(), List.of(), 0, 1)).get("picks").get(0).get("specs");

        assertThat(specs.get("modelo").asText()).isEqualTo("ryzen-7-9800x3d");
        assertThat(specs.get("rendimiento").asInt()).isEqualTo(3339);
        assertThat(specs.get("rendimientoGaming").asInt()).isEqualTo(970);
        assertThat(specs.get("latenciaCl").asInt()).isEqualTo(30);
        assertThat(specs.get("anioChipset").asInt()).isEqualTo(2024);
    }

    @Test
    @DisplayName("referencias is an object keyed by slot; absent references serialize as JSON null, none as {}")
    void referenciasSerialize() {
        assertThat(PcBuildJson.toJson(new PcBuild(List.of(), List.of(), List.of(), 0, 0))
                .get("referencias").isObject()).isTrue();
        assertThat(PcBuildJson.toJson(new PcBuild(List.of(), List.of(), List.of(), 0, 0))
                .get("referencias").size()).isZero();

        var ref = new ar.scraper.pcs.ReferenciaDeRendimiento("gaming",
                new ar.scraper.pcs.ReferenciaDeRendimiento.Puntaje("a", 970, Gama.ALTA),
                null,
                new ar.scraper.pcs.ReferenciaDeRendimiento.Puntaje("b", 1000, Gama.ALTA));
        ObjectNode json = PcBuildJson.toJson(new PcBuild(List.of(), List.of(), List.of(), 0, 0, Map.of(),
                Map.of("cpu", ref)));

        var cpu = json.get("referencias").get("cpu");
        assertThat(cpu.get("escala").asText()).isEqualTo("gaming");
        assertThat(cpu.get("pick").get("modelo").asText()).isEqualTo("a");
        assertThat(cpu.get("pick").get("puntaje").asInt()).isEqualTo(970);
        assertThat(cpu.get("mejorDeGama").isNull()).isTrue();
        assertThat(cpu.get("mejorDelCatalogo").get("puntaje").asInt()).isEqualTo(1000);
        assertThat(cpu.get("mejorDelCatalogo").get("gama").asText()).isEqualTo("ALTA");
    }
}
