package ar.scraper.indices;

import ar.scraper.testsupport.TestRubros;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IndicesEdgesTest {

    private static PuntoIndice punto(Indice i, String fecha, double valor) {
        return new PuntoIndice(i, LocalDate.parse(fecha), valor);
    }

    private static final class Memoria implements IndicePort {
        final List<PuntoIndice> filas = new ArrayList<>();

        @Override
        public void guardar(List<PuntoIndice> puntos) {
            filas.addAll(puntos);
        }

        @Override
        public List<PuntoIndice> serie(Indice indice) {
            return filas.stream().filter(p -> p.indice() == indice).toList();
        }
    }

    @Test
    void labelsAreTheUserFacingNames() {
        assertThat(Indice.IPC.etiqueta()).isEqualTo("inflacion");
        assertThat(Indice.USD_OFICIAL.etiqueta()).isEqualTo("dolar oficial");
    }

    @Test
    void aZeroAnchorGivesNoVariationInsteadOfInfinity() {
        Serie mensual = new Serie(Indice.IPC, List.of(punto(Indice.IPC, "2026-01-31", 0), punto(Indice.IPC, "2026-02-28", 5)));
        Serie diaria = new Serie(Indice.USD_OFICIAL,
                List.of(punto(Indice.USD_OFICIAL, "2026-01-28", 0), punto(Indice.USD_OFICIAL, "2026-02-28", 5)));

        assertThat(mensual.variacionHace(1)).isEmpty();
        assertThat(diaria.variacionHace(1)).isEmpty();
    }

    @Test
    void aPositiveAnchorGivesThePercentageChange() {
        Serie s = new Serie(Indice.IPC, List.of(punto(Indice.IPC, "2026-01-31", 100), punto(Indice.IPC, "2026-02-28", 103)));
        assertThat(s.variacionHace(1).orElseThrow()).isCloseTo(3.0, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void theServiceExposesMonthlyVariationDeflatorAndRefreshDate() {
        Memoria db = new Memoria();
        db.guardar(List.of(punto(Indice.IPC, "2026-01-31", 100), punto(Indice.IPC, "2026-02-28", 110)));
        IndiceService service = new IndiceService(db, Map.of(), TestRubros.deflactor());

        assertThat(service.ultimaActualizacion()).isEqualTo("sin datos");
        service.cargarDesdeDB();

        assertThat(service.variacionMensual(Indice.IPC).orElseThrow()).isCloseTo(10.0, org.assertj.core.data.Offset.offset(1e-9));
        assertThat(service.variacionMensual(Indice.USD_OFICIAL)).isEmpty();
        assertThat(service.deflactorParaRubro("indumentaria", "Remera", LocalDate.parse("2026-01-31"),
                LocalDate.parse("2026-02-28"))).isNotNull();
    }

    @Test
    void aSuccessfulRefreshStampsToday() {
        Memoria db = new Memoria();
        FuenteIndicePort ok = i -> List.of(punto(i, "2026-01-31", 1), punto(i, "2026-02-28", 2));
        IndiceService service = new IndiceService(db, Map.of(Indice.IPC, ok), TestRubros.deflactor());
        service.cargarDesdeDB();

        service.refrescar();

        assertThat(service.ultimaActualizacion()).isEqualTo(LocalDate.now().toString());
    }

    @Test
    void chainWithNoSourcesNamesTheIndex() {
        assertThatThrownBy(() -> new FuenteIndiceEncadenada(List.of()).descargar(Indice.IPC))
                .isInstanceOf(FuenteIndiceException.class)
                .hasMessage("Sin fuentes configuradas para IPC");
    }

    @Test
    void chainRethrowsTheLastFailure() {
        FuenteIndicePort rota = i -> { throw new FuenteIndiceException("primera"); };
        FuenteIndicePort corta = i -> List.of();

        assertThatThrownBy(() -> new FuenteIndiceEncadenada(List.of(rota, corta)).descargar(Indice.IPC))
                .isInstanceOf(FuenteIndiceException.class)
                .hasMessageContaining("devolvió 0 punto(s)");
    }
}
