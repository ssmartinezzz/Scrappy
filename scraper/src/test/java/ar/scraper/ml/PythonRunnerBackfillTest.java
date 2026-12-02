package ar.scraper.ml;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("ML Pipeline")
@Feature("Python Runner")
@Story("Embeddings backfill launcher")
@DisplayName("PythonRunner — backfill ProcessBuilder wiring")
class PythonRunnerBackfillTest {

    private final PythonRunner runner = new PythonRunner();

    @Test
    void commandContainsBackfillSubcommandWithoutDbPathArgv() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        assertThat(pb.command()).contains("backfill");
        assertThat(pb.command()).doesNotContain("scraper.db");
    }

    @Test
    void commandIncludesForceFlagWhenForceTrue() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", true, true);

        assertThat(pb.command()).contains("--force");
    }

    @Test
    void commandOmitsForceFlagWhenForceFalse() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        assertThat(pb.command()).doesNotContain("--force");
    }

    @Test
    void commandIncludesNoGpuFlagWhenGpuDisabled() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, false);

        assertThat(pb.command()).contains("--no-gpu");
    }

    @Test
    void commandOmitsNoGpuFlagWhenGpuEnabled() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        assertThat(pb.command()).doesNotContain("--no-gpu");
    }

    @Test
    void setsCudaVisibleDevicesWhenGpuDisabled() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, false);

        assertThat(pb.environment()).containsEntry("CUDA_VISIBLE_DEVICES", "-1");
    }

    @Test
    void leavesCudaVisibleDevicesUnsetWhenGpuEnabled() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        assertThat(pb.environment()).doesNotContainKey("CUDA_VISIBLE_DEVICES");
    }

    @Test
    void setsUtf8EnvironmentForSubprocess() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        assertThat(pb.environment())
                .containsEntry("PYTHONIOENCODING", "utf-8")
                .containsEntry("PYTHONUTF8", "1")
                .containsEntry("PYTHONUNBUFFERED", "1");
    }

    @Test
    void setsHfHomeToModelsMarqoDirectoryUnderWorkDirFallback() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        Path expected = Paths.get("").toAbsolutePath().resolve("_models").resolve("marqo");
        assertThat(pb.environment()).containsEntry("HF_HOME", expected.toString());
    }

    @Test
    void setsScraperModelsRootEnvVar() {
        ProcessBuilder pb = runner.construirProcessBuilderBackfill(
                "python", "script.py", false, true);

        Path expected = Paths.get("").toAbsolutePath().resolve("_models");
        assertThat(pb.environment()).containsEntry("SCRAPER_MODELS_ROOT", expected.toString());
    }

    @Test
    void resolveModelsRootPrefersExplicitEnvValue(@org.junit.jupiter.api.io.TempDir Path workDir) {
        String resolved = PythonRunner.resolveModelsRoot("/custom/models/root", workDir);
        assertThat(resolved).isEqualTo("/custom/models/root");
    }

    @Test
    void resolveModelsRootFallsBackToWorkDirModelsWhenEnvUnset(
            @org.junit.jupiter.api.io.TempDir Path workDir) {
        String resolved = PythonRunner.resolveModelsRoot(null, workDir);
        assertThat(resolved).isEqualTo(workDir.resolve("_models").toString());
    }

    @Test
    void resolveModelsRootFallsBackToWorkDirModelsWhenEnvBlank(
            @org.junit.jupiter.api.io.TempDir Path workDir) {
        String resolved = PythonRunner.resolveModelsRoot("   ", workDir);
        assertThat(resolved).isEqualTo(workDir.resolve("_models").toString());
    }

    @Test
    void hfHomeParaModelsRootAppendsMarqo() {
        String resolved = PythonRunner.hfHomeParaModelsRoot("/some/root");
        assertThat(resolved).isEqualTo(Paths.get("/some/root").resolve("marqo").toString());
    }

    @Test
    void toPsycopgDsnStripsJdbcPrefix() {
        String dsn = PythonRunner.toPsycopgDsn(
                "jdbc:postgresql://127.0.0.1:5432/scraper", null, null);
        assertThat(dsn).isEqualTo("postgresql://127.0.0.1:5432/scraper");
    }

    @Test
    void toPsycopgDsnAppendsUsernameAndPasswordAsQueryParams() {
        String dsn = PythonRunner.toPsycopgDsn(
                "jdbc:postgresql://127.0.0.1:5432/scraper", "postgres", "secret");
        assertThat(dsn).isEqualTo("postgresql://127.0.0.1:5432/scraper?user=postgres&password=secret");
    }

    @Test
    void toPsycopgDsnAppendsOnlyUsernameWhenPasswordBlank() {
        String dsn = PythonRunner.toPsycopgDsn(
                "jdbc:postgresql://127.0.0.1:5432/scraper", "postgres", "");
        assertThat(dsn).isEqualTo("postgresql://127.0.0.1:5432/scraper?user=postgres");
    }

    @Test
    void toPsycopgDsnLeavesNonJdbcUrlUnchangedWhenAlreadyPlain() {
        String dsn = PythonRunner.toPsycopgDsn(
                "postgresql://127.0.0.1:5432/scraper", null, null);
        assertThat(dsn).isEqualTo("postgresql://127.0.0.1:5432/scraper");
    }

    @Test
    void toPsycopgDsnReturnsNullWhenInputNull() {
        assertThat(PythonRunner.toPsycopgDsn(null, "postgres", "x")).isNull();
    }

    @Test
    void aplicarEnvBaseDatosYModelosSetsPsycopgFormattedDatabaseUrlFromEnv(
            @org.junit.jupiter.api.io.TempDir Path workDir) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("python", "script.py");
        PythonRunner runner = new PythonRunner();
        runner.aplicarEnvBaseDatosYModelos(pb, workDir);

        String jvmDatabaseUrl = System.getenv("DATABASE_URL");
        if (jvmDatabaseUrl == null) {
            assertThat(pb.environment()).doesNotContainKey("DATABASE_URL");
        } else {
            assertThat(pb.environment().get("DATABASE_URL")).doesNotStartWith("jdbc:");
        }
    }
}
