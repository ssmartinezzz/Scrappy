package ar.scraper.scrapers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Step;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** Contra un stub {@link HttpServer} que imita el POST /v1: no hace falta FlareSolverr real. */
@Epic("Scraping")
@Feature("FlareSolverr Client")
@DisplayName("FlareSolverrClient — challenge solver contract")
class FlareSolverrClientTest {

    private HttpServer server;
    private String baseUrl;
    private final AtomicReference<String> lastBody = new AtomicReference<>("");
    private final AtomicReference<Integer> statusToReturn = new AtomicReference<>(200);
    private final AtomicReference<String> bodyToReturn = new AtomicReference<>("");

    @BeforeEach
    void startStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1", this::handle);
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private void handle(HttpExchange ex) throws IOException {
        byte[] req = ex.getRequestBody().readAllBytes();
        lastBody.set(new String(req, StandardCharsets.UTF_8));
        byte[] resp = bodyToReturn.get().getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(statusToReturn.get(), resp.length);
        ex.getResponseBody().write(resp);
        ex.close();
    }

    @AfterEach
    void stopStub() {
        server.stop(0);
    }

    @Step("Configure the stub to answer a FlareSolverr solution payload")
    private void returnSolution(int solutionStatus, String cookiesJson) {
        bodyToReturn.set("""
                {"status":"ok","message":"","solution":{"url":"https://fullh4rd.com.ar/","status":%d,
                "headers":{},"response":"<html></html>","cookies":[%s],
                "userAgent":"Mozilla/5.0 (X11; Linux x86_64) Chrome/152.0.0.0 Safari/537.36"}}
                """.formatted(solutionStatus, cookiesJson));
    }

    @Test
    @DisplayName("Resuelve el challenge y devuelve cf_clearance + UA")
    void readsClearanceCookieAndUserAgent() {
        returnSolution(200, """
                {"name":"cf_clearance","value":"abc123"},
                {"name":"__cf_bm","value":"xyz789"},
                {"name":"_ga","value":"GA1.1.1"}""");

        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 60_000);

