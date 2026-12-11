package ar.scraper.db;

import ar.scraper.catalog.GrupoStats;
import ar.scraper.db.support.PostgresTestBase;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("grupo_precio_stats")
@Story("V170 — the price group each product was scored against")
@DisplayName("grupo_precio_stats — save, upsert and bounded load by key")
class GrupoPrecioStatsRepositoryTest extends PostgresTestBase {

    private final ObjectMapper mapper = new ObjectMapper();
    private DatabaseService db;
    private CategoriaStatsRepository repo;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
        repo = new CategoriaStatsRepository(dataSource());
    }

    private ObjectNode grupos() {
        ObjectNode g = mapper.createObjectNode();
        ObjectNode a = g.putObject("remera|compresion|Hombre");
        a.put("etiqueta", "Remera · Compresión · Hombre");
        a.put("n", 25).put("mean", 52000).put("median", 51000).put("mode", 50000).put("std", 9000)
                .put("cv", 17.3).put("q1", 45000).put("q3", 58000).put("iqr", 13000).put("mad", 6000)
                .put("fence_low", 25500).put("fence_high", 77500);
        ObjectNode b = g.putObject("tech|celular|smartphone");
        b.put("etiqueta", "Celular · Smartphone");
        b.put("n", 12).put("median", 900000);
        return g;
    }

    @Test
    @DisplayName("the twelve stats and the label round-trip")
    void roundTrip() {
        db.categoriaStats().guardarGruposStats(grupos());

        Map<String, GrupoStats> cargado = repo.paraGrupos(List.of("remera|compresion|Hombre"));

        assertThat(cargado).containsOnlyKeys("remera|compresion|Hombre");
        GrupoStats r = cargado.get("remera|compresion|Hombre");
        assertThat(r.etiqueta()).isEqualTo("Remera · Compresión · Hombre");
        assertThat(r.n()).isEqualTo(25);
        assertThat(r.mean()).isEqualTo(52000);
        assertThat(r.median()).isEqualTo(51000);
        assertThat(r.mode()).isEqualTo(50000);
        assertThat(r.std()).isEqualTo(9000);
        assertThat(r.cv()).isEqualTo(17.3);
        assertThat(r.q1()).isEqualTo(45000);
        assertThat(r.q3()).isEqualTo(58000);
        assertThat(r.iqr()).isEqualTo(13000);
        assertThat(r.mad()).isEqualTo(6000);
        assertThat(r.fenceLow()).isEqualTo(25500);
        assertThat(r.fenceHigh()).isEqualTo(77500);
    }

    @Test
    @DisplayName("only the requested keys are loaded, and unknown keys are simply absent")
    void boundedLoad() {
        db.categoriaStats().guardarGruposStats(grupos());

        assertThat(repo.paraGrupos(List.of("tech|celular|smartphone", "no-existe")))
                .containsOnlyKeys("tech|celular|smartphone");
        assertThat(repo.paraGrupos(List.of())).isEmpty();
    }

    @Test
    @DisplayName("saving the same group again updates the row instead of duplicating it")
    void upsert() {
        db.categoriaStats().guardarGruposStats(grupos());
        ObjectNode otra = mapper.createObjectNode();
        otra.putObject("tech|celular|smartphone").put("etiqueta", "Celular · Smartphone").put("n", 30);

        db.categoriaStats().guardarGruposStats(otra);

        Map<String, GrupoStats> cargado = repo.paraGrupos(List.of("tech|celular|smartphone", "remera|compresion|Hombre"));
        assertThat(cargado).hasSize(2);
        assertThat(cargado.get("tech|celular|smartphone").n()).isEqualTo(30);
    }
}
