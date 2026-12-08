package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosAlmacenamiento;
import ar.scraper.model.atributos.AtributosCooler;
import ar.scraper.model.atributos.AtributosCpu;
import ar.scraper.model.atributos.AtributosFuente;
import ar.scraper.model.atributos.AtributosGabinete;
import ar.scraper.model.atributos.AtributosGpu;
import ar.scraper.model.atributos.AtributosMiniPc;
import ar.scraper.model.atributos.AtributosMotherboard;
import ar.scraper.model.atributos.AtributosRam;

import java.util.function.Consumer;

public final class RasgosTecnologia implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        String c = RasgosTipados.categoria(p);
        switch (p.atributos()) {
            case AtributosCpu a -> {
                RasgosTipados.categorico(c, "socket", a.socket(), rasgos);
                RasgosTipados.enumerado(c, "gama", a.gama(), rasgos);
                RasgosTipados.categorico(c, "chip", a.marcaChip(), rasgos);
                RasgosTipados.categorico(c, "modelo", a.modelo(), rasgos);
            }
            case AtributosMotherboard a -> {
                RasgosTipados.categorico(c, "socket", a.socket(), rasgos);
                RasgosTipados.categorico(c, "ddr", a.ddr(), rasgos);
                RasgosTipados.categorico(c, "formato", a.formFactor(), rasgos);
                RasgosTipados.categorico(c, "chip", a.marcaChip(), rasgos);
                if (a.wifi()) RasgosTipados.categorico(c, "wifi", "si", rasgos);
            }
            case AtributosRam a -> {
                RasgosTipados.categorico(c, "ddr", a.ddr(), rasgos);
                RasgosTipados.categorico(c, "memoria", a.tipoMemoria(), rasgos);
                RasgosTipados.numerico(c, EscalasDeRasgos.RAM_VELOCIDAD, a.velocidadMhz(), rasgos);
            }
            case AtributosGpu a -> {
                RasgosTipados.categorico(c, "chip", a.marcaChip(), rasgos);
                RasgosTipados.enumerado(c, "gama", a.gama(), rasgos);
                RasgosTipados.categorico(c, "modelo", a.modelo(), rasgos);
            }
            case AtributosFuente a -> RasgosTipados.enumerado(c, "certificacion", a.certificacion(), rasgos);
            case AtributosGabinete a -> {
                RasgosTipados.categorico(c, "formato", a.formFactor(), rasgos);
                RasgosTipados.enumerado(c, "tamanio", a.tamanioGabinete(), rasgos);
            }
            case AtributosCooler a -> {
                RasgosTipados.enumerado(c, "tipo", a.tipoCooler(), rasgos);
                RasgosTipados.enumerado(c, "disipador", a.claseDisipador(), rasgos);
                for (String socket : a.socketsSoportados()) RasgosTipados.categorico(c, "socket", socket, rasgos);
            }
            case AtributosAlmacenamiento a -> RasgosTipados.enumerado(c, "tipo", a.tipoAlmacenamiento(), rasgos);
            case AtributosMiniPc a -> {
                RasgosTipados.enumerado(c, "gama", a.gama(), rasgos);
                RasgosTipados.categorico(c, "chip", a.marcaChip(), rasgos);
            }
            default -> {
            }
        }
    }
}
