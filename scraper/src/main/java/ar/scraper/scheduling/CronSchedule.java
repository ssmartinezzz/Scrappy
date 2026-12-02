package ar.scraper.scheduling;

import java.time.ZonedDateTime;

public interface CronSchedule {

    ZonedDateTime nextRun(String cronExpr, ZonedDateTime from);

    boolean isValid(String cronExpr);
}
