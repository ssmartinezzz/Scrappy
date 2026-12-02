package ar.scraper.ml;

import ar.scraper.ml.PythonRunner.TrainingStatus;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("ML Pipeline")
@Feature("Python Runner")
@Story("Sequenced text-training + embeddings backfill (T5.4)")
@DisplayName("PythonRunner — construirIndiceVisualEnBackground sequencing seams")
class PythonRunnerSequencingTest {

    private final PythonRunner runner = new PythonRunner();

    @Test
    void skipsWhenModelExistsAndRecentAndNotForced() {
        long unaHora = 3600_000L;
        assertThat(runner.debeSaltearEntrenamientoPorFrescura(true, false, unaHora)).isTrue();
    }

    @Test
    void doesNotSkipWhenForceRetrainTrueEvenIfRecent() {
        long unaHora = 3600_000L;
        assertThat(runner.debeSaltearEntrenamientoPorFrescura(true, true, unaHora)).isFalse();
    }

    @Test
    void doesNotSkipWhenModelDoesNotExist() {
        long unaHora = 3600_000L;
        assertThat(runner.debeSaltearEntrenamientoPorFrescura(false, false, unaHora)).isFalse();
    }

    @Test
    void doesNotSkipWhenModelOlderThan24h() {
        long veinticincoHoras = 25L * 3600_000L;
        assertThat(runner.debeSaltearEntrenamientoPorFrescura(true, false, veinticincoHoras)).isFalse();
    }

    @Test
    void borderlineExactly24hIsNotSkipped() {
        long veinticuatroHoras = 24L * 3600_000L;
        assertThat(runner.debeSaltearEntrenamientoPorFrescura(true, false, veinticuatroHoras)).isFalse();
    }

    @Test
    void parsesValidProgressLineTaggedWithMacroPhaseTraining() {
        TrainingStatus previo = new TrainingStatus(true, "training", 0, "", "2026-01-01T00:00:00Z");
        TrainingStatus result = runner.parsearLineaProgreso(
                "{\"phase\":\"text\",\"pct\":42,\"msg\":\"entrenando\"}", "training", previo);

        assertThat(result.phase()).isEqualTo("training");
        assertThat(result.pct()).isEqualTo(42);
        assertThat(result.msg()).isEqualTo("entrenando");
        assertThat(result.startedAt()).isEqualTo("2026-01-01T00:00:00Z");
        assertThat(result.running()).isTrue();
    }

    @Test
    void parsesValidProgressLineTaggedWithMacroPhaseEmbedding() {
        TrainingStatus previo = new TrainingStatus(true, "embedding", 0, "", "2026-01-01T00:00:00Z");
        TrainingStatus result = runner.parsearLineaProgreso(
                "{\"phase\":\"embedding\",\"pct\":70,\"msg\":\"clasificando\"}", "embedding", previo);

        assertThat(result.phase()).isEqualTo("embedding");
        assertThat(result.pct()).isEqualTo(70);
        assertThat(result.msg()).isEqualTo("clasificando");
    }

    @Test
    void nonJsonLineLeavesStatusUnchanged() {
        TrainingStatus previo = new TrainingStatus(true, "training", 10, "prev", "t0");
        TrainingStatus result = runner.parsearLineaProgreso("not json at all", "training", previo);

        assertThat(result).isEqualTo(previo);
    }

    @Test
    void jsonLineWithoutPctKeyLeavesStatusUnchanged() {
        TrainingStatus previo = new TrainingStatus(true, "training", 10, "prev", "t0");
        TrainingStatus result = runner.parsearLineaProgreso("{\"status\":\"ok\"}", "training", previo);

        assertThat(result).isEqualTo(previo);
    }

    @Test
    void malformedJsonLeavesStatusUnchanged() {
        TrainingStatus previo = new TrainingStatus(true, "training", 10, "prev", "t0");
        TrainingStatus result = runner.parsearLineaProgreso("{\"pct\": not-a-number", "training", previo);

        assertThat(result).isEqualTo(previo);
    }

    @Test
    void nullLineLeavesStatusUnchanged() {
        TrainingStatus previo = new TrainingStatus(true, "training", 10, "prev", "t0");
        TrainingStatus result = runner.parsearLineaProgreso(null, "training", previo);

        assertThat(result).isEqualTo(previo);
    }

    @Test
    void extraerProcesadasParsesProcessedCountFromPerRowProgressLine() {
        String line = "{\"phase\":\"embedding\",\"pct\":25,\"msg\":\"5/20 — https://site.com/p\"}";
        assertThat(runner.extraerProcesadasDeLineaProgreso(line)).isEqualTo(5);
    }

    @Test
    void extraerProcesadasReturnsMinusOneForNoPendingProductsMessage() {
        String line = "{\"phase\":\"embedding\",\"pct\":100,\"msg\":\"sin productos pendientes\"}";
        assertThat(runner.extraerProcesadasDeLineaProgreso(line)).isEqualTo(-1);
    }

