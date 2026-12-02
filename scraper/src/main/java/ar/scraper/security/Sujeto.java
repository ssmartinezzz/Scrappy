package ar.scraper.security;

import java.util.UUID;

public final class Sujeto {

    private Sujeto() {
    }

    public static final class SinSujeto extends RuntimeException {
        SinSujeto() {
            super("La operación es personal y no hay un sujeto autenticado.");
        }
    }

    public static UUID de(ActorResolver actorResolver) {
        return actorResolver.currentUsuarioId().orElseThrow(SinSujeto::new);
    }
}
