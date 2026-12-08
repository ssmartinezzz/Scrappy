package ar.scraper.web;

import ar.scraper.catalog.ReposicionDeAtributos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ReposicionDeAtributosAlArrancar — backfills after Flyway and refreshes the in-memory catalog only if it wrote")
class ReposicionDeAtributosAlArrancarTest {

    private ReposicionDeAtributos reposicion;
    private ScraperService service;
    private ReposicionDeAtributosAlArrancar arranque;

    @BeforeEach
    void setUp() {
        reposicion = mock(ReposicionDeAtributos.class);
        service = mock(ScraperService.class);
        arranque = new ReposicionDeAtributosAlArrancar(reposicion, service);
    }

    @Test
    @DisplayName("nothing to backfill: the catalog in memory is left alone")
    void nadaQueReponer() {
        when(reposicion.reponer()).thenReturn(0);

        arranque.alArrancar();

        verify(service, never()).recargarCatalogo();
    }

    @Test
    @DisplayName("rows were written: the catalog in memory is reloaded so it carries the new attributes")
    void reponeYRecarga() {
        when(reposicion.reponer()).thenReturn(120);

        arranque.alArrancar();

        verify(service).recargarCatalogo();
    }

    @Test
    @DisplayName("a failing backfill never stops the boot")
    void unFalloNoTumbaElArranque() {
        when(reposicion.reponer()).thenThrow(new IllegalStateException("db"));

        assertThatCode(arranque::alArrancar).doesNotThrowAnyException();
        verify(service, never()).recargarCatalogo();
    }
}
