package ar.scraper.config;

import ar.scraper.scheduling.RunLogCapture;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;

class LogbackRunLogCaptureTest {

    private static final String NAME = "ar.scraper.config.LogbackRunLogCaptureTest.capture";

    @Test
    void capturesFormattedMessagesOneLineEachUntilClosed() {
        Logger log = LoggerFactory.getLogger(NAME);
        RunLogCapture.Handle handle = new LogbackRunLogCapture().start(NAME);
        log.warn("first {}", 1);
        log.warn("second");

        assertThat(handle.lines()).isEqualTo("first 1\nsecond\n");

        handle.close();
        log.info("after close");
        assertThat(handle.lines()).isEqualTo("first 1\nsecond\n");
    }

    @Test
    void emptyBeforeAnythingIsLogged() {
        RunLogCapture.Handle handle = new LogbackRunLogCapture().start(NAME + ".empty");
        try {
            assertThat(handle.lines()).isEmpty();
        } finally {
            handle.close();
        }
    }
}
