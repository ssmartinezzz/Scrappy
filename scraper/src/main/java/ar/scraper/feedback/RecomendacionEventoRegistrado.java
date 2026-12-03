package ar.scraper.feedback;

import java.time.Instant;
import java.util.UUID;

public record RecomendacionEventoRegistrado(UUID usuarioId, String url, String tipo, Integer dwellMs,
                                            Integer posicion, Instant ocurridoEn) {
}
