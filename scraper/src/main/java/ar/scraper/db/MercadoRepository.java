package ar.scraper.db;

import ar.scraper.mercado.ActivosDeRubro;
import ar.scraper.mercado.GrupoDescuento;
import ar.scraper.mercado.GrupoMovimiento;
import ar.scraper.mercado.GrupoSemana;
import ar.scraper.mercado.MercadoPort;
import ar.scraper.mercado.Percentiles;
import ar.scraper.mercado.PrecioDeCategoria;
import ar.scraper.mercado.Rango;
import ar.scraper.mercado.Semana;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
class MercadoRepository implements MercadoPort {

    private static final String RUBRO = "COALESCE(NULLIF(rubro, ''), 'indumentaria')";
    private static final String CATEGORIA = "COALESCE(NULLIF(categoria, ''), 'Otros')";
    private static final String VIVOS = "activo IS NOT FALSE AND precio > 0";

    private static final String MOVIMIENTO = """
            WITH a AS MATERIALIZED (
                SELECT url, %2$s categoria, %1$s rubro, sitio, precio FROM productos WHERE %3$s),
            o AS MATERIALIZED (
                SELECT DISTINCT ON (h.url) h.url, h.precio p0 FROM precio_historico h
                WHERE h.fecha <= ?::date - ?::int ORDER BY h.url, h.fecha DESC),
            mv AS MATERIALIZED (
                SELECT a.*, a.precio / o.p0 - 1 r FROM a JOIN o USING (url)
                WHERE o.p0 > 0 AND a.precio / o.p0 BETWEEN 0.2 AND 5)
            SELECT rubro, categoria, count(*) n, count(DISTINCT sitio) tiendas,
                   100.0 * avg((r > 0.005)::int) sube, 100.0 * avg((r < -0.005)::int) baja,
                   100 * (exp(avg(ln(1 + r))) - 1) cambio,
                   100 * percentile_cont(0.5) WITHIN GROUP (ORDER BY r) FILTER (WHERE r > 0.005) tipica_suba,
                   100 * percentile_cont(0.5) WITHIN GROUP (ORDER BY r) FILTER (WHERE r < -0.005) tipica_baja
            FROM mv GROUP BY GROUPING SETS ((), (rubro), (categoria), (rubro, categoria))
            """.formatted(RUBRO, CATEGORIA, VIVOS);

    private static final String SEMANAS = """
            WITH hoy AS (SELECT ?::date f),
            puntos AS (SELECT j, hoy.f - 7 * j d FROM hoy, generate_series(0, 8) j),
            iv AS (
                SELECT h.url, %s rubro, h.precio, h.fecha desde,
                       lead(h.fecha) OVER (PARTITION BY h.url ORDER BY h.fecha) hasta
                FROM precio_historico h
                JOIN productos pr ON pr.url = h.url AND pr.activo IS NOT FALSE AND pr.precio > 0, hoy
                WHERE h.fecha <= hoy.f),
            pv AS (
                SELECT iv.url, iv.rubro, p.j, iv.precio FROM iv
                JOIN puntos p ON p.d >= iv.desde AND (iv.hasta IS NULL OR p.d < iv.hasta)),
            pivote AS (
                SELECT url, rubro,
                       max(precio) FILTER (WHERE j = 0) p0, max(precio) FILTER (WHERE j = 1) p1,
                       max(precio) FILTER (WHERE j = 2) p2, max(precio) FILTER (WHERE j = 3) p3,
                       max(precio) FILTER (WHERE j = 4) p4, max(precio) FILTER (WHERE j = 5) p5,
                       max(precio) FILTER (WHERE j = 6) p6, max(precio) FILTER (WHERE j = 7) p7,
                       max(precio) FILTER (WHERE j = 8) p8
                FROM pv GROUP BY url, rubro),
            semanas AS (
                SELECT s.k, pivote.rubro, s.nuevo / s.viejo - 1 r FROM pivote,
                LATERAL (VALUES (0, p0, p1), (1, p1, p2), (2, p2, p3), (3, p3, p4),
                                (4, p4, p5), (5, p5, p6), (6, p6, p7), (7, p7, p8)) s(k, nuevo, viejo)
                WHERE s.viejo > 0 AND s.nuevo > 0 AND s.nuevo / s.viejo BETWEEN 0.2 AND 5)
            SELECT k, rubro, (SELECT f FROM hoy) - 7 * k fin, count(*) n,
                   100.0 * avg((r > 0.005)::int) sube, 100.0 * avg((r < -0.005)::int) baja
            FROM semanas GROUP BY GROUPING SETS ((k), (k, rubro)) ORDER BY k DESC
            """.formatted(RUBRO);

    private static final String RANGOS = """
            SELECT categoria, rubro, count(*) n, count(DISTINCT sitio) tiendas,
                   percentile_cont(ARRAY[0.1, 0.25, 0.5, 0.75, 0.9]) WITHIN GROUP (ORDER BY precio) p
            FROM (SELECT %2$s categoria, %1$s rubro, sitio, precio FROM productos WHERE %3$s) a
            WHERE categoria <> 'Otros'
            GROUP BY GROUPING SETS ((categoria), (rubro, categoria))
            HAVING count(*) >= 100
            ORDER BY count(*) DESC, categoria, rubro
            """.formatted(RUBRO, CATEGORIA, VIVOS);

