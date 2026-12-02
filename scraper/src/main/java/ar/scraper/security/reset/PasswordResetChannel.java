package ar.scraper.security.reset;

public interface PasswordResetChannel {

    void enviar(String destino, String enlace);
}
