package ar.scraper.json;

import ar.scraper.catalog.PoliticaStock;
import ar.scraper.catalog.ProductKey;
import ar.scraper.model.Product;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class ProductJson {

    private ProductJson() {}

    public static String safe(String s) { return s != null ? s : ""; }

    public static String iso(Instant t) {
        return t != null ? t.truncatedTo(ChronoUnit.SECONDS).toString() : null;
    }

    public static double precioUnitario(Product p) {
        return p.cantidadUnidades() > 0 ? p.precio() / p.cantidadUnidades() : p.precio();
    }

    public static void escribir(ObjectNode n, Product p) {
        escribir(n, p, PoliticaStock.porDefecto());
    }

    public static void escribir(ObjectNode n, Product p, PoliticaStock politica) {
        n.put("key",        ProductKey.of(p.url()));
        n.put("sitio",      safe(p.sitio()));
        n.put("nombre",     safe(p.nombre()));
        n.put("precio",     p.precio());
        n.put("precioOrig", p.precioOriginal());
        n.put("descuento",  p.tieneDescuento());
        String img = safe(p.imagenUrl());
        if (img.startsWith("//")) img = "https:" + img;
        n.put("img",        img);
        n.put("categoria",  safe(p.categoria()));
        n.put("genero",     safe(p.genero()));
        n.put("marca",      safe(p.marca()));
        n.put("rubro",      p.rubro() != null ? p.rubro() : "indumentaria");
        n.put("deporte",    safe(p.deporte()));
        n.put("cantidadUnidades", p.cantidadUnidades());
        n.put("esPack",     p.esPack());
        n.put("precioUnitario", precioUnitario(p));
        if (p.enStock() != null) n.put("enStock", p.enStock()); else n.putNull("enStock");
        n.put("stock", politica.estado(p).wire());
        n.put("vistoEnStockAt", iso(p.vistoEnStockAt()));
        n.put("stockChequeadoAt", iso(p.stockChequeadoAt()));
        ArrayNode tallesArr = n.putArray("talles");
        if (p.talles() != null) p.talles().forEach(tallesArr::add);
        if (p.ml() != null) {
            ObjectNode ml = n.putObject("ml");
            ml.put("badge",      p.ml().badge() != null ? p.ml().badge() : "");
            ArrayNode badgesArr = ml.putArray("badges");
            if (p.ml().badges() != null) p.ml().badges().forEach(badgesArr::add);
            ml.put("scoreP",     p.ml().scoreP());
            ml.put("ofertaReal", p.ml().ofertaReal());
            ml.put("tendencia",  p.ml().tendencia() != null ? p.ml().tendencia() : "estable");
            ml.put("pctil",      p.ml().pctilCategoria());
            ml.put("zScore",     p.ml().zScore());
            ml.put("segment",    p.ml().segment() != null ? p.ml().segment() : "standard");
            if (!p.ml().grupo().isEmpty()) ml.put("grupo", p.ml().grupo());
            if (!p.ml().segmento().isEmpty()) ml.put("segmento", p.ml().segmento());
        }
        if (p.segmento() != null) n.set("segmento", SegmentoJson.de(p.segmento()));
        Product.SenalCompra senal = p.senal() != null ? p.senal() : Product.SenalCompra.EMPTY;
        ObjectNode senalNode = n.putObject("senal");
        senalNode.put("senal",       senal.senal());
        senalNode.put("scoreCompra", senal.scoreCompra());
        senalNode.put("confianza",   senal.confianzaDeflactor().name().toLowerCase());
    }
}
