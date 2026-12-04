package ar.scraper.pcs.reglas;

import ar.scraper.pcs.ContextoDeArmado;
import ar.scraper.model.atributos.tecnologia.TechSpecs;
import ar.scraper.model.atributos.tecnologia.TipoAlmacenamiento;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("ReglaCapacidadMinima — candidato.capacidadGb() contra el piso pedido (fase 9, D3)")
class ReglaCapacidadMinimaTest {

    private final ContextoDeArmado contexto = ContextoDeArmado.inicial(450);

    private static TechSpecs conCapacidad(int gb) {
        return TechSpecs.builder().capacidadGb(gb).tipoAlmacenamiento(TipoAlmacenamiento.NVME).build();
    }

    @Test
    void noFiltraCuandoNoSePidioCapacidad() {
        assertThat(new ReglaCapacidadMinima(null).permite(TechSpecs.EMPTY, contexto)).isTrue();
    }

    @Test
    void permiteExactamenteElPiso() {
        assertThat(new ReglaCapacidadMinima(1024).permite(conCapacidad(1024), contexto)).isTrue();
    }

    @Test
    void permiteMasQueElPiso() {
        assertThat(new ReglaCapacidadMinima(1024).permite(conCapacidad(2048), contexto)).isTrue();
    }

    @Test
    void vetaPorDebajoDelPiso() {
        assertThat(new ReglaCapacidadMinima(1024).permite(conCapacidad(512), contexto)).isFalse();
    }

    @Test
    void laAbstencionVetaCuandoSePidioCapacidad() {
        assertThat(new ReglaCapacidadMinima(512).permite(conCapacidad(0), contexto)).isFalse();
    }

    @Test
    void elMotivoNombraElPisoPedido() {
        assertThat(new ReglaCapacidadMinima(1024).motivo()).contains("1024");
    }
}
