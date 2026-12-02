package ar.scraper.web;

import ar.scraper.db.UsuarioRepository;
import ar.scraper.security.PasswordHasher;
import ar.scraper.security.JwtAuthFilter;
import ar.scraper.security.RefreshTokenService;
import ar.scraper.security.SecurityConfig;
import ar.scraper.security.reset.PasswordResetService;
import ar.scraper.security.TokenService;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthEndpoints.class)
@Import({SecurityConfig.class, JwtAuthFilter.class})
@TestPropertySource(properties = "auth.jwt.secret=un-secreto-de-al-menos-32-bytes-para-hs256")
@Epic("Security")
@Feature("Login")
@Story("POST /api/auth/login is actually mapped")
@DisplayName("AuthEndpoints — HTTP mapping")
class AuthEndpointsMappingTest {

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
    @DisplayName("POST /api/auth/login is routed — bad credentials reach the endpoint and get 401")
    void loginIsMappedAndReturnsUnauthorizedForBadCredentials() throws Exception {
        when(usuarios.buscarActivaPorUsername(anyString())).thenReturn(Optional.empty());
        when(hasher.verify(any(), any())).thenReturn(false);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"ana\",\"password\":\"mal\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("GET /api/auth/login is refused before it ever reaches a mapping")
    void loginIsPostOnly() throws Exception {
        mockMvc.perform(get("/api/auth/login"))
                .andExpect(status().isUnauthorized());
    }
}
