package ar.scraper.config;

import ar.scraper.atributos.ExtractorDeAtributosBelleza;
import ar.scraper.atributos.ExtractorDeAtributosCalzado;
import ar.scraper.atributos.ExtractorDeAtributosCelular;
import ar.scraper.atributos.ExtractorDeAtributosElectrodomesticos;
import ar.scraper.atributos.ExtractorDeAtributosHogar;
import ar.scraper.atributos.ExtractorDeAtributosJuguete;
import ar.scraper.atributos.ExtractorDeAtributosSuplemento;
import ar.scraper.catalog.AtributosPort;
import ar.scraper.catalog.ExtractorDeAtributos;
import ar.scraper.catalog.IndexadorDeAtributos;
import ar.scraper.catalog.RegistroDeExtractoresDeAtributos;
import ar.scraper.catalog.ReposicionDeAtributos;
import ar.scraper.pcs.ExtractorDeAtributosTecnologia;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class AtributosConfig {

    @Bean
    ExtractorDeAtributosTecnologia extractorDeAtributosTecnologia() {
        return new ExtractorDeAtributosTecnologia();
    }

    @Bean
    ExtractorDeAtributosSuplemento extractorDeAtributosSuplemento() {
        return new ExtractorDeAtributosSuplemento();
    }

    @Bean
    ExtractorDeAtributosBelleza extractorDeAtributosBelleza() {
        return new ExtractorDeAtributosBelleza();
    }

    @Bean
    ExtractorDeAtributosCalzado extractorDeAtributosCalzado() {
        return new ExtractorDeAtributosCalzado();
    }

    @Bean
    ExtractorDeAtributosJuguete extractorDeAtributosJuguete() {
        return new ExtractorDeAtributosJuguete();
    }

    @Bean
    ExtractorDeAtributosCelular extractorDeAtributosCelular() {
        return new ExtractorDeAtributosCelular();
    }

    @Bean
    ExtractorDeAtributosElectrodomesticos extractorDeAtributosElectrodomesticos() {
        return new ExtractorDeAtributosElectrodomesticos();
    }

    @Bean
    ExtractorDeAtributosHogar extractorDeAtributosHogar() {
        return new ExtractorDeAtributosHogar();
    }

    @Bean
    RegistroDeExtractoresDeAtributos registroDeExtractoresDeAtributos(List<ExtractorDeAtributos> extractores) {
        return new RegistroDeExtractoresDeAtributos(extractores);
    }

    @Bean
    IndexadorDeAtributos indexadorDeAtributos(AtributosPort port) {
        return new IndexadorDeAtributos(port);
    }

    @Bean
    ReposicionDeAtributos reposicionDeAtributos(AtributosPort port, RegistroDeExtractoresDeAtributos registro) {
        return new ReposicionDeAtributos(port, registro);
    }
}
