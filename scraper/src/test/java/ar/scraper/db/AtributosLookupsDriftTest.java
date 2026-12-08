package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.SocketDeNombre;
import ar.scraper.model.atributos.tecnologia.Certificacion;
import ar.scraper.model.atributos.tecnologia.ClaseDisipador;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TamanioGabinete;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoCooler;
import ar.scraper.pcs.TechSpecsParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Tech attribute lookups — every value an extractor can emit exists in its seeded lookup")
class AtributosLookupsDriftTest extends PostgresTestBase {

    private Set<String> sembrados(String tabla) {
        return new LinkedHashSet<>(new JdbcTemplate(dataSource()).queryForList("SELECT nombre FROM " + tabla, String.class));
    }

    private static Set<String> emitidos(String categoria, List<String> nombres, Function<TechSpecs, String> campo) {
        Set<String> valores = new LinkedHashSet<>();
        for (String nombre : nombres) {
            String valor = campo.apply(TechSpecsParser.parse(nombre, categoria));
            if (valor != null && !valor.isEmpty()) valores.add(valor);
        }
        return valores;
    }

    private static List<String> conDigito(String plantilla) {
        List<String> nombres = new ArrayList<>();
        for (int d = 0; d <= 9; d++) nombres.add(plantilla.formatted(d));
        return nombres;
    }

    private static <E extends Enum<E>> Set<String> conocidos(Class<E> tipo, E sentinela) {
        Set<String> nombres = new LinkedHashSet<>();
        for (E valor : tipo.getEnumConstants()) if (valor != sentinela) nombres.add(valor.name());
        return nombres;
    }

    @Test
    @DisplayName("socket holds every socket SocketDeNombre and the cooler reader can emit, Xeon E5 v3/v4 included")
    void socket() {
        Set<String> deCooler = new LinkedHashSet<>();
        for (String token : List.of("am3", "am4", "am5", "lga1700", "lga1851", "lga1200", "lga1151", "115x")) {
            deCooler.addAll(TechSpecsParser.parse("Cooler " + token, "Cooler").socketsSoportados());
        }

        assertThat(sembrados("socket")).containsAll(SocketDeNombre.vocabulario()).containsAll(deCooler);
        assertThat(SocketDeNombre.vocabulario()).contains("LGA2011-3");
    }

    @Test
    @DisplayName("ddr holds every generation the RAM and motherboard readers emit, DDR2 included")
    void ddr() {
        Set<String> ram = emitidos("RAM", conDigito("Memoria RAM Kimota DDR%d 2GB 800MHz"), TechSpecs::ddr);
        Set<String> mother = emitidos("Motherboard", conDigito("Mother B650 DDR%d ATX"), TechSpecs::ddr);

        assertThat(ram).contains("DDR2", "DDR5");
        assertThat(sembrados("ddr")).containsAll(ram).containsAll(mother);
    }

    @Test
    @DisplayName("form_factor holds every size the motherboard and case readers emit")
    void formFactor() {
        List<String> tamanios = List.of("itx", "matx", "m atx", "micro atx", "eatx", "e atx", "atx");
        Set<String> mother = emitidos("Motherboard", tamanios.stream().map(t -> "Mother " + t).toList(), TechSpecs::formFactor);
        Set<String> gabinete = emitidos("Gabinete", tamanios.stream().map(t -> "Gabinete " + t).toList(), TechSpecs::formFactor);

        assertThat(gabinete).hasSize(4);
        assertThat(sembrados("form_factor")).containsAll(mother).containsAll(gabinete);
    }

    @Test
    @DisplayName("marca_chip holds every brand the CPU, GPU, mini PC and motherboard readers emit")
    void marcaChip() {
        Set<String> emitidas = new LinkedHashSet<>();
        for (String categoria : List.of("CPU", "GPU", "Mini PC")) {
            emitidas.addAll(emitidos(categoria, List.of("intel core i5", "amd ryzen 5", "nvidia geforce rtx", "radeon rx",
                    "intel arc", "celeron", "athlon"), TechSpecs::marcaChip));
        }
        emitidas.addAll(emitidos("Motherboard", List.of("Mother AM5", "Mother LGA1700"), TechSpecs::marcaChip));

        assertThat(emitidas).containsExactlyInAnyOrder("INTEL", "AMD", "NVIDIA");
        assertThat(sembrados("marca_chip")).containsAll(emitidas);
    }

    @Test
    @DisplayName("tipo_memoria holds DIMM and SODIMM")
    void tipoMemoria() {
        Set<String> emitidos = emitidos("RAM", List.of("Memoria RAM 8GB", "Memoria RAM SODIMM 8GB"), TechSpecs::tipoMemoria);

        assertThat(emitidos).containsExactlyInAnyOrder("DIMM", "SODIMM");
        assertThat(sembrados("tipo_memoria")).containsAll(emitidos);
    }

    @Test
    @DisplayName("every known value of each enum-backed lookup is seeded under its own name")
    void enumerados() {
        assertThat(sembrados("certificacion")).containsExactlyInAnyOrderElementsOf(conocidos(Certificacion.class, Certificacion.NINGUNA));
        assertThat(sembrados("tamanio_gabinete")).containsExactlyInAnyOrderElementsOf(conocidos(TamanioGabinete.class, TamanioGabinete.DESCONOCIDO));
        assertThat(sembrados("tipo_cooler")).containsExactlyInAnyOrderElementsOf(conocidos(TipoCooler.class, TipoCooler.DESCONOCIDO));
        assertThat(sembrados("clase_disipador")).containsExactlyInAnyOrderElementsOf(conocidos(ClaseDisipador.class, ClaseDisipador.DESCONOCIDA));
        assertThat(sembrados("tipo_almacenamiento")).containsExactlyInAnyOrderElementsOf(conocidos(TipoAlmacenamiento.class, TipoAlmacenamiento.DESCONOCIDO));
    }

    @Test
    @DisplayName("gama holds the name every known Gama maps to")
    void gama() {
        List<String> nombres = Arrays.stream(Gama.values()).filter(Gama::esConocida).map(GamaMapeo::nombreDeGama).toList();

        assertThat(sembrados("gama")).containsAll(nombres);
    }

    @Test
    @DisplayName("chipset_tier holds the three tiers a motherboard chipset can map to")
    void chipsetTier() {
        assertThat(sembrados("chipset_tier")).containsExactlyInAnyOrder("X_Z", "B", "A_H");
        assertThat(Stream.of("x670", "z790", "b650", "a620", "h610", "b840")
                .map(c -> TechSpecsParser.parse("Mother " + c, "Motherboard").tierChipset()))
                .allMatch(tier -> tier >= 1 && tier <= 3);
    }
}
