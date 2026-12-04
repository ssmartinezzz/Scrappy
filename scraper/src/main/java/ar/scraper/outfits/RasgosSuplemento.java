package ar.scraper.outfits;

import ar.scraper.model.Product;
import ar.scraper.model.atributos.AtributosSuplemento;

import java.util.function.Consumer;

public final class RasgosSuplemento implements ExtractorDeRasgos {

    @Override
    public void agregar(Product p, Consumer<String> rasgos) {
        if (!(p.atributos() instanceof AtributosSuplemento a)) return;
        String c = RasgosTipados.categoria(p);
        RasgosTipados.categorico(c, "subtipo", a.subtipo(), rasgos);
        EscalaDeRasgos escala = switch (a.tamanioFamilia()) {
            case MASA -> EscalasDeRasgos.SUPLEMENTO_MASA;
            case VOLUMEN -> EscalasDeRasgos.SUPLEMENTO_VOLUMEN;
            case CONTEO -> EscalasDeRasgos.SUPLEMENTO_CONTEO;
            case DESCONOCIDA -> null;
        };
        if (escala != null) RasgosTipados.numerico(c, escala, a.tamanioValor(), rasgos);
    }
}
