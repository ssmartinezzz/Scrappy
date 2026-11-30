package ar.scraper.web.events;

import ar.scraper.scrape.ScraperStatus;
import ar.scraper.scrape.StatusEvent;
import ar.scraper.scrape.StatusEvents;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatusStreamsTest {

    private static final long LONG_PING = TimeUnit.HOURS.toMillis(1);

    private static final class Bus implements StatusEvents {
        final List<Consumer<StatusEvent>> listeners = new CopyOnWriteArrayList<>();
        final AtomicInteger closed = new AtomicInteger();

        @Override
        public void publish(StatusEvent event) {
            listeners.forEach(l -> l.accept(event));
        }

        @Override
        public Subscription subscribe(Consumer<StatusEvent> listener) {
            listeners.add(listener);
            return () -> {
                closed.incrementAndGet();
                listeners.remove(listener);
            };
        }
    }

    /** Stands in for the servlet-side handler a real response would attach to the emitter. */
    private static final class Client {
        final BlockingQueue<String> sent = new LinkedBlockingQueue<>();
        final AtomicBoolean completed = new AtomicBoolean();
        final CountDownLatch completedLatch = new CountDownLatch(1);
        final AtomicBoolean failSends = new AtomicBoolean();
        volatile Runnable onTimeout;
        volatile Consumer<Throwable> onError;
        volatile Runnable onCompletion;

        void attach(SseEmitter emitter) throws Exception {
            Class<?> handler = Class.forName(ResponseBodyEmitter.class.getName() + "$Handler");
            Object proxy = Proxy.newProxyInstance(handler.getClassLoader(), new Class<?>[] {handler},
                    (p, m, args) -> {
                        switch (m.getName()) {
                            case "send" -> {
                                if (failSends.get()) throw new IOException("client gone");
                                if (args[0] instanceof Set<?> set) {
                                    StringBuilder sb = new StringBuilder();
                                    for (Object o : set) {
                                        sb.append(((ResponseBodyEmitter.DataWithMediaType) o).getData());
                                    }
                                    sent.add(sb.toString());
                                } else {
                                    sent.add(String.valueOf(args[0]));
                                }
                            }
                            case "complete" -> {
                                completed.set(true);
                                completedLatch.countDown();
                            }
                            case "onTimeout" -> onTimeout = (Runnable) args[0];
                            case "onError" -> {
                                @SuppressWarnings("unchecked")
                                Consumer<Throwable> c = (Consumer<Throwable>) args[0];
                                onError = c;
                            }
                            case "onCompletion" -> onCompletion = (Runnable) args[0];
                            default -> { }
                        }
                        return null;
                    });
            ReflectionTestUtils.invokeMethod(emitter, "initialize", proxy);
        }

        String next() throws InterruptedException {
            String s = sent.poll(5, TimeUnit.SECONDS);
            assertThat(s).as("a frame within 5s").isNotNull();
            return s;
        }
    }

    private static StatusStreams streams(Bus bus) {
        return new StatusStreams(bus, 8, 60_000, LONG_PING);
    }

    private static StatusEvent.ScrapeStatus status(String msg) {
        return new StatusEvent.ScrapeStatus(ScraperStatus.DONE, msg);
    }

    private static StatusEvent.DbChanged cron() {
        return new StatusEvent.DbChanged("cron_execution", "insert", 1L, null, null, 1L, null);
    }

    @Test
    void firstFrameIsTheSnapshotAndTheStreamCountsAsOpen() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client client = new Client();

        SseEmitter emitter = s.open(false, () -> Map.of("a", 1));
        client.attach(emitter);

        String frame = client.next();
        assertThat(frame).contains("event:snapshot").contains("{\"a\":1}");
        assertThat(s.openStreams()).isEqualTo(1);
        assertThat(bus.listeners).hasSize(1);
        client.onCompletion.run();
    }

    @Test
    void liveEventsAreDeliveredAfterTheSnapshot() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client client = new Client();
        client.attach(s.open(false, () -> Map.of()));
        client.next();

        bus.publish(status("hola"));

        assertThat(client.next()).contains("event:scrape.status").contains("hola");
        client.onCompletion.run();
    }

    @Test
    void cronExecutionChangesReachOnlyAdmins() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client user = new Client();
        Client admin = new Client();
        user.attach(s.open(false, () -> Map.of()));
        admin.attach(s.open(true, () -> Map.of()));
        user.next();
        admin.next();

        bus.publish(cron());
        bus.publish(status("marker"));

        assertThat(user.next()).contains("marker");
        assertThat(admin.next()).contains("db.changed");
        assertThat(admin.next()).contains("marker");
        user.onCompletion.run();
        admin.onCompletion.run();
    }

    @Test
    void completionReleasesTheSlotAndTheSubscriptionExactlyOnce() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client client = new Client();
        client.attach(s.open(false, () -> Map.of()));
        client.next();

        client.onCompletion.run();
        client.onCompletion.run();

        assertThat(s.openStreams()).isZero();
        assertThat(bus.closed).hasValue(1);
        assertThat(bus.listeners).isEmpty();
    }

    @Test
    void anErrorClosesTheStream() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client client = new Client();
        client.attach(s.open(false, () -> Map.of()));
        client.next();

        client.onError.accept(new IOException("boom"));

        assertThat(s.openStreams()).isZero();
        assertThat(bus.closed).hasValue(1);
    }

    @Test
    void aTimeoutCompletesTheEmitter() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client client = new Client();
        client.attach(s.open(false, () -> Map.of()));
        client.next();

        client.onTimeout.run();

        assertThat(client.completed).isTrue();
        client.onCompletion.run();
    }

    @Test
    void aSendFailureCompletesAndClosesTheStream() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        Client client = new Client();
        client.attach(s.open(false, () -> Map.of()));
        client.next();

        client.failSends.set(true);
        bus.publish(status("lost"));

        assertThat(client.completedLatch.await(5, TimeUnit.SECONDS)).isTrue();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (s.openStreams() != 0 && System.nanoTime() < deadline) Thread.onSpinWait();
        assertThat(s.openStreams()).isZero();
        assertThat(bus.closed).hasValue(1);
    }

    @Test
    void anIdleStreamSendsPings() throws Exception {
        Bus bus = new Bus();
        StatusStreams s = new StatusStreams(bus, 8, 60_000, 5);
        Client client = new Client();
        client.attach(s.open(false, () -> Map.of()));
        client.next();

        assertThat(client.next()).contains("ping");
        client.onCompletion.run();
    }

    @Test
    void aFailingSnapshotReleasesEverythingAndPropagatesTheSameException() {
        Bus bus = new Bus();
        StatusStreams s = streams(bus);
        IllegalArgumentException boom = new IllegalArgumentException("no snapshot");

        assertThatThrownBy(() -> s.open(false, () -> { throw boom; })).isSameAs(boom);

        assertThat(s.openStreams()).isZero();
        assertThat(bus.closed).hasValue(1);
    }
}
