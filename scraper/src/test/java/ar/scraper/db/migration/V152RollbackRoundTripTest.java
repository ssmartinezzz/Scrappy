package ar.scraper.db.migration;

import ar.scraper.db.support.PostgresTestBase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("V152 migration — the documented rollback rebuilds producto_tech_specs from the family tables")
class V152RollbackRoundTripTest extends PostgresTestBase {

    private static final String[] TABLAS_DE_V152 = {
            "producto_attr_cpu", "producto_attr_motherboard", "producto_attr_ram", "producto_attr_gpu",
            "producto_attr_fuente", "producto_attr_gabinete", "producto_attr_cooler",
            "producto_attr_cooler_socket", "producto_attr_almacenamiento", "producto_attr_minipc",
            "clase_disipador"
    };

    @Test
    @DisplayName("the family tables and clase_disipador are gone and producto_tech_specs is back with its V37 shape")
    void rollbackRestauraLaTablaAncha() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);

                st.execute(DocumentedRollback.sqlFor("V152"));

                for (String tabla : TABLAS_DE_V152) {
                    assertThat(existeTabla(st, tabla)).as(tabla + " should be dropped").isFalse();
                }
                assertThat(existeTabla(st, "producto_tech_specs")).isTrue();
                for (String columna : List.of("socket_id", "ddr_id", "form_factor_id", "tipo_memoria_id",
                        "certificacion_id", "gama_id", "tipo_almacenamiento_id", "watts", "capacidad_gb",
                        "velocidad_mhz", "marca_chip_id", "chipset_tier_id", "tipo_cooler_id", "generacion",
                        "modulos", "wifi", "tamanio_gabinete_id", "radiador_mm")) {
                    assertThat(existeColumna(st, "producto_tech_specs", columna)).as(columna).isTrue();
                }
                assertThat(existeConstraint(st, "chk_producto_tech_specs_enteros_positivos")).isTrue();
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the rows come back with the columns the old table persisted, and a socket V35 never had becomes NULL")
    void rollbackConservaLosDatosQueLaTablaViejaPersistia() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);

                st.execute(DocumentedRollback.sqlFor("V152"));

                assertThat(valor(st, "SELECT s.nombre || '/' || g.nombre || '/' || t.generacion FROM producto_tech_specs t "
                        + "JOIN socket s ON s.id = t.socket_id JOIN gama g ON g.id = t.gama_id "
                        + "WHERE t.url = 'https://v152-rollback.test/cpu'")).isEqualTo("AM5/ALTA/9");
                assertThat(valor(st, "SELECT watts || '/' || c.nombre FROM producto_tech_specs t "
                        + "JOIN certificacion c ON c.id = t.certificacion_id "
                        + "WHERE t.url = 'https://v152-rollback.test/fuente'")).isEqualTo("750/GOLD");
                assertThat(valor(st, "SELECT wifi::text FROM producto_tech_specs "
                        + "WHERE url = 'https://v152-rollback.test/mother'")).isEqualTo("false");
                assertThat(valor(st, "SELECT coalesce(socket_id::text, 'NULL') FROM producto_tech_specs "
                        + "WHERE url = 'https://v152-rollback.test/mother'"))
                        .as("LGA1200 did not exist before V152").isEqualTo("NULL");
                assertThat(valor(st, "SELECT (wifi IS NULL)::text FROM producto_tech_specs "
                        + "WHERE url = 'https://v152-rollback.test/cpu'"))
                        .as("only a motherboard row affirms wifi").isEqualTo("true");
                assertThat(valor(st, "SELECT count(*) FROM producto_tech_specs")).isEqualTo("4");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("socket goes back to its four values")
    void rollbackRestauraElDominioDeSocket() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                sembrar(st);

                st.execute(DocumentedRollback.sqlFor("V152"));

                List<String> nombres = new ArrayList<>();
                try (ResultSet rs = st.executeQuery("SELECT nombre FROM socket ORDER BY nombre")) {
                    while (rs.next()) nombres.add(rs.getString(1));
                }
                assertThat(nombres).containsExactly("AM4", "AM5", "LGA1700", "LGA1851");
            } finally {
                c.rollback();
            }
        }
    }

    @Test
    @DisplayName("the block builds the old table before dropping the new ones, and never CASCADEs")
    void rollbackOrdenaLosPasos() {
        String sql = DocumentedRollback.sqlFor("V152");

        int crea = sql.indexOf("CREATE TABLE producto_tech_specs");
        int primeraBaja = sql.indexOf("DROP TABLE producto_attr_");
        int hijaAntesQuePadre = sql.indexOf("DROP TABLE producto_attr_cooler_socket;");
        int padre = sql.indexOf("DROP TABLE producto_attr_cooler;");
        int borraSockets = sql.indexOf("DELETE FROM socket");
        int restauraCheck = sql.lastIndexOf("ADD CONSTRAINT chk_socket_nombre_domain");

        assertThat(crea).isNotNegative();
        assertThat(primeraBaja).as("the data is copied out before the family tables go").isGreaterThan(crea);
        assertThat(hijaAntesQuePadre).isLessThan(padre);
        assertThat(borraSockets).as("the extra sockets are deleted after the tables that referenced them")
                .isGreaterThan(padre);
        assertThat(restauraCheck).isGreaterThan(borraSockets);
        assertThat(sql).doesNotContainPattern("(?m)^(DROP|TRUNCATE).*CASCADE");
    }

    private void sembrar(Statement st) throws Exception {
        st.execute("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
        for (String[] p : new String[][] {
                {"cpu", "CPU"}, {"mother", "Motherboard"}, {"fuente", "Fuente"}, {"cooler", "Cooler"}}) {
            st.execute("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria) VALUES "
                    + "('https://v152-rollback.test/" + p[0] + "', 'Sitio', 'Producto', 1000, 'tecnologia', '" + p[1] + "')");
        }
        st.execute("INSERT INTO producto_attr_cpu (url, socket_id, gama_id, generacion, nivel, modelo, rendimiento) "
                + "SELECT 'https://v152-rollback.test/cpu', s.id, g.id, 9, 7, 'ryzen 7 9700x', 1200 "
                + "FROM socket s, gama g WHERE s.nombre = 'AM5' AND g.nombre = 'ALTA'");
        st.execute("INSERT INTO producto_attr_motherboard (url, socket_id, wifi) "
                + "SELECT 'https://v152-rollback.test/mother', s.id, false FROM socket s WHERE s.nombre = 'LGA1200'");
        st.execute("INSERT INTO producto_attr_fuente (url, watts, certificacion_id) "
                + "SELECT 'https://v152-rollback.test/fuente', 750, c.id FROM certificacion c WHERE c.nombre = 'GOLD'");
        st.execute("INSERT INTO producto_attr_cooler (url, tipo_cooler_id, heatpipes) "
                + "SELECT 'https://v152-rollback.test/cooler', t.id, 6 FROM tipo_cooler t WHERE t.nombre = 'AIRE'");
        st.execute("INSERT INTO producto_attr_cooler_socket (url, socket_id) "
                + "SELECT 'https://v152-rollback.test/cooler', s.id FROM socket s WHERE s.nombre IN ('AM3', 'AM4')");
    }

    private static String valor(Statement st, String sql) throws Exception {
        try (ResultSet rs = st.executeQuery(sql)) {
            assertThat(rs.next()).as(sql).isTrue();
            return rs.getString(1);
        }
    }

    private static boolean existeTabla(Statement st, String tabla) throws Exception {
        return Integer.parseInt(valor(st, """
                SELECT count(*) FROM information_schema.tables
                WHERE table_schema = 'public' AND table_name = '%s'
                """.formatted(tabla))) > 0;
    }

    private static boolean existeColumna(Statement st, String tabla, String columna) throws Exception {
        return Integer.parseInt(valor(st, """
                SELECT count(*) FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = '%s' AND column_name = '%s'
                """.formatted(tabla, columna))) > 0;
    }

    private static boolean existeConstraint(Statement st, String nombre) throws Exception {
        return Integer.parseInt(valor(st, """
                SELECT count(*) FROM information_schema.table_constraints
                WHERE constraint_schema = 'public' AND constraint_name = '%s'
                """.formatted(nombre))) > 0;
    }
}
