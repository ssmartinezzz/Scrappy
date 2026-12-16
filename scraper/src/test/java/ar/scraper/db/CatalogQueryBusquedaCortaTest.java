package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Catalog search")
@Story("A term too short for a trigram never goes through the trigram index")
@DisplayName("CatalogQueryRepository — q predicate vs the V53 trigram indexes")
class CatalogQueryBusquedaCortaTest extends PostgresTestBase {

    @Test
    @DisplayName("a 1–2 character term is not answered by the trigram indexes, even as a generic plan")
    void unTerminoCortoNoUsaElIndice() throws Exception {
        assertThat(planGenerico("ab")).doesNotContain("_trgm");
        assertThat(planGenerico("x")).doesNotContain("_trgm");
        assertThat(planGenerico("8")).doesNotContain("_trgm");
        assertThat(planGenerico("1 l")).doesNotContain("_trgm");
        assertThat(planGenerico("16 oz")).doesNotContain("_trgm");
        assertThat(planGenerico("%%%")).doesNotContain("_trgm");
    }

    @Test
    @DisplayName("a term of 3+ characters is answered by both trigram indexes")
    void unTerminoLargoUsaLosIndices() throws Exception {
        assertThat(planGenerico("monky"))
                .contains("idx_productos_nombre_trgm")
                .contains("idx_productos_marca_trgm");
    }

    @Test
    @DisplayName("a quantity is answered by the index, and a short word next to a long one does not prevent it")
    void unaCantidadUsaElIndice() throws Exception {
        assertThat(planGenerico("1tb")).contains("idx_productos_nombre_trgm");
        assertThat(planGenerico("1 tb")).contains("idx_productos_nombre_trgm");
        assertThat(planGenerico("heladera lg")).contains("idx_productos_nombre_trgm");
    }

    private String planGenerico(String q) throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("SET LOCAL enable_seqscan = off");
                st.execute("SET LOCAL plan_cache_mode = force_generic_plan");
                BusquedaSql busqueda = BusquedaSql.de(q);
                String sql = "EXPLAIN SELECT count(*) FROM productos p WHERE "
                        + busqueda.condicion();
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    int i = 1;
                    for (Object param : busqueda.params()) {
                        ps.setObject(i++, param instanceof TextArray array
                                ? c.createArrayOf("text", array.valores().toArray()) : param);
                    }
                    StringBuilder plan = new StringBuilder();
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) plan.append(rs.getString(1)).append('\n');
                    }
                    return plan.toString();
                }
            } finally {
                c.rollback();
            }
        }
    }
}
