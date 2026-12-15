package ar.scraper.web;

import ar.scraper.tipoproducto.ReposicionDeTipos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ReposicionDeTiposAlArrancar — backfills the product type after Flyway and never stops the boot")
class ReposicionDeTiposAlArrancarTest {

    @Test
    @DisplayName("the backfill runs once when the application is ready")
    void reponeAlArrancar() {
        ReposicionDeTipos reposicion = mock(ReposicionDeTipos.class);
        when(reposicion.reponer()).thenReturn(120);

        ScraperService service = mock(ScraperService.class);

        new ReposicionDeTiposAlArrancar(reposicion, service).alArrancar();

        verify(reposicion).reponer();
        verify(service).recargarCatalogo();
    }

    @Test
    @DisplayName("the in-memory catalog is not reloaded when no row changed")
    void sinCambiosNoRecarga() {
        ReposicionDeTipos reposicion = mock(ReposicionDeTipos.class);
        when(reposicion.reponer()).thenReturn(0);
        ScraperService service = mock(ScraperService.class);

        new ReposicionDeTiposAlArrancar(reposicion, service).alArrancar();

        verify(service, never()).recargarCatalogo();
    }

    @Test
    @DisplayName("a failing backfill never stops the boot")
    void unFalloNoTumbaElArranque() {
        ReposicionDeTipos reposicion = mock(ReposicionDeTipos.class);
        when(reposicion.reponer()).thenThrow(new IllegalStateException("db"));

        assertThatCode(() -> new ReposicionDeTiposAlArrancar(reposicion, mock(ScraperService.class)).alArrancar()).doesNotThrowAnyException();
    }
}
