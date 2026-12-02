package ar.scraper.db.support;

import ar.scraper.db.UsuarioRepository;
import ar.scraper.db.support.TestRepositories;

import javax.sql.DataSource;
import java.util.UUID;

public final class UsuarioDePrueba {

    private UsuarioDePrueba() {
    }

    public static UUID crear(DataSource dataSource, String username) {
        return crear(dataSource, username, "VIEWER");
    }

    public static UUID crear(DataSource dataSource, String username, String rol) {
        UsuarioRepository repo = TestRepositories.usuarios(dataSource);
        repo.crear(username, null, "$argon2id$de-prueba", false);
        repo.asignarRol(username, rol);
        return repo.buscarActivaPorUsername(username).orElseThrow().id();
    }

    public static UUID yo(DataSource dataSource) {
        return crear(dataSource, "yo");
    }
}
