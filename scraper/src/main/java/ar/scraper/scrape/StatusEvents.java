package ar.scraper.scrape;

import java.util.function.Consumer;

public interface StatusEvents {

    void publish(StatusEvent event);

    Subscription subscribe(Consumer<StatusEvent> listener);

    interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    StatusEvents NONE = new StatusEvents() {
        @Override
        public void publish(StatusEvent event) {
        }

        @Override
        public Subscription subscribe(Consumer<StatusEvent> listener) {
            return () -> { };
        }
    };
}
