package ar.scraper.perf;

import static us.abstracta.jmeter.javadsl.JmeterDsl.jtlWriter;
import static us.abstracta.jmeter.javadsl.JmeterDsl.testPlan;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadGroup;

import org.junit.jupiter.api.Test;
import us.abstracta.jmeter.javadsl.core.TestPlanStats;

public class SmokeIT {

  @Test
  void cadaEndpointContestaDentroDeSuPresupuesto() throws Exception {
    TestPlanStats stats = testPlan(
        threadGroup("smoke", 1, 20, Config.mix(Config.token())),
        jtlWriter("target/jtl/smoke")
    ).run();

    Veredicto.dentroDePresupuesto(stats);
  }
}
