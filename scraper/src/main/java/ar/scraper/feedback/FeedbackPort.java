package ar.scraper.feedback;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface FeedbackPort {

    void guardarOutfitFeedbackItem(UUID usuarioId, String genero, String slot, String url,
                                   boolean liked, String estilo);

    List<OutfitItemRow> obtenerOutfitFeedback(UUID usuarioId);

    void limpiarOutfitFeedback(UUID usuarioId);

    void limpiarOutfitFeedback(UUID usuarioId, String estilo);

    void guardarCategoriaDismiss(UUID usuarioId, String categoria);

    void borrarCategoriaDismiss(UUID usuarioId, String categoria);

    Set<String> obtenerCategoriaDismiss(UUID usuarioId);

    void guardarRecomendacionEventos(UUID usuarioId, List<RecomendacionEvento> eventos);

    List<RecomendacionEventoRegistrado> obtenerRecomendacionEventos(int limite);

    List<RecomendacionEventoRegistrado> obtenerRecomendacionEventos(UUID usuarioId, int limite);
}
