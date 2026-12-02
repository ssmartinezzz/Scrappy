package ar.scraper.perf;

import static us.abstracta.jmeter.javadsl.JmeterDsl.jtlWriter;
import static us.abstracta.jmeter.javadsl.JmeterDsl.testPlan;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadGroup;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import us.abstracta.jmeter.javadsl.core.TestPlanStats;

public class StressIT {

  @Test
  void escalonesHastaDoscientosUsuarios() throws Exception {
    TestPlanStats stats = testPlan(
        threadGroup("stress")
            .rampToAndHold(25,  Duration.ofSeconds(15), Duration.ofMinutes(1))
            .rampToAndHold(50,  Duration.ofSeconds(15), Duration.ofMinutes(1))
            .rampToAndHold(100, Duration.ofSeconds(15), Duration.ofMinutes(1))
            .rampToAndHold(200, Duration.ofSeconds(15), Duration.ofMinutes(1))
            .rampTo(0, Duration.ofSeconds(10))
            .children(Config.mix(Config.token())),
        jtlWriter("target/jtl/stress")
    ).run();

    System.out.printf("p95 global: %d ms · %d errores en %d requests%n",
        stats.overall().sampleTime().perc95().toMillis(),
        stats.overall().errorsCount(),
        stats.overall().samplesCount());
  }
}
