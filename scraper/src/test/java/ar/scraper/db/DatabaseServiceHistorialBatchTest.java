package ar.scraper.db;

import ar.scraper.catalog.HistorialEntry;
import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("Batch price-history load")
@Story("getHistorialPrecios(List)")
@DisplayName("DatabaseService — batch historial load on Postgres")
class DatabaseServiceHistorialBatchTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product producto(String url, double precio) {
        return Product.builder()
                .sitio("Sitio")
                .nombre("Producto")
                .precio(precio)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M"))
                .ml(Product.MlScore.EMPTY)
                .marca("Nike")
                .rubro("indumentaria")
                .gymrat(false)
                .marcaPremium(false)
                .senal(Product.SenalCompra.EMPTY)
                .finan(Product.SenalFinanciacion.EMPTY)
                .cantidadUnidades(1)
                .build();
    }

    @Test
    @DisplayName("carga el historial de varias URLs en una sola llamada")
    void cargaElHistorialDeVariasUrls() {
        db.upsertProductos(List.of(producto("https://site.com/a", 100.0),
                                   producto("https://site.com/b", 200.0)));

        Map<String, List<HistorialEntry>> historial =
                db.getHistorialPrecios(List.of("https://site.com/a", "https://site.com/b"));

        assertThat(historial).containsOnlyKeys("https://site.com/a", "https://site.com/b");
        assertThat(historial.get("https://site.com/a")).hasSize(1);
        assertThat(historial.get("https://site.com/a").get(0).precio()).isEqualTo(100.0);
        assertThat(historial.get("https://site.com/b").get(0).precio()).isEqualTo(200.0);
    }

    @Test
    @DisplayName("una URL sin historial no aparece como clave del mapa")
    void urlSinHistorialNoApareceComoClave() {
        db.upsertProductos(List.of(producto("https://site.com/a", 100.0)));

        Map<String, List<HistorialEntry>> historial =
                db.getHistorialPrecios(List.of("https://site.com/a", "https://site.com/fantasma"));

        assertThat(historial).containsOnlyKeys("https://site.com/a");
    }

    @Test
    @DisplayName("el historial de cada URL viene ordenado por fecha ascendente")
    void elHistorialVieneOrdenadoPorFecha() {
        db.upsertProductos(List.of(producto("https://site.com/a", 100.0)));
        insertarHistorial("https://site.com/a", "2026-01-05", 300.0);
        insertarHistorial("https://site.com/a", "2026-01-02", 200.0);

        List<HistorialEntry> entradas = db.getHistorialPrecios(List.of("https://site.com/a"))
                .get("https://site.com/a");

        assertThat(entradas).extracting(HistorialEntry::fecha).isSorted();
        assertThat(entradas).extracting(HistorialEntry::precio)
                .containsSubsequence(200.0, 300.0);
    }

    @Test
    @DisplayName("URLs nulas o en blanco se ignoran sin romper la consulta")
    void urlsNulasOEnBlancoSeIgnoran() {
        db.upsertProductos(List.of(producto("https://site.com/a", 100.0)));

        Map<String, List<HistorialEntry>> historial = db.getHistorialPrecios(
                Arrays.asList("https://site.com/a", null, "", "   "));

        assertThat(historial).containsOnlyKeys("https://site.com/a");
    }

    @Test
    @DisplayName("una URL repetida no duplica sus entradas")
    void urlRepetidaNoDuplicaEntradas() {
        db.upsertProductos(List.of(producto("https://site.com/a", 100.0)));

        Map<String, List<HistorialEntry>> historial = db.getHistorialPrecios(
                List.of("https://site.com/a", "https://site.com/a", "https://site.com/a"));

        assertThat(historial.get("https://site.com/a")).hasSize(1);
    }

    @Test
    @DisplayName("lista vacía devuelve mapa vacío sin consultar")
    void listaVaciaDevuelveMapaVacio() {
        assertThat(db.getHistorialPrecios(List.of())).isEmpty();
        assertThat(db.getHistorialPrecios((List<String>) null)).isEmpty();
    }

    @Test
    @DisplayName("un lote mayor al límite de 65535 parámetros sigue devolviendo el historial")
    void lotesMasGrandesQueElLimiteDeParametrosSiguenFuncionando() {
        db.upsertProductos(List.of(producto("https://site.com/real", 100.0)));

        List<String> urls = new ArrayList<>();
        urls.add("https://site.com/real");
        for (int i = 0; i < 70_000; i++) urls.add("https://site.com/relleno/" + i);

        Map<String, List<HistorialEntry>> historial = db.getHistorialPrecios(urls);

        assertThat(historial)
                .as("a 70k-URL batch must still resolve the one URL that has history")
                .containsOnlyKeys("https://site.com/real");
        assertThat(historial.get("https://site.com/real").get(0).precio()).isEqualTo(100.0);
    }

    @Test
    @DisplayName("un lote que se parte en varias consultas junta el historial de todas")
    void unLoteQueSeParteJuntaElHistorialDeTodasLasConsultas() {
        db.upsertProductos(List.of(producto("https://site.com/primera", 100.0),
                                   producto("https://site.com/ultima", 300.0)));

        List<String> urls = new ArrayList<>();
        urls.add("https://site.com/primera");
        for (int i = 0; i < HistorialRepository.TAMANO_LOTE * 2; i++) urls.add("https://site.com/relleno/" + i);
        urls.add("https://site.com/ultima");

        Map<String, List<HistorialEntry>> historial = db.getHistorialPrecios(urls);

        assertThat(historial).containsOnlyKeys("https://site.com/primera", "https://site.com/ultima");
        assertThat(historial.get("https://site.com/primera").get(0).precio()).isEqualTo(100.0);
        assertThat(historial.get("https://site.com/ultima").get(0).precio()).isEqualTo(300.0);
    }

    @Test
    @DisplayName("lotes de distinto tamaño devuelven resultados consistentes")
    void lotesDeDistintoTamanoSonConsistentes() {
        db.upsertProductos(List.of(producto("https://site.com/a", 100.0)));

        for (int tamano : new int[]{1, 10, 1000}) {
            List<String> urls = new ArrayList<>(List.of("https://site.com/a"));
            for (int i = 1; i < tamano; i++) urls.add("https://site.com/x" + i);

            assertThat(db.getHistorialPrecios(urls).get("https://site.com/a"))
                    .as("batch de %d URLs", tamano)
                    .hasSize(1);
        }
    }

    private void insertarHistorial(String url, String fecha, double precio) {
        try (var c = dataSource().getConnection();
             var ps = c.prepareStatement(
                     "INSERT INTO precio_historico(url, fecha, precio) VALUES (?,?,?) " +
                     "ON CONFLICT (url, fecha) DO NOTHING")) {
            ps.setString(1, url);
            ps.setObject(2, java.time.LocalDate.parse(fecha));
            ps.setDouble(3, precio);
            ps.executeUpdate();
        } catch (Exception e) {
            throw new IllegalStateException("no pude sembrar historial", e);
        }
    }
}
