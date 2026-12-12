package ar.scraper.json;

import ar.scraper.catalog.SegmentoConStats;
import ar.scraper.catalog.SegmentoStats;
import ar.scraper.model.SegmentoRef;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

public final class SegmentoJson {

    private SegmentoJson() {}

    public static ObjectNode de(SegmentoRef s) {
        ObjectNode n = JsonNodeFactory.instance.objectNode();
        n.put("slug", s.slug());
        n.put("etiqueta", s.etiqueta());
        ArrayNode ruta = n.putArray("ruta");
        for (SegmentoRef.Nodo nodo : s.ruta()) {
            ObjectNode paso = ruta.addObject();
            paso.put("slug", nodo.slug());
            paso.put("etiqueta", nodo.etiqueta());
        }
        return n;
    }

    public static ObjectNode stats(SegmentoConStats c) {
        SegmentoStats s = c.stats();
        ObjectNode n = JsonNodeFactory.instance.objectNode();
        n.put("etiqueta", c.etiqueta());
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
