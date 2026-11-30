package ar.scraper.security.egress;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Security")
@Feature("Outbound egress")
@Story("Egress proxy")
@DisplayName("EgressProxy — request parsing, replies and lifecycle")
class EgressProxyProtocolTest {

    private final List<AutoCloseable> toClose = new ArrayList<>();
    private final List<String> resolvedHosts = new CopyOnWriteArrayList<>();
    private EgressProxy proxy;

    private void startProxy() throws IOException {
        proxy = new EgressProxy(host -> {
            resolvedHosts.add(host);
            return "blocked.test".equals(host) ? Optional.empty() : Optional.of(InetAddress.getLoopbackAddress());
        });
        proxy.start();
        toClose.add(proxy);
    }

    @AfterEach
    void cleanUp() throws Exception {
        for (AutoCloseable c : toClose) c.close();
    }

    @Test
    void repliesCarryTheirReasonPhraseAndCloseTheConnection() throws Exception {
        startProxy();
        int closedPort = closedPort();

        assertThat(request("CONNECT blocked.test:80 HTTP/1.1\r\n\r\n"))
                .isEqualTo("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
        assertThat(request("CONNECT allowed.test:" + closedPort + " HTTP/1.1\r\n\r\n"))
                .isEqualTo("HTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
        assertThat(request("garbage\r\n\r\n"))
                .isEqualTo("HTTP/1.1 400 Bad Request\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
        assertThat(request("GET http://allowed.test/ HTTP/1.1\r\nX: " + "a".repeat(70_000) + "\r\n\r\n"))
                .isEqualTo("HTTP/1.1 431 Request Header Fields Too Large\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
    }

    @Test
    void aRefusedRequestStillGetsItsReplyWhenTheClientKeepsSendingBytes() throws Exception {
        startProxy();

        try (Socket client = connect()) {
            client.getOutputStream().write(("CONNECT blocked.test:80 HTTP/1.1\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            client.getOutputStream().write(new byte[100_000]);
            assertThat(readHead(client.getInputStream())).startsWith("HTTP/1.1 403");
        }
    }

    @Test
    void headEndingAtTheLimitIsAcceptedAndOneByteOverIsRefused() throws Exception {
        startProxy();
        String prefix = "GET http://blocked.test/ HTTP/1.1\r\nX: ";
        int limit = 64 * 1024;

        String atLimit = prefix + "a".repeat(limit - prefix.length() - 4) + "\r\n\r\n";
        String overLimit = prefix + "a".repeat(limit - prefix.length() - 3) + "\r\n\r\n";

        assertThat(atLimit).hasSize(limit);
        assertThat(request(atLimit)).startsWith("HTTP/1.1 403");
        assertThat(request(overLimit)).startsWith("HTTP/1.1 431");
    }

    @Test
    void aConnectionClosedBeforeTheHeadEndsGetsNoUpstreamContact() throws Exception {
        startProxy();

        try (Socket client = connect()) {
            client.getOutputStream().write("CONNECT allowed.test:80 HTTP/1.1\r\n".getBytes(StandardCharsets.US_ASCII));
            client.shutdownOutput();
            assertThat(readHead(client.getInputStream())).startsWith("HTTP/1.1 400");
        }
        assertThat(resolvedHosts).isEmpty();
    }

    @Test
    void anEmptyRequestLineIsAnswered400() throws Exception {
        startProxy();

        assertThat(request("\r\n\r\n")).startsWith("HTTP/1.1 400");
        assertThat(resolvedHosts).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CONNECT allowed.test:80 HTTP/2.0", "CONNECT allowed.test:80 FTP/1.1",
            "CONNECT allowed.test:80 http/1.1", "CONNECT allowed.test:80", "CONNECT  allowed.test:80 HTTP/1.1",
            "CONNECT allowed.test: HTTP/1.1", "CONNECT :80 HTTP/1.1", "CONNECT allowed.test:8a HTTP/1.1",
            "CONNECT allowed.test:-1 HTTP/1.1", "CONNECT allowed.test:000080 HTTP/1.1",
            "CONNECT allowed.test:65536 HTTP/1.1", "CONNECT allowed.test:99999 HTTP/1.1",
            "CONNECT [::1 HTTP/1.1", "CONNECT [::1] HTTP/1.1", "CONNECT [::1]: HTTP/1.1", "CONNECT [::1]80 HTTP/1.1",
            "CONNECT [zz::1]:80 HTTP/1.1", "CONNECT [::1]:0 HTTP/1.1", "CONNECT []:80 HTTP/1.1",
            "GET http://allowed.test:0/ HTTP/1.1", "GET http://allowed.test:65536/ HTTP/1.1",
            "GET http://a b/ HTTP/1.1", "GET http:///path HTTP/1.1", "GET http://[zz::1]/ HTTP/1.1"})
    void invalidTargetsAreRefusedBeforeAnyLookup(String requestLine) throws Exception {
        startProxy();

        assertThat(request(requestLine + "\r\n\r\n")).startsWith("HTTP/1.1 400");
        assertThat(resolvedHosts).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"CONNECT allowed.test:1 HTTP/1.1", "CONNECT allowed.test:65535 HTTP/1.1",
            "CONNECT allowed.test:00080 HTTP/1.0", "GET http://allowed.test:1/ HTTP/1.1",
            "GET http://allowed.test:65535/ HTTP/1.0", "GET http://allowed.test/ HTTP/1.1"})
    void targetsAtTheValidEdgesReachTheConnectStep(String requestLine) throws Exception {
        startProxy();

        String reply = request(requestLine + "\r\n\r\n");

        assertThat(reply).doesNotStartWith("HTTP/1.1 400");
        assertThat(resolvedHosts).containsExactly("allowed.test");
    }

    @Test
    void connectToAnIpv6LiteralHandsTheBareAddressToTheResolver() throws Exception {
        startProxy();

        request("CONNECT [::1]:" + closedPort() + " HTTP/1.1\r\n\r\n");

        assertThat(resolvedHosts).containsExactly("::1");
    }

    @Test
    void absoluteUriWithAnIpv6LiteralOrUppercaseSchemeIsAccepted() throws Exception {
        startProxy();
        int port = closedPort();

        assertThat(request("GET http://[::1]:" + port + "/ HTTP/1.1\r\n\r\n")).startsWith("HTTP/1.1 502");
        assertThat(request("GET HTTP://Allowed.Test:" + port + "/ HTTP/1.1\r\n\r\n")).startsWith("HTTP/1.1 502");

        assertThat(resolvedHosts).containsExactly("::1", "Allowed.Test");
    }

    @Test
    void connectIsATunnelButAnyOtherMethodIsForwardedAsAPlainRequest() throws Exception {
        startProxy();
        List<String> heads = new CopyOnWriteArrayList<>();
        ServerSocket upstream = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        toClose.add(upstream);
        Thread.ofVirtual().start(() -> {
            try (Socket s = upstream.accept()) {
                heads.add(readHead(s.getInputStream()));
                s.getOutputStream().write("HTTP/1.1 204 No Content\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
            } catch (IOException ignored) {
            }
        });

        String reply = request("HEAD http://allowed.test:" + upstream.getLocalPort() + "/x HTTP/1.1\r\n\r\n");

        assertThat(reply).startsWith("HTTP/1.1 204").doesNotContain("Connection Established");
        assertThat(heads).hasSize(1);
        assertThat(heads.get(0)).startsWith("HEAD /x HTTP/1.1\r\n");
    }

    @Test
    void anAbsoluteRequestWithNoPathIsForwardedToTheRoot() throws Exception {
        startProxy();
        List<String> heads = new CopyOnWriteArrayList<>();
        int port = upstreamRecordingHeads(heads);

        request("GET http://allowed.test:" + port + " HTTP/1.1\r\n\r\n");
        request("GET http://allowed.test:" + port + "?q=1 HTTP/1.1\r\n\r\n");

        assertThat(heads).hasSize(2);
        assertThat(heads.get(0)).startsWith("GET / HTTP/1.1\r\n");
        assertThat(heads.get(1)).startsWith("GET /?q=1 HTTP/1.1\r\n");
    }

    @Test
    void hopByHopHeadersAreStrippedWhateverTheirCaseAndSpacing() throws Exception {
        startProxy();
        List<String> heads = new CopyOnWriteArrayList<>();
        int port = upstreamRecordingHeads(heads);

        request("GET http://allowed.test:" + port + "/ HTTP/1.1\r\nHost: allowed.test\r\nPROXY-CONNECTION: x\r\n"
                + "Proxy-Authorization : y\r\nCONNECTION: keep-alive\r\nkeep-ALIVE: 5\r\nUpgrade: websocket\r\n"
                + "X-Keep: Connection\r\n\r\n");

        assertThat(heads).hasSize(1);
        String head = heads.get(0);
        assertThat(head).contains("Host: allowed.test\r\n", "X-Keep: Connection\r\n", "Connection: close\r\n\r\n")
                .doesNotContainIgnoringCase("proxy-connection")
                .doesNotContainIgnoringCase("proxy-authorization")
                .doesNotContainIgnoringCase("keep-alive")
                .doesNotContainIgnoringCase("upgrade")
                .doesNotContain("CONNECTION: keep-alive");
    }

    @ParameterizedTest
    @ValueSource(strings = {"NoColonHeader", ": value"})
    void aMalformedHeaderLineIsAnswered400AndNothingIsForwarded(String header) throws Exception {
        startProxy();
        List<String> heads = new CopyOnWriteArrayList<>();
        int port = upstreamRecordingHeads(heads);

        String reply = request("GET http://allowed.test:" + port + "/ HTTP/1.1\r\n" + header + "\r\n\r\n");

        assertThat(reply).startsWith("HTTP/1.1 400");
        // Headers are validated after the upstream connect, so the upstream may see an empty
        // connection; what must never reach it is a request head.
        assertThat(heads).allMatch(String::isEmpty);
    }

    @Test
    void halfClosingTheClientSideReachesTheUpstreamAsEndOfStream() throws Exception {
        startProxy();
        List<String> received = new CopyOnWriteArrayList<>();
        ServerSocket upstream = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        toClose.add(upstream);
        Thread.ofVirtual().start(() -> {
            try (Socket s = upstream.accept()) {
                received.add(new String(s.getInputStream().readAllBytes(), StandardCharsets.US_ASCII));
                s.getOutputStream().write("done".getBytes(StandardCharsets.US_ASCII));
            } catch (IOException ignored) {
            }
        });

        try (Socket client = connect()) {
            client.getOutputStream().write(("CONNECT allowed.test:" + upstream.getLocalPort() + " HTTP/1.1\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            assertThat(readHead(client.getInputStream())).startsWith("HTTP/1.1 200");
            client.getOutputStream().write("hi".getBytes(StandardCharsets.US_ASCII));
            client.shutdownOutput();
            assertThat(new String(client.getInputStream().readAllBytes(), StandardCharsets.US_ASCII)).isEqualTo("done");
        }

        assertThat(received).containsExactly("hi");
    }

    @Test
    void closeStopsAcceptingAndIsIdempotent() throws Exception {
        java.util.Set<Thread> before = acceptorThreads();
        startProxy();
        java.util.Set<Thread> ours = acceptorThreads();
        ours.removeAll(before);
        assertThat(ours).hasSize(1);
        Thread acceptor = ours.iterator().next();

        proxy.close();
        proxy.close();

        // Not a connect to the freed port: surefire runs 4 forks, and another one can bind it.
        acceptor.join(2_000);
        assertThat(acceptor.isAlive()).isFalse();
    }

    private static java.util.Set<Thread> acceptorThreads() {
        java.util.Set<Thread> found = new java.util.HashSet<>();
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (t.getName().equals("egress-proxy-acceptor")) found.add(t);
        }
        return found;
    }

    @Test
    void closingAProxyThatNeverStartedIsHarmless() throws Exception {
        new EgressProxy(host -> Optional.empty()).close();
    }

    @Test
    void startingTwiceKeepsTheSameListener() throws Exception {
        startProxy();
        int port = proxy.address().getPort();

        proxy.start();

        assertThat(proxy.address().getPort()).isEqualTo(port);
        assertThat(request("garbage\r\n\r\n")).startsWith("HTTP/1.1 400");
    }

    private int upstreamRecordingHeads(List<String> heads) throws IOException {
        ServerSocket upstream = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        toClose.add(upstream);
        Thread.ofVirtual().start(() -> {
            try {
                while (true) {
                    Consumer<Socket> handler = s -> {
                        try (s) {
                            heads.add(readHead(s.getInputStream()));
                            s.getOutputStream().write("HTTP/1.1 204 No Content\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                        } catch (IOException ignored) {
                        }
                    };
                    handler.accept(upstream.accept());
                }
            } catch (IOException ignored) {
            }
        });
        return upstream.getLocalPort();
    }

    private String request(String raw) throws IOException {
        try (Socket client = connect()) {
            client.getOutputStream().write(raw.getBytes(StandardCharsets.ISO_8859_1));
            return new String(client.getInputStream().readAllBytes(), StandardCharsets.ISO_8859_1);
        }
    }

    private static int closedPort() throws IOException {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        }
    }

    private Socket connect() throws IOException {
        Socket s = new Socket(proxy.address().getAddress(), proxy.address().getPort());
        s.setSoTimeout(10_000);
        toClose.add(s);
        return s;
    }

    private static String readHead(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            buf.write(b);
            byte[] a = buf.toByteArray();
            int n = a.length;
            if (n >= 4 && a[n - 4] == '\r' && a[n - 3] == '\n' && a[n - 2] == '\r' && a[n - 1] == '\n') break;
        }
        return buf.toString(StandardCharsets.ISO_8859_1);
    }
}
