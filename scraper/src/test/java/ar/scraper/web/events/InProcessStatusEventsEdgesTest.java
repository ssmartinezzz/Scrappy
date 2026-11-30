package ar.scraper.web.events;

import ar.scraper.scrape.StatusEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InProcessStatusEventsEdgesTest {

    private static StatusEvent.ScrapeProgress progress(int n) {
        return new StatusEvent.ScrapeProgress(10, n, n, List.of());
    }

    @Test
    void progressExactlyOnTheGapGoesOutAtOnce() {
        AtomicLong clock = new AtomicLong(1_000);
        List<Runnable> scheduled = new ArrayList<>();
        InProcessStatusEvents bus = new InProcessStatusEvents(250, clock::get, (d, t) -> scheduled.add(t));
        List<StatusEvent> heard = new ArrayList<>();
        bus.subscribe(heard::add);

        bus.publish(progress(1));
        clock.addAndGet(250);
        bus.publish(progress(2));

        assertThat(heard).containsExactly(progress(1), progress(2));
        assertThat(scheduled).isEmpty();
    }

    @Test
    void shutdownWithoutAnOwnSchedulerIsHarmless() {
        new InProcessStatusEvents(250, () -> 0L, (d, t) -> { }).shutdown();
    }

    @Test
    void shutdownStopsTheOwnScheduler() {
        InProcessStatusEvents bus = new InProcessStatusEvents();
        bus.shutdown();

        bus.publish(progress(1));
        assertThatThrownBy(() -> bus.publish(progress(2))).isInstanceOf(RejectedExecutionException.class);
    }

    @Test
    void theDefaultFlushRunsOnANamedDaemonThread() throws Exception {
        InProcessStatusEvents bus = new InProcessStatusEvents();
        List<Thread> flushed = new CopyOnWriteArrayList<>();
        CountDownLatch second = new CountDownLatch(1);
        Thread caller = Thread.currentThread();
        bus.subscribe(e -> {
            if (Thread.currentThread() != caller) {
                flushed.add(Thread.currentThread());
                second.countDown();
            }
        });
        try {
            bus.publish(progress(1));
            bus.publish(progress(2));

            assertThat(second.await(5, TimeUnit.SECONDS)).isTrue();
            assertThat(flushed.get(0).getName()).isEqualTo("status-events-flush");
            assertThat(flushed.get(0).isDaemon()).isTrue();
        } finally {
            bus.shutdown();
        }
    }
}
