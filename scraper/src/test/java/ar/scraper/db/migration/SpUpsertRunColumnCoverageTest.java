package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Manual classification lock")
@Story("Every productos column is accounted for by a declared upsert bucket")
@DisplayName("sp_upsert_run — every productos column falls into exactly one bucket")
class SpUpsertRunColumnCoverageTest extends PostgresTestBase {

    private static final Set<String> OVERWRITTEN = Set.of(
            "sitio", "nombre", "precio", "precio_orig", "imagen_url",
            "ml_score", "ml_oferta", "ml_tendencia", "ml_segment", "ml_zscore",
            "gymrat", "cantidad_unidades", "activo", "touched_at");

    private static final Set<String> FILL_ONLY = Set.of(
            "fit", "estampado", "escote", "color_dominante",
            "en_stock", "visto_en_stock_at", "stock_chequeado_at");

    private static final Set<String> LOCKED = Set.of(
            "categoria", "sub_categoria", "marca", "genero", "rubro", "deporte");

    private static final Set<String> LOCKED_METADATA = Set.of(
            "bloqueado_por", "bloqueado_at");

    private static final Set<String> NEVER_IN_UPSERT = Set.of(
            "url", "created_at", "sitio_categoria_id");

    private static final Set<String> GENERADAS = Set.of("sitio_key", "producto_key");

    @Test
    void everyProductosColumnFallsIntoExactlyOneDeclaredBucket() throws Exception {
        List<String> columns = readProductosColumns();
        assertThat(columns).as("productos table has columns").isNotEmpty();

        List<Set<String>> buckets =
                List.of(OVERWRITTEN, FILL_ONLY, LOCKED, LOCKED_METADATA, NEVER_IN_UPSERT, GENERADAS);
        Set<String> allDeclared = new HashSet<>();
        for (Set<String> bucket : buckets) {
            for (String col : bucket) {
                assertThat(allDeclared.add(col))
                        .as("column '%s' declared in more than one bucket", col)
                        .isTrue();
            }
        }

        List<String> uncovered = new ArrayList<>();
        for (String column : columns) {
            if (!allDeclared.contains(column)) {
                uncovered.add(column);
            }
        }

        assertThat(uncovered)
                .as("every productos column must be classified into a bucket, or sp_upsert_run's "
                        + "treatment of it is undocumented")
                .isEmpty();
    }

    private List<String> readProductosColumns() throws Exception {
        List<String> columns = new ArrayList<>();
        try (Connection c = dataSource().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT column_name FROM information_schema.columns "
                             + "WHERE table_schema = 'public' AND table_name = 'productos' "
                             + "ORDER BY ordinal_position")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    columns.add(rs.getString(1));
                }
            }
        }
        return columns;
    }
}
