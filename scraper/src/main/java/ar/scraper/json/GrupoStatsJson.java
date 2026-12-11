package ar.scraper.json;

import ar.scraper.catalog.GrupoStats;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

public final class GrupoStatsJson {

    private GrupoStatsJson() {}

    public static ObjectNode de(GrupoStats s) {
        ObjectNode n = JsonNodeFactory.instance.objectNode();
        n.put("etiqueta", s.etiqueta());
        n.put("n", s.n());
        n.put("mean", s.mean());
        n.put("median", s.median());
        n.put("mode", s.mode());
        n.put("std", s.std());
        n.put("cv", Math.round(s.cv() * 10.0) / 10.0);
        n.put("q1", s.q1());
        n.put("q3", s.q3());
        n.put("iqr", s.iqr());
        n.put("mad", s.mad());
        n.put("fence_low", s.fenceLow());
        n.put("fence_high", s.fenceHigh());
        return n;
    }
}
