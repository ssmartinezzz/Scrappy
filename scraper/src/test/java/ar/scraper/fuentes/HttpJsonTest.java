package ar.scraper.fuentes;

import ar.scraper.indices.Indice;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class HttpJsonTest {

    private HttpServer server;
    private final AtomicReference<String> userAgent = new AtomicReference<>();
    private final AtomicReference<String> accept = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", ex -> {
            userAgent.set(ex.getRequestHeaders().getFirst("User-Agent"));
            accept.set(ex.getRequestHeaders().getFirst("Accept"));
            String path = ex.getRequestURI().getPath();
            int code = Integer.parseInt(path.substring(1));
            byte[] body = ("{\"code\":" + code + "}").getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(code, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private String url(int code) {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/" + code;
    }

    @Test
    void returnsTheBodyOfASuccessfulResponseAndIdentifiesItself() throws Exception {
        assertThat(HttpJson.get(url(200))).isEqualTo("{\"code\":200}");
        assertThat(userAgent.get()).isEqualTo("FashionScraper/1.0");
        assertThat(accept.get()).isEqualTo("application/json");
    }

    @Test
    void anyStatusBelow400IsABody() throws Exception {
        assertThat(HttpJson.get(url(399))).isEqualTo("{\"code\":399}");
    }

    @Test
    void status400AndAboveFail() {
        assertThatThrownBy(() -> HttpJson.get(url(400)))
                .isInstanceOf(IOException.class)
                .hasMessage("HTTP 400 de " + url(400));
        assertThatThrownBy(() -> HttpJson.get(url(500))).isInstanceOf(IOException.class);
    }

    @Test
    void theIndexConfigChainsTheIpcSourcesAndOnlyTheDollarSourceForTheDollar() {
        var map = new FuenteIndiceConfig().fuentesPorIndice(mock(ArgentinaDatosIpcFuente.class),
                mock(DatosGobIpcFuente.class), mock(ArgentinaDatosDolarFuente.class));

        assertThat(map).containsOnlyKeys(Indice.IPC, Indice.USD_OFICIAL);
        assertThat(map.values()).allSatisfy(f -> assertThat(f).isInstanceOf(ar.scraper.indices.FuenteIndiceEncadenada.class));
    }
}