    private static final String DESCUENTOS = """
            WITH b AS (
                SELECT url, bool_or(badge = 'verified_deal') confirmado, bool_or(badge = 'fake_discount') dudoso,
                       bool_or(badge = 'all_time_low') minimo
                FROM producto_badge WHERE badge IN ('verified_deal', 'fake_discount', 'all_time_low') GROUP BY url),
            a AS (
                SELECT p.sitio, %1$s rubro, (p.precio_orig > p.precio * 1.005) tachado,
                       COALESCE(b.confirmado, false) confirmado, COALESCE(b.dudoso, false) dudoso,
                       COALESCE(b.minimo, false) minimo
                FROM productos p LEFT JOIN b USING (url) WHERE p.%2$s)
            SELECT rubro, sitio,
                   count(*) FILTER (WHERE tachado) tachados,
                   count(*) FILTER (WHERE tachado AND confirmado) confirmados,
                   count(*) FILTER (WHERE tachado AND dudoso AND NOT confirmado) dudosos,
                   count(*) FILTER (WHERE minimo) minimos
            FROM a GROUP BY GROUPING SETS ((), (rubro), (sitio), (rubro, sitio))
            """.formatted(RUBRO, VIVOS);

    private static final String PRECIO = """
            SELECT count(*) n, count(DISTINCT sitio) tiendas,
                   100.0 * count(*) FILTER (WHERE precio > ?) / NULLIF(count(*), 0) mas_caros,
                   percentile_cont(ARRAY[0.1, 0.25, 0.5, 0.75, 0.9]) WITHIN GROUP (ORDER BY precio) p
            FROM productos WHERE %s AND categoria = ?
            """.formatted(VIVOS);

    private final JdbcTemplate jdbc;

    MercadoRepository(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public Optional<LocalDate> primeraFechaDePrecios() {
        return fecha("SELECT min(fecha) FROM precio_historico");
    }

    @Override
    public Optional<LocalDate> ultimaFechaDePrecios() {
        return fecha("SELECT max(fecha) FROM precio_historico");
    }

    @Override
    public List<GrupoMovimiento> movimiento(LocalDate hoy, int dias) {
        return jdbc.query(MOVIMIENTO, (rs, i) -> new GrupoMovimiento(
                rs.getString("rubro"), rs.getString("categoria"), rs.getInt("n"), rs.getInt("tiendas"),
                rs.getDouble("sube"), rs.getDouble("baja"), rs.getDouble("cambio"),
                decimal(rs, "tipica_suba"), decimal(rs, "tipica_baja")), hoy, dias);
    }

    @Override
    public List<GrupoSemana> semanas(LocalDate hoy) {
        return jdbc.query(SEMANAS, (rs, i) -> new GrupoSemana(rs.getString("rubro"), new Semana(
                rs.getObject("fin", LocalDate.class), rs.getInt("n"), rs.getDouble("sube"), rs.getDouble("baja"))), hoy);
    }

    @Override
    public List<ActivosDeRubro> activosPorRubro() {
        return jdbc.query("SELECT %s rubro, count(*) n FROM productos WHERE %s GROUP BY 1".formatted(RUBRO, VIVOS),
                (rs, i) -> new ActivosDeRubro(rs.getString("rubro"), rs.getInt("n")));
    }

    @Override
    public List<Rango> rangos() {
        return jdbc.query(RANGOS, (rs, i) -> new Rango(
                rs.getString("categoria"), rs.getString("rubro"), rs.getInt("n"), rs.getInt("tiendas"),
                percentiles(rs.getArray("p"))));
    }

    @Override
    public List<GrupoDescuento> descuentos() {
        return jdbc.query(DESCUENTOS, (rs, i) -> new GrupoDescuento(
                rs.getString("rubro"), rs.getString("sitio"), rs.getInt("tachados"), rs.getInt("confirmados"),
                rs.getInt("dudosos"), rs.getInt("minimos")));
    }

    @Override
    public Optional<PrecioDeCategoria> precioDeCategoria(String categoria, double precio) {
        return Optional.ofNullable(jdbc.queryForObject(PRECIO, (rs, i) -> rs.getInt("n") == 0 ? null
                : new PrecioDeCategoria(categoria, rs.getInt("n"), rs.getInt("tiendas"), rs.getDouble("mas_caros"),
                        percentiles(rs.getArray("p"))), precio, categoria));
    }

    private Optional<LocalDate> fecha(String sql) {
        return Optional.ofNullable(jdbc.queryForObject(sql, LocalDate.class));
    }

    private static Double decimal(ResultSet rs, String columna) throws SQLException {
        return rs.getObject(columna, Double.class);
    }

    private static Percentiles percentiles(Array arreglo) throws SQLException {
        Object[] p = (Object[]) arreglo.getArray();
        return new Percentiles(((Number) p[0]).doubleValue(), ((Number) p[1]).doubleValue(),
                ((Number) p[2]).doubleValue(), ((Number) p[3]).doubleValue(), ((Number) p[4]).doubleValue());
    }
}
