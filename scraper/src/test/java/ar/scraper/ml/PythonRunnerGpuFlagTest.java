package ar.scraper.ml;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("ML Pipeline")
@Feature("Python Runner")
@Story("GPU flag")
@DisplayName("PythonRunner — force-CPU wiring via CUDA_VISIBLE_DEVICES")
class PythonRunnerGpuFlagTest {

    private final PythonRunner runner = new PythonRunner();

    @Test
    void scoringProcessBuilderSetsCudaVisibleDevicesWhenGpuDisabled() {
        ProcessBuilder pb = runner.construirProcessBuilderScoring(
                "python", Path.of("script.py"), Path.of("prod.json"),
                Path.of("out.json"), Path.of("hist.json"), Path.of("."), false);

        assertThat(pb.environment()).containsEntry("CUDA_VISIBLE_DEVICES", "-1");
    }

    @Test
    void scoringProcessBuilderLeavesCudaVisibleDevicesUnsetWhenGpuEnabled() {
        ProcessBuilder pb = runner.construirProcessBuilderScoring(
                "python", Path.of("script.py"), Path.of("prod.json"),
                Path.of("out.json"), Path.of("hist.json"), Path.of("."), true);

        assertThat(pb.environment()).doesNotContainKey("CUDA_VISIBLE_DEVICES");
    }

    @Test
    void trainingProcessBuilderSetsCudaVisibleDevicesWhenGpuDisabled() {
        ProcessBuilder pb = runner.construirProcessBuilderEntrenamiento(
                List.of("python", "ml_train.py", "db.sqlite"), Path.of("."), false);

        assertThat(pb.environment()).containsEntry("CUDA_VISIBLE_DEVICES", "-1");
    }

    @Test
    void trainingProcessBuilderLeavesCudaVisibleDevicesUnsetWhenGpuEnabled() {
        ProcessBuilder pb = runner.construirProcessBuilderEntrenamiento(
                List.of("python", "ml_train.py", "db.sqlite"), Path.of("."), true);

        assertThat(pb.environment()).doesNotContainKey("CUDA_VISIBLE_DEVICES");
    }

    @Test
    void probeProcessBuilderSetsCudaVisibleDevicesWhenForceCpu() {
        ProcessBuilder pb = runner.construirProcessBuilderProbe("python", "import torch", true);

        assertThat(pb.environment()).containsEntry("CUDA_VISIBLE_DEVICES", "-1");
    }

    @Test
    void probeProcessBuilderLeavesCudaVisibleDevicesUnsetWhenNotForceCpu() {
        ProcessBuilder pb = runner.construirProcessBuilderProbe("python", "import torch", false);

        assertThat(pb.environment()).doesNotContainKey("CUDA_VISIBLE_DEVICES");
    }

    @Test
    void setUseGpuDefaultsToTrue() {
        assertThat(runner.isUseGpu()).isTrue();
    }

    @Test
    void setUseGpuUpdatesFlag() {
        runner.setUseGpu(false);
        assertThat(runner.isUseGpu()).isFalse();

        runner.setUseGpu(true);
        assertThat(runner.isUseGpu()).isTrue();
    }

    @Test
    void forceCpuParaProbesIsFalseWhenGpuEnabled() {
        assertThat(runner.forceCpuParaProbes(true)).isFalse();
    }

    @Test
    void forceCpuParaProbesIsTrueWhenGpuDisabled() {
        assertThat(runner.forceCpuParaProbes(false)).isTrue();
    }
}
