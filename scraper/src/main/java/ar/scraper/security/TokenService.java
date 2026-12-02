package ar.scraper.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import org.apache.commons.lang3.StringUtils;

@Component
public class TokenService {

    public static final Duration TTL = Duration.ofMinutes(15);

    private static final int MIN_SECRET_BYTES = 32;

    private final byte[] secreto;
    private final Clock reloj;

    public TokenService(@Value("${auth.jwt.secret}") String secreto, Clock reloj) {
        byte[] bytes = secreto == null ? new byte[0] : secreto.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "AUTH_JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes for HS256; got "
                            + bytes.length + ". A short key makes the signature forgeable, which defeats "
                            + "the entire point of signing the token.");
        }
        if (Placeholders.isExample(secreto)) {
            throw new IllegalStateException(
                    "AUTH_JWT_SECRET still holds an .env.example placeholder, which is public and long "
                            + "enough to pass the length check. A world-known key lets anyone forge a token "
                            + "for any account. Generate one with `openssl rand -base64 48` and restart.");
        }
        this.secreto = bytes;
        this.reloj = reloj;
    }

    public String emitir(UUID usuarioId) {
        Instant ahora = reloj.instant();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(usuarioId.toString())
                .issueTime(Date.from(ahora))
                .expirationTime(Date.from(ahora.plus(TTL)))
                .jwtID(UUID.randomUUID().toString())
                .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secreto));
            return jwt.serialize();
        } catch (Exception e) {
            throw new IllegalStateException("no se pudo firmar el access token", e);
        }
    }

    public Optional<UUID> verificar(String token) {
        if (StringUtils.isBlank(token)) {
            return Optional.empty();
        }
        try {
            SignedJWT jwt = SignedJWT.parse(token);

            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())) {
                return Optional.empty();
            }
            if (!jwt.verify(new MACVerifier(secreto))) {
                return Optional.empty();
            }
            Date vence = jwt.getJWTClaimsSet().getExpirationTime();
            if (vence == null || !reloj.instant().isBefore(vence.toInstant())) {
                return Optional.empty();
            }
            return Optional.of(UUID.fromString(jwt.getJWTClaimsSet().getSubject()));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public Optional<Instant> emitidoEn(String token) {
        if (verificar(token).isEmpty()) {
            return Optional.empty();
        }
        try {
            Date emitido = SignedJWT.parse(token).getJWTClaimsSet().getIssueTime();
            return Optional.ofNullable(emitido).map(Date::toInstant);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
