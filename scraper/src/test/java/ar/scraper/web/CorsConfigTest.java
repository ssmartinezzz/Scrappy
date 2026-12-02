package ar.scraper.web;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import ar.scraper.db.UsuarioRepository;
import ar.scraper.security.JwtAuthFilter;
import ar.scraper.security.SecurityConfig;
import ar.scraper.security.TokenService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RootController.class)
@Import({CorsConfig.class, SecurityConfig.class, JwtAuthFilter.class, TokenService.class})
@TestPropertySource(properties = {
        "app.cors.allowed-origins=http://localhost:5173",
        "auth.jwt.secret=un-secreto-de-al-menos-32-bytes-para-hs256"
})
@Epic("REST API")
@Feature("CORS configuration")
@Story("API-only backend cross-origin policy")
@DisplayName("CorsConfig — allowed vs disallowed origins, non-SPA root response")
class CorsConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UsuarioRepository usuarios;

    @Test
    @DisplayName("request from the configured allowed origin succeeds and echoes Access-Control-Allow-Origin")
    void allowedOriginSucceeds() throws Exception {
        mockMvc.perform(get("/").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    @DisplayName("request from a disallowed origin is blocked (403)")
    void disallowedOriginIsBlocked() throws Exception {
        mockMvc.perform(get("/").header("Origin", "http://evil.example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("GET / returns a non-SPA JSON status response, not index.html")
    void rootReturnsNonSpaJsonResponse() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(org.springframework.http.MediaType.APPLICATION_JSON))
                .andExpect(content().string(not(containsString("<html"))));
    }
}
