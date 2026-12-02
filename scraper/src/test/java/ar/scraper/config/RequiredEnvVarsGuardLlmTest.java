package ar.scraper.config;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Configuration")
@Feature("Environment-only config fail-fast")
@Story("LLM agent config stays optional (D6)")
@DisplayName("RequiredEnvVarsGuard — LLM_* vars are never required")
class RequiredEnvVarsGuardLlmTest {

    @Test
    @DisplayName("REQUIRED_VARS contains no LLM_* entry")
    void requiredVarsExcludesAnyLlmVar() {
        assertThat(RequiredEnvVarsGuard.REQUIRED_VARS)
                .noneMatch(v -> v.startsWith("LLM_"));
    }
}
