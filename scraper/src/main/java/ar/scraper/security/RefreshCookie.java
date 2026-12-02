package ar.scraper.security;

import org.springframework.http.ResponseCookie;

import java.time.Duration;

public final class RefreshCookie {

    public static final String NOMBRE = "refresh";
    public static final String PATH = "/api/auth/refresh";

    private RefreshCookie() {
    }

    public static ResponseCookie emitir(String rawToken, Duration vida) {
        return base(rawToken).maxAge(vida).build();
    }

    public static ResponseCookie limpiar() {
        return base("").maxAge(0).build();
    }

    private static ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(NOMBRE, valor)
                .httpOnly(true)
                .secure(true)
                .sameSite("Strict")
                .path(PATH);
    }
}
