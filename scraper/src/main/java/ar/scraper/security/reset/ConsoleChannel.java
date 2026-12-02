package ar.scraper.security.reset;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "password.reset.channel", havingValue = "console", matchIfMissing = true)
public class ConsoleChannel implements PasswordResetChannel {

    private static final Logger LOG = LoggerFactory.getLogger(ConsoleChannel.class);

    @Override
    public void enviar(String destino, String enlace) {
        LOG.info("""

                ╔══════════════════════════════════════════════════════════════╗
                ║  RESETEO DE CONTRASEÑA — canal `console`                     ║
                ╠══════════════════════════════════════════════════════════════╣
                ║  Para:  {}
                ║
                ║  El link (con el token de un solo uso) NO se escribe acá: es
                ║  la credencial entera. Para verlo en desarrollo, subí este
                ║  logger a DEBUG; en producción usá el canal SMTP.
                ║  Un solo uso, vence en 30 minutos.
                ╚══════════════════════════════════════════════════════════════╝
                """, destino);
        LOG.debug("[RESET] link para {}: {}", destino, enlace);
    }
}
