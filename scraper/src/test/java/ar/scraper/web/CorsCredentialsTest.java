package ar.scraper.web;

import ar.scraper.db.UsuarioRepository;
import ar.scraper.security.PasswordHasher;
import ar.scraper.security.RefreshCookie;
import ar.scraper.security.RefreshTokenService;
import ar.scraper.security.reset.PasswordResetService;
import ar.scraper.security.TokenService;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.SecurityFilterAutoConfiguration;
import org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Epic("REST API")
@Feature("CORS configuration")
@Story("Credentials scoped to the refresh path only")
@DisplayName("CorsConfig — credentialed refresh path")
class CorsCredentialsTest {

    private static final String ORIGEN = "http://localhost:5173";

    @Nested
    @WebMvcTest(controllers = {RootController.class, AuthEndpoints.class},
            excludeAutoConfiguration = {SecurityAutoConfiguration.class,
                    SecurityFilterAutoConfiguration.class, ServletWebSecurityAutoConfiguration.class,
                    UserDetailsServiceAutoConfiguration.class})
    @Import(CorsConfig.class)
    @TestPropertySource(properties = "app.cors.allowed-origins=" + ORIGEN)
    @DisplayName("through the real filter/handler stack")
    class PorHttp {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private UsuarioRepository usuarios;
        @MockitoBean
        private PasswordHasher hasher;
        @MockitoBean
        private TokenService tokens;
        @MockitoBean
        private RefreshTokenService sesiones;

        @MockitoBean
        private PasswordResetService reseteos;

        @Test
        @DisplayName("the refresh path echoes the exact origin and allows credentials")
        void refreshPathAllowsCredentials() throws Exception {
            mockMvc.perform(options(RefreshCookie.PATH)
                            .header("Origin", ORIGEN)
                            .header("Access-Control-Request-Method", "POST"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGEN))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }

        @Test
        @DisplayName("the login path allows credentials too — its response plants the cookie")
        void loginPathAllowsCredentials() throws Exception {
            mockMvc.perform(options("/api/auth/login")
                            .header("Origin", ORIGEN)
                            .header("Access-Control-Request-Method", "POST"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGEN))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }

        @Test
        @DisplayName("every path outside the cookie-bearing pair grants no credentials")
        void otherPathsGrantNoCredentials() throws Exception {
            mockMvc.perform(options("/api/auth/password-reset/request")
                            .header("Origin", ORIGEN)
                            .header("Access-Control-Request-Method", "POST"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", ORIGEN))
                    .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        }
    }

    @Nested
    @DisplayName("structurally, without a context")
    class Estructural {

        private static final class RegistroVisible extends CorsRegistry {
            Map<String, CorsConfiguration> configuraciones() {
                return getCorsConfigurations();
            }
        }

        private CorsConfig configCon(String origenes) {
            CorsConfig config = new CorsConfig();
            ReflectionTestUtils.setField(config, "allowedOrigins", origenes);
            return config;
        }

        @Test
        @DisplayName("both cookie-bearing mappings are registered before the catch-all")
        void theCookieBearingMappingsComeFirst() {
            RegistroVisible registro = new RegistroVisible();

            configCon(ORIGEN).addCorsMappings(registro);

            List<String> patrones = List.copyOf(registro.configuraciones().keySet());
            assertThat(patrones)
                    .as("first match wins: registered after /**, a credentialed rule is never "
                            + "consulted and the browser silently drops the cookie")
                    .containsExactly(RefreshCookie.PATH, "/api/auth/login", "/**");
            assertThat(registro.configuraciones().get(RefreshCookie.PATH).getAllowCredentials()).isTrue();
            assertThat(registro.configuraciones().get("/api/auth/login").getAllowCredentials()).isTrue();
            assertThat(registro.configuraciones().get("/**").getAllowCredentials()).isFalse();
        }

        @Test
        @DisplayName("allowedHeaders stays '*' — valid under credentialed CORS because Spring echoes names")
        void allowedHeadersIsLeftAlone() {
            RegistroVisible registro = new RegistroVisible();

            configCon(ORIGEN).addCorsMappings(registro);

            assertThat(registro.configuraciones().get(RefreshCookie.PATH).getAllowedHeaders())
                    .containsExactly("*");
        }

        @Test
        @DisplayName("a wildcard origin fails at startup, naming the variable")
        void aWildcardOriginFailsAtStartup() {
            assertThatThrownBy(() -> configCon("*").validarOrigenes())
                    .as("left to Spring this surfaces as a 500 on login, at request time, "
                            + "pointing at CORS internals instead of at the variable")
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_CORS_ALLOWED_ORIGINS");
        }

        @Test
        @DisplayName("a wildcard hidden in a list is caught too")
        void aWildcardInsideAListIsCaught() {
            assertThatThrownBy(() -> configCon(ORIGEN + ",*").validarOrigenes())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_CORS_ALLOWED_ORIGINS");
        }

        @Test
        @DisplayName("an empty list fails at startup too")
        void anEmptyListFailsAtStartup() {
            assertThatThrownBy(() -> configCon("   ").validarOrigenes())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_CORS_ALLOWED_ORIGINS");
        }

        @Test
        @DisplayName("an explicit list starts normally")
        void anExplicitListIsAccepted() {
            assertThatCode(() -> configCon(ORIGEN + ",https://app.example.com").validarOrigenes())
                    .doesNotThrowAnyException();
        }
    }
}
