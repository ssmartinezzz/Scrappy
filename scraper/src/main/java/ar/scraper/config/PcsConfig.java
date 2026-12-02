package ar.scraper.config;

import ar.scraper.pcs.TechSpecsIndexer;
import ar.scraper.pcs.PcBuilder;
import ar.scraper.pcs.TechSpecsPort;
import ar.scraper.pcs.capacidad.CatalogoDeCapacidades;
import ar.scraper.pcs.capacidad.NivelAlmacenamiento;
import ar.scraper.pcs.capacidad.NivelCapacidad;
import ar.scraper.pcs.capacidad.NivelFuente;
import ar.scraper.pcs.capacidad.NivelGpu;
import ar.scraper.pcs.capacidad.NivelLiquida;
import ar.scraper.pcs.capacidad.NivelRam;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class PcsConfig {

    @Bean
    PcBuilder pcBuilder() {
        return new PcBuilder();
    }

    @Bean
    TechSpecsIndexer techSpecsIndexer(TechSpecsPort port) {
        return new TechSpecsIndexer(port);
    }

    @Bean
    NivelAlmacenamiento nivelAlmacenamiento() {
        return new NivelAlmacenamiento();
    }

    @Bean
    NivelRam nivelRam() {
        return new NivelRam();
    }

    @Bean
    NivelGpu nivelGpu() {
        return new NivelGpu();
    }

    @Bean
    NivelFuente nivelFuente() {
        return new NivelFuente();
    }

    @Bean
    NivelLiquida nivelLiquida() {
        return new NivelLiquida();
    }

    @Bean
    CatalogoDeCapacidades catalogoDeCapacidades(List<NivelCapacidad> niveles) {
        return new CatalogoDeCapacidades(niveles);
    }
}
