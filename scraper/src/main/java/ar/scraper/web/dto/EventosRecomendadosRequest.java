package ar.scraper.web.dto;

import ar.scraper.api.ApiException;
import ar.scraper.feedback.RecomendacionEvento;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpStatus;

import java.util.List;
import java.util.Set;

public record EventosRecomendadosRequest(List<Evento> eventos) {

    public static final int MAX_EVENTOS = 200;
    public static final int MAX_URL = 2048;
    private static final Set<String> TIPOS = Set.of("impresion", "detalle", "ver", "favorito", "like", "dislike");

    public record Evento(String url, String tipo, Integer dwellMs, Integer posicion) {
    }

    public List<RecomendacionEvento> validar() {
        if (eventos == null || eventos.isEmpty()) {
            throw invalida("eventos es obligatorio y no puede estar vacío");
        }
        if (eventos.size() > MAX_EVENTOS) {
            throw invalida("eventos admite como máximo " + MAX_EVENTOS + " elementos");
        }
        return eventos.stream().map(EventosRecomendadosRequest::validar).toList();
    }

    private static RecomendacionEvento validar(Evento e) {
        if (e == null || StringUtils.isBlank(e.url())) {
            throw invalida("cada evento necesita url");
        }
        if (e.url().length() > MAX_URL) {
            throw invalida("url admite como máximo " + MAX_URL + " caracteres");
        }
        if (e.tipo() == null || !TIPOS.contains(e.tipo())) {
            throw invalida("tipo desconocido: " + e.tipo());
        }
        if (e.dwellMs() != null && e.dwellMs() < 0) {
            throw invalida("dwellMs no puede ser negativo");
        }
        if (e.posicion() != null && e.posicion() < 0) {
            throw invalida("posicion no puede ser negativa");
        }
        return new RecomendacionEvento(e.url(), e.tipo(), e.dwellMs(), e.posicion());
    }

    private static ApiException invalida(String mensaje) {
        return new ApiException(HttpStatus.BAD_REQUEST, "solicitud_invalida", mensaje);
    }
}
