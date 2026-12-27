package ar.scraper.scrape;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface ScrapeRunPort {

    long crear(UUID scrapeUuid, Instant startedAt, UUID triggeredBy, Long cronJobId,
               Collection<String> sitios);

    void marcarSitioEnCurso(long runId, String sitio, Instant cuando);

    void marcarSitioTerminado(long runId, String sitio, String status, int productosCount,
                              String error, Instant cuando);

    void finalizar(long runId, String status, int productosCount, Instant finishedAt);

    List<Long> marcarInterrumpidosAlArrancar(Instant cuando);

    Optional<CorridaInterrumpida> ultimaInterrumpida();

    void reabrir(long runId);

    List<Long> descartarInterrumpidas(Instant cuando);

    List<String> marcarAusentesDelRegistro(long runId, Collection<String> nombresActuales);

    boolean existeCorridaCompletada();

    Optional<UltimaCorrida> ultimaCompletada();

    Optional<Instant> startedAtDe(long runId);

    Map<String, Long> duracionesHistoricasMs();

    Map<String, Integer> ultimoRendimientoPositivo(long excluirRunId);

    Set<String> sitiosNuevos();
}