    @Test
    void extraerProcesadasReturnsMinusOneForCompletionMessage() {
        String line = "{\"phase\":\"embedding\",\"pct\":100,\"msg\":\"backfill completo\"}";
        assertThat(runner.extraerProcesadasDeLineaProgreso(line)).isEqualTo(-1);
    }

    @Test
    void extraerProcesadasReturnsMinusOneForNonJsonOrMalformedLine() {
        assertThat(runner.extraerProcesadasDeLineaProgreso("not json")).isEqualTo(-1);
        assertThat(runner.extraerProcesadasDeLineaProgreso(null)).isEqualTo(-1);
        assertThat(runner.extraerProcesadasDeLineaProgreso("{\"pct\": not-a-number")).isEqualTo(-1);
    }

    @Test
    void backfillIsDegradedWhenEveryProcessedRowHadNoVisualSignal() {
        assertThat(runner.esBackfillDegradado(20, 20)).isTrue();
    }

    @Test
    void backfillIsNotDegradedWhenSomeRowsPersistedSignal() {
        assertThat(runner.esBackfillDegradado(20, 5)).isFalse();
    }

    @Test
    void backfillIsNotDegradedWhenNoRowsWereProcessed() {
        assertThat(runner.esBackfillDegradado(-1, 0)).isFalse();
        assertThat(runner.esBackfillDegradado(0, 0)).isFalse();
    }

    @Test
    void resetsToIdleOnlyWhenBothPhasesSucceed() {
        assertThat(runner.debeResetearAIdleTrasSecuencia(true, true)).isTrue();
    }

    @Test
    void doesNotResetToIdleWhenTrainingPhaseFails() {
        assertThat(runner.debeResetearAIdleTrasSecuencia(false, true)).isFalse();
    }

    @Test
    void doesNotResetToIdleWhenBackfillPhaseFails() {
        assertThat(runner.debeResetearAIdleTrasSecuencia(true, false)).isFalse();
    }

    @Test
    void doesNotResetToIdleWhenBothPhasesFail() {
        assertThat(runner.debeResetearAIdleTrasSecuencia(false, false)).isFalse();
    }

    private static final String PYTHON_INEXISTENTE = "this-python-executable-does-not-exist-xyz";

    @Test
    void trainingPhaseWritesDurableErrorStatusWhenProcessCannotStart(@org.junit.jupiter.api.io.TempDir
            java.nio.file.Path workDir) {
        boolean ok = runner.ejecutarFaseEntrenamientoSecuenciada(
                PYTHON_INEXISTENTE, workDir, false, false, 8, false);

        assertThat(ok).isFalse();
        TrainingStatus estado = runner.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isEqualTo("error");
        assertThat(estado.msg()).contains("training");
    }

    @Test
    void backfillPhaseWritesDurableErrorStatusWhenProcessCannotStart(@org.junit.jupiter.api.io.TempDir
            java.nio.file.Path workDir) {
        boolean ok = runner.ejecutarFaseBackfillSecuenciada(
                PYTHON_INEXISTENTE, workDir, false, false);

        assertThat(ok).isFalse();
        TrainingStatus estado = runner.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isEqualTo("error");
        assertThat(estado.msg()).contains("embedding");
    }

