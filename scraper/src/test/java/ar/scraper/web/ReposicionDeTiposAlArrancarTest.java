package ar.scraper.web;

import ar.scraper.tipoproducto.ReposicionDeTipos;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ReposicionDeTiposAlArrancar — backfills the product type after Flyway and never stops the boot")
class ReposicionDeTiposAlArrancarTest {

    @Test
    @DisplayName("the backfill runs once when the application is ready")
    void reponeAlArrancar() {
        ReposicionDeTipos reposicion = mock(ReposicionDeTipos.class);
        when(reposicion.reponer()).thenReturn(120);

        new ReposicionDeTiposAlArrancar(reposicion).alArrancar();

        verify(reposicion).reponer();
    }

    @Test
    @DisplayName("a failing backfill never stops the boot")
    void unFalloNoTumbaElArranque() {
        ReposicionDeTipos reposicion = mock(ReposicionDeTipos.class);
        when(reposicion.reponer()).thenThrow(new IllegalStateException("db"));

        assertThatCode(() -> new ReposicionDeTiposAlArrancar(reposicion).alArrancar()).doesNotThrowAnyException();
    }
}
