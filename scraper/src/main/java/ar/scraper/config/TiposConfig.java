package ar.scraper.config;

import ar.scraper.model.AgrupadorDeOfertas;
import ar.scraper.tipoproducto.AgrupadorPorTipo;
import ar.scraper.tipoproducto.RegistroDeResolutoresDeTipo;
import ar.scraper.tipoproducto.ReposicionDeTipos;
import ar.scraper.tipoproducto.TiposPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class TiposConfig {

    @Bean
    RegistroDeResolutoresDeTipo registroDeResolutoresDeTipo() {
        return RegistroDeResolutoresDeTipo.porDefecto();
    }

    @Bean
    ReposicionDeTipos reposicionDeTipos(TiposPort port, RegistroDeResolutoresDeTipo registro) {
        return new ReposicionDeTipos(port, registro);
    }

    @Bean
    AgrupadorDeOfertas agrupadorPorTipo() {
        return new AgrupadorPorTipo();
    }
}