    private String escribirPythonFalso(java.nio.file.Path dir, int trainExitCode, int backfillExitCode)
            throws Exception {
        java.nio.file.Path script = dir.resolve("fake_python.bat");
        String contenido = "@echo off\r\n"
                + "echo %1 | findstr /C:\"ml_train.py\" >nul\r\n"
                + "if %errorlevel%==0 exit /b " + trainExitCode + "\r\n"
                + "echo %1 | findstr /C:\"ml_embeddings.py\" >nul\r\n"
                + "if %errorlevel%==0 exit /b " + backfillExitCode + "\r\n"
                + "exit /b 0\r\n";
        java.nio.file.Files.writeString(script, contenido);
        return script.toAbsolutePath().toString();
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    @DisplayName("both phases succeed -> terminal status resets to idle")
    void bothPhasesSucceedEndsIdle(@org.junit.jupiter.api.io.TempDir java.nio.file.Path workDir) throws Exception {
        String python = escribirPythonFalso(workDir, 0, 0);

        runner.ejecutarSecuenciaIndiceVisual(python, workDir,
                false, false, 8, false, false);

        TrainingStatus estado = runner.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isEqualTo("idle");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    @DisplayName("FIXV-001 regression: training fails, backfill succeeds -> durable non-running error status, never stuck running")
    void trainingFailsBackfillSucceedsEndsInDurableErrorNeverStuckRunning(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path workDir) throws Exception {
        String python = escribirPythonFalso(workDir, 1, 0);

        runner.ejecutarSecuenciaIndiceVisual(python, workDir,
                false, false, 8, false, false);

        TrainingStatus estado = runner.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isNotEqualTo("idle");
        assertThat(estado.phase()).isEqualTo("error");
        assertThat(estado.msg()).contains("training");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    @DisplayName("training succeeds, backfill fails -> durable error status (pre-existing, unaffected by the fix)")
    void trainingSucceedsBackfillFailsEndsInDurableError(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path workDir) throws Exception {
        String python = escribirPythonFalso(workDir, 0, 1);

        runner.ejecutarSecuenciaIndiceVisual(python, workDir,
                false, false, 8, false, false);

        TrainingStatus estado = runner.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isNotEqualTo("idle");
        assertThat(estado.phase()).isEqualTo("error");
        assertThat(estado.msg()).contains("embedding");
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    @DisplayName("both phases fail -> durable error status (pre-existing, unaffected by the fix)")
    void bothPhasesFailEndInDurableError(@org.junit.jupiter.api.io.TempDir java.nio.file.Path workDir)
            throws Exception {
        String python = escribirPythonFalso(workDir, 1, 1);

        runner.ejecutarSecuenciaIndiceVisual(python, workDir,
                false, false, 8, false, false);

        TrainingStatus estado = runner.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isNotEqualTo("idle");
        assertThat(estado.phase()).isEqualTo("error");
    }

    @Test
    @DisplayName("guard reserves the slot from idle and flips trainingStatus synchronously")
    void reservaSecuenciaTieneExitoDesdeIdle() {
        assertThat(runner.isTrainingRunning()).isFalse();

        boolean reservado = runner.intentarReservarSecuenciaIndiceVisual();

        assertThat(reservado).isTrue();
        assertThat(runner.isTrainingRunning()).isTrue();
    }

    @Test
    @DisplayName("guard rejects a second reservation while one is already in flight")
    void reservaSecuenciaFallaCuandoYaHayUnaEnCurso() {
        assertThat(runner.intentarReservarSecuenciaIndiceVisual()).isTrue();

        boolean segundaReserva = runner.intentarReservarSecuenciaIndiceVisual();

        assertThat(segundaReserva).isFalse();
    }

    @Test
    @DisplayName("guard succeeds again from a durable non-idle error state (running=false but phase!=idle)")
    void reservaSecuenciaTieneExitoTrasEstadoDeErrorDurable(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path workDir) {
        runner.ejecutarFaseEntrenamientoSecuenciada(PYTHON_INEXISTENTE, workDir,
                false, false, 8, false);
        assertThat(runner.getTrainingStatus().phase()).isEqualTo("error");
        assertThat(runner.isTrainingRunning()).isFalse();

        assertThat(runner.intentarReservarSecuenciaIndiceVisual()).isTrue();
    }

    @Test
    @DisplayName("construirIndiceVisualEnBackground no-ops when a sequence is already reserved/running")
    void construirIndiceVisualNoOpCuandoYaHayUnaSecuenciaEnCurso() throws Exception {
        assertThat(runner.intentarReservarSecuenciaIndiceVisual()).isTrue();
        TrainingStatus antes = runner.getTrainingStatus();

        boolean iniciado = runner.construirIndiceVisualEnBackground(false, false, 8, false);
        Thread.sleep(100);

        assertThat(iniciado).isFalse();
        assertThat(runner.getTrainingStatus()).isEqualTo(antes);
    }

    @Test
    @DisplayName("RESI-002: entrypoint returns the CAS result — winner true, immediate second caller false")
    void construirIndiceVisualDevuelveResultadoDelCas() {
        PythonRunner sinHiloReal = new PythonRunner() {
            @Override String detectarPython() { return "python-fake"; }
            @Override Thread lanzarHiloSecuencia(Runnable body) { return new Thread(body); }
        };

        boolean ganador  = sinHiloReal.construirIndiceVisualEnBackground(false, false, 8, false);
        boolean perdedor = sinHiloReal.construirIndiceVisualEnBackground(false, false, 8, false);

        assertThat(ganador).isTrue();
        assertThat(perdedor).isFalse();
        assertThat(sinHiloReal.isTrainingRunning()).isTrue();
    }

    @Test
    @DisplayName("RESI-001: thread-start failure writes a durable error, releases the slot, and rethrows")
    void falloAlLanzarHiloLiberaLaReservaYPropagaElError() {
        PythonRunner fallaAlLanzar = new PythonRunner() {
            @Override String detectarPython() { return "python-fake"; }
            @Override Thread lanzarHiloSecuencia(Runnable body) {
                throw new IllegalStateException("no se pudo crear el hilo");
            }
        };

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                fallaAlLanzar.construirIndiceVisualEnBackground(false, false, 8, false))
            .isInstanceOf(IllegalStateException.class);

        TrainingStatus estado = fallaAlLanzar.getTrainingStatus();
        assertThat(estado.running()).isFalse();
        assertThat(estado.phase()).isEqualTo("error");
        assertThat(fallaAlLanzar.intentarReservarSecuenciaIndiceVisual()).isTrue();
    }
}
