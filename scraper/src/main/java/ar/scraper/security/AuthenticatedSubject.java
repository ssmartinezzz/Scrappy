package ar.scraper.security;

import java.util.UUID;

public record AuthenticatedSubject(UUID id, String username) {

    @Override
    public String toString() {
        return username;
    }
}
