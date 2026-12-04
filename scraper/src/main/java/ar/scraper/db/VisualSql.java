package ar.scraper.db;

import ar.scraper.model.Product;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class VisualSql {

    private static final String SELECT = """
            SELECT v.url, f.nombre AS fit, e.nombre AS estampado, s.nombre AS escote, c.nombre AS color
            FROM producto_visual v
            LEFT JOIN fit f ON f.id = v.fit_id
            LEFT JOIN estampado e ON e.id = v.estampado_id
            LEFT JOIN escote s ON s.id = v.escote_id
            LEFT JOIN color c ON c.id = v.color_id""";

    private VisualSql() {
    }

    static Map<String, Product.VisualAttrs> cargar(JdbcTemplate jdbc, List<String> urls) {
        Map<String, Product.VisualAttrs> porUrl = new HashMap<>();
        if (urls != null && urls.isEmpty()) return porUrl;
        jdbc.query(SELECT + (urls != null ? " WHERE v.url = ANY(?)" : ""),
                ps -> {
                    if (urls != null) ps.setArray(1, ps.getConnection().createArrayOf("text", urls.toArray()));
                },
                rs -> {
                    porUrl.put(rs.getString("url"), new Product.VisualAttrs(
                            StringUtils.defaultString(rs.getString("fit")),
                            StringUtils.defaultString(rs.getString("estampado")),
                            StringUtils.defaultString(rs.getString("escote")),
                            StringUtils.defaultString(rs.getString("color"))));
                });
        return porUrl;
    }
}