        assertThat(ticket).isPresent();
        assertThat(ticket.get().cookies()).extracting(FlareSolverrClient.CfCookie::name)
                .containsExactlyInAnyOrder("cf_clearance", "__cf_bm");
        assertThat(ticket.get().clearance("cf_clearance")).contains("abc123");
        assertThat(ticket.get().userAgent()).contains("Chrome");
    }

    @Test
    @DisplayName("Envía POST /v1 con request.get y la URL pedida")
    void postsRequestGetContract() {
        returnSolution(200, """
                {"name":"cf_clearance","value":"abc123"}""");

        new FlareSolverrClient(baseUrl).resolver("https://fullh4rd.com.ar/productos", 30_000);

        assertThat(lastBody.get()).contains("\"cmd\":\"request.get\"");
        assertThat(lastBody.get()).contains("\"url\":\"https://fullh4rd.com.ar/productos\"");
        assertThat(lastBody.get()).contains("\"maxTimeout\":30000");
    }

    @Test
    @DisplayName("Solver caído no lanza: devuelve vacío")
    void solverDownReturnsEmpty() {
        // Point at a port with no listener: stop the stub, keep the URL.
        server.stop(0);
        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 5_000);
        assertThat(ticket).isEmpty();
    }

    @Test
    @DisplayName("HTTP 500 del solver devuelve vacío")
    void solverHttp500ReturnsEmpty() {
        statusToReturn.set(500);
        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 5_000);
        assertThat(ticket).isEmpty();
    }

    @Test
    @DisplayName("Sin challenge detectado devuelve ticket sin clearance, con el UA")
    void noChallengeDetectedReturnsTicketWithoutClearance() {
        bodyToReturn.set("""
                {"status":"ok","message":"Challenge not detected!","solution":{"url":"https://fullh4rd.com.ar/",
                "status":200,"headers":{},"response":"<html></html>","cookies":[{"name":"_ga","value":"GA1.1.1"}],
                "userAgent":"Mozilla/5.0 (X11; Linux x86_64) Chrome/152.0.0.0 Safari/537.36"}}
                """);
        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 5_000);
        assertThat(ticket).isPresent();
        assertThat(ticket.get().cookies()).isEmpty();
        assertThat(ticket.get().userAgent()).contains("Chrome/152");
    }

    @Test
    @DisplayName("Solución sin cf_clearance devuelve vacío")
    void solutionWithoutClearanceReturnsEmpty() {
        returnSolution(200, """
                {"name":"_ga","value":"GA1.1.1"}""");
        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 5_000);
        assertThat(ticket).isEmpty();
    }

    @Test
    @DisplayName("Solution status distinto de 200 devuelve vacío")
    void solutionNon200ReturnsEmpty() {
        returnSolution(403, """
                {"name":"cf_clearance","value":"abc123"}""");
        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 5_000);
        assertThat(ticket).isEmpty();
    }

    @Test
    @DisplayName("Status error del solver devuelve vacío")
    void solverErrorStatusReturnsEmpty() {
        bodyToReturn.set("""
                {"status":"error","message":"error solving the challenge"}
                """);
        Optional<FlareSolverrClient.Ticket> ticket = new FlareSolverrClient(baseUrl)
                .resolver("https://fullh4rd.com.ar/", 5_000);
        assertThat(ticket).isEmpty();
    }

    @Test
    @DisplayName("pagina devuelve el HTML renderizado, el status y el ticket")
    void paginaReturnsRenderedHtml() {
        bodyToReturn.set("""
                {"status":"ok","message":"","solution":{"url":"https://fullh4rd.com.ar/prod/1","status":200,
                "headers":{},"response":"<html><body>Precio especial</body></html>",
                "cookies":[{"name":"cf_clearance","value":"abc123"}],"userAgent":"Mozilla/5.0 Chrome/152.0.0.0"}}
                """);

        Optional<FlareSolverrClient.Pagina> pagina = new FlareSolverrClient(baseUrl)
                .pagina("https://fullh4rd.com.ar/prod/1", 5_000);

        assertThat(pagina).isPresent();
        assertThat(pagina.get().html()).isEqualTo("<html><body>Precio especial</body></html>");
        assertThat(pagina.get().status()).isEqualTo(200);
        assertThat(pagina.get().ticket().clearance("cf_clearance")).contains("abc123");
    }

    @Test
    @DisplayName("pagina tambien acepta 'Challenge not detected' y devuelve el HTML")
    void paginaAcceptsChallengeNotDetected() {
        bodyToReturn.set("""
                {"status":"ok","message":"Challenge not detected!","solution":{"url":"https://fullh4rd.com.ar/",
                "status":200,"headers":{},"response":"<html>ok</html>","cookies":[],"userAgent":"Chrome/152"}}
                """);

        Optional<FlareSolverrClient.Pagina> pagina = new FlareSolverrClient(baseUrl)
                .pagina("https://fullh4rd.com.ar/", 5_000);

        assertThat(pagina).isPresent();
        assertThat(pagina.get().html()).isEqualTo("<html>ok</html>");
        assertThat(pagina.get().ticket().cookies()).isEmpty();
    }

    @Test
    @DisplayName("pagina con solution status distinto de 200 devuelve vacio")
    void paginaNon200ReturnsEmpty() {
        returnSolution(403, """
                {"name":"cf_clearance","value":"abc123"}""");
        assertThat(new FlareSolverrClient(baseUrl).pagina("https://fullh4rd.com.ar/", 5_000)).isEmpty();
    }

    @Test
    @DisplayName("Una URL con comillas produce un JSON valido en el cuerpo del request")
    void urlWithQuoteIsEscapedInRequestBody() throws IOException {
        returnSolution(200, """
                {"name":"cf_clearance","value":"abc123"}""");
        String url = "https://fullh4rd.com.ar/prod/1?q=\"x\"\\y";

        new FlareSolverrClient(baseUrl).pagina(url, 5_000);

        var sent = new com.fasterxml.jackson.databind.ObjectMapper().readTree(lastBody.get());
        assertThat(sent.path("url").asText()).isEqualTo(url);
        assertThat(sent.path("cmd").asText()).isEqualTo("request.get");
    }

    @Test
    @DisplayName("Dos challenges a la vez nunca llegan juntos a FlareSolverr (maneja un solo browser)")
    void neverSendsTwoChallengesAtOnce() throws Exception {
        java.util.concurrent.atomic.AtomicInteger enVuelo = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger maximo = new java.util.concurrent.atomic.AtomicInteger();
        returnSolution(200, "{\"name\":\"cf_clearance\",\"value\":\"abc\"}");
        // A multi-threaded stub: the default executor is serial and would hide any overlap.
        HttpServer paralelo = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        paralelo.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(4));
        paralelo.createContext("/v1", ex -> {
            maximo.accumulateAndGet(enVuelo.incrementAndGet(), Math::max);
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            enVuelo.decrementAndGet();
            handle(ex);
        });
        paralelo.start();
        String url = "http://127.0.0.1:" + paralelo.getAddress().getPort();
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> new FlareSolverrClient(url).resolver("https://www.venex.com.ar", 10_000));
            var b = pool.submit(() -> new FlareSolverrClient(url).resolver("https://fullh4rd.com.ar", 10_000));
            assertThat(a.get()).isPresent();
            assertThat(b.get()).isPresent();
        } finally {
            paralelo.stop(0);
        }
        assertThat(maximo.get()).isEqualTo(1);
    }
}
