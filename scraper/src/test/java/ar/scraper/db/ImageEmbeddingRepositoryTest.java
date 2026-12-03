package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.outfits.ImageEmbeddingIndex;
import ar.scraper.outfits.ImageEmbeddingIndexProvider;
import ar.scraper.outfits.ImageEmbeddingIndexTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ImageEmbeddingRepository")
class ImageEmbeddingRepositoryTest extends PostgresTestBase {

    private static final String VERSION = ImageEmbeddingIndexProvider.VERSION_MODELO;
    private static final String INSERT_PRODUCTO = """
            INSERT INTO productos (url, sitio, nombre, precio, activo, touched_at, created_at, imagen_url, rubro)
            VALUES (?, 'Sitio', 'P', 100, ?, now(), now(), ?, ?)
            """;

    private JdbcTemplate jdbc;
    private ImageEmbeddingRepository repo;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(dataSource());
        repo = new ImageEmbeddingRepository(dataSource());
        jdbc.update("INSERT INTO sitio (nombre, sitio_key, plataforma, es_premium, rubro_forzado, origen) "
                + "VALUES ('Sitio', 'sitio', 'tiendanube', false, NULL, 'historico') ON CONFLICT DO NOTHING");
    }

    private void producto(String url, Boolean activo, String imagen, String rubro) {
        jdbc.update(INSERT_PRODUCTO, url, activo, imagen, rubro);
    }

    private void embedding(String url, int dim, byte[] blob, String version) {
        jdbc.update("INSERT INTO image_embeddings (url, embedding, dim, model_version, computed_at) "
                + "VALUES (?, ?, ?, ?, now())", url, blob, dim, version);
    }

    private List<String> leer() {
        List<String> urls = new ArrayList<>();
        repo.leerIndumentariaActiva(VERSION, (url, dim, blob) -> urls.add(url + "|" + dim + "|" + blob.length));
        return urls;
    }

    @Test
    @DisplayName("streams only embeddings of the current model for images of active indumentaria rows")
    void filtersByModelActivityAndRubro() {
        byte[] blob = ImageEmbeddingIndexTestSupport.blob(new float[]{1, 0, 0, 0});
        producto("p1", true, "img-ok", "indumentaria");
        producto("p1b", true, "img-ok", "indumentaria");
        producto("p2", false, "img-inactivo", "indumentaria");
        producto("p3", true, "img-tech", "tecnologia");
        producto("p4", true, "img-viejo", "indumentaria");
        producto("p5", null, "img-null", "indumentaria");
        producto("p6", true, "img-sin-embedding", "indumentaria");
        for (String u : List.of("img-ok", "img-inactivo", "img-tech", "img-null")) embedding(u, 4, blob, VERSION);
        embedding("img-viejo", 4, blob, "otro-modelo");

        assertThat(leer()).containsExactlyInAnyOrder("img-ok|4|16", "img-null|4|16");
    }

    @Test
    @DisplayName("feeds the index builder, which skips corrupt rows")
    void buildsAnIndex() {
        producto("p1", true, "a", "indumentaria");
        producto("p2", true, "b", "indumentaria");
        producto("p3", true, "c", "indumentaria");
        embedding("a", 4, ImageEmbeddingIndexTestSupport.blob(new float[]{1, 0, 0, 0}), VERSION);
        embedding("b", 4, ImageEmbeddingIndexTestSupport.blob(new float[]{0, 1, 0, 0}), VERSION);
        embedding("c", 4, new byte[7], VERSION);

        ImageEmbeddingIndex.Builder builder = ImageEmbeddingIndex.builder();
        repo.leerIndumentariaActiva(VERSION, builder::agregar);
        var indice = builder.construir();

        assertThat(indice.size()).isEqualTo(2);
        assertThat(indice.slot("c")).isEqualTo(-1);
        assertThat(indice.coseno(indice.slot("a"), indice.slot("b"))).isZero();
    }

    @Test
    @DisplayName("returns nothing when there are no embeddings")
    void empty() {
        assertThat(leer()).isEmpty();
    }
}
