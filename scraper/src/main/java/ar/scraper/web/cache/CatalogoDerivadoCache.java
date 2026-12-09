package ar.scraper.web.cache;

import ar.scraper.aggregator.CatalogSnapshotPort;
import ar.scraper.catalog.PoliticaStock;
import ar.scraper.catalog.SubChipsSource;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.aggregator.grouping.ProductGroup;
import ar.scraper.config.CacheNames;
import ar.scraper.pcs.capacidad.CatalogoDeCapacidades;
import ar.scraper.web.dto.MarcasPicksDtos;
import org.apache.commons.lang3.StringUtils;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class CatalogoDerivadoCache {

    private final CatalogSnapshotPort snapshot;
    private final GroupingService grouping;
    private final PoliticaStock politicaStock;
    private final CatalogoDeCapacidades capacidades;
    private final SubChipsSource subChips;

    public CatalogoDerivadoCache(CatalogSnapshotPort snapshot, GroupingService grouping) {
        this(snapshot, grouping, PoliticaStock.porDefecto());
    }

    public CatalogoDerivadoCache(CatalogSnapshotPort snapshot, GroupingService grouping, PoliticaStock politicaStock) {
        this(snapshot, grouping, politicaStock, CatalogoDeCapacidades.porDefecto());
    }

    public CatalogoDerivadoCache(CatalogSnapshotPort snapshot, GroupingService grouping, PoliticaStock politicaStock,
            org.springframework.beans.factory.ObjectProvider<CatalogoDeCapacidades> capacidades) {
        this(snapshot, grouping, politicaStock, capacidades.getIfAvailable(CatalogoDeCapacidades::porDefecto));
    }

    @org.springframework.beans.factory.annotation.Autowired
    public CatalogoDerivadoCache(CatalogSnapshotPort snapshot, GroupingService grouping, PoliticaStock politicaStock,
            org.springframework.beans.factory.ObjectProvider<CatalogoDeCapacidades> capacidades,
            org.springframework.beans.factory.ObjectProvider<SubChipsSource> subChips) {
        this(snapshot, grouping, politicaStock, capacidades.getIfAvailable(CatalogoDeCapacidades::porDefecto),
                subChips.getIfAvailable(SubChipsSource::vacio));
    }

    public CatalogoDerivadoCache(CatalogSnapshotPort snapshot, GroupingService grouping, PoliticaStock politicaStock,
            CatalogoDeCapacidades capacidades) {
        this(snapshot, grouping, politicaStock, capacidades, SubChipsSource.vacio());
    }

    public CatalogoDerivadoCache(CatalogSnapshotPort snapshot, GroupingService grouping, PoliticaStock politicaStock,
            CatalogoDeCapacidades capacidades, SubChipsSource subChips) {
        this.snapshot = snapshot;
        this.grouping = grouping;
        this.politicaStock = politicaStock;
        this.capacidades = capacidades;
        this.subChips = subChips;
    }

    public record GruposKey(long ver, String q, String categoria, String rubro, boolean soloMulti) {
        public static GruposKey de(long ver, String q, String categoria, String rubro, boolean soloMulti) {
            return new GruposKey(ver, normalizar(q), normalizar(categoria), normalizar(rubro), soloMulti);
        }
    }

    @Cacheable(cacheNames = CacheNames.GRUPOS, key = "#k", sync = true)
    public List<ProductGroup> grupos(GruposKey k) {
        var r = snapshot.getLastResult();
        if (r == null) return List.of();

        var filtrados = r.productos().stream()
            .filter(p -> k.q().isEmpty()
                || p.nombre().toLowerCase().contains(k.q())
                || (p.marca() != null && p.marca().toLowerCase().contains(k.q())))
            .filter(p -> k.categoria().isEmpty()
                || (p.categoria() != null && p.categoria().equalsIgnoreCase(k.categoria())))
            .filter(p -> k.rubro().isEmpty()
                || (p.rubro() != null && p.rubro().equalsIgnoreCase(k.rubro())))
            .toList();
        return List.copyOf(grouping.agrupar(filtrados, k.soloMulti()));
    }

    public record MarcasKey(long ver, String rubro, String q, String sort) {
        public static MarcasKey de(long ver, String rubro, String q, String sort) {
            return new MarcasKey(ver, normalizar(rubro), normalizar(q), StringUtils.defaultIfBlank(sort, "nombre"));
        }
    }

    public record MejoresKey(long ver, String rubro, boolean gymrat, String genero) {
        public static MejoresKey de(long ver, String rubro, Boolean gymrat, String genero) {
            String g = normalizar(genero == null ? null : genero.trim());
            return new MejoresKey(ver, normalizar(rubro), Boolean.TRUE.equals(gymrat),
                    "hombre".equals(g) || "mujer".equals(g) ? g : "");
        }

        public static MejoresKey de(long ver, String rubro, Boolean gymrat) {
            return de(ver, rubro, gymrat, null);
        }

        public static MejoresKey de(long ver, String rubro) {
            return de(ver, rubro, false);
        }
    }

    @Cacheable(cacheNames = CacheNames.MARCAS, key = "#k", sync = true)
    public List<MarcasPicksView.MarcaRank> marcas(MarcasKey k) {
        var r = snapshot.getLastResult();
        if (r == null) return List.of();
        return MarcasPicksView.marcasRanking(r, k.rubro(), k.q(), k.sort());
    }

    @Cacheable(cacheNames = CacheNames.MEJORES, key = "#k", sync = true)
    public List<MarcasPicksDtos.MejoresCategoria> mejores(MejoresKey k) {
        var r = snapshot.getLastResult();
        if (r == null) return List.of();
        Map<String, List<SubChipsSource.SubChip>> chips = subChips.porCategoria();
        return List.copyOf(MarcasPicksView.mejores(r, k.rubro(), k.gymrat(), k.genero(), politicaStock,
                categoria -> chips.getOrDefault(categoria, List.of())));
    }

    @Cacheable(cacheNames = CacheNames.MEJORES_RANKING, key = "#k", sync = true)
    public Map<String, MarcasPicksView.RankingPicks> rankingPicks(MejoresKey k) {
        var r = snapshot.getLastResult();
        if (r == null) return Map.of();
        return MarcasPicksView.rankingPicks(r, k.rubro(), k.gymrat(), k.genero(), capacidades::valor, politicaStock);
    }

    private static String normalizar(String s) {
        return StringUtils.isBlank(s) ? "" : s.toLowerCase();
    }
}
