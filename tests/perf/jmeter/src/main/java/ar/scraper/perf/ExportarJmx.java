package ar.scraper.perf;

import static us.abstracta.jmeter.javadsl.JmeterDsl.testPlan;
import static us.abstracta.jmeter.javadsl.JmeterDsl.threadGroup;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public class ExportarJmx {

  public static void main(String[] args) throws Exception {
    Path destino = Path.of(args.length > 0 ? args[0] : "target/jmx");
    Files.createDirectories(destino);

    String token = "PEGAR_UN_TOKEN_ACA";

    testPlan(threadGroup("smoke", 1, 20, Config.mix(token)))
        .saveAsJmx(destino.resolve("smoke.jmx").toString());

    testPlan(
        threadGroup("carga")
            .rampToAndHold(20, Duration.ofSeconds(30), Duration.ofMinutes(3))
            .children(Config.mixConPausa(token)))
        .saveAsJmx(destino.resolve("carga.jmx").toString());

    System.out.println("planes escritos en " + destino.toAbsolutePath());
  }
}
