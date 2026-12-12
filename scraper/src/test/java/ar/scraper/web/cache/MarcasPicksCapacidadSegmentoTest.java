package ar.scraper.web.cache;

import ar.scraper.aggregator.CatalogSnapshotPort;
import ar.scraper.aggregator.ResultAggregator;
import ar.scraper.aggregator.ResultAggregator.AggregatedResult;
import ar.scraper.aggregator.grouping.GroupingService;
import ar.scraper.aggregator.grouping.JaccardSimilarity;
import ar.scraper.aggregator.grouping.ProductIdentity;
import ar.scraper.model.Product;
import ar.scraper.model.SegmentoRef;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import ar.scraper.web.cache.CatalogoDerivadoCache.MejoresKey;
import ar.scraper.web.dto.MarcasPicksDtos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("/picks capacity slices read the persisted segment, not the name or the attributes")
class MarcasPicksCapacidadSegmentoTest {

    private static final String CATEGORIA = "Almacenamiento";
    private static final MejoresKey CLAVE = MejoresKey.de(1, "tecnologia");

    private CatalogoPaginas paginas;

    @BeforeEach
    void setUp() {
        List<Product> catalogo = List.of(
                ssd("a", 1000, "1tb", "nvme", 100),
                ssd("b", 1000, "1tb", "nvme", 101),
                ssd("c", 500, "500gb", "nvme", 102),
                ssd("d", 500, "1tb", "sata", 103),
                ssd("e", 2000, null, "nvme", 104),
                ssd("f", 1000, "", "", 105).toBuilder().segmento(null).build());
        AggregatedResult foto = new AggregatedResult(catalogo, Map.of(), Map.of(),
                ResultAggregator.calcularFacets(catalogo), 0, 0);
        CatalogSnapshotPort puerto = () -> foto;
        var derivados = new CatalogoDerivadoCache(puerto,
                new GroupingService(new ProductIdentity(), new JaccardSimilarity()));
        paginas = new CatalogoPaginas(derivados);
    }

    private static Product ssd(String id, int gbDeLosAtributos, String capacidadPersistida, String sub, int score) {
        SegmentoRef segmento = capacidadPersistida == null ? null
                : new SegmentoRef("almacenamiento/" + sub + "/" + capacidadPersistida, CATEGORIA, capacidadPersistida, List.of());
        return Product.builder().sitio("Sitio").nombre("SSD " + id).precio(1000 + score).url("https://s/" + id)
                .imagenUrl("img").categoria(CATEGORIA).subCategoria(sub).genero("unisex").talles(List.of())
                .ml(new Product.MlScore(score, List.of(), false, "estable", score, 0.0, "standard"))
                .rubro("tecnologia").senal(Product.SenalCompra.EMPTY).finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1).visual(Product.VisualAttrs.EMPTY)
                .atributos(new AtributosAlmacenamiento(gbDeLosAtributos, TipoAlmacenamiento.NVME))
                .segmento(segmento).build();
    }

    private List<String> urls(MarcasPicksDtos.PicksPagina pagina) {
        return pagina.getPicks().stream().map(MarcasPicksDtos.Pick::getUrl).toList();
    }

    @Test
    @DisplayName("a slug keeps the products whose persisted segment holds that capacity, whatever their attributes say")
    void sliceFollowsThePersistedCapacity() {
        var pagina = paginas.picks(CLAVE, CATEGORIA, null, "1tb", null, 50);

        assertThat(urls(pagina)).containsExactly("https://s/a", "https://s/b", "https://s/d");
        assertThat(pagina.getTotal()).isEqualTo(3);
    }

    @Test
    @DisplayName("the buckets and their counts come from the persisted segments of the sub-filtered list, in bucket order")
    void bucketsAreCountedFromPersistedSegments() {
        var pagina = paginas.picks(CLAVE, CATEGORIA, null, null, null, 50);

        assertThat(pagina.getCapacidades()).extracting(MarcasPicksDtos.Capacidad::getSlug).containsExactly("500gb", "1tb");
        assertThat(pagina.getCapacidades()).extracting(MarcasPicksDtos.Capacidad::getCount).containsExactly(1, 3);
        assertThat(pagina.getCapacidadTitulo()).isNotEmpty();
    }

    @Test
    @DisplayName("the capacity slice composes with the sub filter and the buckets ignore the capacity filter")
    void composesWithTheSub() {
        var pagina = paginas.picks(CLAVE, CATEGORIA, "nvme", "1tb", null, 50);

        assertThat(urls(pagina)).containsExactly("https://s/a", "https://s/b");
        assertThat(pagina.getCapacidades()).extracting(MarcasPicksDtos.Capacidad::getSlug).containsExactly("500gb", "1tb");
    }

    @Test
    @DisplayName("a product with no segment, or none on a capacity node, is in no bucket and no slice")
    void productsWithoutACapacityAreInNoSlice() {
        assertThat(urls(paginas.picks(CLAVE, CATEGORIA, null, "2tb", null, 50))).isEmpty();
        assertThat(urls(paginas.picks(CLAVE, CATEGORIA, null, null, null, 50))).contains("https://s/e", "https://s/f");
    }

    @Test
    @DisplayName("an unknown slug is an empty page")
    void unknownSlugIsEmpty() {
        assertThat(urls(paginas.picks(CLAVE, CATEGORIA, null, "7tb", null, 50))).isEmpty();
    }
}
