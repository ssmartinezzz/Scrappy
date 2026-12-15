package ar.scraper.ml;

import ar.scraper.classification.CategoriasPartidas;
import ar.scraper.classification.FamiliasDePrenda;
import ar.scraper.model.Product;
import ar.scraper.catalog.RutaDeSegmento;
import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

@Component
public class MlEnricher {

    private static final Logger LOG = LoggerFactory.getLogger(MlEnricher.class);
    private static final JsonFactory FACTORY =
            new JsonFactory().disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET);

    private final RutaDeSegmento rutaDeSegmento;

    public MlEnricher() {
        this(RutaDeSegmento.NINGUNA);
    }

    @Autowired
    public MlEnricher(RutaDeSegmento rutaDeSegmento) {
        this.rutaDeSegmento = rutaDeSegmento;
    }

    public List<Product> enriquecer(List<Product> productos, JsonNode mlOutput) {
        if (mlOutput == null || mlOutput.isNull() || mlOutput.isEmpty()) return productos;
        JsonNode scores = mlOutput.path("scores");
        if (scores.isMissingNode()) return productos;

        int enriquecidos = 0;
        int catRefinadas  = 0;
        int generosRellenados = 0;
        List<Product> result = new ArrayList<>();

        for (Product p : productos) {
            String key = StringUtils.isNotBlank(p.url()) ? p.url() : p.nombre();
            JsonNode s  = scores.path(key);
            if (s.isMissingNode()) { result.add(p); continue; }

            List<String> badges = new ArrayList<>();
            JsonNode badgesNode = s.path("badges");
            if (badgesNode.isArray()) {
                for (JsonNode bn : badgesNode) {
                    String b = bn.asText("");
                    if (!b.isBlank()) badges.add(b);
                }
            } else {
                String badgeFallback = s.path("badge").asText("");
                if (!badgeFallback.isBlank()) badges.add(badgeFallback);
            }

            String catFinal = p.categoria();
            String catML    = s.path("categoriaML").asText("");
            double catConf  = s.path("catMLConf").asDouble(0.0);
            if (!catML.isBlank() && catConf >= 0.80 && !CategoriasPartidas.volveriaAlOrigen(catFinal, catML)
                    && !FamiliasDePrenda.cruzaDeFamilia(catFinal, catML)) {
                catFinal = catML;
                catRefinadas++;
            }

            String segmentoElegido = s.path("segmento").asText("");
            if (!segmentoElegido.isEmpty()
                    && !rutaDeSegmento.de(p.toBuilder().categoria(catFinal).build()).contains(segmentoElegido)) {
                segmentoElegido = "";
            }

            Product.MlScore ml = new Product.MlScore(
                    s.path("composite").asInt(s.path("pctil").asInt(50)),
                    badges,
                    s.path("ofertaReal").asBoolean(
                        s.path("descuentoSig").asBoolean(false)
                        && s.path("ratio").asDouble(1.0) >= 1.15),
                    s.path("tendenciaPrecio").asText("estable"),
                    s.path("pctil").asInt(50),
                    s.path("mzScore").asDouble(0.0),
                    s.path("segment").asText("standard"),
                    segmentoElegido
            );

            String generoFinal = p.genero();
            if (StringUtils.isBlank(generoFinal)) {
                String gML   = s.path("generoML").asText("");
                double gConf = s.path("genImgConf").asDouble(0.0);
                if (("hombre".equals(gML) || "mujer".equals(gML)) && gConf >= 0.80) {
                    generoFinal = gML;
                    generosRellenados++;
                }
            }

            Product.VisualAttrs visualPrevio = p.visual() != null ? p.visual() : Product.VisualAttrs.EMPTY;
            Product.VisualAttrs visual = new Product.VisualAttrs(
                    valorScoreOPrevio(s.path("fit").asText(""), visualPrevio.fit()),
                    valorScoreOPrevio(s.path("print").asText(""), visualPrevio.estampado()),
                    valorScoreOPrevio(s.path("neckline").asText(""), visualPrevio.escote()),
                    valorScoreOPrevio(s.path("color").asText(""), visualPrevio.colorDominante())
            );

            Product enriched = p.toBuilder()
                    .categoria(catFinal)
                    .genero(generoFinal)
                    .ml(ml)
                    .rubro(p.rubro() != null ? p.rubro() : "indumentaria")
                    .subCategoria(p.subCategoria() != null ? p.subCategoria() : "")
                    .visual(visual)
                    .build();
            result.add(enriched);
            enriquecidos++;
        }

        LOG.info("[ML] {} productos enriquecidos | {} categorías refinadas por modelo | {} géneros rellenados por imagen",
                 enriquecidos, catRefinadas, generosRellenados);
        return result;
    }

    private static String valorScoreOPrevio(String valorScore, String valorPrevio) {
        if (StringUtils.isNotBlank(valorScore)) return valorScore;
        return valorPrevio != null ? valorPrevio : "";
    }

    public ProductosParaMl productosParaMl(List<Product> productos) {
        return out -> escribirProductos(productos, out, rutaDeSegmento);
    }

    public String serializarProductos(List<Product> productos) {
        try {
            var bytes = new ByteArrayOutputStream();
            escribirProductos(productos, bytes, rutaDeSegmento);
            return bytes.toString(StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOG.warn("[ML] Error serializando: {}", e.getMessage());
            return "[]";
        }
    }

    private static void escribirProductos(List<Product> productos, OutputStream out, RutaDeSegmento rutaDeSegmento)
            throws IOException {
        var codificador = StandardCharsets.UTF_8.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try (JsonGenerator g = FACTORY.createGenerator(new OutputStreamWriter(out, codificador))) {
            g.writeStartArray();
            for (Product p : productos) {
                g.writeStartObject();
                g.writeStringField("url",            StringUtils.defaultString(p.url()));
                g.writeStringField("nombre",         p.nombre());
                g.writeNumberField("precio",         p.precio());
                g.writeFieldName("precioOriginal");
                if (p.precioOriginal() == null) g.writeNull(); else g.writeNumber(p.precioOriginal());
                g.writeStringField("categoria",      StringUtils.defaultString(p.categoria()));
                g.writeStringField("genero",         StringUtils.defaultString(p.genero()));
                g.writeStringField("subCategoria",   StringUtils.defaultString(p.subCategoria()));
                g.writeStringField("sitio",          p.sitio());
                g.writeStringField("marca",          StringUtils.defaultString(p.marca()));
                g.writeStringField("img",            StringUtils.defaultString(p.imagenUrl()));
                g.writeArrayFieldStart("segmento");
                for (String slug : rutaDeSegmento.de(p)) g.writeString(slug);
                g.writeEndArray();
                g.writeEndObject();
            }
            g.writeEndArray();
        }
    }
}
