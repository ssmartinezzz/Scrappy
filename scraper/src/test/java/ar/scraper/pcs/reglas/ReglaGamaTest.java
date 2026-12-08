package ar.scraper.pcs.reglas;

import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.model.atributos.tecnologia.Gama;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ReglaGama — candidato.gama() vs la gama pedida; D2: la unica regla donde la abstencion veta")
class ReglaGamaTest {

    private final ReglaGama regla = new ReglaGama();

    @Test
    @DisplayName("does not veto when the candidate's gama matches the requested one")
    void noVetaCuandoCoincideConLaPedida() {
        ContextoDeArmado contexto = ContextoDeArmado.inicial(450, Gama.ALTA, ar.scraper.model.atributos.tecnologia.Certificacion.NINGUNA);
        TechSpecs cpu = TechSpecs.builder().gama(Gama.ALTA).build();

        assertThat(regla.permite(cpu, contexto)).isTrue();
    }

    @Test
    @DisplayName("vetoes when the candidate's gama is known but different from the requested one")
    void vetaCuandoDifiereDeLaPedida() {
        ContextoDeArmado contexto = ContextoDeArmado.inicial(450, Gama.ALTA, ar.scraper.model.atributos.tecnologia.Certificacion.NINGUNA);
        TechSpecs cpu = TechSpecs.builder().gama(Gama.MEDIA).build();

        assertThat(regla.permite(cpu, contexto)).isFalse();
    }

    @Test
    @DisplayName("D2: vetoes on abstention (candidato.gama()==DESCONOCIDA) when a gama was requested — the house's inverse")
    void vetaPorAbstencionCuandoSePidioGama() {
        ContextoDeArmado contexto = ContextoDeArmado.inicial(450, Gama.ALTA, ar.scraper.model.atributos.tecnologia.Certificacion.NINGUNA);

        assertThat(regla.permite(TechSpecs.EMPTY, contexto)).isFalse();
    }

    @Test
    @DisplayName("does not filter at all when no gama was requested (gamaPedida == null)")
    void noFiltraCuandoNoSePidioGama() {
        ContextoDeArmado contexto = ContextoDeArmado.inicial(450);

        assertThat(regla.permite(TechSpecs.EMPTY, contexto)).isTrue();
        assertThat(regla.permite(
                TechSpecs.builder().gama(Gama.BAJA).build(),
                contexto)).isTrue();
    }

    @Test
    @DisplayName("motivo explains what this rule vetoes")
    void motivoNoEstaVacio() {
        assertThat(regla.motivo()).isNotBlank();
    }
}
