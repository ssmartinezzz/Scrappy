package ar.scraper.json;

import ar.scraper.pcs.PcBuild;
import ar.scraper.pcs.PcPick;
import ar.scraper.pcs.ReferenciaDeRendimiento;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class PcBuildJson {

    private static String safe(String s) { return s != null ? s : ""; }

    public static ObjectNode toJson(PcBuild build) {
        ObjectNode root = JsonNodeFactory.instance.objectNode();
        ArrayNode picksArr = root.putArray("picks");
        for (PcPick pick : build.picks()) {
            pick(picksArr.addObject(), pick);
        }
        ArrayNode sinStockArr = root.putArray("sinStock");
        build.sinStock().forEach(sinStockArr::add);
        ArrayNode sinCompatibleArr = root.putArray("sinCompatible");
        build.sinCompatible().forEach(sinCompatibleArr::add);
        root.put("presupuesto", build.presupuesto());
        root.put("totalEstimado", build.totalEstimado());
        root.put("excedente", build.excedente());
        build.cambioMasBarato().ifPresentOrElse(cambio -> {
            ObjectNode n = root.putObject("cambioMasBarato");
            n.put("total", cambio.total());
            pick(n.putObject("pick"), cambio.pick());
        }, () -> root.putNull("cambioMasBarato"));
        ObjectNode mensajes = root.putObject("mensajes");
        build.mensajes().forEach(mensajes::put);
        ObjectNode referencias = root.putObject("referencias");
        build.referencias().forEach((slot, r) -> {
            ObjectNode n = referencias.putObject(slot);
            n.put("escala", r.escala());
            puntaje(n, "pick", r.pick());
            puntaje(n, "mejorDeGama", r.mejorDeGama());
            puntaje(n, "mejorDelCatalogo", r.mejorDelCatalogo());
        });
        return root;
    }

    private static void pick(ObjectNode n, PcPick pick) {
        n.put("slot",   pick.slot());
        n.put("sitio",  safe(pick.sitio()));
        n.put("nombre", safe(pick.nombre()));
        n.put("precio", pick.precio());
        n.put("url",    safe(pick.url()));
        n.put("img",    safe(pick.img()));
        n.put("marca",  safe(pick.marca()));
        ObjectNode specs = n.putObject("specs");
        specs.put("socket",             pick.specs().socket());
        specs.put("ddr",                pick.specs().ddr());
        specs.put("formFactor",         pick.specs().formFactor());
        specs.put("watts",              pick.specs().watts());
        specs.put("capacidadGb",        pick.specs().capacidadGb());
        specs.put("tipoMemoria",        pick.specs().tipoMemoria());
        specs.put("gama",               pick.specs().gama().name());
        specs.put("certificacion",      pick.specs().certificacion().name());
        specs.put("velocidadMhz",       pick.specs().velocidadMhz());
        specs.put("tipoAlmacenamiento", pick.specs().tipoAlmacenamiento().name());
        specs.put("marcaChip",          pick.specs().marcaChip());
        specs.put("generacion",         pick.specs().generacion());
        specs.put("tierChipset",        pick.specs().tierChipset());
        specs.put("modulos",            pick.specs().modulos());
        specs.put("wifi",               pick.specs().wifi());
        specs.put("tipoCooler",         pick.specs().tipoCooler().name());
        specs.put("tamanioGabinete",    pick.specs().tamanioGabinete().name());
        specs.put("radiadorMm",         pick.specs().radiadorMm());
        specs.put("modelo",             safe(pick.specs().modelo()));
        specs.put("rendimiento",        pick.specs().rendimiento());
        specs.put("rendimientoGaming",  pick.specs().rendimientoGaming());
        specs.put("latenciaCl",         pick.specs().latenciaCl());
        specs.put("anioChipset",        pick.specs().anioChipset());
    }

    private static void puntaje(ObjectNode parent, String campo, ReferenciaDeRendimiento.Puntaje p) {
        if (p == null) {
            parent.putNull(campo);
            return;
        }
        ObjectNode n = parent.putObject(campo);
        n.put("modelo", safe(p.modelo()));
        n.put("puntaje", p.puntaje());
        n.put("gama", p.gama().name());
    }
}
