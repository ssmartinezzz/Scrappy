package ar.scraper.ml;

import ar.scraper.ml.PythonRunner.ResultadoEspera;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("ML Pipeline")
@Feature("Python Runner")
@Story("Bounded subprocess read + timeout (RESI-001)")
@DisplayName("PythonRunner — esperarConDrain bounded read/timeout")
@EnabledOnOs(OS.WINDOWS)
class PythonRunnerEsperarConDrainTest {

    private final PythonRunner runner = new PythonRunner();

    @Test
    @DisplayName("times out promptly when the child stays alive with silent stdout, instead of blocking forever")
    void timesOutPromptlyWhenChildStaysAliveWithSilentStdout() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "ping -n 5 127.0.0.1 >NUL");
        Process proc = pb.start();

        long start = System.nanoTime();
        ResultadoEspera resultado = runner.esperarConDrain(
                proc, 300, TimeUnit.MILLISECONDS, "training", null, null);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;

        assertThat(resultado.finished()).isFalse();
        assertThat(resultado.exitCode()).isEqualTo(-1);
        assertThat(elapsedMs).isLessThan(3000);
        assertThat(proc.isAlive()).isFalse();
    }

    @Test
    @DisplayName("returns exit code and drains both streams when the process finishes normally")
    void returnsExitCodeAndDrainsStreamsWhenProcessFinishesNormally() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "echo out-line 1>&2 & exit /b 0");
        Process proc = pb.start();

        List<String> stderrLines = new CopyOnWriteArrayList<>();
        List<String> stdoutLines = new CopyOnWriteArrayList<>();
        ResultadoEspera resultado = runner.esperarConDrain(
                proc, 10, TimeUnit.SECONDS, "training", stdoutLines::add, stderrLines::add);

        assertThat(resultado.finished()).isTrue();
        assertThat(resultado.exitCode()).isZero();
        assertThat(stderrLines).anySatisfy(l -> assertThat(l).contains("out-line"));
    }

    @Test
    @DisplayName("non-zero exit code is surfaced when the process finishes")
    void surfacesNonZeroExitCode() throws Exception {
        ProcessBuilder pb = new ProcessBuilder("cmd", "/c", "exit /b 3");
        Process proc = pb.start();

        ResultadoEspera resultado = runner.esperarConDrain(
                proc, 10, TimeUnit.SECONDS, "embedding", null, null);

        assertThat(resultado.finished()).isTrue();
        assertThat(resultado.exitCode()).isEqualTo(3);
    }
}
