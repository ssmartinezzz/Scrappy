package ar.scraper.web.events;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClientQueueResyncFlagTest {

    private static final StatusEventJson.Wire RESYNC = new StatusEventJson.Wire("resync", "{}");

    private static StatusEventJson.Wire wire(int n) {
        return new StatusEventJson.Wire("scrape.status", "{\"n\":" + n + "}");
    }

    @Test
    void deliveringAResyncAllowsTheNextOne() throws Exception {
        ClientQueue q = new ClientQueue(4);
        q.offer(RESYNC);
        assertThat(q.poll(1)).isEqualTo(RESYNC);

        q.offer(RESYNC);

        assertThat(q.size()).isEqualTo(1);
    }

    @Test
    void deliveringAnOrdinaryEventKeepsTheQueuedResyncUnique() throws Exception {
        ClientQueue q = new ClientQueue(4);
        q.offer(wire(1));
        q.offer(RESYNC);
        assertThat(q.poll(1)).isEqualTo(wire(1));

        q.offer(RESYNC);

        assertThat(q.size()).isEqualTo(1);
    }

    @Test
    void sizeCountsQueuedEntries() {
        ClientQueue q = new ClientQueue(4);
        q.offer(wire(1));
        q.offer(wire(2));
        assertThat(q.size()).isEqualTo(2);
    }

    @Test
    void clearEmptiesTheQueueAndForgetsTheResync() throws Exception {
        ClientQueue q = new ClientQueue(4);
        q.offer(wire(1));
        q.offer(RESYNC);

        q.clear();

        assertThat(q.size()).isZero();
        assertThat(q.poll(1)).isNull();
        q.offer(RESYNC);
        assertThat(q.size()).isEqualTo(1);
    }
}
