package ar.scraper.db.migration;

import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.db.support.PostgresTestBase;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Base de datos")
@Feature("Categorías partidas")
@DisplayName("V161 — the six split categories are seeded with rubro and chips, and the documented rollback puts every row back")
class V161CategoriasPartidasTest extends PostgresTestBase {

    private static final String URL = "https://v161.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    private static String texto(Statement st, String sql) throws Exception {
        List<String> filas = columna(st, sql);
        return filas.isEmpty() ? null : filas.get(0);
    }

    @Test
    @DisplayName("every destination has its categoria row and the rubro the classification tables expect")
    void categoriasYRubro() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            for (String destino : CategoriasPartidas.destinos()) {
                assertThat(texto(st, "SELECT nombre FROM categoria WHERE nombre = '" + destino + "'")).as(destino).isEqualTo(destino);
            }
            assertThat(texto(st, "SELECT indice FROM categoria WHERE nombre = 'Soporte TV'")).isEqualTo("USD_OFICIAL");
            assertThat(texto(st, "SELECT indice FROM categoria WHERE nombre = 'Accesorio de Celular'")).isNull();
            assertThat(texto(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Accesorio de Celular' AND sub_categoria = ''")).isEqualTo("celulares");
            assertThat(texto(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Soporte TV' AND sub_categoria = ''")).isEqualTo("electrodomesticos");
            assertThat(texto(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Repuesto de Electrodoméstico' AND sub_categoria = ''")).isEqualTo("electrodomesticos");
            assertThat(texto(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Insumo de Impresión' AND sub_categoria = ''")).isEqualTo("tecnologia");
            assertThat(texto(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Pasta Térmica' AND sub_categoria = ''")).isEqualTo("tecnologia");
            assertThat(texto(st, "SELECT rubro FROM categoria_rubro WHERE categoria = 'Correa de Reloj' AND sub_categoria = ''")).isEqualTo("tecnologia");
        }
    }

    @Test
    @DisplayName("the accessory chips moved: Celular keeps Smartphone, Accesorio de Celular and Insumo de Impresión carry the rest, Reloj and Cooler lose theirs")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Celular' ORDER BY orden"))
                    .containsExactly("Smartphone");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Accesorio de Celular' ORDER BY orden"))
                    .containsExactly("Funda", "Protector", "Cargador", "Batería Externa", "Cable", "Soporte", "Repuesto");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Insumo de Impresión' ORDER BY orden"))
                    .containsExactly("tinta", "toner", "filamento");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Impresión' ORDER BY orden"))
                    .containsExactly("impresora", "impresora 3d");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Reloj' AND sub_categoria = 'malla'")).isEmpty();
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cooler' AND sub_categoria = 'pasta'")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback returns each split row to its parent (restoring malla, pasta, Accesorio y Repuesto, Soporte), restores the chips and removes the six categories")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                insertar(st, "cel", "Accesorio de Celular", "Funda", "celulares");
                insertar(st, "ins", "Insumo de Impresión", "tinta", "tecnologia");
                insertar(st, "cor", "Correa de Reloj", null, "tecnologia");
                insertar(st, "pas", "Pasta Térmica", null, "tecnologia");
                insertar(st, "rep", "Repuesto de Electrodoméstico", null, "electrodomesticos");
                insertar(st, "sop", "Soporte TV", null, "electrodomesticos");
                insertar(st, "tel", "Celular", "Smartphone", "celulares");

                st.execute(DocumentedRollback.sqlFor("V161"));

                assertThat(fila(st, "cel")).isEqualTo("Celular/Funda");
                assertThat(fila(st, "ins")).isEqualTo("Impresión/tinta");
                assertThat(fila(st, "cor")).isEqualTo("Reloj/malla");
                assertThat(fila(st, "pas")).isEqualTo("Cooler/pasta");
                assertThat(fila(st, "rep")).isEqualTo("Pequeño Electrodoméstico/Accesorio y Repuesto");
                assertThat(fila(st, "sop")).isEqualTo("TV y Audio/Soporte");
                assertThat(fila(st, "tel")).isEqualTo("Celular/Smartphone");
                assertThat(columna(st, "SELECT nombre FROM categoria WHERE nombre IN ('Accesorio de Celular', 'Insumo de Impresión', "
                        + "'Correa de Reloj', 'Pasta Térmica', 'Repuesto de Electrodoméstico', 'Soporte TV')")).isEmpty();
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Celular' ORDER BY orden"))
                        .containsExactly("Smartphone", "Funda", "Protector", "Cargador", "Batería Externa", "Cable", "Soporte", "Repuesto");
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Impresión' ORDER BY orden"))
                        .containsExactly("impresora", "impresora 3d", "filamento", "tinta", "toner");
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Reloj' AND sub_categoria = 'malla'"))
                        .containsExactly("malla");
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cooler' AND sub_categoria = 'pasta'"))
                        .containsExactly("pasta");
            } finally {
                c.rollback();
            }
        }
    }

    private static void insertar(Statement st, String id, String categoria, String sub, String rubro) throws Exception {
        st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('"
                + URL + id + "', 'Easy', 'Producto de prueba', 1000, '" + rubro + "', '" + categoria + "', "
                + (sub == null ? "NULL" : "'" + sub + "'") + ")");
    }

    private static String fila(Statement st, String id) throws Exception {
        return texto(st, "SELECT categoria || '/' || coalesce(sub_categoria, '') FROM productos WHERE url = '" + URL + id + "'");
    }
}
