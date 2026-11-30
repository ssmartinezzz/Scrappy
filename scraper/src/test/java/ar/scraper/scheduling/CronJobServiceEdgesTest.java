package ar.scraper.scheduling;

import org.junit.jupiter.api.Test;

import ar.scraper.config.SpringCronSchedule;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class CronJobServiceEdgesTest {

    private static final ZoneId ZONE = ZoneId.of("America/Argentina/Buenos_Aires");
    private final Clock clock = Clock.fixed(ZonedDateTime.of(2026, 7, 5, 10, 0, 0, 0, ZONE).toInstant(), ZONE);
    private final CronPort db = mock(CronPort.class);
    private final CronJobService service = new CronJobService(db, mock(CronJobRunner.class), clock,
            new SpringCronSchedule());

    private static CronJob job(long id, String nextRunAt) {
        return new CronJob(id, "J" + id, 0, 0, List.of(), false, false, "0 0 3 * * *", true, "c", "u", null,
                nextRunAt);
    }

    @Test
    void updateReportsWhatTheStoreSays() {
        assertThat(service.updateJob(1, "n", 0, 1, List.of(), false, false, "0 0 5 * * *", true)).isFalse();
    }

    @Test
    void nextRunWithAnOffsetIsComparedAsAnInstant() {
        // 12:00Z is 09:00 in Buenos Aires, before the fixed "now" of 10:00; 14:00Z is 11:00 there, after it.
        CronJob past = job(1, "2026-07-05T12:00:00Z");
        CronJob future = job(2, "2026-07-05T14:00:00Z");

        List<CronJob> due = service.dueJobs(List.of(past, future), ZonedDateTime.now(clock));

        assertThat(due).extracting(CronJob::id).containsExactly(1L);
    }
}
