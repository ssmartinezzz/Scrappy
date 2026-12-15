package ar.scraper.db;

import ar.scraper.model.Product;
import ar.scraper.tipoproducto.RegistroDeResolutoresDeTipo;
import ar.scraper.tipoproducto.TipoProducto;
import ar.scraper.tipoproducto.TiposPort;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Array;
import java.sql.Connection;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

final class TiposSql {

    private static final String SQL_ASIGNAR = "UPDATE productos SET tipo_producto_id = "
            + "CASE WHEN ?::text IS NULL THEN NULL ELSE tipo_producto_asegurar(?, ?, ?, ?, ?) END "
            + "WHERE url = ?";

    private static final String SQL_FILAS = "SELECT p.url, p.sitio, p.nombre, p.categoria, p.sub_categoria, p.rubro, p.marca, p.genero, "
            + "p.cantidad_unidades, "
            + "t.categoria || '/' || t.clave AS identidad "
            + "FROM productos p LEFT JOIN tipo_producto t ON t.id = p.tipo_producto_id ";

    private TiposSql() {
    }

    static int asignar(JdbcTemplate jdbc, List<TiposPort.Asignacion> asignaciones) {
        if (asignaciones.isEmpty()) return 0;
        int[][] conteos = jdbc.batchUpdate(SQL_ASIGNAR, asignaciones, asignaciones.size(), (ps, a) -> {
            Optional<TipoProducto> tipo = a.tipo();
            ps.setString(1, tipo.map(TipoProducto::clave).orElse(null));
            if (tipo.isPresent()) {
                ps.setString(2, tipo.get().categoria());
                ps.setString(3, tipo.get().marca());
                ps.setString(4, tipo.get().modelo());
                ps.setString(5, tipo.get().clave());
                ps.setString(6, tipo.get().etiqueta());
            } else {
                for (int i = 2; i <= 6; i++) ps.setNull(i, Types.VARCHAR);
            }
            ps.setString(7, a.url());
        });
        int escritas = 0;
        for (int[] lote : conteos) {
            for (int n : lote) {
                if (n > 0 || n == java.sql.Statement.SUCCESS_NO_INFO) escritas++;
            }
        }
        return escritas;
    }

    static List<TiposPort.FilaDeTipo> filasPorRevisar(JdbcTemplate jdbc, java.util.Set<String> categorias,
                                                      String despuesDeUrl, int limite) {
        List<TiposPort.FilaDeTipo> filas = new ArrayList<>();
        jdbc.query(SQL_FILAS + "WHERE p.url > ? AND (p.categoria = ANY (?) OR p.tipo_producto_id IS NOT NULL) "
                        + "ORDER BY p.url LIMIT ?",
                ps -> {
                    ps.setString(1, despuesDeUrl);
                    ps.setArray(2, texto(ps.getConnection(), categorias));
                    ps.setInt(3, limite);
                },
                rs -> {
                    filas.add(new TiposPort.FilaDeTipo(producto(rs), rs.getString("identidad")));
                });
        return filas;
    }

    static void reponerDe(JdbcTemplate jdbc, RegistroDeResolutoresDeTipo registro, Collection<String> urls) {
        if (urls.isEmpty()) return;
        List<TiposPort.FilaDeTipo> filas = new ArrayList<>();
        jdbc.query(SQL_FILAS + "WHERE p.url = ANY (?)",
                ps -> ps.setArray(1, texto(ps.getConnection(), urls)),
                rs -> {
                    filas.add(new TiposPort.FilaDeTipo(producto(rs), rs.getString("identidad")));
                });
        List<TiposPort.Asignacion> cambios = new ArrayList<>();
        for (TiposPort.FilaDeTipo f : filas) {
            Optional<TipoProducto> tipo = registro.resolver(f.producto());
            if (!java.util.Objects.equals(f.claveActual(), tipo.map(TipoProducto::identidad).orElse(null))) {
                cambios.add(new TiposPort.Asignacion(f.producto().url(), tipo));
            }
        }
        asignar(jdbc, cambios);
    }

    private static Product producto(java.sql.ResultSet rs) throws java.sql.SQLException {
        return Product.builder()
                .sitio(rs.getString("sitio"))
                .nombre(rs.getString("nombre"))
                .url(rs.getString("url"))
                .categoria(rs.getString("categoria"))
                .rubro(rs.getString("rubro"))
                .subCategoria(StringUtils.defaultString(rs.getString("sub_categoria")))
                .marca(StringUtils.defaultString(rs.getString("marca")))
                .genero(StringUtils.defaultString(rs.getString("genero")))
                .cantidadUnidades(rs.getInt("cantidad_unidades"))
                .build();
    }

    private static Array texto(Connection c, Collection<String> valores) throws java.sql.SQLException {
        return c.createArrayOf("text", valores.toArray());
    }
}
