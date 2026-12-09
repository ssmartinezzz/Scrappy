package ar.scraper.db.migration;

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
@Feature("Subcategorías de electro y tecnología")
@DisplayName("V167 — Aspiradora, Ventilador and Aire Acondicionado get their sub vocabulary and chips, Cámara and Cable get theirs appended, and the documented rollback empties what it seeded")
class V167SubcategoriaElectroTecnologiaTest extends PostgresTestBase {

    private static final String URL = "https://v167.test/";

    private static List<String> columna(Statement st, String sql) throws Exception {
        List<String> filas = new ArrayList<>();
        try (ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    @DisplayName("new categorias carry their chips in order and the extended ones append after the chips they already had")
    void chips() throws Exception {
        try (Connection c = dataSource().getConnection(); Statement st = c.createStatement()) {
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Aire Acondicionado' ORDER BY orden"))
                    .containsExactly("Split", "Ventana", "Portátil");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria = 'Aspiradora'")).containsExactly("6");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria = 'Ventilador'")).containsExactly("6");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Monitor' ORDER BY orden")).containsExactly("4k", "curvo", "gaming");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria = 'Gabinete'")).containsExactly("5");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cámara' ORDER BY orden"))
                    .containsExactly("exterior", "interior", "wifi", "Seguridad", "Acción y 360", "Digital y Fotográfica", "Instantánea");
            assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cable' ORDER BY orden").subList(3, 7))
                    .containsExactly("audio", "Tipo C y Lightning", "Cable de Red", "Interno de PC");
            assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Organización', 'Libro')")).containsExactly("0");
            assertThat(columna(st, "SELECT categoria FROM sub_categoria_chip k WHERE NOT EXISTS (SELECT 1 FROM sub_categoria s WHERE s.nombre = k.sub_categoria)")).isEmpty();
        }
    }

    @Test
    @DisplayName("the rollback clears the subs and chips it seeded and leaves the subs and chips the extended categorias already had")
    void rollback() throws Exception {
        try (Connection c = dataSource().getConnection()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "asp', 'Oncity', "
                        + "'Aspiradora Robot Smartlife', 1000, 'electrodomesticos', 'Aspiradora', 'Robot')");
                st.executeUpdate("INSERT INTO productos (url, sitio, nombre, precio, rubro, categoria, sub_categoria) VALUES ('" + URL + "mon', 'Hadriatica', "
                        + "'Monitor Gamer 27 Curvo', 1000, 'tecnologia', 'Monitor', 'curvo')");

                st.execute(DocumentedRollback.sqlFor("V167"));

                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "asp'")).containsExactly("NULL");
                assertThat(columna(st, "SELECT coalesce(sub_categoria, 'NULL') FROM productos WHERE url = '" + URL + "mon'")).containsExactly("curvo");
                assertThat(columna(st, "SELECT count(*) FROM sub_categoria_chip WHERE categoria IN ('Aspiradora', 'Ventilador', 'Aire Acondicionado')")).containsExactly("0");
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Monitor' ORDER BY orden")).containsExactly("4k", "curvo", "gaming");
                assertThat(columna(st, "SELECT sub_categoria FROM sub_categoria_chip WHERE categoria = 'Cable' ORDER BY orden")).containsExactly("poder", "usb", "video");
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('Vertical e Inalámbrica', 'Split', 'Robot')")).isEmpty();
                assertThat(columna(st, "SELECT nombre FROM sub_categoria WHERE nombre IN ('2k', 'full hd', 'hd', 'Cable de Red') ORDER BY nombre")).containsExactly("2k", "Cable de Red", "full hd", "hd");
            } finally {
                c.rollback();
            }
        }
    }
}
