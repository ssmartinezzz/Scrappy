package ar.scraper.security;

import ar.scraper.db.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.commons.lang3.StringUtils;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final Logger LOG = LoggerFactory.getLogger(RefreshTokenService.class);

    public static final Duration VIDA = Duration.ofDays(14);

    public static final Duration GRACIA = Duration.ofSeconds(10);

    private static final int TOKEN_BYTES = 32;
    private static final int NONCE_BYTES = 32;

    private final RefreshTokenRepository repo;
    private final TokenService accessTokens;
    private final Clock reloj;
    private final SecureRandom random = new SecureRandom();

    private final Map<String, Replay> replays = new ConcurrentHashMap<>();

    public record Sesion(String refreshToken, String csrfNonce, UUID familyId, Instant expiraEn) {}

    public sealed interface Resultado permits Rotada, Replay, Rechazada, ReusoDetectado, CsrfInvalido {}

    public record Rotada(String accessToken, Sesion sesion) implements Resultado {}

    public record Replay(String accessToken, Sesion sesion, Instant vence) implements Resultado {}

    public record Rechazada(String motivo) implements Resultado {}

    public record ReusoDetectado() implements Resultado {}

    public record CsrfInvalido() implements Resultado {}

    public Sesion abrir(UUID usuarioId) {
        return emitir(usuarioId, UUID.randomUUID());
    }

    public Optional<Sesion> abrirSiCorresponde(UUID usuarioId, boolean esServicio) {
        return esServicio ? Optional.empty() : Optional.of(abrir(usuarioId));
    }

    public Resultado rotar(String rawToken, String nonce) {
        return rotar(rawToken, nonce, false);
    }

    public Resultado rotar(String rawToken, String nonce, boolean bootstrapAdmitido) {
        if (StringUtils.isBlank(rawToken)) {
            return new Rechazada("sin token");
        }

        Instant ahora = reloj.instant();
        purgarReplaysVencidos(ahora);

        Optional<RefreshTokenRepository.Fila> quiza = repo.buscar(rawToken);
        if (quiza.isEmpty()) {
            return new Rechazada("desconocido");
        }
        RefreshTokenRepository.Fila fila = quiza.get();

        if (!nonceCoincide(fila.csrfNonce(), nonce, bootstrapAdmitido)) {
            return new CsrfInvalido();
        }

        if (fila.revocado()) {
            return new Rechazada("revocado");
        }
        if (!ahora.isBefore(fila.expiresAt())) {
            return new Rechazada("vencido");
        }

        if (fila.rotado()) {
            Replay replay = replays.get(RefreshTokenRepository.hash(rawToken));
            if (replay != null && ahora.isBefore(replay.vence())) {
                return replay;
            }
            LOG.warn("[AUTH] refresh token reusado fuera de la ventana de gracia — se revoca la familia {}",
                    fila.familyId());
            repo.revocarFamilia(fila.familyId(), ahora);
            olvidarReplaysDe(fila.familyId());
            return new ReusoDetectado();
        }

        if (!repo.marcarRotado(fila.id(), ahora)) {
            return new Rechazada("ya rotado");
        }

        Sesion sucesor = emitir(fila.usuarioId(), fila.familyId());
        Rotada rotada = new Rotada(accessTokens.emitir(fila.usuarioId()), sucesor);
        replays.put(RefreshTokenRepository.hash(rawToken),
                new Replay(rotada.accessToken(), sucesor, ahora.plus(GRACIA)));
        return rotada;
    }

    public boolean cerrar(String rawToken, String nonce) {
        if (StringUtils.isBlank(rawToken)) {
            return false;
        }
        Optional<RefreshTokenRepository.Fila> quiza = repo.buscar(rawToken);
        if (quiza.isEmpty()) {
            return false;
        }
        RefreshTokenRepository.Fila fila = quiza.get();
        if (!nonceCoincide(fila.csrfNonce(), nonce, false)) {
            return false;
        }
        repo.revocarFamilia(fila.familyId(), reloj.instant());
        olvidarReplaysDe(fila.familyId());
        return true;
    }

    public int revocarTodasLasDe(UUID usuarioId) {
        return repo.revocarTodasLasDe(usuarioId, reloj.instant());
    }

    private void olvidarReplaysDe(UUID familyId) {
        replays.values().removeIf(replay -> replay.sesion().familyId().equals(familyId));
    }

    private Sesion emitir(UUID usuarioId, UUID familyId) {
        String token = aleatorio(TOKEN_BYTES);
        String nonce = aleatorio(NONCE_BYTES);
        Instant vence = reloj.instant().plus(VIDA);
        repo.crear(usuarioId, token, familyId, nonce, vence);
        return new Sesion(token, nonce, familyId, vence);
    }

    private String aleatorio(int bytes) {
        byte[] buffer = new byte[bytes];
        random.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    private static boolean nonceCoincide(String esperado, String recibido, boolean bootstrapAdmitido) {
        if (esperado == null) {
            return true;
        }
        if (recibido == null) {
            return bootstrapAdmitido;
        }
        return java.security.MessageDigest.isEqual(
                esperado.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                recibido.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private void purgarReplaysVencidos(Instant ahora) {
        replays.values().removeIf(replay -> !ahora.isBefore(replay.vence()));
    }
}
