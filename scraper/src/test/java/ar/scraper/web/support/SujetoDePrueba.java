package ar.scraper.web.support;

import ar.scraper.security.AuthenticatedSubject;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.sql.DataSource;
import java.util.List;
import java.util.UUID;

public final class SujetoDePrueba {

    private SujetoDePrueba() {
    }

    public static UUID entrar(DataSource dataSource, String rol) {
        UUID id = ar.scraper.db.support.UsuarioDePrueba.crear(dataSource, "test-" + rol.toLowerCase(), rol);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new AuthenticatedSubject(id, "test-" + rol.toLowerCase()),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
        return id;
    }

    public static UUID entrar(String rol) {
        UUID id = UUID.randomUUID();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        new AuthenticatedSubject(id, "test-" + rol.toLowerCase()),
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + rol))));
        return id;
    }

    public static void salir() {
        SecurityContextHolder.clearContext();
    }
}
