package ar.scraper.db;

import ar.scraper.db.support.PostgresTestBase;
import ar.scraper.model.Product;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Persistence")
@Feature("PostgreSQL write-path (decouple-services-postgres)")
@Story("Concurrent writers, no lock dance")
@DisplayName("DatabaseService — concurrent scrape+cron+API writers, no SQLITE_BUSY-class failures")
class DatabaseServiceConcurrencyTest extends PostgresTestBase {

    private DatabaseService db;

    @BeforeEach
    void setUp() {
        db = TestDatabaseServices.create(dataSource());
    }

    private Product producto(String url, String nombre, double precio) {
        return Product.builder()
                .sitio("Sitio")
                .nombre(nombre)
                .precio(precio)
                .precioOriginal(null)
                .url(url)
                .imagenUrl("http://img.example/x.jpg")
                .categoria("Remera")
                .genero("unisex")
                .talles(List.of("M", "L"))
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
    @DisplayName("scrape (upsertProductos) + cron writer concurrentes: sin batches perdidos, sin errores de lock")
    void concurrentScrapeAndCronWritersLoseNoUpdatesAndNeverBusyFail() throws Exception {
        final int iteraciones = 20;
        final int productosPorBatch = 10;
        CountDownLatch arranque = new CountDownLatch(1);
        List<Throwable> errores = Collections.synchronizedList(new ArrayList<>());
        List<Long> jobIds = Collections.synchronizedList(new ArrayList<>());

        List<Product> baseSet = new ArrayList<>();
        for (int n = 0; n < productosPorBatch; n++) {
            baseSet.add(producto("https://site.com/race" + n, "Producto " + n, 1000.0 + n));
        }

        Thread hiloScrape = new Thread(() -> {
            try {
                arranque.await();
                for (int i = 0; i < iteraciones; i++) {
                    List<Product> batch = new ArrayList<>();
                    for (int n = 0; n < productosPorBatch; n++) {
                        batch.add(producto("https://site.com/race" + n, "Producto " + n, 1000.0 + n + i));
                    }
                    db.upsertProductos(batch);
                }
            } catch (Throwable t) {
                errores.add(t);
            }
        }, "scrape-writer");

        Thread hiloCron = new Thread(() -> {
            try {
                arranque.await();
                for (int i = 0; i < iteraciones; i++) {
                    long id = db.insertCronJob("Job " + i, 1000, 50000, List.of("Freres"),
                            false, true, "0 0 3 * * *", true, "2026-08-01T03:00:00");
                    if (id > 0) {
                        jobIds.add(id);
                        db.updateCronJob(id, "Job " + i + " editado", 2000, 60000, List.of("VCP"),
                                true, false, "0 0 4 * * *", true, "2026-08-02T04:00:00");
                    }
                }
            } catch (Throwable t) {
                errores.add(t);
            }
        }, "cron-writer");

        Thread hiloApiParcial = new Thread(() -> {
            try {
                arranque.await();
                for (int i = 0; i < iteraciones; i++) {
                    List<Product> batch = new ArrayList<>();
                    for (int n = 0; n < productosPorBatch; n++) {
                        batch.add(producto("https://site.com/race" + n, "Producto " + n, 5000.0 + n + i));
                    }
                    db.upsertParcial(batch);
                }
            } catch (Throwable t) {
                errores.add(t);
            }
        }, "api-parcial-writer");

        hiloScrape.start();
        hiloCron.start();
        hiloApiParcial.start();
        arranque.countDown();
        hiloScrape.join(60_000);
        hiloCron.join(60_000);
        hiloApiParcial.join(60_000);

        assertThat(hiloScrape.isAlive()).as("hiloScrape no terminó dentro del timeout").isFalse();
        assertThat(hiloCron.isAlive()).as("hiloCron no terminó dentro del timeout").isFalse();
        assertThat(hiloApiParcial.isAlive()).as("hiloApiParcial no terminó dentro del timeout").isFalse();

        assertThat(errores).as("ningún hilo debe fallar (sin locks de aplicación, MVCC de Postgres)").isEmpty();

        List<Product> cargados = db.cargarProductos();
        Map<String, Double> precios = cargados.stream()
                .collect(Collectors.toMap(Product::url, Product::precio));
        assertThat(precios).hasSize(productosPorBatch);
        for (int n = 0; n < productosPorBatch; n++) {
            assertThat(precios).containsKey("https://site.com/race" + n);
            assertThat(precios.get("https://site.com/race" + n)).isNotNull();
        }

        assertThat(jobIds).hasSize(iteraciones);
        for (long id : jobIds) {
            var job = db.getCronJob(id);
            assertThat(job).isPresent();
            assertThat(job.get().name()).endsWith("editado");
            assertThat(job.get().precioMin()).isEqualTo(2000);
        }
    }
}
