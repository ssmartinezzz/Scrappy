package ar.scraper.db.support;

import ar.scraper.db.NotificacionOutboxRepository;
import ar.scraper.db.PasswordResetRepository;
import ar.scraper.db.RefreshTokenRepository;
import ar.scraper.db.UsuarioRepository;

import javax.sql.DataSource;

public final class TestRepositories {

    private TestRepositories() {}

    public static UsuarioRepository usuarios(DataSource raw) {
        return TestTransactions.proxy(new UsuarioRepository(TestTransactions.aware(raw)),
                TestTransactions.manager(raw));
    }

    public static PasswordResetRepository passwordResets(DataSource raw) {
        return new PasswordResetRepository(TestTransactions.aware(raw));
    }

    public static RefreshTokenRepository refreshTokens(DataSource raw) {
        return new RefreshTokenRepository(TestTransactions.aware(raw));
    }

    public static NotificacionOutboxRepository notificaciones(DataSource raw) {
        return TestTransactions.proxy(new NotificacionOutboxRepository(TestTransactions.aware(raw)),
                TestTransactions.manager(raw));
    }
}
